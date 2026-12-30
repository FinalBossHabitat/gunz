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
        var r=new net.minecraft.client.input.KeyEvent(21,'r',192,false);
        if (!"gunz reload".equals(Controls.shortcutCommand(1,r)) ||
                Controls.shortcutCommand(0,r)!=null ||
                Controls.shortcutCommand(1,new net.minecraft.client.input.KeyEvent(21,'r',0,true))!=null ||
                Controls.shortcutCommand(1,new net.minecraft.client.input.KeyEvent(21,'r',768,false))!=null)
            throw new AssertionError("26.4.1 SDL reload press, release, repeat, modifiers");
        if (Controls.command(20)!=null || Controls.command(82)!=null || !"gunz reload".equals(Controls.command(21)) ||
            !"gunz grenade".equals(Controls.command(10)) || !"gunz melee".equals(Controls.command(25)))
            throw new AssertionError("Q must remain the vanilla drop key");
        System.out.println("26.4.1 client integration bytecode OK");
    }
}
