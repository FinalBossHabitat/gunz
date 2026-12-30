package kr.gunz;

import org.bukkit.entity.Player;

// Paper 26.4.1. Only the client receives a different walking-speed denominator.
// The player's movement attribute, permission flags and server abilities stay unchanged.
final class ZoomView {
    static Object packet(Object source, double zoom) throws ReflectiveOperationException {
        return packet(source,zoom,0);
    }
    static Object packet(Object source,double zoom,float pace) throws ReflectiveOperationException {
        Class<?> type=source.getClass();
        Object copy=type.getConstructor().newInstance();
        var packed=type.getMethod("pack").invoke(source);
        type.getMethod("apply",packed.getClass()).invoke(copy,packed);
        if (zoom>1 || pace>0) {
            float base=pace>0?pace:(float)type.getMethod("getWalkingSpeed").invoke(source);
            type.getMethod("setWalkingSpeed",float.class).invoke(copy,Rules.viewSpeed(base,zoom));
        }
        return Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket")
            .getConstructor(type).newInstance(copy);
    }
    static void send(Player player,double zoom,float pace) throws ReflectiveOperationException {
        Object handle=player.getClass().getMethod("getHandle").invoke(player);
        Object abilities=handle.getClass().getMethod("getAbilities").invoke(handle);
        Object channel=handle.getClass().getField("connection").get(handle);
        channel.getClass().getMethod("send",Class.forName("net.minecraft.network.protocol.Packet"))
            .invoke(channel,packet(abilities,zoom,pace));
    }
}
