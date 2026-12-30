package kr.gunz;

// A drill uses its own health counter. The player never dies or drops items.
final class Drill {
    static final int GOAL=10, LIMIT=60*20;
    final long start;
    int health=20,kills;
    Drill(long start) {this.start=start;}
    String outcome(long tick) {
        if (health<=0) return "피격 한도 초과";
        if (kills>=GOAL) return "훈련 성공";
        return tick-start>=LIMIT?"시간 종료":null;
    }
    int seconds(long tick) {return Math.max(0,(int)((LIMIT-(tick-start)+19)/20));}
    String summary(long tick) {return "§e"+seconds(tick)+"초 §f"+kills+"/"+GOAL+" §cHP "+health;}
    int warning() {return Math.max(10,20-kills);}
    int delay() {return Math.max(22,50-3*kills);}
}
