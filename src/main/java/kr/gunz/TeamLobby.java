package kr.gunz;

import io.papermc.paper.math.Position;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import java.util.*;

final class TeamLobby {
    enum Side { NONE, RED, BLUE }
    // Original selectors at (-1,1..3,-32). dx/dy/dz include the final block.
    private static final BoundingBox RED=new BoundingBox(-7,20,-7,-2,41,12);
    private static final BoundingBox BLUE=new BoundingBox(3,20,-7,8,39,10);
    private static final BoundingBox CENTER=new BoundingBox(-1,20,-3,1,39,14);
    static boolean enabled(Rules.Mode mode) {
        return mode==Rules.Mode.LIVES || mode==Rules.Mode.TIMED || mode==Rules.Mode.BOSS;
    }
    static Side select(Side previous,BoundingBox box) {
        if (CENTER.overlaps(box)) return Side.NONE;
        if (RED.overlaps(box)) return Side.RED;
        if (BLUE.overlaps(box)) return Side.BLUE;
        return previous;
    }
    static boolean ready(Rules.Mode mode,int red,int blue) {
        return red>0 && (mode==Rules.Mode.BOSS?red+blue>=2:blue>0);
    }
    static String label(Side side,boolean boss) {
        return switch(side) {
            case NONE -> "§7CCTV 관전";
            case RED -> boss?"§d보스 후보":"§cRed";
            case BLUE -> boss?"§e헌터":"§9Blue";
        };
    }
    static String guide(boolean boss) {
        return label(Side.RED,boss)+" §f← 유리 바닥 → "+label(Side.BLUE,boss)+" §7· 중앙 관전";
    }
    // Show ready_tdm / ready_boss colours to the waiting player without rewriting the map.
    static void floor(Player player,boolean boss) {
        Map<Position,BlockData> changes=new HashMap<>();
        var left=(boss?Material.MAGENTA_STAINED_GLASS:Material.RED_STAINED_GLASS).createBlockData();
        var right=(boss?Material.YELLOW_STAINED_GLASS:Material.BLUE_STAINED_GLASS).createBlockData();
        for (int x=3;x<=7;x++) for (int z=-7;z<=7;z++) {
            changes.put(Position.block(-x,20,z),left);
            changes.put(Position.block(x,20,z),right);
        }
        player.sendMultiBlockChange(changes);
    }
}
