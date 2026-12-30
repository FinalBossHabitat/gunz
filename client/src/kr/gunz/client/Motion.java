package kr.gunz.client;

import kr.gunz.Handling;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Interpolate the actual baked transforms. Never modify a shared model or the camera. */
final class Motion {
    ItemStackRenderState hand;
    private String model="";
    private ItemTransform from,pose;
    private long start,previous;
    private double phase,pace,seconds;
    private int weight;
    private boolean scoped;
    void clear() {hand=null;model="";from=pose=null;pace=0;previous=0;}
    static float ease(float t) {t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    static float angle(float a,float b,float t) {return a+(float)Math.IEEEremainder(b-a,360)*t;}
    static ItemTransform blend(ItemTransform a,ItemTransform b,float t) {
        if (t>=1) return b;
        Vector3fc x=a.rotation(),y=b.rotation();
        return new ItemTransform(new Vector3f(angle(x.x(),y.x(),t),angle(x.y(),y.y(),t),angle(x.z(),y.z(),t)),
            new Vector3f(a.translation()).lerp(b.translation(),t),new Vector3f(a.scale()).lerp(b.scale(),t));
    }
    ItemTransform frame(ItemTransform target,String id,double speed,long now) {
        if (Controls.hip(id)) {
            model=id;from=pose=target;scoped=false;pace=0;previous=now;
            weight=Math.max(1,Handling.weight(id));
            return target;
        }
        if (now-previous>500_000_000L) {model="";pose=null;pace=0;}
        double dt=Math.clamp((now-previous)*1e-9,0,.05);
        previous=now;
        if (!id.equals(model)) {
            boolean aim=id.endsWith("_aim"),load=id.endsWith("_reload");
            boolean swap=!aim && !load && !scoped && !model.endsWith("_reload");
            if (!aim && !load || weight==0) weight=Math.max(1,Handling.weight(id));
            seconds=Handling.aimMillis(weight)*.001;
            if (load || model.endsWith("_reload")) seconds+=.05;
            from=pose;
            if (swap || from==null) {
                from=new ItemTransform(new Vector3f(target.rotation()).add(-18,5,-9),
                    new Vector3f(target.translation()).add(.06f,-.32f,.12f),target.scale());
                seconds*=1.35;
            }
            start=now;model=id;scoped=aim;
        }
        float t=ease((float)((now-start)*1e-9/seconds));
        pose=blend(from,target,t);
        pace+=(Math.clamp(speed/.22,0,1.3)-pace)*(1-Math.exp(-dt*12));
        phase+=dt*(6+pace*4);
        float sway=(float)pace*(scoped?.0017f:.010f);
        if (sway<.00001f && t>=1) return pose;
        float arc=4*t*(1-t);
        return new ItemTransform(new Vector3f(pose.rotation()).add(0,0,(float)Math.sin(phase)*sway*35-2*arc),
            new Vector3f(pose.translation()).add((float)Math.sin(phase)*sway,
                (float)Math.cos(phase*2)*sway*.65f-.024f*arc,.02f*arc),pose.scale());
    }
}
