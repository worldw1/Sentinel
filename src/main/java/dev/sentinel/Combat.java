package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.BoundingBox;

/** Context only. No reach verdicts or extra violation counts. */
final class Combat implements Listener {
    private record Sample(int tick,String text) {}
    private final Map<UUID,Deque<Sample>> context=new HashMap<>();
    private void remember(Player p,String text) {
        var samples=context.computeIfAbsent(p.getUniqueId(),k->new ArrayDeque<>());
        if(samples.size()>=8)samples.removeFirst();
        samples.addLast(new Sample(Bukkit.getCurrentTick(),text));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(org.bukkit.event.player.PlayerItemHeldEvent e){
        remember(e.getPlayer(),"slot "+(e.getPreviousSlot()+1)+"→"+(e.getNewSlot()+1));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e){
        if(e.getDamager() instanceof Player p)remember(p,"hit "+e.getEntity().getType());
        if(e.getEntity() instanceof Player p)remember(p,"damage from "+e.getDamager().getType());
    }
    String snapshot(Player p){
        var inv=p.getInventory();
        StringJoiner row=new StringJoiner(" · ");
        row.add("slot "+(inv.getHeldItemSlot()+1)+" "+inv.getItemInMainHand().getType());
        row.add("offhand "+inv.getItemInOffHand().getType());
        int now=Bukkit.getCurrentTick();
        var recent=context.get(p.getUniqueId());
        if(recent!=null)for(Sample event:recent)
            if(now-event.tick()<=100)row.add("-"+(now-event.tick())+"t "+event.text());
        return row.toString();
    }
    private record Motion(int tick,Location start) {}
    private final Map<UUID,Sample> reach=new HashMap<>(), movement=new HashMap<>();
    private final Map<UUID,Motion> pending=new HashMap<>();

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent event) {
        if(event.getCause()!=DamageCause.ENTITY_ATTACK || !(event.getDamager() instanceof Player a)
                || !(event.getEntity() instanceof Player v)) return;
        Location eye=a.getEyeLocation();
        BoundingBox b=v.getBoundingBox();
        double dx=eye.getX()-Math.clamp(eye.getX(),b.getMinX(),b.getMaxX());
        double dy=eye.getY()-Math.clamp(eye.getY(),b.getMinY(),b.getMaxY());
        double dz=eye.getZ()-Math.clamp(eye.getZ(),b.getMinZ(),b.getMaxZ());
        int tick=Bukkit.getCurrentTick();
        reach.put(a.getUniqueId(),new Sample(tick,String.format(Locale.ROOT,"hit distance %.2f blocks",Math.sqrt(dx*dx+dy*dy+dz*dz))));
        pending.put(v.getUniqueId(),new Motion(tick,v.getLocation()));
        movement.remove(v.getUniqueId());
    }
    void tick(int now) {
        pending.entrySet().removeIf(entry -> {
            Motion motion=entry.getValue();
            if(now-motion.tick()<5) return false;
            Player p=Bukkit.getPlayer(entry.getKey());
            Location start=motion.start();
            if(p!=null && !p.isDead() && p.getWorld()==start.getWorld()) {
                Location end=p.getLocation();
                double distance=Math.hypot(end.getX()-start.getX(),end.getZ()-start.getZ());
                movement.put(entry.getKey(),new Sample(now,String.format(Locale.ROOT,"post-hit travel %.2f blocks / 5 ticks",distance)));
            }
            return true;
        });
    }
    String context(Player p) {
        if(p==null) return "";
        StringBuilder result=new StringBuilder();
        for(var map:List.of(reach,movement)) {
            Sample sample=map.get(p.getUniqueId());
            if(sample!=null && Bukkit.getCurrentTick()-sample.tick()<100) result.append(" | ").append(sample.text());
        }
        return result.toString();
    }
    @EventHandler public void leave(PlayerQuitEvent event) {
        UUID id=event.getPlayer().getUniqueId();
        context.remove(id);reach.remove(id); movement.remove(id); pending.remove(id);
    }
}
