package kr.gunz.client;

import net.minecraft.client.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public final class Controls {
    static boolean isGun(String id) {
        return id.startsWith("gunz:tdm/") || id.startsWith("gunz:br/");
    }
    static String model(ItemStack stack) {
        var id=stack.get(DataComponents.ITEM_MODEL);
        return id==null?"":id.toString();
    }
    static String held() {
        var mc=Minecraft.getInstance();
        return mc==null || mc.player==null?"":model(mc.player.getMainHandItem());
    }
    public static boolean attackClick(Options options) {
        if (!isGun(held())) return options.keyAttack.consumeClick();
        // One toggle per right click, even while firing or pointing at a block.
        if (options.keyUse.consumeClick()) {
            var mc=Minecraft.getInstance();
            if (mc.gui.screen()==null && mc.isWindowActive()) mc.player.connection.sendCommand("gunz aim");
        }
        return false;
    }
    public static boolean attackDown(Options options) {
        return !isGun(held()) && options.keyAttack.isDown();
    }
    private static java.lang.ref.WeakReference<Object> reported=new java.lang.ref.WeakReference<>(null);
    public static KeyMapping use(Options options) {
        if (!isGun(held())) return options.keyUse;
        var connection=Minecraft.getInstance().player.connection;
        if (connection!=null && reported.get()!=connection) {
            reported=new java.lang.ref.WeakReference<>(connection);
            connection.sendCommand("gunz fps 082");
        }
        return options.keyAttack;
    }
    static String command(int key) {
        return switch(key) {
            case InputConstants.KEY_R -> "gunz reload";
            case InputConstants.KEY_G -> "gunz grenade";
            case InputConstants.KEY_V -> "gunz melee";
            default -> null;
        };
    }
    static String shortcutCommand(int action,KeyEvent key) {
        if (action!=InputConstants.PRESS || key.repeat() ||
            (key.modifiers()&(InputConstants.MOD_ALT|InputConstants.MOD_SUPER))!=0) return null;
        return command(key.key());
    }
    public static void shortcut(long window,int action,KeyEvent key) {
        String actionName=shortcutCommand(action,key);
        if (actionName==null) return;
        var mc=Minecraft.getInstance();
        if (mc.gui.screen()==null && mc.isWindowActive() && (window==0 || window==mc.getWindow().handle()) && isGun(held()))
            mc.player.connection.sendCommand(actionName);
    }
    public static boolean aiming() {
        var id=held();
        return isGun(id) && id.endsWith("_aim");
    }
    static float retainedYaw(float view,float lag,float factor) {
        return view-factor*(float)Math.IEEEremainder(view-lag,360f);
    }
    static boolean hip(String id) {
        return id.startsWith("gunz:tdm/") && !id.endsWith("_aim") && !id.endsWith("_reload");
    }
    public static void stabilize(FirstPersonHandsAndItemsRenderState state) {
        if (state.mainHandItem==null) return;
        var id=model(state.mainHandItem);
        if (!isGun(id)) return;
        // WeaponMechanics Cancel.Arm_Swing_Animation. Affect only the rendered main hand.
        if (hip(id)) {
            if (state.attackHand==net.minecraft.world.InteractionHand.MAIN_HAND) state.attackHand=null;
            state.mainHandSwapScale=0;
            state.xBob=state.viewXRot;
            state.yBob=state.viewYRot;
            return;
        }
        float factor=id.endsWith("_aim")?0:.25f;
        state.xBob=state.viewXRot-factor*(state.viewXRot-state.xBob);
        state.yBob=retainedYaw(state.viewYRot,state.yBob,factor);
    }
    public static double movement(AbstractClientPlayer player,double speed) {
        return player==Minecraft.getInstance().player && aiming()?.1:speed;
    }
}
