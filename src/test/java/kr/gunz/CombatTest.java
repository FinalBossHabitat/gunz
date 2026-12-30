package kr.gunz;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class CombatTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError();}
    static void near(double a,double b) {check(Math.abs(a-b)<.00001);}
    public static void main(String[] args) throws IOException {
        var root=Path.of("src/main/resources");
        var arsenal=Arsenal.read(Files.newBufferedReader(root.resolve("weapons.json")));
        Map<String,Rules.Gun> guns=new HashMap<>();
        for (String row:Files.readAllLines(root.resolve("scopes.csv"))) {
            var p=Rules.Profile.parse(row);
            guns.put(p.model(),new Rules.Gun(Rules.Kit.ASSAULT,p,arsenal.get(p.model())));
        }
        var rocket=guns.get("tdm/sidewinder");
        near(Combat.resolve(rocket,Combat.Zone.BODY,false,0,1).amount(),36);
        near(Combat.resolve(rocket,Combat.Zone.BLAST,false,0,1).amount(),23);
        near(Combat.resolve(rocket,Combat.Zone.BLAST,false,80,.5).amount(),11.5);
        near(Combat.resolve(rocket,Combat.Zone.BLAST,true,0,1).amount(),0);
        near(Combat.resolve(guns.get("tdm/m79"),Combat.Zone.BLAST,false,0,1).amount(),20);
        check(guns.get("tdm/wither_skeleton").spec.radius()==0);
        for (var g:guns.values()) {
            if (g.weight<1 || g.weight>5) throw new AssertionError("No weight for "+g.weapon());
            check(Handling.weight(g.weapon()+"_aim")==g.weight);
        }
        check(Handling.weight("br/uhk416")==3 && Handling.weight("br/ump45")==2);
        near(Handling.penalty(5),.14);near(Handling.penalty(1),0);
        check(Handling.aimMillis(1)==120 && Handling.aimMillis(5)==280);
        check(Combat.Flight.of("tdm/twilight").allows(9,false,false));
        check(!Combat.Flight.of("tdm/twilight").allows(10,false,false));
        check(Combat.Flight.of("tdm/m200").allows(2,true,false));
        check(!Combat.Flight.of("tdm/m200").allows(3,false,true));
        check(!Combat.Flight.of("tdm/skeleton").allows(0,false,false));
        check(Combat.Flight.of("tdm/railgun").allows(99,false,true));
        check(Combat.Flight.of("tdm/med_h").allows(63,false,true));
        check(!Combat.Flight.of("tdm/med_s").allows(0,true,false));
        check(!Combat.Flight.of("br/railgun").allows(0,true,false));
        var tag=Combat.resolve(guns.get("br/marker"),Combat.Zone.BODY,false,10,1);
        check(tag.glow()==50 && tag.amount()==0);
        check(Combat.resolve(guns.get("br/marker"),Combat.Zone.BODY,true,10,1).glow()==0);
        var stun=Combat.resolve(guns.get("br/taser"),Combat.Zone.BODY,false,10,1);
        check(stun.blind()==20 && stun.slow()==30);
        check(Combat.resolve(guns.get("br/railgun"),Combat.Zone.FEET,false,10,1).blind()==60);
        check(Combat.resolve(guns.get("br/anticcrossbow"),Combat.Zone.BLAST,false,10,.5).slow()==60);
        System.out.println("99 weapon weights, penetration, ricochet and BR effects OK");
        var bot=new Combat.BotFire();
        bot.reset(0,2);
        check(bot.step(35,true,2,70)==Combat.BotFire.Action.WAIT);
        check(bot.step(36,true,2,70)==Combat.BotFire.Action.AIM);
        check(bot.step(45,false,2,70)==Combat.BotFire.Action.WAIT && bot.rounds==2);
        check(bot.step(55,true,2,70)==Combat.BotFire.Action.AIM);
        check(bot.step(64,true,2,70)==Combat.BotFire.Action.FIRE && bot.rounds==1);
        check(bot.step(74,true,2,70)==Combat.BotFire.Action.AIM);
        check(bot.step(83,true,2,70)==Combat.BotFire.Action.FIRE);
        check(bot.step(152,true,2,70)==Combat.BotFire.Action.WAIT);
        check(bot.step(153,true,2,70)==Combat.BotFire.Action.AIM);
        bot.interrupt(154);
        check(bot.step(162,true,2,70)==Combat.BotFire.Action.WAIT);
        bot.reset(200,30);
        check(bot.rounds==30 && !bot.locked && bot.ready==236);
        System.out.println("Bot telegraph, cover, reload, interruption and respawn reset OK");
        var injury=new Combat.Injury();
        injury.hit(2);injury.hit(2);
        for (int i=0;i<84;i++) check(!injury.canRecover());
        check(injury.canRecover());
        injury.hit(20);check(!injury.canRecover() && injury.ticks==307);
        injury.reset();check(injury.canRecover());
        var r=new Combat.Recoil();
        r.add(3,6,3);
        near(r.poll().pitch(),-2);
        r.add(-2,6,2);
        for(int i=0;i<2;i++) {
            var step=r.poll();near(step.yaw(),0);near(step.pitch(),-5);
        }
        check(r.poll()==null);
        r.add(1,1,6);r.clear();check(r.poll()==null);
        for (String model:List.of("tdm/p226","br/p226")) {
            var s=arsenal.get(model);
            for(double v:s.vertical()) {
                double y=Combat.Recoil.lift(model,v,s.factor(s.recoilScale(),2,true));
                int hold=Combat.Recoil.pistol(model)?2:0;
                if (model.startsWith("tdm/")) {
                    near(y,v*.9*.7);
                    near(Combat.Recoil.lift(model,v,s.factor(s.recoilScale(),2,false)),v*.9);
                    check(hold==0 && s.recover()==6);
                } else check(y>.95 && y<2 && hold==2);
                r.add(.2,y,s.recover(),hold);
                for (int t=0;t<hold;t++) near(r.poll().pitch(),0);
                double residual=.2;
                for (int i=0;i<s.recover();i++) {var impulse=r.poll();y+=impulse.pitch();residual+=impulse.yaw();}
                near(y,0);near(residual,0);check(r.poll()==null);
            }
        }
        near(Combat.Recoil.lift("tdm/hk416",1.4,.6),.84);
        System.out.println("TDM P226 source recoil, BR hold and complete recovery OK");
        var rifle=guns.get("tdm/hk416");
        var pair=new Rules.Loadout();
        var pistol=guns.get("tdm/p226");
        pair.reset(rifle,pistol);
        check(rifle.begin(0) && rifle.toggle(1));
        var discarded=pair.drop();
        check(pair.gun==null && pair.weapons[0]==null && pair.drop()==null);
        check(!discarded.aiming && discarded.triggerStart==-1 && discarded.rounds==29);
        pair.select(1,10);
        check(pair.gun==pistol && pair.pickup(discarded,11)==0 && pair.gun==pistol);
        check(pair.pickup(guns.get("br/g18"),11)==-1);
        pair.select(0,12);
        check(pair.gun==rifle && pair.gun.rounds==29 && pair.gun.reload(13));
        check(pair.drop()==rifle && rifle.finish==0 && rifle.rounds==29);
        check(pair.pickup(rifle,50)==0 && pair.gun==rifle && rifle.rounds==29);
        pair.select(8,51);
        check(pair.gun==null && pair.drop()==null && pair.weapons[1]==pistol);
        var actions=QuickActions.read(Files.newBufferedReader(root.resolve("actions.json")));
        var grenade=actions.get("grenade");
        var melee=actions.get("baton");
        check(grenade.fuse()==40 && grenade.interval()==120 && grenade.weapon().spec.radius()==9);
        check(melee.interval()==11 && melee.weapon().spec.limit()==1.8);
        near(Combat.resolve(melee.weapon(),Combat.Zone.BODY,false,1,1).amount(),11);
        near(Combat.resolve(grenade.weapon(),Combat.Zone.BLAST,false,0,.5).amount(),18);
        var cooldown=new QuickActions.Cooldown();
        check(cooldown.start(true,0,120) && !cooldown.start(false,1,11));
        check(cooldown.start(false,6,11) && !cooldown.start(false,16,11));
        check(!cooldown.start(true,119,120) && cooldown.start(true,120,120));
        System.out.println("Q drop, ammo recovery, slots, melee and grenades OK");
        var head=Combat.resolve(rifle,Combat.Zone.at(1.65,1.62),false,8,1);
        var foot=Combat.resolve(rifle,Combat.Zone.at(.23,1.62),false,8,1);
        var body=Combat.resolve(rifle,Combat.Zone.at(.8,1.62),false,8,1);
        check(head.blind()==20 && foot.slow()==20 && body.blind()==0 && body.slow()==0);
        near(head.amount(),6.6);near(body.amount(),4.4);
        near(Combat.resolve(rifle,Combat.Zone.BODY,true,8,1).amount(),0);
        var heal=Combat.resolve(guns.get("tdm/med_s"),Combat.Zone.BODY,true,6,1);
        near(heal.amount(),-8);
        var shield=new Combat.Shield();
        shield.grant(heal,50);near(shield.absorb(6,60),0);near(shield.absorb(15,61),1);
        shield.grant(heal,100);near(shield.remaining(1299),20);near(shield.absorb(3,1300),3);
        var drill=new Drill(55);
        check(drill.seconds(55)==60 && drill.outcome(1254)==null && drill.outcome(1255)!=null);
        drill.kills=10;check("훈련 성공".equals(drill.outcome(1254)));
        drill.health=0;check("피격 한도 초과".equals(drill.outcome(500)));
        var supplies=new Supplies(Files.newBufferedReader(root.resolve("loot.csv")),guns.keySet());
        check(supplies.pools.size()==384 && !supplies.hint(0,0,0).isEmpty());
        for (var point:supplies.pools.keySet()) {
            check(supplies.pools.get(point).contains(supplies.draw(point)));
            check(supplies.draw(point)==null);
        }
        check(supplies.hint(0,0,0).isEmpty());
        supplies.opened.clear();check(supplies.draw(supplies.pools.keySet().iterator().next())!=null);
        System.out.println("Recoil, hit zones, shield expiry, solo drill, 384 supply pools OK");
    }
}
