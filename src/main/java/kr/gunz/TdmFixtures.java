package kr.gunz;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.Side;
import org.bukkit.event.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.*;

/** Restore only block entities stripped from the terrain import, never commands or inventories. */
final class TdmFixtures implements Listener {
    record Face(String color,boolean glow,JsonObject[] lines) {}
    record Fixture(int x,int y,int z,Face front,Face back,Map<Integer,String> slots) {}
    private final Map<Long,List<Fixture>> chunks=new HashMap<>();
    private static long key(int x,int z) {return ((long)x<<32)|(z&0xffffffffL);}
    TdmFixtures(InputStream stream) {
        try (var in=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
            for (var f:new Gson().fromJson(in,Fixture[].class))
                chunks.computeIfAbsent(key(f.x>>4,f.z>>4),k->new ArrayList<>()).add(f);
        } catch (IOException e) {throw new UncheckedIOException(e);}
    }
    private void restoreFace(Sign sign,Side which,Face face) {
        var side=sign.getSide(which);
        side.setColor(DyeColor.valueOf(face.color.toUpperCase(Locale.ROOT)));
        side.setGlowingText(face.glow);
        for (int i=0;i<4;i++)
            side.line(i,GsonComponentSerializer.gson().deserialize(face.lines[i].toString()));
    }
    @EventHandler public void load(ChunkLoadEvent event) {restore(event.getChunk());}
    void restore(Chunk chunk) {
        if (!chunk.getWorld().getKey().equals(new NamespacedKey("gunz","tdm"))) return;
        var fixtures=chunks.get(key(chunk.getX(),chunk.getZ()));
        if (fixtures==null) return;
        for (var f:fixtures) {
            Block b=chunk.getBlock(f.x&15,f.y,f.z&15);
            // Paper materializes a missing sign/chest tile when the state is first requested.
            if (f.slots!=null) {
                if (b.getType()==Material.CHEST) b.getState(false);
                continue;
            }
            if (!(b.getState() instanceof Sign sign)) continue;
            if (Arrays.stream(Side.values()).flatMap(side->sign.getSide(side).lines().stream())
                    .anyMatch(line->!PlainTextComponentSerializer.plainText().serialize(line).isEmpty())) continue;
            restoreFace(sign,Side.FRONT,f.front);
            restoreFace(sign,Side.BACK,f.back);
            sign.setWaxed(true);
            sign.update(false,false);
        }
    }
    Fixture chest(Block b) {
        if (b.getType()!=Material.CHEST || b.getWorld()!=Hub.world("tdm")) return null;
        for (var f:chunks.getOrDefault(key(b.getX()>>4,b.getZ()>>4),List.of()))
            if (f.x==b.getX() && f.y==b.getY() && f.z==b.getZ() && f.slots!=null) return f;
        return null;
    }
    static String model(String name) {
        return switch (name) {
            case "WitherSkeleton" -> "tdm/wither_skeleton";
            case "MedigunH" -> "tdm/med_h";
            case "MedigunS" -> "tdm/med_s";
            default -> "tdm/"+name.toLowerCase(Locale.ROOT);
        };
    }
    static final class Locker implements InventoryHolder {
        final TeamRoom room;
        final Rules.Kit kit;
        final Map<Integer,String> choices=new HashMap<>();
        private final Inventory view;
        Locker(TeamRoom room,Fixture f) {
            this.room=room;
            kit=Rules.Kit.values()[room.lane(f.x)];
            view=Bukkit.createInventory(this,27,Component.text(kit.title+" · 장비 선택"));
            for (var entry:f.slots.entrySet()) {
                String name=entry.getValue(),id=model(name);
                boolean primary=Arrays.asList(kit.guns).contains(id.substring(4));
                boolean secondary=Rules.SIDEARMS.contains(id);
                boolean available=primary || secondary;
                var item=new ItemStack(available?Material.PAPER:Material.GRAY_DYE);
                var meta=item.getItemMeta();
                if (available) {
                    choices.put(entry.getKey(),id);
                    meta.setItemModel(new NamespacedKey("gunz",id));
                }
                meta.displayName(Component.text(name));
                meta.lore(List.of(Component.text(available?(primary?"주무기":"보조무기")+" · 클릭하여 선택":
                    name.equals("Baton")?"V · 기본 근접 공격":"원본 장비 · 선택 미지원")));
                item.setItemMeta(meta);
                view.setItem(entry.getKey(),item);
            }
        }
        public Inventory getInventory() {return view;}
    }
}
