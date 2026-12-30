package kr.gunz;

import java.util.zip.ZipFile;
import java.nio.charset.StandardCharsets;

public class KitPackTest {
    public static void main(String[] args) throws Exception {
        try (var items=new ZipFile("dist/Gunz-Resources.zip");
             var data=new ZipFile("dist/world/datapacks/Gunz.zip")) {
            if (data.getEntry("data/gunz/function/tdm/boss.mcfunction")==null) throw new AssertionError();
            var inventory=new java.util.HashSet<>(Rules.SIDEARMS);
            for (var kit:Rules.Kit.values()) {
                if (kit!=Rules.Kit.PISTOL) for (int i=0;i<kit.guns.length;i++) {
                    if (!inventory.add(kit.weapon(i))) throw new AssertionError(kit);
                }
                String mode=kit==Rules.Kit.PISTOL?"br":"tdm";
                var entry=data.getEntry("data/gunz/function/"+mode+"/kit.mcfunction");
                String fn=new String(data.getInputStream(entry).readAllBytes(),StandardCharsets.UTF_8);
                for (String path:new String[]{kit.weapon(),kit.helmet(true),kit.helmet(false),kit.helmet(true,true),kit.helmet(false,true)}) {
                    if (path==null) continue;
                    if (items.getEntry("assets/gunz/items/"+path+".json")==null ||
                        !fn.contains("item_model=\"gunz:"+path+"\"")) throw new AssertionError(path);
                }
            }
            var expected=new java.util.HashSet<String>();
            for (var line:java.nio.file.Files.readAllLines(java.nio.file.Path.of("src/main/resources/scopes.csv")))
                if (line.startsWith("tdm/")) expected.add(line.split(",")[0]);
            if (inventory.size()!=31 || !inventory.equals(expected)) throw new AssertionError(inventory);
        }
        System.out.println("Paper kit models match both packs");
    }
}
