package kr.gunz.client;
public class Check {
    public static void main(String[] args) throws Exception {
        for(String name:GunzClient.TARGETS.keySet()) {
            Class.forName(name.replace('/','.'),false,Check.class.getClassLoader()).getDeclaredMethods();
        }
        if (!GunzClient.loaded.equals(GunzClient.TARGETS.keySet()) || !Controls.isGun("gunz:br/m4a1")
            || Controls.isGun("minecraft:paper")) throw new AssertionError();
        if (Controls.retainedYaw(-179,179,.25f)!=-179.5f ||
            Controls.retainedYaw(179,-179,0)!=179) throw new AssertionError();
        if (Controls.command(81)!=null || !"gunz reload".equals(Controls.command(82)) ||
            !"gunz grenade".equals(Controls.command(71)) || !"gunz melee".equals(Controls.command(86)))
            throw new AssertionError("Q must remain the vanilla drop key");
        System.out.println("26.4.1 client integration bytecode OK");
    }
}
