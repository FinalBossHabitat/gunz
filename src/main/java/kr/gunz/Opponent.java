package kr.gunz;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.bukkit.plugin.Plugin;
import java.util.*;

/** A match-owned combatant. Physics moves the mannequin; only spawns use teleportation. */
final class Opponent {
    final Player player;
    final Rules.Gun rifle;
    final ItemStack gun,hat;
    final Combat.Injury injury=new Combat.Injury();
    Mannequin body;
    double hp=20,dealt;
    int kills,deaths;
    long respawn,blind,slow,marked;
    private final Plugin plugin;
    private final Set<Chunk> tickets=new HashSet<>();
    private Deque<BotRoute.Cell> route=new ArrayDeque<>();
    private long reconsider;
    private Location base;
    private Vector target;
    private final Combat.BotFire fire=new Combat.BotFire();
    Opponent(Plugin plugin,Player player,Rules.Gun rifle,ItemStack gun,ItemStack hat) {
        this.plugin=plugin;this.player=player;this.rifle=rifle;this.gun=gun;this.hat=hat;
    }
    void remove() {
        if (body!=null) body.remove();
        body=null;target=null;
        route.clear();
        for (Chunk chunk:tickets) chunk.removePluginChunkTicket(plugin);
        tickets.clear();
    }
    boolean owns(org.bukkit.entity.Entity e) {return body!=null && body.equals(e);}
    private boolean open(Location at) {
        var w=at.getWorld();
        if (!w.isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4) ||
            at.getY()<w.getMinHeight()+1 || at.getY()>w.getMaxHeight()-2) return false;
        var b=at.getBlock();
        return b.isPassable() && !b.isLiquid() && b.getRelative(0,1,0).isPassable() &&
            !b.getRelative(0,-1,0).isPassable();
    }
    private static boolean visible(Location from,Vector delta) {
        return delta.lengthSquared()<.001 || from.getWorld().rayTraceBlocks(from,delta.clone().normalize(),
            delta.length(),FluidCollisionMode.NEVER,true)==null;
    }
    private void keepLoaded(Location at) {
        int x=at.getBlockX()>>4,z=at.getBlockZ()>>4;
        if (tickets.size()==9 && tickets.stream().allMatch(c->Math.abs(c.getX()-x)<=1 && Math.abs(c.getZ()-z)<=1)) return;
        for (int i=x-1;i<=x+1;i++) for (int j=z-1;j<=z+1;j++) {
            Chunk c=at.getWorld().getChunkAt(i,j);
            if (!tickets.contains(c) && c.addPluginChunkTicket(plugin)) tickets.add(c);
        }
        tickets.removeIf(c->{
            if (Math.abs(c.getX()-x)<=1 && Math.abs(c.getZ()-z)<=1) return false;
            c.removePluginChunkTicket(plugin);
            return true;
        });
    }
    private static BotRoute.Cell cell(Location l) {
        return new BotRoute.Cell(l.getBlockX(),l.getBlockY(),l.getBlockZ());
    }
    private void approach(long now) {
        var here=body.getLocation();
        var world=here.getWorld();
        if (now>=reconsider) {
            route=BotRoute.find(cell(here),cell(player.getLocation()),(x,y,z)->open(new Location(world,x,y,z)));
            reconsider=now+20;
        }
        while (!route.isEmpty()) {
            var next=route.peek();
            Vector move=new Vector(next.x()+.5-here.getX(),0,next.z()+.5-here.getZ());
            if (move.lengthSquared()<.09) {route.remove();continue;}
            move.normalize().multiply(now<slow?.055:.17);
            if (next.y()>here.getBlockY()) move.setY(.42);
            body.setVelocity(move);
            return;
        }
    }
    boolean spawn(long now) {
        var at=base.clone();
        remove();
        keepLoaded(at);
        body=at.getWorld().spawn(at,Mannequin.class,b->{
            b.setPersistent(false);b.setImmovable(false);b.setInvulnerable(true);b.setCollidable(false);
            b.setDescription(null);b.setCustomNameVisible(true);
            b.getEquipment().setHelmet(hat);
            b.getEquipment().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
            b.getEquipment().setItemInMainHand(gun);
        });
        hp=20;injury.reset();blind=slow=marked=0;reconsider=now;fire.reset(now,rifle.capacity);
        label();
        return body.isValid();
    }
    private void label() {
        body.customName(Component.text("◆ BLUE  ·  BOT   "+(int)Math.ceil(hp)+" ♥"+(target==null?"":"  !"),NamedTextColor.AQUA));
    }
    boolean hurt(Combat.Strike effect,long now) {
        if (body==null) return false;
        if (effect.blind()>0) {blind=now+effect.blind();target=null;fire.interrupt(now);}
        if (effect.slow()>0) slow=now+effect.slow();
        if (effect.glow()>0) {marked=now+effect.glow();body.setGlowing(true);}
        if (effect.amount()<=0) return false;
        injury.hit(effect.amount());
        hp=Math.max(0,hp-effect.amount());
        player.playSound(player.getLocation(),"entity.arrow.hit_player",1,1.6f);
        if (hp>0) {label();return false;}
        deaths++;remove();respawn=now+Rules.RESPAWN_TICKS;
        return true;
    }
    // Return damage only after the telegraphed shot still intersects the player.
    double step(long now,boolean dead,Location blueBase) {
        if (base==null) base=blueBase.clone();
        if (body==null || !body.isValid()) {
            if (now>=respawn && !spawn(now)) throw new IllegalStateException("BLUE spawn failed");
            return 0;
        }
        keepLoaded(body.getLocation());
        if (dead || body.getWorld()!=player.getWorld()) {
            target=null;fire.interrupt(now);reconsider=now;
            if (now%5==0) label();
            return 0;
        }
        if (marked!=0 && now>=marked) {body.setGlowing(false);marked=0;}
        if (injury.canRecover()) hp=Math.min(20,hp+.2);
        if (now%5==0) label();
        var origin=body.getEyeLocation();
        var delta=player.getLocation().add(0,1,0).toVector().subtract(origin.toVector());
        double dist=delta.length();
        boolean sight=dist<36 && visible(origin,delta);
        if (sight) reconsider=now;
        if (now<blind) return 0;
        var look=origin.clone().setDirection(delta);
        body.setRotation(look.getYaw(),look.getPitch());
        var dir=delta.clone().setY(0);
        if (!sight && body.isOnGround()) approach(now);
        else if (sight && dir.lengthSquared()>.01 && body.isOnGround()) {
            dir.normalize();
            var side=new Vector(-dir.getZ(),0,dir.getX()).multiply((now/36)%2==0?1:-1);
            var walk=dir.multiply(dist>17?1:dist<8?-.9:0).add(side.multiply(.85));
            var next=body.getLocation().add(walk.clone().normalize().multiply(.85));
            if (open(next)) body.setVelocity(walk.multiply(now<slow?.035:.12));
            else if (open(next.add(0,1,0))) body.setVelocity(walk.multiply(.09).setY(.42));
        }
        var action=fire.step(now,sight,rifle.capacity,rifle.profile.reload());
        if (!sight) target=null;
        if (action==Combat.BotFire.Action.WAIT) return 0;
        if (action==Combat.BotFire.Action.AIM) {
            target=player.getLocation().add(0,1,0).toVector();
            label();
            body.getWorld().spawnParticle(Particle.CRIT,origin,6,.15,.15,.15,.01);
            return 0;
        }
        var shot=target.clone().subtract(origin.toVector());
        boolean hit=visible(origin,shot) && player.getBoundingBox().expand(.12).contains(target);
        target=null;
        for (var sound:rifle.spec.fire()) if (sound.delay()==0)
            origin.getWorld().playSound(origin,sound.key(),sound.volume(),sound.pitch());
        for (int i=1;i<=16;i++) origin.getWorld().spawnParticle(Particle.CRIT,origin.clone().add(shot.clone().multiply(i/16.0)),1);
        return hit?Combat.resolve(rifle,Combat.Zone.BODY,false,shot.length(),1).amount():0;
    }
}
