package kr.gunz;

/** Game balance weights, shared by the server and the first-person renderer. */
public final class Handling {
    private Handling() {}
    public static int weight(String model) {
        String id=model.substring(model.lastIndexOf('/')+1).replaceFirst("_(aim|reload)$","");
        if (id.startsWith("u") && !id.equals("usp9") && !id.equals("ump45") &&
            !id.equals("ump_45") && !id.equals("usas_12")) id=id.substring(1);
        return switch (id) {
            case "p226","p30l","usp9","m1911","g18","taser","marker","tokarev_33" -> 1;
            case "rsh_127","44mag","vz45","supershorty","k7","ump45","ump_45","vector","vector45",
                 "mp5","med_s","med_h","anticcrossbow","sxssg","sxs_sg" -> 2;
            case "hk416","hk233","scar_h","m4","m4a1","clockwork","twilight","sdmg","groza_4",
                 "vss","fusileger","sks","benelli","spas_12","m79","m79gl","onyxb","onyxblaster" -> 3;
            case "skeleton","wither_skeleton","witherskeleton","dragunov","mk11","m200","minishark",
                 "usas_12","striker","gatlinglight","celebration","m32mgl","m32msgl" -> 4;
            case "m249","pkp","megashark","railgun","sidewinder","tankgewehr","m82","smawrl" -> 5;
            default -> 0;
        };
    }
    public static int aimMillis(int weight) {return 80+40*weight;}
    public static double penalty(int weight) {return Math.max(0,weight-1)*.035;}
}
