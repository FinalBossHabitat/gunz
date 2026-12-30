package kr.gunz;

import java.util.*;

final class Combat {
    enum Zone {
        HEAD("머리"), BODY("몸통"), FEET("다리"), BLAST("폭발");
        final String label;
        Zone(String label) { this.label=label; }
        static Zone at(double height,double eye) {
            if (height>=eye-.22) return HEAD;
            return height<eye*.29?FEET:BODY;
        }
    }
    static final class BotFire {
        enum Action { WAIT, AIM, FIRE }
        int rounds;
        long ready;
        boolean locked;
        void reset(long now,int size) {rounds=size;ready=now+36;locked=false;}
        void interrupt(long now) {locked=false;ready=Math.max(ready,now+10);}
        Action step(long now,boolean clear,int capacity,int reload) {
            if (!clear) {interrupt(now);return Action.WAIT;}
            if (now<ready) return Action.WAIT;
            if (!locked) {
                locked=true;ready=now+9;
                return Action.AIM;
            }
            locked=false;ready=now+10;
            if (--rounds==0) {ready=now+reload;rounds=capacity;}
            return Action.FIRE;
        }
    }
    enum Flight {
        NORMAL(0,1), SNIPER(3,.975), RAIL(100,1), MEDIC(64,1), RICOCHET(10,.5);
        final int limit;
        final double retention;
        Flight(int limit,double retention) {this.limit=limit;this.retention=retention;}
        static Flight of(String id) {
            return switch(id) {
                case "tdm/m200","tdm/skeleton" -> SNIPER;
                case "tdm/railgun" -> RAIL;
                case "tdm/med_h","tdm/med_s" -> MEDIC;
                case "tdm/twilight" -> RICOCHET;
                default -> NORMAL;
            };
        }
        boolean allows(int used,boolean entity,boolean glass) {
            return used<limit && (this==RICOCHET || (entity?this!=MEDIC:glass));
        }
    }
    record Strike(double amount,int blind,int slow,int absorption,int duration,int glow) {}
    static Strike resolve(Rules.Gun gun, Zone zone, boolean ally,double distance,double scale) {
        var s=gun.spec;
        if (ally) return new Strike(-s.healing(),0,0,s.absorption(),s.absorptionTicks(),0);
        double base=zone==Zone.BLAST && s.blastDamage()!=null?s.blastDamage():s.scaledDamage(distance);
        double amount=base*scale*(zone==Zone.HEAD?1.5:1)/Rules.HP_SCALE;
        int blind=zone==Zone.HEAD?s.blind():0,slow=zone==Zone.FEET?s.slow():0,glow=0;
        switch(gun.weapon()) {
            case "br/marker" -> glow=50;
            case "br/railgun" -> blind=60;
            case "br/taser" -> {blind=20;slow=30;}
            case "br/anticcrossbow" -> slow=60;
        }
        return new Strike(amount,blind,slow,0,0,glow);
    }
    // Original potion.mcfunction sums every damage threshold reached in one tick.
    static final class Injury {
        private static final int[] THRESHOLDS={2,10,20,40,60,80,100};
        private double pending;
        int ticks;
        void hit(double damage) { pending+=damage; }
        void reset() { pending=0;ticks=0; }
        boolean canRecover() {
            int originalHP=(int)Math.round(pending*Rules.HP_SCALE);
            for (int i=0;i<THRESHOLDS.length && originalHP>=THRESHOLDS[i];i++) ticks+=20+i*8;
            pending=0;
            if (ticks==0) return true;
            ticks--;
            return false;
        }
    }
    static final class Shield {
        double hp;
        long expires;
        void grant(Strike hit,long tick) {
            if (hit.absorption()>0) { hp=hit.absorption(); expires=tick+hit.duration(); }
        }
        double remaining(long tick) { if (tick>=expires) hp=0; return hp; }
        double absorb(double damage,long tick) {
            double spent=Math.min(remaining(tick),damage);
            hp-=spent;return damage-spent;
        }
    }
    static final class Recoil {
        record Step(double yaw,double pitch) {}
        private final ArrayDeque<Step> pending=new ArrayDeque<>();
        static boolean pistol(String id) {return id.equals("br/p226");}
        static double lift(String id,double sample,double scale) {
            // Only BR uses the custom pistol impulse. TDM samples the source recoil table.
            return (pistol(id)?Math.clamp(sample*2,1.55,2.1):sample)*scale;
        }
        void add(double yaw,double pitch,int ticks) {add(yaw,pitch,ticks,0);}
        void add(double yaw,double pitch,int ticks,int hold) {
            if (ticks<=0) return;
            // Each shot finishes recovery on its own deadline, even during a burst.
            int count=pending.size();
            for (int i=0;i<Math.max(count,ticks+hold);i++) {
                Step old=i<count?pending.removeFirst():new Step(0,0);
                pending.addLast(i<hold || i>=ticks+hold?old:new Step(old.yaw-yaw/ticks,old.pitch-pitch/ticks));
            }
        }
        Step poll() { return pending.pollFirst(); }
        void clear() { pending.clear(); }
    }
}
