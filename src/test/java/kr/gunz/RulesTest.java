package kr.gunz;
public class RulesTest {
    static void check(boolean valid) { if (!valid) throw new AssertionError(); }
    public static void main(String[] args) {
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
        timed.seconds=300;check(timed.finalSeconds()==0);check("RED".equals(timed.end(1,1)));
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
