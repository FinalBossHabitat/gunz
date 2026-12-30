package kr.gunz;
import com.google.gson.*;
import java.io.Reader;
import java.util.*;

final class QuickActions {
    record Action(int interval,int fuse,Arsenal.Cue[] bounce,Rules.Gun weapon) {}
    static Map<String,Action> read(Reader input) {
        var result=new HashMap<String,Action>();
        var gson=new Gson();
        var json=gson.fromJson(input,JsonObject.class);
        for (String name:List.of("grenade","baton")) {
            var data=json.getAsJsonObject(name);
            var spec=gson.fromJson(data,Arsenal.Spec.class);
            int delay=data.get("interval").getAsInt();
            var gun=new Rules.Gun(Rules.Kit.ASSAULT,new Rules.Profile("tdm/"+name,1,0,1,1,delay),spec);
            result.put(name,new Action(delay,data.get("fuse").getAsInt(),
                gson.fromJson(data.get("bounce"),Arsenal.Cue[].class),gun));
        }
        return Map.copyOf(result);
    }
    static final class Cooldown {
        long swing,throwAt;
        boolean start(boolean grenade,long tick,int interval) {
            if (tick<swing || (grenade && tick<throwAt)) return false;
            if (grenade) throwAt=tick+interval;
            swing=tick+(grenade?6:interval);
            return true;
        }
    }
}
