package kr.gunz;

import java.nio.file.*;
import java.util.zip.ZipFile;

public class ScopeTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        var lines=Files.readAllLines(Path.of("src/main/resources/scopes.csv"));
        var specs=Arsenal.read(Files.newBufferedReader(Path.of("src/main/resources/weapons.json")));
        check(lines.size()==99 && specs.size()==99);
        try (var pack=new ZipFile("dist/Gunz-Resources.zip")) {
            for (var row:lines) {
                var profile=Rules.Profile.parse(row);
                var spec=specs.get(profile.model());
                var gun=new Rules.Gun(Rules.Kit.ASSAULT,profile,spec);
                check(gun.display().equals(profile.model()));
                boolean scoped=profile.zoom()>1;
                check(gun.toggle(0)==scoped && !gun.toggle(1) && gun.aiming==scoped);
                check(scoped!=gun.display().equals(profile.model()));
                if (profile.model().equals("br/udragunov")) check(gun.display().equals("tdm/dragunov_aim"));
                if (profile.model().equals("br/m4a1")) check(gun.display().equals("tdm/m4_aim"));
                if (profile.model().equals("br/mk11")) check(gun.display().equals("br/mk11_aim"));
                for (String model:new String[]{profile.model(),gun.display(),spec.variant(profile.model(),false,true)})
                    check(pack.getEntry("assets/gunz/items/"+model+".json")!=null);
                int t=profile.delay();
                check(!gun.shoot(t-1) && gun.shoot(t));
                check(gun.reload(t) && !gun.aiming && !gun.toggle(t));
                check(!gun.reload(t) && !gun.shoot(t+profile.reload()-1));
                gun.update(t+profile.reload());
                check(gun.display().equals(profile.model()) && gun.rounds==profile.size());
                if (scoped) check(gun.toggle(200) && gun.toggle(205) && !gun.aiming);
                double factor=(1+0.1/Rules.viewSpeed(.1f,profile.zoom()))/2;
                check(Math.abs(factor-1/profile.zoom())<0.00001);
                if (profile.model().equals("tdm/hk416")) {
                    check(spec.fire().length==4 && spec.load().length==5);
                    check(java.util.Arrays.equals(java.util.Arrays.stream(spec.load()).mapToInt(Arsenal.Cue::delay).sorted().toArray(),new int[]{0,25,45,65,69}));
                    check(gun.begin(300));
                    for (int i=1;i<20;i++) gun.continued(300+i,true);
                    check(gun.rounds==16 && !gun.continued(320,false) && !gun.continued(321,true));
                }
                if (profile.model().equals("br/m4a1")) {
                    check(gun.begin(300) && gun.continued(301,false) && gun.continued(302,false));
                    check(!gun.continued(303,false) && gun.rounds==27);
                }
                if (profile.model().equals("tdm/m200")) {
                    check(gun.begin(300) && !gun.begin(328) && gun.begin(329));
                    check(spec.cycle().length==3 && spec.cycle()[2].delay()==28);
                }
                if (profile.model().equals("br/p226")) {
                    check(gun.capacity==16 && profile.reload()==30 && spec.fire().length==3);
                }
                if (profile.model().equals("tdm/benelli")) {
                    check(gun.begin(300) && gun.begin(320) && gun.reload(321));
                    gun.update(339);
                    check(gun.rounds==6 && gun.finish==357);
                    gun.update(357);
                    check(gun.rounds==7 && gun.finish==0);
                }
            }
        }
        System.out.println("99 weapon profiles, models, automatic, burst, reload and sound timing OK");
        if (args.length==0) return;
        var type=Class.forName("net.minecraft.world.entity.player.Abilities");
        var source=type.getConstructor().newInstance();
        type.getField("mayfly").setBoolean(source,true);
        for (double zoom:new double[]{1,1.25,1.5,2,2.75,3,1}) {
            Object packet=ZoomView.packet(source,zoom);
            float original=(float)type.getMethod("getWalkingSpeed").invoke(source);
            check(original==.1f);
            for (var kit:Rules.Kit.values()) {
                float pace=(float)kit.pace(false);
                Object adjusted=ZoomView.packet(source,zoom,pace);
                float speed=(float)adjusted.getClass().getMethod("getWalkingSpeed").invoke(adjusted);
                check(speed==Rules.viewSpeed(pace,zoom));
                check((float)type.getMethod("getWalkingSpeed").invoke(source)==original);
            }
            check((boolean)packet.getClass().getMethod("canFly").invoke(packet));
            check((float)packet.getClass().getMethod("getWalkingSpeed").invoke(packet)==Rules.viewSpeed(original,zoom));
        }
        System.out.println("Paper ability packet and reset OK");
    }
}
