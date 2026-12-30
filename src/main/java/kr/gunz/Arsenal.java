package kr.gunz;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

final class Arsenal {
    record Cue(String key, float volume, float pitch, int delay, float noise) {
        float randomizedPitch() {
            return (float)Math.clamp(pitch+(ThreadLocalRandom.current().nextDouble()*2-1)*noise,0.5,2);
        }
    }
    record Spec(Cue[] fire, Cue[] cycle, Cue[] load, Cue[] finish, Cue[] aim, Cue[] unAim,
                int automatic, int burst, int gap, int pellets, double speed, double gravity,
                double drag, int lifetime, double limit, double density,
                double spread, double[] spreadScale, double[] vertical, double[] horizontal,
                double[] recoilScale, int recover, int perLoad, double damage, double[][] drop,
                Double blastDamage, double radius, Cue[] impact, int arming, int equip, Cue[] acquire,
                int blind,int slow,int healing,int absorption,int absorptionTicks,
                String aimModel, String reloadModel) {
        double scaledDamage(double distance) {
            double offset=0, last=0;
            for (var pair:drop) {
                if (distance<=pair[0]) {
                    double scale=pair[0]==last?1:(distance-last)/(pair[0]-last);
                    return Math.max(0,damage+offset+(pair[1]-offset)*scale);
                }
                last=pair[0]; offset=pair[1];
            }
            return Math.max(0,damage+offset);
        }
        double factor(double[] table,int state,boolean scoped) {
            return table[state]*(scoped?table[0]:1);
        }
        String variant(String base,boolean aiming,boolean loading) {
            String id=loading?reloadModel:aiming?aimModel:"";
            return id.isEmpty()?base:id.contains("/")?id:"tdm/"+id;
        }
    }
    static Map<String,Spec> read(Reader reader) {
        var json=new Gson();
        var entries=json.fromJson(reader,com.google.gson.JsonObject.class);
        Map<String,Spec> specs=new LinkedHashMap<>();
        for (var e:entries.entrySet()) {
            var s=json.fromJson(e.getValue(),Spec.class);
            if (s.perLoad<1 || s.pellets<1 || s.automatic>20 || s.speed<=0 || s.vertical.length==0 ||
                s.horizontal.length==0 || s.recoilScale.length!=8 || s.spreadScale.length!=8)
                throw new IllegalArgumentException(e.getKey());
            specs.put(e.getKey(),s);
        }
        return specs;
    }
    static double sample(double[] options) {
        return options[ThreadLocalRandom.current().nextInt(options.length)];
    }
}
