package kr.gunz;
public class RulesTest {
    static void check(boolean valid) { if (!valid) throw new AssertionError(); }
    public static void main(String[] args) {
        for (boolean red:new boolean[]{true,false}) for (boolean boss:new boolean[]{true,false}) {
            var room=new TeamRoom(red,boss,100);
            check(room.entryX()==(red?-1:1)*(boss?29:9));
            check(room.respawnX()==(red?-1:1)*(boss?29:8));
            check(room.gate(room.changeX(),1,39,99)==TeamRoom.Gate.NONE);
            check(room.gate(room.changeX(),1,39,100)==TeamRoom.Gate.CHANGE);
            if (!boss || !red) {
                check(room.gate(room.repeatX(),1,39,99)==TeamRoom.Gate.NONE);
                check(room.gate(room.repeatX(),1,39,101)==TeamRoom.Gate.REPEAT);
            }
            for (int i=0;i<8;i++) {
                int x=room.laneX(i);
                check(room.lane(x)==i && room.lane(-x)==-1);
                check(room.gate(x,2,18,99)==TeamRoom.Gate.NONE);
                check(room.gate(x,2,18,100)==TeamRoom.Gate.DEPLOY);
                check(room.gate(x,2,23,5000)==TeamRoom.Gate.NONE);
                check(room.gate(room.entryX(),1,34,5000)==TeamRoom.Gate.NONE);
                check(room.gate(x,1,25,100)==(boss && red && i>=3 && i<=6?TeamRoom.Gate.NONE:TeamRoom.Gate.SELECT));
            }
        }
        var goal=new BotRoute.Cell(8,1,0);
        var route=BotRoute.find(new BotRoute.Cell(0,1,0),goal,
            (x,y,z)->y==1 && (x!=3 || z==2));
        check(route.getLast().equals(goal) && route.contains(new BotRoute.Cell(3,1,2)));
        check(BotRoute.find(new BotRoute.Cell(0,1,0),goal,(x,y,z)->false).isEmpty());
        System.out.println("TDM protected rooms, timed gates, bot route around cover OK");
        var none=TeamLobby.Side.NONE;
        var redSide=TeamLobby.select(none,new org.bukkit.util.BoundingBox(-4,21,0,-3,23,1));
        check(redSide==TeamLobby.Side.RED);
        check(TeamLobby.select(redSide,new org.bukkit.util.BoundingBox(-1.9,21,0,-1.3,23,1))==redSide);
        check(TeamLobby.select(redSide,new org.bukkit.util.BoundingBox(0,21,0,.6,23,1))==none);
        check(TeamLobby.select(none,new org.bukkit.util.BoundingBox(7,21,0,7.6,23,1))==TeamLobby.Side.BLUE);
        check(!TeamLobby.ready(Rules.Mode.BOSS,0,2) && TeamLobby.ready(Rules.Mode.BOSS,2,0));
        check(!TeamLobby.ready(Rules.Mode.TIMED,2,0) && TeamLobby.ready(Rules.Mode.LIVES,1,1));
        check(!TeamLobby.enabled(Rules.Mode.BR) && !TeamLobby.enabled(Rules.Mode.TDM));
        var defaults=Rules.Settings.DEFAULT;
        var custom=defaults.adjust(Rules.Settings.LIVES,true).adjust(Rules.Settings.TIME,false)
            .adjust(Rules.Settings.BOSS,false).adjust(Rules.Settings.HUNTERS,true);
        check(custom.equals(new Rules.Settings(14,310,11000,29)));
        check(custom.adjust(Rules.Settings.RESET,false).equals(defaults));
        check(custom.timeLabel().equals("5분10초"));
        var low=new Rules.Settings(1,10,1000,1);
        var high=new Rules.Settings(99,3600,30000,99);
        for (int slot=32;slot<=35;slot++) {
            check(low.adjust(slot,true).equals(low) && high.adjust(slot,false).equals(high));
            check(defaults.adjust(slot,true).adjust(slot,false).equals(defaults));
        }
        var sudden=new Rules(Rules.Mode.LIVES,low);
        sudden.recordDeath(false);
        check("RED".equals(sudden.end(1,1)) && sudden.objective().contains("생명 1 "));
        var next=new Rules(Rules.Mode.LIVES,low);
        check(next.red==1 && next.blue==1 && next.end(1,1)==null);
        var shortBoss=new Rules(Rules.Mode.BOSS,low);
        check(shortBoss.damagePerTicket()==1000 && shortBoss.damageBoss(200));
        check("헌터".equals(shortBoss.end(1,1)));
        var nextBoss=new Rules(Rules.Mode.BOSS,low);
        nextBoss.recordDeath(false);
        check("보스".equals(nextBoss.end(1,1)) && nextBoss.bossScore()==1000);
        check(new Rules(Rules.Mode.TIMED,low).finalSeconds()==10);
        var overtime=new Rules(Rules.Mode.TIMED,custom);
        overtime.seconds=300;
        check(overtime.finalSeconds()==10 && overtime.end(1,1)==null);
        overtime.seconds=310;
        check(overtime.finalSeconds()==0 && overtime.end(1,1)==null);
        overtime.seconds++;
        check("무승부".equals(overtime.end(1,1)));
        check(overtime.resultFunction(overtime.end(1,1)).equals("draw {red:0,blue:0}"));
        var mixed=new Rules(Rules.Mode.TDM,low);
        mixed.seconds=10;
        check(mixed.remainingSeconds()==290 && mixed.end(1,1)==null);
        var t = new Rules(Rules.Mode.TDM);
        check(t.end(1,1)==null); check(t.end(0,1).equals("BLUE"));
        t.red=20; check(t.end(2,2).equals("RED"));
        t.blue=20; t.seconds=300; check(t.end(1,1).equals("무승부"));
        var lives=new Rules(Rules.Mode.LIVES);
        check(lives.red==15 && lives.blue==15);
        for(int i=0;i<14;i++) lives.recordDeath(true);
        lives.seconds=360;check(lives.red==1 && lives.end(1,1)==null);
        lives.recordDeath(true);check("BLUE".equals(lives.end(1,1)));
        var timed=new Rules(Rules.Mode.TIMED);
        for(int i=0;i<24;i++) timed.recordDeath(false);
        check(timed.red==24 && timed.end(1,1)==null);
        timed.seconds=289;check(timed.finalSeconds()==0);
        timed.seconds++;check(timed.finalSeconds()==10);
        timed.seconds=299;check(timed.finalSeconds()==1 && timed.end(1,1)==null);
        timed.seconds=300;check(timed.finalSeconds()==0 && timed.end(1,1)==null);
        check(timed.timedHud().contains("§c§l0:00"));
        timed.seconds=236;check(timed.timedHud().contains("§f§l1:04"));
        timed.seconds=290;check(timed.timedHud().contains("§e§l0:10"));
        timed.seconds=300;
        timed.recordDeath(false);
        timed.seconds++;check("RED".equals(timed.end(1,1)));
        check(timed.resultFunction("RED").equals("red {red:25,blue:0}"));
        var b = new Rules(Rules.Mode.BR);
        check(b.radius()==800 && b.end(2,1)==null);
        b.seconds=555; check(b.radius()==2 && b.end(1,0).equals("생존"));
        b.seconds=600; check(b.end(1,1).equals("무승부"));
        check(Rules.Mode.fromSlot(11)==Rules.Mode.LIVES && Rules.Mode.fromSlot(12)==Rules.Mode.TIMED);
        check(Rules.Mode.fromSlot(14)==Rules.Mode.BOSS && Rules.Mode.fromSlot(15)==null);
        check(t.countsForTeam(true) && !b.countsForTeam(true));
        check(t.respawnSeconds(0,100)==5 && t.respawnSeconds(99,100)==1 && t.respawnSeconds(100,100)==0);
        for (int n=2;n<=16;n++) {
            var boss=new Rules(Rules.Mode.BOSS);
            int red=0,normal=0;
            for(int i=0;i<n;i++) {if (boss.redTeam(i)) red++;if (t.redTeam(i)) normal++;}
            check(red==1 && normal==(n+1)/2);
            check(boss.blue==30 && boss.end(1,n-1)==null);
            check("헌터".equals(boss.end(0,n-1)) && "보스".equals(boss.end(1,0)));
            check(boss.bossScore()==10000 && boss.damagePerTicket()==333);
            check(!boss.damageBoss(4.4) && boss.bossScore()==9978);
            for(int i=0;i<29;i++) boss.recordDeath(false);
            check(boss.end(1,n-1)==null && boss.damagePerTicket()==9978);
            boss.recordDeath(false);
            check(boss.damagePerTicket()==0);
            check("보스".equals(boss.end(1,n-1)));
            boss=new Rules(Rules.Mode.BOSS);
            check(!boss.damageBoss(1999.8) && boss.bossScore()==1);
            check(boss.damageBoss(.2) && boss.bossScore()==0);
            check("헌터".equals(boss.end(1,n-1)));
            boss=new Rules(Rules.Mode.BOSS);
            check(boss.damageBoss(10000) && boss.bossHealth()==0);
            boss=new Rules(Rules.Mode.BOSS);
            for(int j=0;j<10;j++) check(!boss.damageBoss(.02));
            check(boss.bossScore()==9999);
            boss.recordDeath(true);
            check("헌터".equals(boss.end(1,n-1)));
        }
        check(Rules.Kit.ASSASSIN.hp(true)==100 && Rules.Kit.HEAVY.hp(false)==28);
        check(Rules.sidearm(0,"tdm/p226").equals("tdm/p30l"));
        var gear=new java.util.HashSet<String>();
        for (var kit:Rules.Kit.values()) {
            check(kit.jumpAmplifier()==(kit==Rules.Kit.ASSASSIN?1:0));
            check(gear.add(kit.weapon()));
            if (kit==Rules.Kit.PISTOL) check(kit.helmet(true)==null && kit.helmet(false)==null);
            else check(gear.add(kit.helmet(true)) && gear.add(kit.helmet(false)));
        }
        check(gear.size()==25);
        System.out.println("Rules OK");
    }
}
