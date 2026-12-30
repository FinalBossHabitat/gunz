package kr.gunz;

import java.io.*;
import java.util.zip.GZIPInputStream;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitRunnable;

/** Main-thread installation. Validate before writing and skip already installed blocks on retry. */
final class MapInstall extends BukkitRunnable {
    private final Gunz plugin;
    private final CommandSender sender;
    private final World world;
    private final boolean br;
    private final int baseX, width, depth;
    private final BlockData[] palette;
    private final byte[] cells;
    private int index;
    private boolean installing;
    private static final int BASE_Y=200;

    MapInstall(Gunz plugin, CommandSender sender, boolean br) throws IOException {
        this.plugin=plugin; this.sender=sender; this.br=br;
        world=Bukkit.getWorlds().get(0);
        baseX=br?384:192;
        try (InputStream file=plugin.getResource("maps/"+(br?"br":"tdm")+".gz")) {
            if (file==null) throw new IOException("지도 누락");
            try (DataInputStream in=new DataInputStream(new GZIPInputStream(file))) {
                width=in.readUnsignedShort();
                int height=in.readUnsignedShort();
                depth=in.readUnsignedShort();
                if (world.getEnvironment()!=World.Environment.NORMAL || world.getMaxHeight()<BASE_Y+height)
                    throw new IOException("오버월드 높이 확인 필요");
                palette=new BlockData[in.readUnsignedShort()];
                for (int i=0;i<palette.length;i++) {
                    StringBuilder line=new StringBuilder();
                    int b;
                    while ((b=in.readUnsignedByte())!=10) line.append((char)b);
                    palette[i]=parse(line.toString());
                }
                cells=in.readNBytes(width*depth*height*2);
                if (cells.length!=width*depth*height*2 || in.read()!=-1) throw new IOException("지도 길이 오류");
            }
        }
    }
    private BlockData parse(String state) {
        String name=state.split("\\[")[0];
        if (name.equals("grass")) state="short_grass";
        if (name.equals("chain")) state="iron_chain"+state.substring(name.length());
        try { return Bukkit.createBlockData("minecraft:"+state); }
        catch (IllegalArgumentException unsupported) {
            plugin.getLogger().warning("지도 블록 기본값 적용: "+state);
            try { return Bukkit.createBlockData("minecraft:"+name); }
            catch (IllegalArgumentException absent) { return Material.STONE.createBlockData(); }
        }
    }
    @Override public void run() {
        try { batch(); }
        catch (RuntimeException ex) {
            cancel(); plugin.installing=false;
            sender.sendMessage("지도 설치 중단 · "+ex.getMessage());
            plugin.getLogger().warning(ex.toString());
        }
    }
    private void batch() {
        long deadline=System.nanoTime()+4_000_000;
        int limit=Math.min(cells.length,index+(installing?4000:24000));
        while (index<limit) {
            int n=index/2;
            int id=(cells[index]&255)*256+(cells[index+1]&255);
            int x=baseX+n%width, y=BASE_Y+n/(width*depth), z=(n/width)%depth;
            if (!installing || id!=0) {
                Block block=world.getBlockAt(x,y,z);
                if (!block.getType().isAir()) {
                    if (id==0 || !block.getBlockData().equals(palette[id]))
                        throw new IllegalStateException("기존 블록 발견 "+x+" "+y+" "+z);
                } else if (installing) block.setBlockData(palette[id],false);
            }
            index+=2;
            if ((index&127)==0 && System.nanoTime()>deadline) return;
        }
        if (index<cells.length) return;
        if (!installing) { installing=true; index=0; sender.sendMessage("빈 공간 검사 완료 · 전장 배치 중"); return; }
        if (br) plugin.getConfig().set("points.br",new Location(world,420.5,206,36.5));
        else {
            plugin.getConfig().set("points.red",new Location(world,204.5,208,28.5,-90,0));
            plugin.getConfig().set("points.blue",new Location(world,308.5,206,63.5,90,0));
        }
        plugin.saveConfig();
        cancel(); plugin.installing=false;
        sender.sendMessage((br?"BR 중앙섬":"TDM 1번")+" 설치 및 스폰 저장 완료");
    }
}
