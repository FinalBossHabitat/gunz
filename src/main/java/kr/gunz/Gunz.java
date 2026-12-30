package kr.gunz;

import java.util.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import net.kyori.adventure.bossbar.BossBar;
import io.papermc.paper.math.Angle;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.*;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;

public final class Gunz extends JavaPlugin implements Listener {
    private final Map<Player,Member> members = new LinkedHashMap<>();
    boolean installing;
    private Hub hub;
    private TdmFixtures fixtures;
    private final Map<UUID,Rules.Kit> choices=new HashMap<>();
    private final Map<UUID,Integer> variants=new HashMap<>();
    private BossBar bossBar;
    private MatchBoard board;
    private final Map<UUID,Integer> secondaries=new HashMap<>();
    private final Map<UUID,List<String>> results=new HashMap<>();
    private boolean bossMode() {return game!=null && game.mode==Rules.Mode.BOSS;}
    private final Map<UUID,Integer> selections=new HashMap<>();
    private Rules.Mode waiting;
    private int arenaId=1;
    private Rules.Settings settings=Rules.Settings.DEFAULT;
    private int countdown;
    private boolean practice;
    private Opponent bot;
    private int shots,hits;
    private Range range;
    private Supplies supplies;
    private Location redBase,blueBase;
    private final Map<String,Rules.Profile> profiles=new LinkedHashMap<>();
    private Map<String,Arsenal.Spec> specs;
    private Map<String,QuickActions.Action> quick;
    private final Set<UUID> fps=new HashSet<>();
    private boolean warnedZoom;
    private void showKeys(Player p) {
        p.sendMessage(fps.contains(p.getUniqueId())?
            "§aGunz FPS 연결됨 §f· 좌클릭 발사 · 우클릭 조준 · R 장전 · G 수류탄 · V 근접 공격":
            "§e기본 조작 §f· 우클릭 발사 · 좌클릭 조준 · F 장전 · /gunz grenade · /gunz melee");
        p.sendMessage("1 주무기 · 2 보조무기 · Q 버리기 · BR 상자를 보고 F로 보급");
    }
    private Rules.Gun gun(Rules.Kit kit) {
        return new Rules.Gun(kit,Objects.requireNonNull(profiles.get(kit.weapon())),specs.get(kit.weapon()));
    }
    private Rules.Gun weapon(Rules.Kit kit,String id) {
        return new Rules.Gun(kit,profiles.get(id),specs.get(id));
    }
    private void equipPair(Member m,Rules.Gun primary) {
        var secondary=br()?null:weapon(m.kit,Rules.sidearm(m.secondary,primary.weapon()));
        m.reset(primary,secondary);
    }
    private void replacePrimary(Player p,Member m,String id) {
        unzoom(p,m);
        Rules.Gun spare=m.weapons[1]!=null?m.weapons[1]:m.weapons[0];
        m.reset(weapon(Rules.Kit.ASSAULT,id),spare);
        m.upgraded=true;
        var inv=p.getInventory();
        inv.setItem(0,gear(Material.PAPER,id));
        inv.setItem(1,spare==null?null:gear(Material.PAPER,spare.weapon()));
        inv.setHeldItemSlot(0);
        acquired(p,m.gun);
    }
    private void renderGun(Player p,Member m) {
        var inv=p.getInventory();
        if (m.gun==null) return;
        ItemStack item=inv.getItem(m.selected);
        if (item==null || item.getType()!=Material.PAPER) return;
        item.setData(DataComponentTypes.ITEM_MODEL,new NamespacedKey("gunz",m.gun.display()));
        inv.setItem(m.selected,item);
    }
    private void view(Player p,boolean aiming,double zoom) {
        syncFov(p,aiming?zoom:1);
        Member member=members.get(p);
        if (member!=null) {
            var g=member.gun;
            play(p,g,aiming?g.spec.aim():g.spec.unAim(),true);
        }
    }
    private void syncFov(Player p,double zoom) {
        var m=members.get(p);
        // The FPS module fixes movement at .1 while scoped. Vanilla sees the role's real pace.
        boolean classSpeed=m!=null && game!=null && !practice && !br() && !(zoom>1 && fps.contains(p.getUniqueId()));
        double basePace=classSpeed?m.kit.pace(bossMode() && m.red):.1;
        float base=m==null?0:(float)(basePace*(zoom>1 && fps.contains(p.getUniqueId())?1:1-Handling.penalty(m.weight)));
        try { ZoomView.send(p,zoom,base); }
        catch (ReflectiveOperationException | LinkageError e) {
            if (!warnedZoom) {
                getLogger().log(java.util.logging.Level.WARNING,"Zoom packet unavailable",e); warnedZoom=true;
            }
        }
    }
    private void unzoom(Player p,Member m) {
        if (m.gun!=null) {
            m.gun.cancelInput();
            if (m.gun.finish!=0) {m.gun.finish=0; renderGun(p,m);}
            if (p.hasActiveItem()) p.clearActiveItem();
            m.recoil.clear();
        }
        if (m.gun!=null && m.gun.aiming) {
            m.gun.aiming=false;
            view(p,false,1);
            renderGun(p,m);
        }
    }
    private void aim(Player p,Member m) {
        if (game==null || m==null || m.gun==null || m.dead || tick<m.actions.swing || p.getInventory().getHeldItemSlot()!=m.selected ||
            p.getInventory().getItemInMainHand().getType()!=Material.PAPER) return;
        if (m.gun.toggle(tick)) {
            m.recoil.clear();
            renderGun(p,m);
            view(p,m.gun.aiming,m.gun.profile.zoom());
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void held(PlayerItemHeldEvent e) {
        Member m=members.get(e.getPlayer());
        if (game==null || m==null || m.dead || m.selected==e.getNewSlot()) return;
        unzoom(e.getPlayer(),m);
        m.select(e.getNewSlot(),tick);
        if (m.gun!=null) {
            renderGun(e.getPlayer(),m);
            if (m.gun.rounds==0) reload(e.getPlayer());
        }
    }
    private boolean ready;
    private void quiet(World w) {
        w.setDifficulty(Difficulty.PEACEFUL);
        for (var rule:List.of(GameRules.SPAWN_MOBS,GameRules.SPAWN_MONSTERS,GameRules.SPAWN_PATROLS,
            GameRules.SPAWN_WANDERING_TRADERS,GameRules.SPAWN_WARDENS,GameRules.SPAWNER_BLOCKS_WORK,
            GameRules.SPAWN_PHANTOMS,GameRules.COMMAND_BLOCKS_WORK,GameRules.ADVANCE_TIME,GameRules.ADVANCE_WEATHER))
            w.setGameRule(rule,false);
        // Paper 26.4.1 rejects time changes in dimensions without a default clock.
        if (w.getDefaultClock()!=null) {
            w.setTime(6000);
            w.setStorm(false);
            w.setThundering(false);
        }
    }
    @EventHandler public void noMobs(CreatureSpawnEvent e) {
        if (e.getEntity() instanceof org.bukkit.entity.Mob) e.setCancelled(true);
    }
    @EventHandler public void loaded(org.bukkit.event.world.WorldLoadEvent e) { quiet(e.getWorld()); }
    @EventHandler public void respawn(PlayerRespawnEvent e) {
        if (ready) e.setRespawnLocation(hub.home());
    }
    @EventHandler public void joined(PlayerJoinEvent e) {
        Player p=e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this,()->{
            if (!p.isOnline() || !ready || members.containsKey(p)) return;
            p.closeInventory();
            if (p.getScoreboardTags().contains("gz_ready")) clearGear(p);
            TAGS.forEach(p::removeScoreboardTag);
            lobby(p);
            hub.pack(p);
            p.sendMessage("§6GUNZ  §fF 또는 /gunz 로 게임 선택 · /gunz leave 로 복귀");
        },5);
    }
    private void lobby(Player p) {
        p.setGameMode(GameMode.ADVENTURE); p.setFallDistance(0);
        p.teleport(hub.home());
        p.sendTitle("§f§lG U N Z","§eF §f게임 선택    §7/    §e/gunz",5,40,10);
    }
    private void menu(Player p,boolean maps) {
        var m=members.get(p);
        if (m!=null && m.room!=null) {
            hub.room(p,m.kit,m.variant,m.secondary,m.room);
            return;
        }
        hub.menu(p,maps,choices.getOrDefault(p.getUniqueId(),Rules.Kit.ASSAULT),
            variants.getOrDefault(p.getUniqueId(),0),secondaries.getOrDefault(p.getUniqueId(),0),selections.getOrDefault(p.getUniqueId(),1),
            settings,game==null && members.isEmpty());
    }
    private void select(Player p,boolean maps,int slot,boolean right) {
        if (!p.isOnline()) return;
        p.closeInventory();
        if (slot==29 && !maps) {solo(p,Rules.Mode.TDM);return;}
        if (!maps && (slot==Rules.Settings.RESET || slot>=Rules.Settings.LIVES && slot<=Rules.Settings.HUNTERS)) {
            if (!p.hasPermission("gunz.admin")) return;
            if (game!=null || !members.isEmpty()) {
                p.sendMessage("대기열과 경기가 모두 비어 있을 때만 설정을 바꿀 수 있습니다.");
                return;
            }
            settings=settings.adjust(slot,right);
            menu(p,false);
            return;
        }
        if (slot==31 && !maps) { leave(p); check(); lobby(p); return; }
        if (!maps && slot==26 && !members.containsKey(p)) {
            secondaries.put(p.getUniqueId(),(secondaries.getOrDefault(p.getUniqueId(),0)+1)%Rules.SIDEARMS.size());
            menu(p,false);return;
        }
        if (!maps && slot>=18 && slot<=25 && !members.containsKey(p)) {
            var role=Rules.Kit.values()[slot-18];
            boolean same=choices.getOrDefault(p.getUniqueId(),Rules.Kit.ASSAULT)==role;
            int index=same?variants.getOrDefault(p.getUniqueId(),0):0;
            choose(p,role,right?(index+1)%role.guns.length:index);
            menu(p,false);return;
        }
        if (members.containsKey(p)) { p.sendMessage("먼저 /gunz leave 로 복귀하세요."); return; }
        if (maps) {
            if (!hub.maps.containsKey(slot+1)) { menu(p,false); return; }
            selections.put(p.getUniqueId(),slot+1);
            if (right) tour(p,false); else menu(p,false);
        } else if (slot==15) menu(p,true);
        else if (slot==16 && right) tour(p,true);
        else {
            var mode=Rules.Mode.fromSlot(slot);
            if (mode!=null) queue(p,mode,slot==13);
        }
    }
    private void choose(Player p,Rules.Kit role,int index) {
        choices.put(p.getUniqueId(),role);variants.put(p.getUniqueId(),index);
        var m=members.get(p);
        if (m!=null && (game==null || m.room!=null)) {m.kit=role;m.variant=index;}
        p.sendMessage("병과 · "+role.title+" · "+role.weapon(index));
    }
    private void tour(Player p,boolean battle) {
        if (game!=null || (battle?Hub.world("br"):Hub.world("tdm"))==null) {
            p.sendMessage("지금은 둘러볼 수 없습니다."); return;
        }
        Location dest=battle?hub.drop(0):hub.team(selections.getOrDefault(p.getUniqueId(),1),true);
        if (!safe(dest)) { p.sendMessage("전장 지형을 확인하세요."); return; }
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(dest); p.sendMessage("둘러보기 · /gunz leave 로 로비 복귀");
    }
    private void solo(Player p,Rules.Mode mode) {
        if (game!=null || !members.isEmpty()) {p.sendMessage("먼저 /gunz leave 로 복귀하세요.");return;}
        queue(p,mode,false,true);
    }
    private void queue(Player p,Rules.Mode mode,boolean solo) {queue(p,mode,solo,false);}
    private void queue(Player p,Rules.Mode mode,boolean solo,boolean withBot) {
        if (game!=null || members.containsKey(p) || members.size()>=16 ||
                (!members.isEmpty() && (solo || waiting!=mode))) {
            p.sendMessage("진행 중인 경기 또는 대기열이 있습니다. /gunz status"); return;
        }
        if (!empty(p) || p.isDead() || p.isInsideVehicle()) {
            p.sendMessage("인벤토리와 장비를 비우고 탈것에서 내리세요."); return;
        }
        if (members.isEmpty()) arenaId=selections.getOrDefault(p.getUniqueId(),1);
        waiting=mode; practice=solo;
        p.setGameMode(GameMode.ADVENTURE); p.teleport(hub.home());
        Member m=new Member(p);
        m.kit=choices.getOrDefault(p.getUniqueId(),Rules.Kit.ASSAULT);
        m.secondary=secondaries.getOrDefault(p.getUniqueId(),0);
        m.variant=variants.getOrDefault(p.getUniqueId(),0);
        members.put(p,m);
        if (withBot) bot=new Opponent(this,p,gun(Rules.Kit.ASSAULT),gear(Material.PAPER,"tdm/hk416"),
            gear(Material.BLUE_WOOL,Rules.Kit.ASSAULT.helmet(false)));
        if (solo || withBot) { start(p,mode); if (game==null) leave(p); return; }
        if (TeamLobby.enabled(mode)) {
            var world=Hub.world("tdm");
            if (world==null || !p.teleport(new Location(world,.5,22,.5,180,0))) {
                leave(p);
                p.sendMessage("팀 대기실 이동 실패");
                return;
            }
            p.sendMessage(TeamLobby.guide(mode==Rules.Mode.BOSS));
            return;
        }
        if (members.size()==2) countdown=200;
        announce(mode+(mode!=Rules.Mode.BR?" #"+arenaId:"")+" · "+members.size()+"명 · "+
            (members.size()<2?"한 명 더 필요합니다":"곧 시작합니다"));
    }
    private Rules game;
    private long tick, roundTicks;
    private Location center;
    private static final List<String> TAGS = List.of("gz_play","gz_ready","gz_red","gz_blue","gz_out","gz_med","gz_upgrade","gz_assault","gz_sniper","gz_heavy","gz_medic","gz_agent","gz_grenadier","gz_frontier","gz_assassin","gz_boss","gz_hunter");
    private static final class Member extends Rules.Loadout {
        final Location home;
        final GameMode previous;
        final double health;
        final int food, slot;
        final float saturation;
        boolean red, dead, spectator;
        TeamLobby.Side side=TeamLobby.Side.NONE;
        long shield;
        final Combat.Recoil recoil=new Combat.Recoil();
        final Combat.Injury injury=new Combat.Injury();
        final Combat.Shield armor=new Combat.Shield();
        final Map<PotionEffectType,Long> applied=new HashMap<>();
        Rules.Kit kit=Rules.Kit.ASSAULT;
        boolean upgraded;
        int variant,secondary,kills,deaths,weight;
        final Map<PotionEffectType,Integer> levels=new HashMap<>();
        final org.bukkit.scoreboard.Scoreboard previousBoard;
        double dealt;
        TeamRoom room;
        boolean previousGlow;
        final QuickActions.Cooldown actions=new QuickActions.Cooldown();
        Member(Player p) {
            previousBoard=p.getScoreboard();previousGlow=p.isGlowing();
            home=p.getLocation(); previous=p.getGameMode(); health=p.getHealth();
            food=p.getFoodLevel(); saturation=p.getSaturation(); slot=p.getInventory().getHeldItemSlot();
        }
    }
    public void onEnable() {
        try (var r=new java.io.BufferedReader(new java.io.InputStreamReader(getResource("scopes.csv")))) {
            r.lines().map(Rules.Profile::parse).forEach(v->profiles.put(v.model(),v));
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
        try (var reader=new java.io.InputStreamReader(getResource("weapons.json"))) {
            specs=Arsenal.read(reader);
            if (!profiles.keySet().equals(specs.keySet())) throw new IllegalStateException("Weapon index mismatch");
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
        try {
            supplies=new Supplies(new java.io.InputStreamReader(getResource("loot.csv")),profiles.keySet());
        } catch (java.io.IOException ex) {throw new java.io.UncheckedIOException(ex);}
        try (var reader=new java.io.InputStreamReader(getResource("actions.json"))) {
            quick=QuickActions.read(reader);
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
        try {functions=new Functions();}
        catch (ReflectiveOperationException e) {throw new IllegalStateException("Paper function API",e);}
        fixtures=new TdmFixtures(getResource("tdm-fixtures.json"));
        Bukkit.getPluginManager().registerEvents(fixtures,this);
        hub=new Hub(this);
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getWorlds().forEach(this::quiet);
        Bukkit.getScheduler().runTask(this,()->{
            try {
                hub.init();
                var tdm=Hub.world("tdm");
                if (tdm!=null) for (var chunk:tdm.getLoadedChunks()) fixtures.restore(chunk);
                ready=true;
                getLogger().info("로비 준비 완료 · TDM "+hub.maps.size()+"개 / BR "+(hub.drops.size()-1)+"개 스폰");
            } catch (Exception err) { getLogger().log(java.util.logging.Level.SEVERE,"로비 생성 실패",err); }
        });
        Bukkit.getScheduler().runTaskTimer(this,this::loop,1,1);
    }
    public void onDisable() { stop("서버 종료"); if (hub!=null) hub.close(); }
    private boolean br() { return game.mode==Rules.Mode.BR; }
    private Functions functions;
    private void fn(String path) {
        functions.execute("minecraft:function gunz:"+path);
    }
    private void announce(String s) { members.keySet().forEach(p -> p.sendMessage("[Gunz] "+s)); }
    private static boolean empty(Player p) {
        return Arrays.stream(p.getInventory().getContents()).allMatch(i -> i==null || i.getType().isAir())
            && p.getItemOnCursor().getType().isAir();
    }
    private static boolean safe(Location l) {
        return l!=null && l.getWorld()!=null && l.getBlock().isPassable()
            && l.clone().add(0,1,0).getBlock().isPassable()
            && l.clone().subtract(0,1,0).getBlock().getType().isSolid();
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args) {
        if (args.length==2 && args[0].equalsIgnoreCase("class"))
            return Arrays.stream(Rules.Kit.values()).filter(k->k!=Rules.Kit.PISTOL)
                .map(k->k.name().toLowerCase(Locale.ROOT)).filter(k->k.startsWith(args[1])).toList();
        if (args.length==3 && args[0].equalsIgnoreCase("class")) {
            for (var k:Rules.Kit.values()) if (k!=Rules.Kit.PISTOL && k.name().equalsIgnoreCase(args[1]))
                return Arrays.stream(k.guns).filter(g->g.startsWith(args[2])).toList();
        }
        if (args.length==2 && args[0].equalsIgnoreCase("bot")) return List.of("tdm","lives","timed");
        if (args.length==2 && args[0].equalsIgnoreCase("join"))
            return List.of("tdm","lives","timed","boss","br").stream().filter(k->k.startsWith(args[1])).toList();
        if (args.length==2 && args[0].equalsIgnoreCase("weapon")) {
            String prefix=args[1].toLowerCase(Locale.ROOT);
            return profiles.keySet().stream().map(k->k.replace("tdm/",""))
                .filter(k->k.startsWith(prefix)).toList();
        }
        if (args.length==1) return List.of("menu","practice","bot","drill","weapon","keys","grenade","melee","stats","join","class","status","leave","reload")
            .stream().filter(k->k.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        return List.of();
    }
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String cmd=a.length==0 ? "status" : a[0].toLowerCase(Locale.ROOT);
        Player p=s instanceof Player player ? player : null;
        if (!ready) { s.sendMessage("로비 준비 중 · Gunz 데이터팩 확인"); return true; }
        if (p!=null && (a.length==0 || cmd.equals("menu"))) { menu(p,false); return true; }
        if (p!=null && cmd.equals("fps") && a.length==2 && List.of("061","080","081","082").contains(a[1])) {
            if (fps.add(p.getUniqueId())) {
                showKeys(p);
                if (a[1].equals("082")) p.sendMessage("§aGunz FPS 0.8.2 · R 장전 · G 수류탄 · V 근접 공격");
                else p.sendMessage("§e기존 FPS 모듈 사용 중 · 최신 Gunz-FPS.jar로 클라이언트를 다시 시작하세요.");
                var m=members.get(p);
                if (m!=null && m.gun!=null && m.gun.aiming) syncFov(p,m.gun.profile.zoom());
            }
            return true;
        }
        if (p!=null && cmd.equals("keys")) {showKeys(p);return true;}
        if (p!=null && (cmd.equals("grenade") || cmd.equals("melee"))) {
            action(p,members.get(p),cmd.equals("grenade")); return true;
        }
        if (p!=null && cmd.equals("aim")) { aim(p,members.get(p)); return true; }
        if (p!=null && cmd.equals("drill")) {
            if (game==null && members.isEmpty()) queue(p,Rules.Mode.TDM,true);
            Member m=members.get(p);
            if (m==null || !practice || range==null) {p.sendMessage("사격 훈련에서만 가능합니다.");return true;}
            if (range.active()) range.finish(tick,"훈련 중지");
            else if (m.gun==null || m.gun.spec.damage()<=0) p.sendMessage("먼저 공격용 무기를 선택하세요. /gunz weapon");
            else {
                unzoom(p,m);
                equipPair(m,weapon(m.kit,m.gun.weapon()));
                if (!issueKit(p)) return true;
                shots=hits=0;
                range.begin(p,tick);
            }
            return true;
        }
        if (p!=null && cmd.equals("weapon")) {
            Member m=members.get(p);
            if (!practice || m==null) { p.sendMessage("사격 훈련에서 사용하세요. /gunz practice"); return true; }
            if (range!=null && range.active()) {p.sendMessage("먼저 /gunz drill 로 교전 훈련을 중지하세요.");return true;}
            String key=a.length==2?a[1].toLowerCase(Locale.ROOT).replace('-','_'):"";
            var profile=profiles.get(key.contains("/")?key:"tdm/"+key);
            if (profile==null) {
                if (a.length>1) p.sendMessage("무기 이름을 확인하세요.");
                p.openInventory(new Hub.Armory(0,profiles,specs).view);
                return true;
            }
            unzoom(p,m);
            equipPair(m,weapon(m.kit,profile.model()));
            if (issueKit(p)) {
                p.getInventory().setHeldItemSlot(0);
                acquired(p,m.gun);
                shots=hits=0;
                if (range!=null) range.reset();
                p.sendMessage("훈련 무기 · "+profile.model());
            }
            return true;
        }
        if (p!=null && cmd.equals("bot")) {
            String option=a.length<2?"tdm":a[1].toLowerCase(Locale.ROOT);
            if (a.length>2 || !List.of("tdm","timed","lives").contains(option)) p.sendMessage("/gunz bot [tdm|timed|lives]");
            else solo(p,Rules.Mode.valueOf(option.toUpperCase(Locale.ROOT)));
            return true;
        }
        if (p!=null && cmd.equals("practice")) { queue(p,Rules.Mode.TDM,true); return true; }
        if (installing) { s.sendMessage("전장 설치 진행 중"); return true; }
        if (cmd.equals("status")) {
            s.sendMessage("Gunz | "+(game==null?(waiting==null?"로비":waiting+" 대기"):practice?"훈련":game.mode)+" | "+members.size()+"명 | /gunz");
        } else if (cmd.equals("join") && p!=null) {
            Rules.Mode mode;
            try { mode=a.length>1?Rules.Mode.valueOf(a[1].toUpperCase(Locale.ROOT)):Rules.Mode.TDM; }
            catch (IllegalArgumentException ex) {s.sendMessage("/gunz join tdm|lives|timed|boss|br");return true;}
            queue(p,mode,false);
        } else if (cmd.equals("leave") && p!=null) { leave(p); check(); lobby(p); }
        else if (cmd.equals("reload") && p!=null) { reload(p); }
        else if (cmd.equals("stats")) {
            if (game==null || practice) {
                if (p!=null && results.containsKey(p.getUniqueId())) results.get(p.getUniqueId()).forEach(p::sendMessage);
                else s.sendMessage("저장된 경기 결과가 없습니다.");
            }
            else standings().forEach(s::sendMessage);
        }
        else if (cmd.equals("class") && p!=null) {
            if (game!=null && (!members.containsKey(p) || members.get(p).room==null)) {s.sendMessage("병과는 보호 구역에서 선택하세요."); return true;}
            for (var k:Rules.Kit.values()) {
                if (k==Rules.Kit.PISTOL || a.length<2 || !k.name().equalsIgnoreCase(a[1])) continue;
                int i=a.length<3?0:List.of(k.guns).indexOf(a[2].toLowerCase(Locale.ROOT));
                if (i<0) s.sendMessage("선택 가능한 무기 · "+String.join(", ",k.guns));
                else choose(p,k,i);
                return true;
            }
            s.sendMessage("/gunz class <병과> [주무기] · Tab으로 목록 확인");
        }
        else if (!s.hasPermission("gunz.admin")) s.sendMessage("운영자 전용입니다.");
        else if (cmd.equals("map")) s.sendMessage("전장은 자동으로 연결됩니다. /gunz 에서 전장을 선택하세요.");
        else if (cmd.equals("stop")) stop("운영자가 종료했습니다.");
        else if (cmd.equals("start") && a.length==2 && game==null) {
            if (waiting!=null && a[1].equalsIgnoreCase(waiting.name())) start(s,waiting);
            else s.sendMessage("현재 대기열을 확인하세요. /gunz status");
        } else s.sendMessage("/gunz menu · practice · join tdm|br · leave · stop");
        return true;
    }
    private boolean teamsReady(Rules.Mode mode) {
        int red=0,blue=0;
        for (var e:members.entrySet()) {
            var p=e.getKey();
            var m=e.getValue();
            boolean boss=mode==Rules.Mode.BOSS;
            m.side=p.getWorld()==Hub.world("tdm")?TeamLobby.select(m.side,p.getBoundingBox()):TeamLobby.Side.NONE;
            if (m.side==TeamLobby.Side.RED) red++;
            if (m.side==TeamLobby.Side.BLUE) blue++;
            if (tick%20==0) {
                TeamLobby.floor(p,boss);
                p.sendActionBar(TeamLobby.label(m.side,boss)+" §f· "+TeamLobby.guide(boss));
            }
        }
        return TeamLobby.ready(mode,red,blue);
    }
    private void start(CommandSender s, Rules.Mode mode) {
        List<Player> players=new ArrayList<>(members.keySet());
        if (players.size()<(practice || bot!=null?1:2) || players.stream().anyMatch(p -> !empty(p) || p.isDead())) {
            s.sendMessage("빈 인벤토리의 참가자가 2명 이상 필요합니다."); return;
        }
        boolean teamLobby=TeamLobby.enabled(mode) && players.size()>1;
        if (teamLobby && !teamsReady(mode)) {
            s.sendMessage(TeamLobby.guide(mode==Rules.Mode.BOSS));return;
        }
        Collections.shuffle(players);
        // A random Red candidate becomes the boss. Remaining Red and Blue become hunters.
        if (mode==Rules.Mode.BOSS) players.sort(Comparator.comparing(p->members.get(p).side!=TeamLobby.Side.RED));
        if (!practice && Hub.world(mode==Rules.Mode.BR?"br":"tdm")==null) {
            s.sendMessage("전장 차원을 불러오지 못했습니다."); return;
        }
        shots=hits=0;
        List<Location> spawns=new ArrayList<>();
        if (practice) redBase=blueBase=hub.range();
        else if (mode==Rules.Mode.BR) {
            supplies.opened.clear();
            center=hub.drop(0);
            if (safe(center)) {
                for (int dz:new int[]{0,-8,8}) {
                    var b=center.clone().add(0,-1,dz).getBlock();
                    if (b.getType()==(dz==0?Material.GRAY_CONCRETE:Material.SMOOTH_STONE))
                        b.setType(dz==0?Material.GOLD_BLOCK:Material.LIME_CONCRETE,false);
                }
            }
            for (int i=1;i<hub.drops.size();i++) spawns.add(hub.drop(i));
            Collections.shuffle(spawns);
            if (!safe(center) || spawns.subList(0,players.size()).stream().anyMatch(l -> !safe(l))) {
                s.sendMessage("BR 스폰 지형 확인 필요"); return;
            }
        } else {
            redBase=hub.team(arenaId,true); blueBase=hub.team(arenaId,false);
            if (!safe(redBase) || !safe(blueBase)) { s.sendMessage("TDM #"+arenaId+" 스폰 지형 확인 필요"); return; }
        }
        roundTicks=0; game=new Rules(mode,settings);
        if (!practice && !br()) board=new MatchBoard(bossMode());
        for (int i=0;i<players.size();i++) {
            Player p=players.get(i); Member m=members.get(p);
            m.red=teamLobby && !bossMode()?m.side==TeamLobby.Side.RED:game.redTeam(i);
            if (teamLobby && m.side==TeamLobby.Side.NONE) {
                m.dead=m.spectator=true;
                p.closeInventory();
                p.setGameMode(GameMode.SPECTATOR);
                if (!p.teleport(redBase)) {stop("관전 이동 실패");return;}
                p.sendMessage("§7CCTV 관전 · /gunz leave");
                continue;
            }
            TAGS.forEach(p::removeScoreboardTag); p.addScoreboardTag("gz_play");
            if (board!=null) {
                p.addScoreboardTag(bossMode()?(m.red?"gz_boss":"gz_hunter"):(m.red?"gz_red":"gz_blue"));
                board.enter(p,m.red,0);
                if (!enterRoom(p,m,true)) return;
            } else {
                equipPair(m,br()?gun(Rules.Kit.PISTOL):weapon(m.kit,m.kit.weapon(m.variant)));
                if (!spawn(p,m,br()?spawns.get(i):redBase)) { stop("이동 실패"); return; }
            }
        }
        if (practice) {
            if (!issueKit(players.getFirst())) return;
            try {range=new Range(hub.lobby);}
            catch (RuntimeException e) {getLogger().log(java.util.logging.Level.WARNING,"훈련 표적 생성 실패",e);}
            acquired(players.getFirst(),members.get(players.getFirst()).gun);
            announce("/gunz drill 교전 훈련 · /gunz weapon 무기 선택 · /gunz keys 조작법 · /gunz leave 복귀");
            return;
        }
        playTimeWarning();
        Rules round=game;
        if (bot!=null) {
            if (!stepBot()) return;
            announce("§bBLUE BOT §f· ! 표시 후 사격합니다. 옆으로 이동해 피하세요.");
        }
        if (bossMode()) {
            bossBar=BossBar.bossBar(bossTitle(players.getFirst()),1f,BossBar.Color.PURPLE,BossBar.Overlay.PROGRESS);
            players.forEach(p->p.showBossBar(bossBar));
        }
        fn(br()?"br/start":bossMode()?"tdm/boss":"tdm/start");
        if (!br()) {
            announce("전장 #"+arenaId+" · "+game.objective()+" · 보호 구역에서 F로 병과 선택 및 출격");
            return;
        }
        // Function calls from a command handler can complete after the handler returns.
        Bukkit.getScheduler().runTask(this,()->{
            if (game!=round) return;
            for (Player p:players) {
                Member m=members.get(p);
                if (m==null || !p.isOnline()) continue;
                if (m.weapons[0]==null) continue;
                if (m.selected!=0) {
                    if (m.weapons[1]!=null) p.getInventory().setItem(1,gear(Material.PAPER,m.weapons[1].weapon()));
                    p.getInventory().setItem(0,gear(Material.PAPER,m.weapons[0].weapon()));
                    continue;
                }
                if (!equipped(p,m)) {
                    getLogger().warning("Kit fallback: "+p.getName()+" / "+m.gun.kit);
                    if (!issueKit(p)) return;
                }
                var item=p.getInventory().getItem(0);
                prepare(item,m.gun.spec);
                if (m.weapons[1]!=null) p.getInventory().setItem(1,gear(Material.PAPER,m.weapons[1].weapon()));
                p.getInventory().setItem(0,item);
                acquired(p,m.gun);
                p.addScoreboardTag("gz_ready");
            }
            announce("기본 우클릭 발사 / 좌클릭 조준 / F 장전 · FPS 모듈 좌클릭 발사 / 우클릭 조준 / R 장전 · "+game.objective());
        });
    }
    private ItemStack gear(Material type,String model) {
        ItemStack item=new ItemStack(type);
        var meta=item.getItemMeta();
        meta.setItemModel(new NamespacedKey("gunz",model));
        meta.displayName(Component.text(model.substring(model.indexOf('/')+1)
            .replace('_','-').toUpperCase(Locale.ROOT)));
        item.setItemMeta(meta);
        if (type==Material.PAPER) prepare(item,specs.get(model));
        return item;
    }
    private void prepare(ItemStack item,Arsenal.Spec spec) {
        var swing=SwingAnimation.swingAnimation().type(SwingAnimation.Animation.NONE).duration(1);
        item.setData(DataComponentTypes.ATTACK_ANIMATION,swing);
        item.setData(DataComponentTypes.INTERACT_ANIMATION,swing);
        if (spec.automatic()>0) {
            item.setData(DataComponentTypes.CONSUMABLE,Consumable.consumable().consumeSeconds(3600)
                .animation(ItemUseAnimation.NONE).hasConsumeParticles(false));
            item.setData(DataComponentTypes.USE_EFFECTS,UseEffects.useEffects().speedMultiplier(1).canSprint(true));
        }
    }
    private boolean matches(ItemStack stack,Material type,String model) {
        return stack!=null && stack.getType()==type &&
            new NamespacedKey("gunz",model).equals(stack.getItemMeta().getItemModel());
    }
    private boolean equipped(Player p,Member m) {
        var kit=m.gun.kit;
        return matches(p.getInventory().getItem(0),Material.PAPER,m.gun.weapon()) &&
            (br() || matches(p.getInventory().getHelmet(),m.red?Material.RED_WOOL:Material.BLUE_WOOL,kit.helmet(m.red,bossMode())));
    }
    private boolean issueKit(Player p) {
        Member m=members.get(p);
        var kit=m.gun.kit;
        try {
            var inventory=p.getInventory();
            inventory.setItem(0,gear(Material.PAPER,m.gun.weapon()));
            inventory.setItem(1,m.weapons[1]==null?null:gear(Material.PAPER,m.weapons[1].weapon()));
            if (!br()) inventory.setHelmet(gear(m.red?Material.RED_WOOL:Material.BLUE_WOOL,kit.helmet(m.red,bossMode())));
            inventory.setHeldItemSlot(0);
            if (!equipped(p,m)) throw new IllegalStateException("Unexpected slot 0 or helmet after equip");
            p.addScoreboardTag("gz_ready");
            getLogger().info("Kit ready: "+p.getName()+" / "+m.gun.weapon()+" / "+p.getWorld().getKey()+" "+p.getLocation().toVector());
            return true;
        } catch (RuntimeException error) {
            getLogger().log(java.util.logging.Level.SEVERE,"Kit error: "+kit.weapon(),error);
            stop("장비 지급 실패 · 서버 로그의 Kit error를 확인하세요.");
            return false;
        }
    }
    private static final NamespacedKey CLASS_STAT=new NamespacedKey("gunz","class_stat");
    private static final NamespacedKey WEIGHT=new NamespacedKey("gunz","weapon_weight");
    private void weight(Player p,Member m,int next) {
        if (m.weight==next) return;
        var attribute=p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attribute.getModifier(WEIGHT)!=null) attribute.removeModifier(WEIGHT);
        m.weight=next;
        if (next>1) attribute.addTransientModifier(new AttributeModifier(WEIGHT,-Handling.penalty(next),
            AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        syncFov(p,m.gun!=null && m.gun.aiming?m.gun.profile.zoom():1);
    }
    private void attributes(Player p,Member m,boolean apply) {
        for (var type:List.of(Attribute.MAX_HEALTH,Attribute.MOVEMENT_SPEED)) {
            var attr=Objects.requireNonNull(p.getAttribute(type));
            if (attr.getModifier(CLASS_STAT)!=null) attr.removeModifier(CLASS_STAT);
            if (apply) {
                boolean boss=bossMode() && m.red;
                double value=type==Attribute.MAX_HEALTH?m.kit.hp(boss):m.kit.pace(boss);
                double delta=value-attr.getBaseValue();
                if (Math.abs(delta)>.000001) attr.addTransientModifier(new AttributeModifier(
                    CLASS_STAT,delta,AttributeModifier.Operation.ADD_NUMBER));
            }
        }
    }
    private boolean spawn(Player p,Member m,Location l) {
        clearEffects(p,m);
        m.injury.reset();
        m.shield=tick+50;
        if (!practice && !br()) {
            attributes(p,m,true);
            refreshJump(p,m);
            if (bossMode() && m.red) p.setGlowing(true);
        }
        p.setHealth(p.getMaxHealth()); p.setFoodLevel(20); p.setFallDistance(0);
        p.getInventory().setHeldItemSlot(0);
        boolean ok=p.teleport(l);
        if (ok && !practice && !br()) syncFov(p,1);
        return ok;
    }
    private void clearGear(Player p) {
        for (int slot=0;slot<2;slot++) {
            ItemStack held=p.getInventory().getItem(slot);
            if (held!=null && (held.getType()==Material.PAPER || held.getType()==Material.CARROT_ON_A_STICK) &&
                held.getItemMeta().hasItemModel() && "gunz".equals(held.getItemMeta().getItemModel().getNamespace()))
                p.getInventory().setItem(slot,null);
        }
        var hat=p.getInventory().getHelmet();
        if (hat!=null && (hat.getType()==Material.RED_WOOL || hat.getType()==Material.BLUE_WOOL)) p.getInventory().setHelmet(null);
    }
    private void leave(Player p) {
        Member m=members.remove(p); if (m==null) return;
        if (m.room!=null) {p.clearTitle();p.closeInventory();}
        unzoom(p,m);
        clearEffects(p,m);
        if (game!=null) clearGear(p);
        if (bossBar!=null) p.hideBossBar(bossBar);
        if (board!=null) board.leave(p,m.previousBoard);
        if (bossMode() && m.red) p.setGlowing(m.previousGlow);
        weight(p,m,0);
        attributes(p,m,false);
        if (members.isEmpty()) {
            if (bot!=null) {bot.remove();bot=null;}
            clearDrops();
            clearThrows();
            waiting=null; countdown=0;
            if (practice) {
                if (range!=null) range.close();
                range=null; practice=false; game=null;
            }
        }
        TAGS.forEach(p::removeScoreboardTag);
        p.setGameMode(m.previous); p.getInventory().setHeldItemSlot(m.slot);
        p.setHealth(Math.min(m.health,p.getMaxHealth())); p.setFoodLevel(m.food); p.setSaturation(m.saturation);
        p.setFallDistance(0); p.teleport(m.home);
        if (game!=null && !practice && !br()) syncFov(p,1);
    }
    private void stop(String result) {stop(result,null);}
    private void stop(String result,String winner) {
        String title=winner==null?null:game.resultFunction(winner);
        if (game!=null && !practice) {
            if (title==null) fn("end");
            if (bossMode()) result+=" · 보스 체력 "+game.bossScore()+" · 헌터 생명 "+game.blue;
            else if (!br()) result+=" · RED / BLUE "+game.red+" : "+game.blue;
        }
        announce(result);
        if (game!=null && !practice) {
            var rows=standings();
            var summary=new ArrayList<String>();
            summary.add(result+" · "+game.objective());summary.addAll(rows);
            for (Player p:members.keySet()) results.put(p.getUniqueId(),List.copyOf(summary));
            rows.forEach(this::announce);
        }
        for (Player p:new ArrayList<>(members.keySet())) {
            leave(p);
            if (title!=null && p.isOnline())
                functions.execute("execute as "+p.getUniqueId()+" at @s run function gunz:tdm/result/"+title);
        }
        game=null;bossBar=null;board=null;
    }
    private List<String> standings() {
        var lines=new ArrayList<>(members.entrySet().stream().filter(e->!e.getValue().spectator).sorted(Comparator.<Map.Entry<Player,Member>>comparingInt(e->e.getValue().kills)
            .thenComparingDouble(e->e.getValue().dealt).reversed()).map(e->{
                var m=e.getValue();
                String team=br()?"":bossMode()?(m.red?"§d보스 ":"§b헌터 "):(m.red?"§cRED ":"§9BLUE ");
                return team+e.getKey().getName()+" §f"+m.kills+"킬 "+m.deaths+"데스 · 피해 "+Math.round(m.dealt);
            }).toList());
        if (bot!=null) lines.add("§9BLUE BOT §f"+bot.kills+"킬 "+bot.deaths+"데스 · 피해 "+Math.round(bot.dealt));
        return lines;
    }
    private void check() {
        if (game==null || practice) return;
        int r=0,b=bot==null?0:1; String last="";
        for (var e:members.entrySet()) if (!e.getValue().spectator && game.countsForTeam(e.getValue().dead)) {
            if (e.getValue().red) r++; else b++;
            last=e.getKey().getName();
        }
        String end=game.end(r,b);
        if (end!=null) stop("결과 · "+(end.equals("생존")?last+" 최후 생존":end),end);
    }
    private void clearEffects(Player p,Member m) {
        m.armor.hp=0;
        m.applied.forEach((type,end)->{
            var effect=p.getPotionEffect(type);
            int level=type==PotionEffectType.JUMP_BOOST?m.kit.jumpAmplifier():m.levels.getOrDefault(type,0);
            if (effect!=null && !effect.isInfinite() && effect.getAmplifier()==level && end>=tick && effect.getDuration()<=end-tick+2)
                p.removePotionEffect(type);
        });
        m.applied.clear();m.levels.clear();
    }
    private void refreshJump(Player p,Member m) {
        var type=PotionEffectType.JUMP_BOOST;
        int level=m.kit.jumpAmplifier();
        var active=p.getPotionEffect(type);
        // Leave other plugins' jump effects alone. A short duration also bounds crash residue.
        if (active!=null && (!m.applied.containsKey(type) || active.isInfinite() ||
            active.getAmplifier()!=level || active.getDuration()>m.applied.get(type)-tick+2)) {
            m.applied.remove(type);
            return;
        }
        if (p.addPotionEffect(new PotionEffect(type,100,level,false,false,false))) m.applied.put(type,tick+100);
    }
    private void afflict(Player p,Member m,PotionEffectType type,int ticks) {
        afflict(p,m,type,ticks,0);
    }
    private void afflict(Player p,Member m,PotionEffectType type,int ticks,int level) {
        if (ticks<=0 || (p.hasPotionEffect(type) && !m.applied.containsKey(type))) return;
        if (p.addPotionEffect(new PotionEffect(type,ticks,level,false,false,true))) {
            m.applied.put(type,tick+ticks);m.levels.put(type,level);
        }
    }
    private int displayHealth(Player p,Member m) {
        if (m.dead) return 0;
        return bossMode() && m.red ? game.bossScore() : (int)Math.ceil(p.getHealth());
    }
    private Component bossTitle(Player boss) {
        return Component.text("보스 · "+boss.getName()+" · "+game.bossScore()+" / "+game.settings.bossMax());
    }
    private void hit(Player p,double amount,Player shooter) {
        Member m=members.get(p);
        if (m==null || m.dead || tick<m.shield || amount<=0) return;
        boolean boss=bossMode() && m.red;
        var attacker=members.get(shooter);
        if (attacker!=null && shooter!=p) attacker.dealt+=Math.min(amount,(boss?game.bossHealth():p.getHealth())+m.armor.remaining(tick));
        amount=m.armor.absorb(amount,tick);
        if (amount<=0) return;
        boolean lethal;
        if (boss) {
            lethal=game.damageBoss(amount);
            if (bossBar!=null) {
                bossBar.name(bossTitle(p));
                bossBar.progress((float)game.bossScore()/game.settings.bossMax());
            }
        } else {
            if (!br() && !practice) m.injury.hit(amount);
            lethal=amount>=p.getHealth();
            if (!lethal) p.setHealth(p.getHealth()-amount);
        }
        if (!lethal) {
            p.playSound(p.getLocation(),"entity.player.hurt",1,1); return;
        }
        unzoom(p,m);
        weight(p,m,0);
        m.deaths++;
        if (attacker!=null && shooter!=p) attacker.kills++;
        if (br()) {
            m.dead=true; p.setGameMode(GameMode.SPECTATOR); p.removeScoreboardTag("gz_out");
            announce(p.getName()+" 탈락");
        } else {
            game.recordDeath(m.red);
            announce((shooter==null?(bot==null?"전장":"BOT"):shooter.getName())+" §7→ §f"+p.getName());
            m.dead=true;
            check();
            if (game!=null && members.get(p)==m) enterRoom(p,m,false);
            return;
        }
        check();
    }
    private boolean stepBot() {
        var enemy=bot;
        var p=enemy.player;
        var m=members.get(p);
        try {
            double damage=enemy.step(tick,m.dead,blueBase);
            if (damage>0 && tick>=m.shield) {
                enemy.dealt+=Math.min(damage,p.getHealth()+m.armor.remaining(tick));
                if (damage>=p.getHealth()+m.armor.remaining(tick)) enemy.kills++;
                hit(p,damage,null);
            }
        } catch (RuntimeException ex) {
            getLogger().log(java.util.logging.Level.WARNING,"BOT",ex);
            stop("봇 이동 실패 · 다른 전장을 선택하세요.");
        }
        return game!=null;
    }
    private void hitBot(Player p,Member m,Rules.Gun gun,Combat.Zone zone,double distance,double scale) {
        if (bot==null || bot.body==null) return;
        var strike=Combat.resolve(gun,zone,false,distance,scale);
        m.dealt+=Math.min(bot.hp,strike.amount());
        if (bot.hurt(strike,tick)) {
            m.kills++;
            game.recordDeath(false);
            announce(p.getName()+" §7→ §bBOT");
            check();
        }
    }
    private boolean enterRoom(Player p,Member m,boolean first) {
        m.dead=true;
        m.room=new TeamRoom(m.red,bossMode(),tick+(first?0:Rules.RESPAWN_TICKS));
        clearEffects(p,m);
        clearGear(p);
        m.reset(null,null);
        m.injury.reset();
        attributes(p,m,false);
        p.removeScoreboardTag("gz_ready");
        p.removeScoreboardTag("gz_"+m.kit.name().toLowerCase(Locale.ROOT));
        p.setHealth(p.getMaxHealth());
        p.setGameMode(GameMode.ADVENTURE);
        p.closeInventory();
        p.sendMessage("§a보호 구역 §f· "+(m.red?(bossMode()?"보스":"RED"):(bossMode()?"헌터":"BLUE"))+
            " · "+(first?"병과 통로로 이동":"같은 병과 X "+m.room.repeatX()+" / 병과 변경 X "+m.room.changeX())+" · F로 선택");
        return roomTeleport(p,first?m.room.entryX():m.room.respawnX(),first?34:50);
    }
    private boolean roomTeleport(Player p,int x,int z) {
        p.setFallDistance(0);
        if (p.teleport(new Location(redBase.getWorld(),x+.5,2,z+.5,180,0))) return true;
        stop("보호 구역 이동 실패");
        return false;
    }
    private void roomStep(Player p,Member m) {
        TeamRoom room=m.room;
        var pos=p.getLocation();
        if (pos.getWorld()!=redBase.getWorld() || pos.getY()<0) {
            roomTeleport(p,room.entryX(),34);
            return;
        }
        if (tick<room.readyAt()) {
            p.sendTitle("§c§lRespawn in","§f§l"+game.respawnSeconds(tick,room.readyAt()),0,10,0);
            return;
        }
        if (tick==room.readyAt()) p.clearTitle();
        int x=pos.getBlockX();
        switch(room.gate(x,pos.getBlockY(),pos.getBlockZ(),tick)) {
            case CHANGE -> roomTeleport(p,room.entryX(),34);
            case REPEAT -> deploy(p,m);
            case SELECT -> {
                var kit=Rules.Kit.values()[room.lane(x)];
                choose(p,kit,m.kit==kit?m.variant:0);
                roomTeleport(p,x,23);
            }
            case DEPLOY -> deploy(p,m);
            case NONE -> {
                if (tick%10==0) p.sendActionBar("§a보호 구역 §f· "+m.kit.title+" · F 병과 선택 / 출격");
            }
        }
    }
    private void deploy(Player p,Member m) {
        if (m.room==null || tick<m.room.readyAt()) return;
        p.closeInventory();
        m.room=null;
        m.dead=false;
        equipPair(m,weapon(m.kit,m.kit.weapon(m.variant)));
        p.addScoreboardTag("gz_"+m.kit.name().toLowerCase(Locale.ROOT));
        if (!spawn(p,m,m.red?redBase:blueBase)) {stop("출격 실패");return;}
        functions.execute("execute as "+p.getUniqueId()+" run function gunz:tdm/kit");
        if (!issueKit(p)) return;
        acquired(p,m.gun);
        p.sendMessage("전장 #"+arenaId+" · "+m.kit.title+" · "+m.gun.weapon().substring(4).toUpperCase(Locale.ROOT));
    }
    private void roomClick(Player p,TeamRoom room,int slot,boolean right) {
        Member m=members.get(p);
        if (m==null || m.room!=room) return;
        if (slot==13) {
            if (tick>=room.readyAt()) deploy(p,m);
            else p.sendMessage("재출격까지 "+game.respawnSeconds(tick,room.readyAt())+"초");
            return;
        }
        if (slot==8) {
            m.secondary=(m.secondary+1)%Rules.SIDEARMS.size();
            secondaries.put(p.getUniqueId(),m.secondary);
        } else if (slot>=0 && slot<8) {
            var kit=Rules.Kit.values()[slot];
            int index=m.kit==kit?m.variant:0;
            choose(p,kit,right?(index+1)%kit.guns.length:index);
        }
        menu(p,false);
    }
    private void playTimeWarning() {
        int remaining=game.finalSeconds();
        if (remaining>0) for (Player player:members.keySet()) {
            player.playSound(player.getLocation(),"block.note_block.pling",1,1);
            if (remaining<=3) player.playSound(player.getLocation(),"block.note_block.snare",1,1);
        }
    }
    private void loop() {
        tick++;
        if (tick%100==0) drops.values().removeIf(d->!d.item().isValid());
        if (range!=null) range.step(tick);
        if (!thrown.isEmpty()) for (var g:List.copyOf(thrown)) {
            if (!g.advance()) {g.display.remove();thrown.remove(g);}
        }
        if (!bullets.isEmpty()) bullets.removeIf(b->!b.advance());
        if (game==null) {
            if (TeamLobby.enabled(waiting)) {
                if (!teamsReady(waiting)) {countdown=0;return;}
                if (countdown==0) countdown=200;
            }
            if (members.size()>=2 && waiting!=null && countdown>0) {
                if (countdown%20==0) announce((countdown/20)+"초 뒤 시작");
                if (--countdown==0) {
                    start(members.keySet().iterator().next(),waiting);
                    if (game==null) stop("시작 실패 · 전장과 장비를 확인하세요.");
                }
            }
            return;
        }
        if (bot!=null && !stepBot()) return;
        if (!br() && !practice) for (var e:members.entrySet()) {
            Player p=e.getKey();Member m=e.getValue();
            if (m.spectator) continue;
            if (board!=null && tick%5==0) board.update(p,m.kills,displayHealth(p,m));
            if (!m.dead) {
                if (tick%60==0) refreshJump(p,m);
                if (!(bossMode() && m.red) && m.injury.canRecover() && p.getHealth()<p.getMaxHealth())
                    p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+.2));
                continue;
            }
            roomStep(p,m);
            if (game==null) return;
        }
        if (++roundTicks%20==0) {
            game.seconds++;
            playTimeWarning();
            if (br()) for (Player p:new ArrayList<>(members.keySet())) {
                Member m=members.get(p); if (m.dead) continue;
                Location l=p.getLocation();
                if (l.getWorld()!=center.getWorld() || Math.hypot(l.getX()-center.getX(),l.getZ()-center.getZ())>game.radius()) {
                    p.addScoreboardTag("gz_out"); hit(p,2,null); if (game==null) return;
                } else p.removeScoreboardTag("gz_out");
            }
            if (!practice) fn(br()?"br/second":"tdm/second");
            if (br()) for (var entry : members.entrySet()) {
                Player p=entry.getKey(); Member m=entry.getValue();
                if (m.dead) continue;
                if (!m.upgraded && p.getScoreboardTags().contains("gz_upgrade")) {
                    replacePrimary(p,m,"br/hk416");
                    p.sendMessage("중앙 보급 · HK416 획득");
                }
                if (game.seconds%30==0) p.removeScoreboardTag("gz_med");
            }
            check();
            if (game==null) return;
        }

        for (var e:members.entrySet()) {
            Player p=e.getKey(); Member m=e.getValue(); if (m.dead) continue;
            weight(p,m,m.gun==null?0:m.gun.weight);
            if (m.gun==null) {
                if (tick%10==0) p.sendActionBar("§7빈손 · 1 주무기 / 2 보조무기"+(practice?" · /gunz weapon":""));
                continue;
            }
            updateReload(p,m);
            var step=m.recoil.poll();
            if (step!=null && (step.yaw()!=0 || step.pitch()!=0)) kick(p,m,step.yaw(),step.pitch(),0);
            if (p.getInventory().getHeldItemSlot()==m.selected && m.gun.continued(tick,p.hasActiveItem())) fire(p,m);
            if (tick%4!=0) continue;
            String hud=practice?"§e훈련 §f"+hits+" / "+shots+"발 · "+(shots==0?0:100*hits/shots)+"%"+(range==null?"":range.hud(tick)):br()?(p.getScoreboardTags().contains("gz_out")?"§c위험 ":"")+"BR · 반경 "+game.radius()+"m · 중심 "+center.getBlockX()+", "+center.getBlockZ()+" · "+(600-game.seconds)+"초":
                bossMode()?(m.red?"§d보스":"§b헌터")+" §f· 헌터 생명 "+game.blue+" · D/T "+game.damagePerTicket():
                game.mode==Rules.Mode.TIMED?game.timedHud():
                (m.red?"§cRED":"§9BLUE")+" §f"+game.red+" : "+game.blue+(game.mode==Rules.Mode.LIVES?" · 남은 생명":" · "+game.remainingSeconds()+"초");
            if (bot!=null) hud+=bot.body==null?" · BOT "+game.respawnSeconds(tick,bot.respawn)+"초":" · BOT "+(int)Math.ceil(bot.hp)+"♥";
            if (!practice && !br()) hud+=" · "+m.kills+"킬 "+m.deaths+"데스";
            if (br() && !m.gun.aiming) hud+=supplies.hint(p.getX(),p.getY(),p.getZ());
            if (m.injury.ticks>0) hud+=" §c부상 "+((m.injury.ticks+19)/20)+"s";
            if (m.armor.remaining(tick)>0) hud+=" §6보호막 "+(int)Math.ceil(m.armor.hp);
            if (m.actions.throwAt>tick) hud+=" §6G "+((m.actions.throwAt-tick+19)/20)+"s";
            p.sendActionBar(hud+(m.gun.aiming?" §b조준 §f":"")+" | "+(m.gun.finish!=0?"재장전 "+m.gun.rounds+" · "+(m.gun.finish-tick+1)/2/10.0+"s":m.gun.rounds+" / "+m.gun.capacity));
        }
    }
    private void acquired(Player p,Rules.Gun gun) {
        gun.next=tick+gun.spec.equip();
        play(p,gun,gun.spec.acquire(),true);
    }
    private void play(Player p,Rules.Gun gun,Arsenal.Cue[] events,boolean local) {
        playAt(p,gun,events,local,null);
    }
    private void playAt(Player p,Rules.Gun gun,Arsenal.Cue[] events,boolean local,Location position) {
        for (var event:events) {
            Runnable task=()->{
                Member m=members.get(p);
                if (m==null || m.gun!=gun || game==null || m.dead || !p.isOnline()) return;
                if (local) p.playSound(p.getLocation(),event.key(),event.volume(),event.randomizedPitch());
                else p.getWorld().playSound(position==null?p.getEyeLocation():position,event.key(),event.volume(),event.randomizedPitch());
            };
            if (event.delay()==0) task.run();
            else Bukkit.getScheduler().runTaskLater(this,task,event.delay());
        }
    }
    private void updateReload(Player p,Member m) {
        var g=m.gun;
        if (g.finish==0 || tick<g.finish) return;
        g.update(tick);
        if (g.finish!=0) play(p,g,g.spec.load(),false);
        else {
            renderGun(p,m);
            play(p,g,g.spec.finish(),false);
        }
    }
    private void reload(Player p) {
        Member m=members.get(p);
        if (game==null || m==null || m.gun==null || m.dead || tick<m.actions.swing) return;
        boolean wasAiming=m.gun.aiming;
        if (m.gun.reload(tick)) {
            if (p.hasActiveItem()) p.clearActiveItem();
            if (wasAiming) view(p,false,1);
            renderGun(p,m);
            play(p,m.gun,m.gun.spec.load(),false);
        }
    }
    @EventHandler public void preventConsume(PlayerItemConsumeEvent event) {
        if (members.containsKey(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void use(PlayerInteractEvent event) {
        Player p=event.getPlayer(); Member m=members.get(p);
        if (m==null) {
            if (ready && p.getWorld()==hub.lobby && event.getHand()==EquipmentSlot.HAND &&
                event.getAction()==Action.RIGHT_CLICK_BLOCK) { event.setCancelled(true); menu(p,false); }
            return;
        }
        event.setCancelled(true);
        if (event.getAction()==Action.RIGHT_CLICK_BLOCK && event.getHand()==EquipmentSlot.HAND &&
                game!=null && !practice && !br() && event.getClickedBlock()!=null) {
            var b=event.getClickedBlock();
            var chest=fixtures.chest(b);
            if (chest!=null && m.room!=null && chest.y()==1 && chest.z()==20 && m.room.lane(chest.x())>=0) {
                p.openInventory(new TdmFixtures.Locker(m.room,chest).getInventory());
                p.playSound(b.getLocation(),"block.chest.open",1,1);
                return;
            }
            if (chest!=null && m.room==null && (m.gun==null || p.isSneaking()) &&
                    b.getState(false) instanceof org.bukkit.block.Chest box) {
                p.openInventory(box.getInventory());
                return;
            }
        }
        if (game==null || m.gun==null || m.dead || event.getHand()!=EquipmentSlot.HAND ||
            p.getInventory().getHeldItemSlot()!=m.selected || p.getInventory().getItemInMainHand().getType()!=Material.PAPER) return;
        if (event.getAction()==Action.LEFT_CLICK_AIR || event.getAction()==Action.LEFT_CLICK_BLOCK) {
            aim(p,m); return;
        }
        if (event.getAction()!=Action.RIGHT_CLICK_AIR && event.getAction()!=Action.RIGHT_CLICK_BLOCK) return;
        updateReload(p,m);
        var g=m.gun;
        if (tick<m.actions.swing) return;
        if (g.finish!=0 && g.spec.perLoad()==1 && g.rounds>0) {
            g.finish=0; renderGun(p,m);
        }
        if (g.finish!=0 || g.burstLeft>0) return;
        if (g.spec.automatic()>0 && g.triggerStart>=0 && p.hasActiveItem()) {
            event.setUseItemInHand(Event.Result.ALLOW);
            return;
        }
        if (g.begin(tick)) {
            if (g.spec.automatic()>0 && g.rounds>0) event.setUseItemInHand(Event.Result.ALLOW);
            fire(p,m);
        }
    }
    private static int stance(Player p) {
        if (p.isInsideVehicle()) return 7;
        if (p.isGliding()) return 6;
        if (!p.isOnGround()) return 5;
        if (p.isSprinting()) return 4;
        if (p.isSneaking()) return 1;
        return p.getVelocity().lengthSquared()>0.01?3:2;
    }
    private void kick(Player p,Member m,double x,double y,int duration) {
        double pitch=p.getLocation().getPitch();
        double dy=Math.clamp(pitch-y,-90,90)-pitch;
        p.setRotation(Angle.relative((float)x),Angle.relative((float)dy));
        if (duration>0) m.recoil.add(x,-dy,duration,Combat.Recoil.pistol(m.gun.weapon())?2:0);
    }
    private void fire(Player p,Member m) {
        var gun=m.gun; var spec=gun.spec;
        Location eye=p.getEyeLocation(); m.shield=0;
        if (gun.weapon().equals("br/gatlinglight")) afflict(p,m,PotionEffectType.SLOWNESS,30,3);
        if (gun.weapon().equals("br/megashark")) afflict(p,m,PotionEffectType.SLOWNESS,6,1);
        play(p,gun,spec.fire(),false);
        if (gun.rounds>0) play(p,gun,spec.cycle(),false);
        int pose=stance(p);
        double spread=spec.spread()*spec.factor(spec.spreadScale(),pose,gun.aiming);
        var random=java.util.concurrent.ThreadLocalRandom.current();
        Shot shot=new Shot(p,gun);
        if (practice) shots++;
        for (int i=0;i<spec.pellets();i++) {
            double theta=random.nextDouble()*Math.PI*2, r=Math.sqrt(random.nextDouble())*spread;
            Location ray=eye.clone();
            ray.setPitch((float)(eye.getPitch()+Math.sin(theta)*r));
            ray.setYaw((float)(eye.getYaw()+Math.cos(theta)*r));
            bullets.add(new Bullet(shot,ray,ray.getDirection().multiply(spec.speed()/20.0)));
        }
        double mult=spec.factor(spec.recoilScale(),pose,gun.aiming);
        kick(p,m,Arsenal.sample(spec.horizontal())*mult,Combat.Recoil.lift(gun.weapon(),Arsenal.sample(spec.vertical()),mult),spec.recover());
        if (gun.rounds==0) reload(p);
    }
    private final List<Thrown> thrown=new ArrayList<>();
    private void clearThrows() {
        for (var g:thrown) g.display.remove();
        thrown.clear();
    }
    private void action(Player p,Member m,boolean grenade) {
        if (game==null || m==null || m.dead || m.gun==null || p.isSwimming() ||
            p.getInventory().getHeldItemSlot()!=m.selected || m.gun.finish!=0 ||
            !matches(p.getInventory().getItemInMainHand(),Material.PAPER,m.gun.display())) return;
        var a=quick.get(grenade?"grenade":"baton");
        if (!m.actions.start(grenade,tick,a.interval())) return;
        unzoom(p,m);
        m.gun.next=Math.max(m.gun.next,m.actions.swing);
        m.shield=0;
        var eye=p.getEyeLocation();
        soundAt(eye,a.weapon().spec.fire());
        if (grenade) {
            thrown.add(new Thrown(p,eye,a));
        } else {
            if (practice) shots++;
            eye.getWorld().spawnParticle(Particle.SWEEP_ATTACK,eye.clone().add(eye.getDirection()),1,0,0,0,0);
            bullets.add(new Bullet(new Shot(p,a.weapon()),eye,eye.getDirection().multiply(a.weapon().spec.speed()/20)));
        }
    }
    private static void soundAt(Location at,Arsenal.Cue[] cues) {
        for (var sound:cues) at.getWorld().playSound(at,sound.key(),sound.volume(),sound.randomizedPitch());
    }
    private final class Thrown {
        final Player owner;
        final Member member;
        final Location at;
        final org.bukkit.util.Vector velocity;
        final QuickActions.Action action;
        final long fuse;
        final org.bukkit.entity.ItemDisplay display;
        boolean resting;
        Thrown(Player p,Location eye,QuickActions.Action a) {
            owner=p;member=members.get(p);at=eye;action=a;fuse=tick+a.fuse();
            velocity=eye.getDirection().multiply(a.weapon().spec.speed()/20);
            display=at.getWorld().spawn(at,org.bukkit.entity.ItemDisplay.class,e->{
                var item=new ItemStack(Material.PAPER);
                item.setData(DataComponentTypes.ITEM_MODEL,new NamespacedKey("gunz","tdm/grenade"));
                e.setItemStack(item);e.setPersistent(false);e.setTeleportDuration(1);
                var transform=e.getTransformation();transform.getScale().set(.55f);e.setTransformation(transform);
            });
        }
        boolean advance() {
            if (members.get(owner)!=member || game==null || !display.isValid() ||
                !at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)) return false;
            if (tick>=fuse) {
                explode(owner,member,action.weapon(),at,0);
                return false;
            }
            if (!resting) {
                velocity.setY(velocity.getY()-action.weapon().spec.gravity()/400);
                double speed=velocity.length();
                var ray=speed<.00001?null:at.getWorld().rayTraceBlocks(at,velocity,speed+.04,FluidCollisionMode.NEVER,true);
                if (ray==null || ray.getHitBlockFace()==null) at.add(velocity);
                else {
                    var normal=ray.getHitBlockFace().getDirection();
                    var hit=ray.getHitPosition().add(normal.clone().multiply(.05));
                    at.setX(hit.getX());at.setY(hit.getY());at.setZ(hit.getZ());
                    velocity.subtract(normal.clone().multiply(2*velocity.dot(normal))).multiply(.6);
                    if (speed>.18) soundAt(at,action.bounce());
                    resting=normal.getY()>0 && velocity.length()<.12;
                }
                display.teleport(at);
            }
            if (tick%2==0) at.getWorld().spawnParticle(Particle.FLAME,at,1,0,0,0,0);
            return true;
        }
    }
    private void explode(Player p,Member m,Rules.Gun gun,Location loc,double traveled) {
        var spec=gun.spec;
        if (range!=null) range.blast(loc,gun,traveled,tick);
        soundAt(loc,spec.impact());
        loc.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER,loc,1);
        if (bot!=null && bot.body!=null && bot.body.getWorld()==loc.getWorld()) {
            var delta=bot.body.getLocation().add(0,1,0).toVector().subtract(loc.toVector());
            double dist=delta.length();
            if (dist<spec.radius() && (dist<.01 || loc.getWorld().rayTraceBlocks(loc,delta.normalize(),dist,
                FluidCollisionMode.NEVER,true)==null)) hitBot(p,m,gun,Combat.Zone.BLAST,traveled,1-dist/spec.radius());
            if (game==null) return;
        }
        // Visual and player damage only. Never destroy arena blocks.
        for (Player q:List.copyOf(members.keySet())) {
            Member victim=members.get(q);
            if (game==null || victim==null || victim.dead || q==p || q.getWorld()!=loc.getWorld() ||
                (!br() && m.red==victim.red)) continue;
            var target=q.getLocation().add(0,1,0).toVector().subtract(loc.toVector());
            double distance=target.length();
            double scale=1-distance/spec.radius();
            if (scale<=0 || (distance>.01 && loc.getWorld().rayTraceBlocks(loc,target,distance,
                    FluidCollisionMode.NEVER,true)!=null)) continue;
            var effect=Combat.resolve(gun,Combat.Zone.BLAST,false,traveled,scale);
            if (tick>=victim.shield && effect.slow()>0) afflict(q,victim,PotionEffectType.SLOWNESS,effect.slow(),1);
            hit(q,effect.amount(),p);
        }
    }
    private static final class Shot {
        final Player shooter;
        final Rules.Gun gun;
        final Set<Player> healed=new HashSet<>();
        final Set<Range.Dummy> healedTargets=new HashSet<>();
        boolean scored;
        Shot(Player p,Rules.Gun gun) { shooter=p; this.gun=gun; }
    }
    private final List<Bullet> bullets=new ArrayList<>();
    private final class Bullet {
        final Shot shot;
        final Member owner;
        final Location loc;
        final org.bukkit.util.Vector velocity;
        int life,contacts;
        final Combat.Flight flight;
        final Set<UUID> passed=new HashSet<>();
        final Set<Range.Dummy> targets=new HashSet<>();
        double traveled;
        Bullet(Shot shot,Location loc,org.bukkit.util.Vector velocity) {
            flight=Combat.Flight.of(shot.gun.weapon());
            this.shot=shot; this.owner=members.get(shot.shooter); this.loc=loc; this.velocity=velocity;
        }
        boolean advance() {
            var p=shot.shooter; var m=members.get(p); var gun=shot.gun; var spec=gun.spec;
            if (m==null || m!=owner || m.dead || game==null || life++>=spec.lifetime() ||
                    !loc.getWorld().isChunkLoaded(loc.getBlockX()>>4,loc.getBlockZ()>>4)) return false;
            double remaining=1;
            while (remaining>1e-6) {
                double speed=velocity.length();
                double step=Math.min(spec.limit()-traveled,speed*remaining);
                if (step<.001) return false;
                double before=traveled;
                int previous=contacts;
                if (!segment(step)) return false;
                if (contacts==previous) break;
                if (game==null || members.get(p)!=owner || !loc.getWorld().isChunkLoaded(loc.getBlockX()>>4,loc.getBlockZ()>>4)) return false;
                remaining-=Math.max(.001,traveled-before)/speed;
            }
            velocity.multiply(spec.drag());
            velocity.setY(velocity.getY()-spec.gravity()/400.0);
            return traveled<spec.limit();
        }
        private boolean segment(double step) {
            var p=shot.shooter;var m=owner;var gun=shot.gun;var spec=gun.spec;
            var dir=velocity.clone().normalize();
            RayTraceResult ray=loc.getWorld().rayTrace(loc,dir,step,FluidCollisionMode.NEVER,true,
                spec.density()/2,e -> !passed.contains(e.getUniqueId()) &&
                ((bot!=null && bot.owns(e)) || (e instanceof Player q && q!=p && members.containsKey(q) && !members.get(q).dead)));
            if (ray!=null) step=ray.getHitPosition().distance(loc.toVector());
            boolean explosive=spec.radius()>0 && life>=spec.arming();
            double targetHit=range==null?-1:range.impact(loc,dir,step,gun,traveled,spec.density()/2,
                explosive,tick,p,shot.healedTargets,targets);
            boolean dummy=targetHit>=0;
            if (!dummy) loc.add(dir.multiply(step));
            traveled+=dummy?targetHit:step;
            if (loc.getWorld().equals(p.getWorld()) && (spec.pellets()==1 || life==1))
                loc.getWorld().spawnParticle(Particle.CRIT,loc,1,0,0,0,0);
            if (!dummy && ray==null) return traveled<spec.limit();
            if (practice && (dummy || (ray.getHitBlock()!=null && ray.getHitBlock().getType()==Material.TARGET)) && !shot.scored) {
                shot.scored=true; hits++;
                p.playSound(p.getLocation(),"block.note_block.pling",1,1.6f);
                p.spawnParticle(Particle.CRIT,loc,12,0.2,0.2,0.2,0.05);
            }
            if (explosive) {
                explode(p,m,gun,loc,traveled);
                return false;
            }
            if (!dummy && bot!=null && bot.owns(ray.getHitEntity())) {
                hitBot(p,m,gun,Combat.Zone.at(loc.getY()-bot.body.getY(),bot.body.getEyeHeight()),traveled,1);
            }
            if (!dummy && ray.getHitEntity() instanceof Player q) {
                var victim=members.get(q);
                var zone=Combat.Zone.at(loc.getY()-q.getY(),q.getEyeHeight());
                boolean ally=!br() && m.red==victim.red;
                var effect=Combat.resolve(gun,zone,ally,traveled,1);
                if ((effect.amount()>0 || effect.glow()>0) && tick>=victim.shield) {
                    p.playSound(p.getLocation(),"entity.arrow.hit_player",1,zone==Combat.Zone.HEAD?2:1.6f);
                    afflict(q,victim,PotionEffectType.BLINDNESS,effect.blind());
                    afflict(q,victim,PotionEffectType.SLOWNESS,effect.slow(),gun.weapon().equals("br/taser")?2:
                        gun.weapon().equals("br/anticcrossbow")?1:0);
                    afflict(q,victim,PotionEffectType.GLOWING,effect.glow());
                    hit(q,effect.amount(),p);
                } else if (effect.amount()<0 && shot.healed.add(q)) {
                    victim.armor.grant(effect,tick);
                    q.setHealth(Math.min(q.getMaxHealth(),q.getHealth()-effect.amount()));
                    q.playSound(q.getLocation(),"entity.experience_orb.pickup",0.5f,1.2f);
                }
            }
            if (game==null || flight==Combat.Flight.NORMAL) return false;
            boolean entity=dummy || ray.getHitEntity()!=null;
            var block=entity?null:ray.getHitBlock();
            boolean glass=block!=null && block.getType().name().contains("GLASS");
            if (!flight.allows(contacts,entity,glass)) return false;
            contacts++;
            if (entity && !dummy) passed.add(ray.getHitEntity().getUniqueId());
            if (flight==Combat.Flight.RICOCHET) {
                var face=dummy?null:ray.getHitBlockFace();
                if (face==null) velocity.multiply(-1);
                else {
                    var normal=face.getDirection();
                    velocity.subtract(normal.multiply(2*velocity.dot(normal)));
                }
                loc.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,loc,5,.03,.03,.03,.02);
            } else if (glass) {
                // Trace back from outside this block to its far face, never skip the next wall.
                var unit=velocity.clone().normalize();
                var exit=org.bukkit.util.BoundingBox.of(block).rayTrace(loc.toVector().add(unit.clone().multiply(2)),
                    unit.clone().multiply(-1),2.01);
                if (exit==null) return false;
                var skip=exit.getHitPosition().subtract(loc.toVector());
                loc.add(skip);traveled+=skip.length();
            }
            velocity.multiply(flight.retention);
            loc.add(velocity.clone().normalize().multiply(.001));
            return traveled<spec.limit();
        }
    }
    @EventHandler public void interactEntity(PlayerInteractEntityEvent e) {
        if (members.containsKey(e.getPlayer())) e.setCancelled(true);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { fps.remove(e.getPlayer().getUniqueId()); leave(e.getPlayer()); check(); }
    private boolean openSupply(Player p,Member m) {
        if (!br() || m.dead || p.getWorld()!=center.getWorld()) return false;
        var block=p.getTargetBlockExact(4);
        if (block==null || block.getType()!=Material.CHEST) return false;
        var point=new Supplies.Point(block.getX(),block.getY(),block.getZ());
        if (!supplies.pools.containsKey(point)) return false;
        String id=supplies.draw(point);
        if (id==null) {p.sendMessage("이미 사용한 무기 상자입니다.");return true;}
        replacePrimary(p,m,id);
        p.addScoreboardTag("gz_upgrade");
        p.playSound(block.getLocation(),"block.chest.open",.8f,1);
        p.sendMessage("무기 상자 · "+id.substring(3).toUpperCase(Locale.ROOT)+" 획득");
        return true;
    }
    @EventHandler public void swap(PlayerSwapHandItemsEvent e) {
        if (members.containsKey(e.getPlayer()) && game!=null) {
            e.setCancelled(true);
            if (members.get(e.getPlayer()).room!=null) {menu(e.getPlayer(),false);return;}
            if (!practice && !br()) {
                var p=e.getPlayer();
                var target=p.getTargetBlockExact(4);
                if (target!=null && fixtures.chest(target)!=null && target.getState(false) instanceof org.bukkit.block.Chest chest) {
                    p.openInventory(chest.getInventory());
                    return;
                }
            }
            if (!openSupply(e.getPlayer(),members.get(e.getPlayer())) && !fps.contains(e.getPlayer().getUniqueId())) reload(e.getPlayer());
        }
        else if (ready) { e.setCancelled(true); menu(e.getPlayer(),false); }
    }
    private record Dropped(org.bukkit.entity.Item item,Rules.Gun gun) {}
    private final Map<UUID,Dropped> drops=new HashMap<>();
    private void clearDrops() {
        drops.values().forEach(d->d.item().remove());
        drops.clear();
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void drop(PlayerDropItemEvent e) {
        Player p=e.getPlayer(); Member m=members.get(p);
        if (game==null || m==null) return;
        var item=e.getItemDrop();
        if (m.dead || m.gun==null || p.getInventory().getHeldItemSlot()!=m.selected ||
            !matches(item.getItemStack(),Material.PAPER,m.gun.display())) {
            e.setCancelled(true);return;
        }
        // Vanilla has already removed this stack from the hand. Keep its throw velocity and pickup delay.
        unzoom(p,m);
        var gun=m.drop();
        item.setItemStack(gear(Material.PAPER,gun.weapon()));
        item.setPersistent(false);
        drops.put(item.getUniqueId(),new Dropped(item,gun));
    }
    @EventHandler public void merge(ItemMergeEvent e) {
        if (drops.containsKey(e.getEntity().getUniqueId()) || drops.containsKey(e.getTarget().getUniqueId()))
            e.setCancelled(true);
    }
    @EventHandler public void hopper(org.bukkit.event.inventory.InventoryPickupItemEvent e) {
        if (drops.containsKey(e.getItem().getUniqueId())) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void pickup(EntityPickupItemEvent e) {
        var dropped=drops.get(e.getItem().getUniqueId());
        var m=members.get(e.getEntity());
        if (dropped==null && m==null) return;
        e.setCancelled(true);
        if (dropped==null || game==null || m==null || m.dead || !(e.getEntity() instanceof Player p)) return;
        int slot=m.pickup(dropped.gun(),tick);
        if (slot<0) return;
        p.getInventory().setItem(slot,gear(Material.PAPER,dropped.gun().weapon()));
        drops.remove(e.getItem().getUniqueId());
        e.getItem().remove();
        p.playSound(p.getLocation(),"entity.item.pickup",.5f,1.3f);
        if (slot==m.selected && m.gun.rounds==0) reload(p);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof TdmFixtures.Locker locker) {
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p)) return;
            var m=members.get(p);
            String id=locker.choices.get(e.getRawSlot());
            if (id==null || m==null || m.room!=locker.room) return;
            int secondary=Rules.SIDEARMS.indexOf(id);
            if (secondary>=0) {
                m.secondary=secondary;
                secondaries.put(p.getUniqueId(),secondary);
                p.sendMessage("보조무기 · "+id);
            } else choose(p,locker.kit,Arrays.asList(locker.kit.guns).indexOf(id.substring(4)));
            p.playSound(p.getLocation(),"item.armor.equip_leather",1,1);
        } else if (e.getView().getTopInventory().getHolder() instanceof Hub.Armory menu) {
            e.setCancelled(true);
            int slot=e.getRawSlot();
            if (slot<0 || slot>=54 || menu.view.getItem(slot)==null || !(e.getWhoClicked() instanceof Player p)) return;
            Bukkit.getScheduler().runTask(this,()->{
                if (!practice || !members.containsKey(p) || p.getOpenInventory().getTopInventory().getHolder()!=menu) return;
                if (slot<Hub.Armory.SIZE) {
                    p.closeInventory();
                    p.performCommand("gunz weapon "+menu.ids.get(menu.page*Hub.Armory.SIZE+slot));
                } else p.openInventory(new Hub.Armory(menu.page+(slot==45?-1:1),profiles,specs).view);
            });
        } else if (e.getView().getTopInventory().getHolder() instanceof Hub.Panel panel) {
            e.setCancelled(true);
            int slot=e.getRawSlot();
            if (slot>=0 && slot<panel.view.getSize() && panel.view.getItem(slot)!=null && e.getWhoClicked() instanceof Player p) {
                boolean right=e.isRightClick();
                Bukkit.getScheduler().runTask(this,()->{
                    if (p.getOpenInventory().getTopInventory().getHolder()!=panel) return;
                    if (panel.room!=null) roomClick(p,panel.room,slot,right);
                    else select(p,panel.maps,slot,right);
                });
            }
        } else if (members.containsKey(e.getWhoClicked())) e.setCancelled(true);
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof TdmFixtures.Locker || e.getView().getTopInventory().getHolder() instanceof Hub.Panel || e.getView().getTopInventory().getHolder() instanceof Hub.Armory || members.containsKey(e.getWhoClicked())) e.setCancelled(true); }
    @EventHandler public void food(FoodLevelChangeEvent e) { if (members.containsKey(e.getEntity())) e.setCancelled(true); }
    @EventHandler public void vanillaHealing(EntityRegainHealthEvent e) {
        if (game!=null && !practice && !br() && members.containsKey(e.getEntity())) e.setCancelled(true);
    }
    @EventHandler public void damage(EntityDamageEvent e) {
        if (e instanceof EntityDamageByEntityEvent attack && attack.getDamager() instanceof Player shooter &&
            e.getCause()==EntityDamageEvent.DamageCause.ENTITY_ATTACK) aim(shooter,members.get(shooter));
        if (ready && e.getEntity() instanceof Player p && p.getWorld()==hub.lobby) {
            e.setCancelled(true);
            if (p.getY()<65) { leave(p); check(); lobby(p); }
            return;
        }
        if (members.containsKey(e.getEntity()) && e.getCause()==EntityDamageEvent.DamageCause.VOID) {
            e.setCancelled(true);
            Player p=(Player)e.getEntity();Member victim=members.get(p);
            if (game!=null && !practice && !victim.dead) {
                victim.shield=0;
                hit(p,10000,null);
                if (members.containsKey(p) && br()) p.teleport(center);
            }
            return;
        }
        if (members.containsKey(e.getEntity()) || (e instanceof EntityDamageByEntityEvent d && members.containsKey(d.getDamager())))
            e.setCancelled(true);
    }
}
