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
        var pose=new net.minecraft.client.resources.model.cuboid.ItemTransform(new org.joml.Vector3f(),
            new org.joml.Vector3f(),new org.joml.Vector3f(1));
        var scoped=new net.minecraft.client.resources.model.cuboid.ItemTransform(new org.joml.Vector3f(),
            new org.joml.Vector3f(-.5f,.2f,0),new org.joml.Vector3f(3));
        var m=new Motion();
        if (m.frame(pose,"gunz:tdm/hk416",.22,0)!=pose ||
            m.frame(pose,"gunz:tdm/hk416",.22,100000000L)!=pose ||
            Controls.hip("gunz:tdm/hk416_aim") || Controls.hip("gunz:br/p226"))
            throw new AssertionError("TDM hip pose");
        m.frame(pose,"gunz:tdm/hk416",0,400000000L);
        m.frame(scoped,"gunz:tdm/hk416_aim",0,410000000L);
        var mid=m.frame(scoped,"gunz:tdm/hk416_aim",0,510000000L);
        if (Math.abs(mid.translation().x()+.25f)>.001 || mid.scale().x()!=2 ||
            m.frame(scoped,"gunz:tdm/hk416_aim",0,620000000L)!=scoped ||
            Motion.angle(179,-179,.5f)!=180) throw new AssertionError("ADS interpolation");
        var moving=m.frame(scoped,"gunz:tdm/hk416_aim",.22,660000000L);
        if (moving.translation().equals(scoped.translation()) ||
            new org.joml.Vector3f(moving.translation()).distance(scoped.translation())>.003)
            throw new AssertionError("ADS walk");
        System.out.println("26.4.1 client integration bytecode OK");
    }
}
