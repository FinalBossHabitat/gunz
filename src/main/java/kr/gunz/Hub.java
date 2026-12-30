package kr.gunz;

import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.block.Block;
import net.kyori.adventure.text.Component;
import static org.bukkit.Material.*;

final class Hub {
    private final Gunz plugin;
    final Map<Integer,int[]> maps=new LinkedHashMap<>();
    final List<int[]> drops=new ArrayList<>();
    private HttpServer server;
    private byte[] hash;
    private String url;
    World lobby;
    Hub(Gunz plugin) { this.plugin=plugin; }

    static World world(String id) { return Bukkit.getWorld(new NamespacedKey("gunz",id)); }
    Location home() { return new Location(lobby,0.5,81,6.5,180,0); }
    Location range() { return new Location(lobby,64.5,81,6.5,180,0); }
    Location team(int id,boolean red) {
        int[] a=maps.get(id);
        int k=red?1:7;
        Location l=new Location(world("tdm"),a[k]+0.5,a[k+1],a[k+2]+0.5);
        return l.setDirection(new org.bukkit.util.Vector(a[k+3]-a[k],0,a[k+5]-a[k+2]));
    }
    Location drop(int i) {
        int[] a=drops.get(i);
        return new Location(world("br"),a[0]+0.5,a[1],a[2]+0.5);
    }
    private void read(String name,boolean teams) throws IOException {
        try (var reader=new BufferedReader(new InputStreamReader(plugin.getResource(name)))) {
            for (String row:reader.lines().toList()) {
                int[] a=Arrays.stream(row.split(",")).mapToInt(Integer::parseInt).toArray();
                if (teams) maps.put(a[0],a); else drops.add(a);
            }
        }
    }
    void init() throws IOException {
        read("arenas.csv",true); read("br.csv",false);
        for (String id:List.of("lobby","tdm","br")) {
            if (world(id)==null) {
                plugin.getLogger().warning("차원 직접 로드 · gunz:"+id);
                WorldCreator.ofKey(new NamespacedKey("gunz",id))
                    .generator(new org.bukkit.generator.ChunkGenerator(){})
                    .generateStructures(false).createWorld();
            }
        }
        lobby=world("lobby");
        if (lobby==null) throw new IOException("gunz:lobby 차원이 없습니다. Gunz.zip을 확인하세요.");
        for (int x:new int[]{-1,0,3,4})
            for (int z=-3;z<=0;z++) lobby.addPluginChunkTicket(x,z,plugin);
        for (TextDisplay t:lobby.getEntitiesByClass(TextDisplay.class))
            if (t.getScoreboardTags().contains("gz_label")) t.remove();
        build();
        try {
            byte[] zip=Files.readAllBytes(Path.of("Gunz-Resources.zip"));
            hash=MessageDigest.getInstance("SHA-1").digest(zip);
            server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),4);
            String path="/"+HexFormat.of().formatHex(hash)+".zip";
            server.createContext(path,exchange -> {
                try (exchange) {
                    if (!exchange.getRequestURI().getPath().equals(path)) { exchange.sendResponseHeaders(404,-1); return; }
                    exchange.getResponseHeaders().set("Content-Type","application/zip");
                    exchange.sendResponseHeaders(200,zip.length);
                    exchange.getResponseBody().write(zip);
                }
            });
            server.start();
            url="http://127.0.0.1:"+server.getAddress().getPort()+path;
        } catch (Exception error) { plugin.getLogger().warning("리소스팩 수동 적용 필요 · "+error); }
    }
    void pack(Player p) {
        if (url!=null && p.getAddress()!=null && p.getAddress().getAddress().isLoopbackAddress())
            p.setResourcePack(url,hash,Component.text("Gunz · 총기와 병과 모델 적용"),false);
        else p.sendMessage("Gunz-Resources.zip을 클라이언트에서 적용하세요.");
    }
    void close() {
        if (server!=null) server.stop(0);
        if (lobby!=null) lobby.removePluginChunkTickets(plugin);
    }
    private void put(int x,int y,int z,Material m) {
        Block b=lobby.getBlockAt(x,y,z);
        if (b.getType().isAir()) b.setType(m,false);
    }
    private void sign(double x,double y,double z,String text,float scale) {
        lobby.spawn(new Location(lobby,x,y,z),TextDisplay.class,t->{
            t.setPersistent(false); t.addScoreboardTag("gz_label");
            t.setText(text); t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true); t.setBackgroundColor(Color.fromARGB(0,0,0,0));
            var transform=t.getTransformation();
            transform.getScale().set(scale);
            t.setTransformation(transform);
        });
    }
    private void build() {
        for (int x=-13;x<=13;x++) for (int z=-12;z<=12;z++) {
            int a=Math.abs(x), b=Math.abs(z);
            if (a+b>21) continue;
            Material accent=x< -3?RED_CONCRETE:x>3?LIGHT_BLUE_CONCRETE:YELLOW_CONCRETE;
            boolean rim=a==13 || b==12 || a+b==21;
            boolean lane=(a==2 || a==9) && z<=2;
            put(x,80,z,rim?SEA_LANTERN:lane?accent:(a%5==0 || b%5==0)?POLISHED_DEEPSLATE:GRAY_CONCRETE);
            if (rim) for (int y=81;y<=83;y++) put(x,y,z,y==81?BLACK_CONCRETE:TINTED_GLASS);
            if (z==-10 && a<=11) for (int y=81;y<=89;y++)
                put(x,y,z,(a==11 || y==89)?SEA_LANTERN:y==85?accent:BLACK_CONCRETE);
        }
        for (int lane=-1;lane<=1;lane++) {
            int x=lane*7;
            Material accent=lane<0?RED_CONCRETE:lane>0?LIGHT_BLUE_CONCRETE:YELLOW_CONCRETE;
            for (int i=-2;i<=2;i++) {
                put(x+i,81,-6,accent); put(x+i,85,-6,accent);
                if (Math.abs(i)==2) for (int y=82;y<=84;y++) put(x+i,y,-6,SEA_LANTERN);
            }
            put(x,82,-6,lane==0?TARGET:LODESTONE);
        }
        for (int x=54;x<=74;x++) for (int z=-45;z<=10;z++) {
            boolean edge=x==54 || x==74 || z==-45 || z==10;
            put(x,80,z,z%5==1 || x==64?LIGHT_GRAY_CONCRETE:GRAY_CONCRETE);
            if (edge) for (int y=81;y<=85;y++) put(x,y,z,y==85?SEA_LANTERN:DEEPSLATE_TILES);
            if (z==4) put(x,81,z,BLACK_CONCRETE);
        }
        for (int i=-2;i<=2;i++) {
            int x=64+i*4,z=-4-7*(i+2);
            for (int y=81;y<=83;y++) put(x,y,z,y==82?TARGET:RED_CONCRETE);
            sign(x+0.5,84,z+0.5,"§e"+(6-z)+" m",1.1f);
        }
        sign(0.5,86.2,-9,"§f§lG U N Z",4);
        sign(-6.5,83.2,-5.4,"§c§lTDM",2);
        sign(0.5,83.2,-5.4,"§e§l사격 훈련",1.6f);
        sign(7.5,83.2,-5.4,"§b§lBR",2);
        sign(0.5,81.6,-1,"§fF  §7·  §f게임 선택     §7/     §f/gunz",1.1f);
        lobby.setSpawnLocation(home());
    }
    static final class Armory implements InventoryHolder {
        final Inventory view;
        final List<String> ids;
        final int page;
        static final int SIZE=45;
        Armory(int page, Map<String,Rules.Profile> profiles,Map<String,Arsenal.Spec> specs) {
            this.page=page;
            ids=List.copyOf(profiles.keySet());
            int pages=(ids.size()+SIZE-1)/SIZE;
            view=Bukkit.createInventory(this,54,Component.text("훈련 무기 선택   "+(page+1)+" / "+pages));
            for (int i=page*SIZE;i<Math.min(ids.size(),(page+1)*SIZE);i++) {
                String id=ids.get(i);
                var profile=profiles.get(id);
                var spec=specs.get(id);
                var item=new ItemStack(PAPER);
                var meta=item.getItemMeta();
                meta.setItemModel(new NamespacedKey("gunz",id));
                meta.setDisplayName((id.startsWith("br/")?"§6":"§b")+id.toUpperCase(Locale.ROOT).replace("/"," · "));
                String mode=spec.automatic()>0?"자동 · 초당 "+spec.automatic()+"발":
                    spec.burst()>1?spec.burst()+"점사":"단발";
                meta.setLore(List.of("§f"+mode+" · 탄창 "+profile.size()+"발",
                    "§7"+(profile.zoom()>1?profile.zoom()+"배 조준":"조준 없음")+" · "+
                    (spec.perLoad()<profile.size()?spec.perLoad()+"발씩 ":"")+"장전 "+profile.reload()/20.0+"초",
                    "§e무게 "+Handling.weight(id)+" / 5 · "+Handling.aimMillis(Handling.weight(id))+"ms",
                    "§7/gunz weapon "+id));
                item.setItemMeta(meta);
                view.setItem(i%SIZE,item);
            }
            if (page>0) arrow(45,"이전 페이지");
            if (page+1<pages) arrow(53,"다음 페이지");
        }
        void arrow(int slot,String name) {
            var item=new ItemStack(ARROW);
            var meta=item.getItemMeta();
            meta.displayName(Component.text(name));
            item.setItemMeta(meta); view.setItem(slot,item);
        }
        public Inventory getInventory() { return view; }
    }
    static final class Panel implements InventoryHolder {
        final Inventory view;
        final boolean maps;
        final TeamRoom room;
        Panel(TeamRoom room) {
            this.maps=false;
            this.room=room;
            view=Bukkit.createInventory(this,18,Component.text("보호 구역 · 병과 선택"));
        }
        Panel(boolean maps) {
            room=null;
            this.maps=maps;
            view=Bukkit.createInventory(this,maps?45:36, Component.text(maps?"GUNZ   /   TDM 전장 선택":"GUNZ   /   작전 선택"));
        }
        public Inventory getInventory() { return view; }
        void add(int slot,Material m,String title,String detail) {
            ItemStack item=new ItemStack(m);
            ItemMeta meta=item.getItemMeta();
            meta.setDisplayName(title); meta.setLore(List.of("§7"+detail));
            item.setItemMeta(meta); view.setItem(slot,item);
        }
    }
    void room(Player p,Rules.Kit kit,int variant,int secondary,TeamRoom room) {
        Panel panel=new Panel(room);
        for (var role:Rules.Kit.values()) {
            if (role==Rules.Kit.PISTOL) continue;
            String weapon=role.weapon(role==kit?variant:0).substring(4).toUpperCase(Locale.ROOT);
            panel.add(role.ordinal(),role==kit?LIME_CONCRETE:WHITE_CONCRETE,
                "§f"+role.title+" · "+weapon,"X "+room.laneX(role.ordinal())+
                " · 좌클릭 선택 / 우클릭 주무기 변경");
        }
        panel.add(8,PAPER,"§e보조무기 · "+Rules.sidearm(secondary,kit.weapon(variant)).substring(4),"클릭으로 교체");
        panel.add(13,DIAMOND_SWORD,"§a출격 · "+kit.title,"대기가 끝나면 클릭 · ESC로 보호 구역에 머무르기");
        p.openInventory(panel.view);
    }
    void menu(Player p,boolean list,Rules.Kit kit,int variant,int secondary,int arena,Rules.Settings settings,boolean editable) {
        Panel panel=new Panel(list);
        if (list) {
            for (int id:maps.keySet()) panel.add(id-1,id==arena?LIME_CONCRETE:MAP,"§fTDM  /  "+id,"클릭 · 선택     우클릭 · 둘러보기");
            panel.add(40,ARROW,"§e돌아가기","작전 선택");
        } else {
            panel.add(10,RED_CONCRETE,"§c팀 데스매치","전장 "+arena+" · 2명부터 자동 시작");
            panel.add(11,TOTEM_OF_UNDYING,"§c팀 생명제","양 팀 각 "+settings.lives()+"회 · 팀 생명 소진 시 패배");
            panel.add(12,CLOCK,"§e시간제 TDM",settings.timeLabel()+"간 최다 처치");
            panel.add(13,TARGET,"§e사격 훈련","고정 · 이동 · 아군 회복 훈련");
            panel.add(16,LIGHT_BLUE_CONCRETE,"§b배틀로얄","2명부터 자동 시작 · 우클릭으로 둘러보기");
            panel.add(14,WITHER_SKELETON_SKULL,"§d보스 vs 헌터","보스 체력 "+settings.bossMax()+" · 헌터 공유 생명 "+settings.hunters());
            panel.add(15,FILLED_MAP,"§6전장 "+arena,"TDM 전장 선택 및 둘러보기");
            for (var role:Rules.Kit.values()) {
                if (role==Rules.Kit.PISTOL) continue;
                String model=role.weapon(role==kit?variant:0);
                int slot=18+role.ordinal();
                panel.add(slot,PAPER,(kit==role?"§a✔ ":"§f")+role.title+" · "+
                    model.substring(4).toUpperCase(Locale.ROOT),"체력 "+role.health+" · 선택 / 우클릭 무기 변경 ("+role.guns.length+")");
                var item=panel.view.getItem(slot);
                var meta=item.getItemMeta();
                meta.setItemModel(new NamespacedKey("gunz",model));
                item.setItemMeta(meta);
                panel.view.setItem(slot,item);
            }
            String pistol=Rules.sidearm(secondary,kit.weapon(variant));
            panel.add(26,PAPER,"§e보조무기 · "+pistol.substring(4).toUpperCase(Locale.ROOT),"클릭으로 교체 · TDM 및 훈련");
            var sidearm=panel.view.getItem(26);
            var meta=sidearm.getItemMeta();
            meta.setItemModel(new NamespacedKey("gunz",pistol));sidearm.setItemMeta(meta);
            panel.view.setItem(26,sidearm);
            panel.add(29,DIAMOND_CHESTPLATE,"§b1인 TDM · BOT","전장 "+arena+" · 1 대 1 / 20점 또는 5분");
            if (editable && p.hasPermission("gunz.admin")) {
                panel.add(Rules.Settings.RESET,COMPARATOR,"§eTDM 기본값 복원","다음 경기부터 모든 TDM 설정 초기화");
                panel.add(Rules.Settings.LIVES,RED_DYE,"§c팀별 생명 · "+settings.lives(),"생명제 · 좌클릭 +1 / 우클릭 -1");
                panel.add(Rules.Settings.TIME,REPEATER,"§e제한 시간 · "+settings.timeLabel(),"시간제 · 좌클릭 +10초 / 우클릭 -10초");
                panel.add(Rules.Settings.BOSS,NETHER_STAR,"§d보스 체력 · "+settings.bossMax(),"좌클릭 +1000 / 우클릭 -1000");
                panel.add(Rules.Settings.HUNTERS,GOLDEN_APPLE,"§b헌터 생명 · "+settings.hunters(),"좌클릭 +1 / 우클릭 -1");
            }
            panel.add(31,BARRIER,"§c로비 복귀","대기 취소 / 훈련 종료");
        }
        p.openInventory(panel.view);
    }
}
