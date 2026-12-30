package kr.gunz;

import java.io.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

final class Supplies {
    record Point(int x,int y,int z) {}
    final Map<Point,List<String>> pools=new LinkedHashMap<>();
    final Set<Point> opened=new HashSet<>();
    Supplies(Reader stream,Set<String> weapons) throws IOException {
        try (var in=new BufferedReader(stream)) {
            for (String line:in.lines().toList()) {
                String[] fields=line.split(",");
                Point point=new Point(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2]));
                var ids=List.of(fields).subList(3,fields.length);
                if (ids.isEmpty() || !weapons.containsAll(ids) || pools.put(point,ids)!=null)
                    throw new IOException("Invalid BR supply at "+point);
            }
        }
    }
    String draw(Point point) {
        var pool=pools.get(point);
        if (pool==null || !opened.add(point)) return null;
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }
    String hint(double x,double y,double z) {
        double best=Double.POSITIVE_INFINITY;
        Point nearest=null;
        for (Point p:pools.keySet()) {
            if (opened.contains(p)) continue;
            double dx=p.x+.5-x,dy=p.y+.5-y,dz=p.z+.5-z;
            double d=dx*dx+dy*dy+dz*dz;
            if (d<best) {best=d;nearest=p;}
        }
        if (nearest==null) return "";
        return " §6상자 "+nearest.x+" "+nearest.y+" "+nearest.z+" · "+Math.round(Math.sqrt(best))+"m";
    }
}
