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
    record Strike(double amount,int blind,int slow,int absorption,int duration) {}
    static Strike resolve(Rules.Gun gun, Zone zone, boolean ally,double distance,double scale) {
        var s=gun.spec;
        if (ally) return new Strike(-s.healing(),0,0,s.absorption(),s.absorptionTicks());
        double base=zone==Zone.BLAST && s.blastDamage()!=null?s.blastDamage():s.scaledDamage(distance);
        double amount=base*scale*(zone==Zone.HEAD?1.5:1)/Rules.HP_SCALE;
        return new Strike(amount,zone==Zone.HEAD?s.blind():0,zone==Zone.FEET?s.slow():0,0,0);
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
        static boolean pistol(String id) {return id.equals("tdm/p226") || id.equals("br/p226");}
        static double lift(String id,double sample,double scale) {
            // Retain the source stance modifiers; provide a distinct single-shot impulse.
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
