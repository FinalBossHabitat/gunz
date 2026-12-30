package kr.gunz;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

// Displays have no collision and never intercept right clicks. Bullet segments
// are tested against the same positions used for the display parts.
final class Range implements AutoCloseable {
    private final List<Dummy> targets=new ArrayList<>();
    private int kills;
    private Drill drill;
    private Player trainee;
    boolean active() {return drill!=null;}
    void begin(Player p,long tick) {
        reset();
        trainee=p;
        drill=new Drill(tick);
        for (var d:targets) d.fireAt=tick+(d.moving?80:50);
        p.sendMessage("§6교전 훈련 · 60초 안에 10명 처치 · 경고선에서 벗어나거나 적을 먼저 쓰러뜨리세요.");
    }
    void finish(long tick,String reason) {
        trainee.sendMessage("§e"+reason+" · "+drill.summary(tick));
        drill=null;trainee=null;
        reset();
    }
    private String last="";
    private long until;
    Range(World world) {
        try {
            targets.add(new Dummy(world,60.5,-3.5,false,false));
            targets.add(new Dummy(world,65.5,-8.5,false,true));
            targets.add(new Dummy(world,69.5,-5.5,true,false));
        } catch (RuntimeException failure) { close(); throw failure; }
    }
    void step(long tick) {
        for (var d:targets) {
            d.step(tick);
            if (active() && !d.ally && drill.outcome(tick)==null) d.attack(tick);
        }
        if (active() && drill.outcome(tick)!=null) finish(tick,drill.outcome(tick));
    }
    void reset() {
        kills=0;last="";until=0;
        for (var d:targets) d.reset();
    }
    String hud(long tick) { return (active()?drill.summary(tick):" §6처치 "+kills)+(tick<until?" §f"+last:""); }
    void report(Dummy d,Combat.Zone zone,double amount,double meters,long tick) {
        if (d.hp<=0) {kills++;if (active()) drill.kills++;}
        String extra=d.hp<=0?" §c처치":d.ally?" §b회복":d.marked>tick?" §e표식":d.blind>tick?" §8실명":d.slow>tick?" §9둔화":"";
        last=String.format(Locale.ROOT,"%s %.1f · %.0fm%s",zone.label,Math.abs(amount),meters,extra);
        until=tick+35;
    }
    double impact(Location start,Vector dir,double step,Rules.Gun gun,double traveled,double padding,
                   boolean explosive,long tick,Player player,Set<Dummy> healed,Set<Dummy> passed) {
        Dummy nearest=null;
        Vector point=null;
        double distance=step;
        for (var d:targets) {
            if (d.hp<=0 || passed.contains(d) || d.world!=start.getWorld()) continue;
            var hit=d.bounds().expand(padding).rayTrace(start.toVector(),dir,distance);
            if (hit!=null) {
                nearest=d;point=hit.getHitPosition();distance=point.distance(start.toVector());
            }
        }
        if (nearest==null) return -1;
        passed.add(nearest);
        start.setX(point.getX());start.setY(point.getY());start.setZ(point.getZ());
        if (!explosive && (!nearest.ally || healed.add(nearest))) nearest.strike(gun,Combat.Zone.at(point.getY()-81,1.62),traveled+distance,1,tick);
        player.spawnParticle(Particle.CRIT,start,6,.08,.08,.08,.02);
        return distance;
    }
    void blast(Location impact,Rules.Gun gun,double distance,long tick) {
        for (var d:targets) {
            if (d.hp<=0 || d.world!=impact.getWorld() || d.ally) continue;
            var delta=d.bounds().getCenter().subtract(impact.toVector());
            double meters=delta.length();
            double scale=1-meters/gun.spec.radius();
            if (scale<=0) continue;
            if (meters>.01 && d.world.rayTraceBlocks(impact,delta,meters,FluidCollisionMode.NEVER,true)!=null) continue;
            d.strike(gun,Combat.Zone.BLAST,distance,scale,tick);
        }
    }
    public void close() {
        for (var d:targets) for (var e:d.parts) e.remove();
        targets.clear();
        drill=null;trainee=null;
    }
    final class Dummy {
        final World world;
        final double base,z;
        final boolean ally,moving;
        final List<Display> parts=new ArrayList<>();
        final Combat.Shield armor=new Combat.Shield();
        TextDisplay label;
        double x,hp,phase;
        long blind,slow,marked,resetAt,fireAt;
        Vector mark;
        void attack(long tick) {
            if (hp<=0 || blind>tick || trainee.getWorld()!=world) {
                mark=null;fireAt=tick+drill.warning()+12;return;
            }
            if (tick<fireAt-drill.warning()) return;
            if (mark==null) {
                mark=trainee.getLocation().add(0,1,0).toVector();
                trainee.playSound(trainee.getLocation(),"block.note_block.hat",.5f,1.2f);
                update(tick);
            }
            Location from=new Location(world,x,82.38,z);
            Vector delta=mark.clone().subtract(from.toVector());
            double len=delta.length();
            if (len>.01 && (tick%3==0 || tick>=fireAt)) {
                var dust=new Particle.DustOptions(tick>=fireAt?Color.RED:Color.ORANGE,1);
                for (int i=1;i<=18;i++)
                    trainee.spawnParticle(Particle.DUST,from.clone().add(delta.clone().multiply(i/18.0)),1,0,0,0,0,dust);
            }
            if (tick<fireAt) return;
            if (len>.01 && world.rayTraceBlocks(from,delta,len,FluidCollisionMode.NEVER,true)==null &&
                trainee.getBoundingBox().expand(.15).contains(mark)) {
                drill.health=Math.max(0,drill.health-4);
                trainee.playSound(trainee.getLocation(),"entity.player.hurt",1,1);
            }
            mark=null;fireAt=tick+drill.delay()+drill.warning();update(tick);
        }
        Dummy(World w,double x,double z,boolean ally,boolean moving) {
            this.world=w;this.base=this.x=x;this.z=z;this.ally=ally;this.moving=moving;
            try {
                Material vest=ally?Material.LIGHT_BLUE_CONCRETE:Material.RED_CONCRETE;
                box(-.27,0,.22,.63,Material.GRAY_CONCRETE);
                box(.05,0,.22,.63,Material.GRAY_CONCRETE);
                box(-.31,.63,.62,.75,vest);
                box(-.235,1.38,.47,.45,ally?Material.CYAN_CONCRETE:Material.ORANGE_CONCRETE);
                label=w.spawn(new Location(w,x,83.12,z),TextDisplay.class,t->{
                    t.setPersistent(false);t.setBillboard(Display.Billboard.CENTER);
                    t.setShadowed(true); t.setTeleportDuration(1);
                });
                parts.add(label);reset();
            } catch (RuntimeException e) {parts.forEach(Entity::remove);throw e;}
        }
        void box(double dx,double dy,double width,double height,Material type) {
            double depth=height>.6?.48:.46;
            parts.add(world.spawn(new Location(world,x+dx,81+dy,z-depth/2),BlockDisplay.class,b->{
                b.setPersistent(false);b.setBlock(type.createBlockData());b.setTeleportDuration(1);
                var t=b.getTransformation();
                t.getScale().set((float)width,(float)height,(float)depth);
                b.setTransformation(t);
            }));
        }
        BoundingBox bounds() { return new BoundingBox(x-.31,81,z-.24,x+.31,82.83,z+.24); }
        void reset() {
            hp=ally?5:20;mark=null;marked=blind=slow=resetAt=0;armor.hp=0;update(0);
        }
        void update(long tick) {
            String title=ally?"§b아군":moving?"§c이동":"§c고정";
            String status=hp<=0?"§7재배치":String.format(Locale.ROOT,"§f%.1f / 20",hp);
            if (armor.remaining(tick)>0) status+=" §6+"+(int)armor.hp;
            if (mark!=null && hp>0 && blind<=tick) status+=" §c⚠";
            for (Display part:parts) if (part!=label && part.isGlowing()!=(marked>tick)) part.setGlowing(marked>tick);
            if (marked>tick) status+=" §e표식";
            if (blind>tick) status+=" §7실명";
            if (slow>tick) status+=" §9둔화";
            label.setText(title+"  "+status);
        }
        void step(long tick) {
            if (resetAt>0 && tick>=resetAt) {
                reset();if (active()) fireAt=tick+drill.delay()+drill.warning();
            }
            if (tick==marked || tick==blind || tick==slow || tick==armor.expires) update(tick);
            if (moving && hp>0) {
                phase+=tick<slow?.021:.043;
                double next=base+3.15*Math.sin(phase);
                for (Display part:parts) part.teleport(part.getLocation().add(next-x,0,0));
                x=next;
            }
        }
        void strike(Rules.Gun gun,Combat.Zone zone,double meters,double scale,long tick) {
            var effect=Combat.resolve(gun,zone,ally,meters,scale);
            if ((effect.amount()==0 && effect.glow()==0) || hp<=0) return;
            if (effect.glow()>0) marked=tick+effect.glow();
            if (effect.blind()>0) blind=tick+effect.blind();
            if (effect.slow()>0) slow=tick+effect.slow();
            armor.grant(effect,tick);
            double previous=hp;
            hp=Math.clamp(hp-effect.amount(),0,20);
            if (hp==0 || ally) resetAt=tick+(ally?80:24);
            update(tick);
            report(this,zone,previous-hp,meters,tick);
        }
    }
}
