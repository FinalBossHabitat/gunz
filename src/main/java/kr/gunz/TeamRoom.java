package kr.gunz;

/** Original TDM room coordinates. Block X is signed, including on the red side. */
record TeamRoom(boolean red,boolean boss,long readyAt) {
    int entryX() {return (red?-1:1)*(boss?29:9);}
    int respawnX() {return (red?-1:1)*(boss?29:8);}
    int changeX() {return boss?(red?-29:25):(red?-4:4);}
    int repeatX() {return boss?(red?0:33):(red?-12:12);}
    int laneX(int index) {return (red?-16:2)+(boss?(red?-20:20):0)+2*index;}
    int lane(int x) {
        int offset=x-laneX(0);
        return offset>=0 && offset<=14 && offset%2==0?offset/2:-1;
    }
    enum Gate { NONE, CHANGE, REPEAT, SELECT, DEPLOY }
    Gate gate(int x,int y,int z,long tick) {
        if (tick<readyAt || y<1 || y>3) return Gate.NONE;
        if (z==39) {
            if (x==changeX()) return Gate.CHANGE;
            if (x!=0 && x==repeatX()) return Gate.REPEAT;
        }
        if (lane(x)<0) return Gate.NONE;
        // The terrain importer omits the original entrance mechanism at Z=24.
        if (z==25 && !(boss && red && x>=-30 && x<=-24)) return Gate.SELECT;
        if (z==18) return Gate.DEPLOY;
        return Gate.NONE;
    }
}
