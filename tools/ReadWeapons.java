import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import org.yaml.snakeyaml.*;
import org.yaml.snakeyaml.constructor.SafeConstructor;

class ReadWeapons {
    public static void main(String[] paths) throws Exception {
        var parser=new Yaml(new SafeConstructor(new LoaderOptions()));
        var values=new TreeMap<String,Object>();
        for (String folder: paths) try(var stream=Files.walk(Path.of(folder))) {
            for(Path path:stream.filter(p->p.toString().endsWith(".yml")).sorted().toList()) {
                String key=Path.of(folder).getFileName()+"/"+path.getFileName();
                values.put(key,parser.load(Files.readString(path)));
            }
        }
        System.out.println(new Gson().toJson(values));
    }
}
