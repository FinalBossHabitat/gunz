package kr.gunz;

final class Rules {
    enum Mode {
        TDM, LIVES, TIMED, BOSS, BR;
        static Mode fromSlot(int slot) {
            return switch(slot) {
                case 10,13 -> TDM;
                case 11 -> LIVES;
                case 12 -> TIMED;
                case 14 -> BOSS;
                case 16 -> BR;
                default -> null;
            };
        }
    }
    static final int RESPAWN_TICKS=100;
    final Mode mode;
    record Settings(int lives,int duration,int bossMax,int hunters) {
        static final Settings DEFAULT=new Settings(15,300,10_000,30);
        static final int RESET=30, LIVES=32, TIME=33, BOSS=34, HUNTERS=35;
        Settings {
            lives=Math.clamp(lives,1,99);
            duration=Math.clamp(duration,10,3600);
            bossMax=Math.clamp(bossMax,1000,30_000);
            hunters=Math.clamp(hunters,1,99);
        }
        Settings adjust(int slot,boolean decrease) {
            int step=decrease?-1:1;
            return switch(slot) {
                case LIVES -> new Settings(lives+step,duration,bossMax,hunters);
                case TIME -> new Settings(lives,duration+10*step,bossMax,hunters);
                case BOSS -> new Settings(lives,duration,bossMax+1000*step,hunters);
                case HUNTERS -> new Settings(lives,duration,bossMax,hunters+step);
                case RESET -> DEFAULT;
                default -> this;
            };
        }
        String timeLabel() {
            return (duration>=60?duration/60+"분":"")+(duration%60==0?"":duration%60+"초");
        }
    }
    final Settings settings;
    static final int HP_SCALE=5;
    // Keep fractional damage between pellets. Only the displayed score is rounded.
    private double bossPoints;
    int bossScore() {return (int)Math.ceil(bossPoints-1e-8);}
    double bossHealth() {return bossPoints/HP_SCALE;}
    int damagePerTicket() {return blue>0?bossScore()/blue:0;}
    boolean damageBoss(double damage) {
        if (mode!=Mode.BOSS) throw new IllegalStateException("No boss");
        bossPoints=Math.max(0,bossPoints-damage*HP_SCALE);
        if (bossPoints<1e-8) bossPoints=0;
        return bossPoints==0;
    }
    String timedHud() {
        int left=remainingSeconds();
        String color=left<=3?"§c":left<=10?"§e":"§f";
        return "§x§F§F§0§0§0§0Red §x§F§F§A§B§8§7§l"+red+"§f | "+color+"§l"+
            left/60+(left%60<10?":0":":")+left%60+"§f | §x§6§B§A§6§F§F§l"+blue+"§x§0§0§0§0§F§F Blue§f";
    }
    int remainingSeconds() {return Math.max(0,(mode==Mode.TIMED?settings.duration():300)-seconds);}
    int finalSeconds() {return mode==Mode.TIMED && remainingSeconds()<=10 ? remainingSeconds() : 0;}
    boolean redTeam(int index) {return mode==Mode.BOSS?index==0:index%2==0;}
    boolean countsForTeam(boolean dead) {return !dead || mode!=Mode.BR;}
    int respawnSeconds(long now,long reviveAt) {return Math.max(0,(int)((reviveAt-now+19)/20));}
    int red, blue, seconds;
    Rules(Mode mode) {this(mode,Settings.DEFAULT);}
    Rules(Mode mode,Settings settings) {
        this.settings=settings;
        this.mode = mode;
        if (mode==Mode.LIVES) red=blue=settings.lives();
        if (mode==Mode.BOSS) {red=1;blue=settings.hunters();bossPoints=settings.bossMax();}
    }
    void recordDeath(boolean redDied) {
        if (mode==Mode.LIVES || mode==Mode.BOSS) {
            if (redDied) red--; else blue--;
        } else {
            if (redDied) blue++; else red++;
        }
    }
    String objective() {
        return switch(mode) {
            case TDM -> "20점 선취 · 5분";
            case LIVES -> "팀 생명 "+settings.lives()+" · 생명 소진 시 패배";
            case TIMED -> "시간제 · "+settings.timeLabel()+"간 최다 처치";
            case BOSS -> "보스 체력 "+settings.bossMax()+" · 헌터 공유 생명 "+settings.hunters();
            case BR -> "상자를 보고 F로 무기 교체";
        };
    }
    int radius() { return Math.max(2, 800 - Math.max(0,seconds-45)*798/510); }
    String resultFunction(String winner) {
        if (mode==Mode.BR || mode==Mode.TDM) return null;
        String name=switch(winner) {
            case "RED" -> "red";
            case "BLUE" -> "blue";
            case "보스" -> "boss";
            case "헌터" -> "hunter";
            case "무승부" -> "draw";
            default -> throw new IllegalArgumentException(winner);
        };
        return name+" {red:"+red+",blue:"+blue+"}";
    }
    String end(int reds, int blues) {
        if (mode == Mode.BR) {
            if (reds + blues <= 1) return reds + blues == 0 ? "무승부" : "생존";
            return seconds >= 600 ? "무승부" : null;
        }
        if (mode==Mode.BOSS) {
            if (bossPoints<=0 || red<=0 || reds==0) return "헌터";
            if (blue<=0 || blues==0) return "보스";
            return null;
        }
        if (reds == 0 || blues == 0) return reds == blues ? "무승부" : reds > 0 ? "RED" : "BLUE";
        if (mode==Mode.LIVES) {
            if (red>0 && blue>0) return null;
        } else if (mode==Mode.TIMED) {
            // play_tdm_time ends on minute underflow, one decrement after 0:00.
            if (seconds<=settings.duration()) return null;
        } else if (remainingSeconds()>0 && red<20 && blue<20) return null;
        return red == blue ? "무승부" : red > blue ? "RED" : "BLUE";
    }
    enum Kit {
        ASSAULT("돌격병","assaultman",20,.15,"hk416","hk233","scar_h","clockwork","twilight","sdmg"),
        SNIPER("저격수","sniper",16,.15,"m200","sks","railgun","fusileger","skeleton","wither_skeleton"),
        HEAVY("중화기병","heavygunner",28,.12,"m249","pkp","megashark","minishark"),
        GRENADIER("척탄병","grenadier",24,.135,"m79","sidewinder"),
        FRONTIER("산탄병","shotgun",20,.15,"benelli","spas_12","usas_12"),
        AGENT("요원","agent",16,.165,"k7","ump_45","vector"),
        MEDIC("의무병","medic",18,.165,"med_s","med_h"),
        ASSASSIN("암살자","assassin",18,.18,"anticcrossbow"),
        PISTOL("BR","",20,.1,"p226");
        final String title,role;
        final int health;
        final double speed;
        final String[] guns;
        Kit(String title,String role,int health,double speed,String... guns) {
            this.title=title;this.role=role;this.health=health;this.speed=speed;this.guns=guns;
        }
        String weapon() { return weapon(0); }
        String weapon(int i) {return (this==PISTOL?"br/":"tdm/")+guns[Math.floorMod(i,guns.length)];}
        String helmet(boolean red) {return helmet(red,false);}
        String helmet(boolean red,boolean bossMode) {
            if (this==PISTOL) return null;
            return "tdm/"+(bossMode?(red?"boss_":"hunter_"):(red?"red_":"blue_"))+role;
        }
        int jumpAmplifier() {return this==ASSASSIN?1:0;}
        int hp(boolean boss) {return boss?100:health;}
        double pace(boolean boss) {return speed*(boss?1.15:1);}
    }
    static final java.util.List<String> SIDEARMS=java.util.List.of("tdm/p226","tdm/p30l","tdm/rsh_127","tdm/vz45");
    static String sidearm(int index,String primary) {
        int i=Math.floorMod(index,SIDEARMS.size());
        return SIDEARMS.get(i).equals(primary)?SIDEARMS.get((i+1)%SIDEARMS.size()):SIDEARMS.get(i);
    }
    record Profile(String model,double zoom,int delay,int size,int reload,int interval) {
        static Profile parse(String line) {
            String[] f=line.split(",");
            return new Profile(f[0],Double.parseDouble(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),
                Integer.parseInt(f[4]),Integer.parseInt(f[5]));
        }
    }
    static float viewSpeed(float base,double zoom) {
        // Vanilla FOV factor = (1 + movement / walkSpeed) / 2.
        if (zoom==2) return 10000f;
        return (float)(base/(2/zoom-1));
    }
    static class Loadout {
        final Gun[] weapons=new Gun[2];
        Gun gun;
        int selected;
        void reset(Gun primary,Gun sidearm) {
            weapons[0]=primary; weapons[1]=sidearm;
            selected=0; gun=primary;
        }
        void select(int slot,long tick) {
            if (gun!=null) gun.stow();
            selected=slot;
            gun=slot>=0 && slot<weapons.length?weapons[slot]:null;
            if (gun!=null) gun.next=Math.max(gun.next,tick+gun.spec.equip());
        }
        Gun drop() {
            if (gun==null) return null;
            var old=gun; old.stow();
            weapons[selected]=gun=null;
            return old;
        }
        int pickup(Gun item,long tick) {
            int slot=selected>=0 && selected<2 && gun==null?selected:weapons[0]==null?0:weapons[1]==null?1:-1;
            if (slot>=0) {
                weapons[slot]=item;
                if (slot==selected) select(slot,tick);
            }
            return slot;
        }
    }
    static final class Gun {
        final Profile profile;
        final Arsenal.Spec spec;
        int burstLeft;
        long burstAt, triggerStart=-1;
        int fired;
        void stow() {cancelInput(); aiming=false; finish=0;}
        void release() { triggerStart=-1; fired=0; }
        void cancelInput() { release(); burstLeft=0; }
        boolean begin(long tick) {
            if (!shoot(tick)) return false;
            triggerStart=tick; fired=1;
            burstLeft=spec.burst()-1; burstAt=tick+spec.gap();
            return true;
        }
        boolean continued(long tick,boolean held) {
            if (!held) release();
            if (finish!=0 || rounds==0) { cancelInput(); return false; }
            if (burstLeft>0 && tick>=burstAt) {
                burstLeft--; burstAt=tick+spec.gap();
            } else if (triggerStart>=0 && spec.automatic()>0 &&
                (tick-triggerStart)*spec.automatic()>=20L*fired) fired++;
            else return false;
            rounds--; next=tick+profile.interval();
            return true;
        }
        boolean aiming;
        long nextToggle;
        String weapon() { return profile.model(); }
        String display() {
            return spec.variant(weapon(),aiming,finish!=0);
        }
        boolean toggle(long tick) {
            if (profile.zoom()<=1 || tick<nextToggle || finish!=0) return false;
            nextToggle=tick+4;
            aiming=!aiming;
            if (aiming) next=Math.max(next,tick+profile.delay());
            return true;
        }
        final Kit kit;
        final int capacity,weight;
        int rounds;
        long next, finish;
        Gun(Kit kit,Profile profile,Arsenal.Spec spec) {
            this.spec=spec;
            this.kit=kit; this.profile=profile;
            capacity=rounds=profile.size();weight=Handling.weight(profile.model());
        }
        void update(long tick) {
            if (finish != 0 && tick >= finish) {
                rounds=Math.min(capacity,rounds+spec.perLoad());
                finish=rounds==capacity?0:tick+profile.reload();
            }
        }
        boolean reload(long tick) {
            if (rounds == capacity || finish != 0) return false;
            cancelInput(); aiming=false; finish = tick + profile.reload(); return true;
        }
        boolean shoot(long tick) {
            if (finish != 0 || tick < next || rounds == 0) return false;
            rounds--; next = tick + profile.interval();
            return true;
        }
    }
}
