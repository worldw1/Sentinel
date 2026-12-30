package dev.sentinel;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import java.util.*;

final class Totems implements Listener {
    private final Sentinel plugin;
    private final Map<UUID,Integer> watching = new HashMap<>();
    private final Map<UUID,Pop> pending = new HashMap<>();
    private final Map<UUID,LayoutRefills> layouts=new HashMap<>();
    void discard(UUID id){layouts.remove(id);pending.remove(id);}
    private record Pop(int tick, EquipmentSlot hand, boolean manual,long layout) {}
    private long layout(Player player) {
        long mask=0;
        for(int slot=0;slot<36;slot++) {
            var item=player.getInventory().getItem(slot);
            if(item!=null && item.getType()==Material.TOTEM_OF_UNDYING)mask|=1L<<slot;
        }
        return mask;
    }
    Totems(Sentinel plugin) { this.plugin = plugin; }
    boolean external() { return Bukkit.getPluginManager().isPluginEnabled("TotemGuard"); }
    void cancel(Player player) {
        watching.remove(player.getUniqueId());
        pending.computeIfPresent(player.getUniqueId(),(id,pop)->new Pop(pop.tick(),pop.hand(),false,pop.layout()));
    }
    String watch(Player player) {
        if (external()) return "TotemGuard active. Its checks own totem monitoring.";
        if (player==null || player.getGameMode()!=GameMode.SURVIVAL) return "Choose an online survival player.";
        if (pending.containsKey(player.getUniqueId())) return "A pop is already being measured.";
        watching.put(player.getUniqueId(),Bukkit.getCurrentTick());
        return "Watching "+player.getName()+" for a natural pop for 60 seconds. No forced damage.";
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pop(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player p) || external() || p.getGameMode()!=GameMode.SURVIVAL) return;
        EquipmentSlot slot = event.getHand();
        if (slot==null || p.getInventory().getItem(slot).getType()!=Material.TOTEM_OF_UNDYING) return;
        UUID id = p.getUniqueId();
        boolean manual = watching.remove(id)!=null;
        plugin.precision.pop(p,slot);
        plugin.timing.pop(p);
        Pop previous = pending.put(id,new Pop(Bukkit.getCurrentTick(),slot,manual,plugin.analysis.healthy(p)?layout(p):0));
        if (previous!=null && previous.manual()) plugin.report(p,"Manual check interrupted by another pop");
    }
    @EventHandler public void leave(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        watching.remove(id);
        pending.remove(id);discard(id);
    }
    private String sample(Player p,Pop pop,int tick,int dt,boolean fast) {
        if(!plugin.enabled("AutoTotemH") || external() || !plugin.analysis.healthy(p))return "";
        var a=plugin.analysis;
        return layouts.computeIfAbsent(p.getUniqueId(),k->new LayoutRefills()).record(
            tick,pop.layout(),dt,fast,a.span,a.min,a.percent,a.cooldown);
    }
    void tick(int tick) {
        watching.entrySet().removeIf(e -> {
            if (tick-e.getValue()<1200) return false;
            Player p=Bukkit.getPlayer(e.getKey());
            if (p!=null) plugin.report(p,"Manual check expired • no pop");
            return true;
        });
        pending.entrySet().removeIf(e -> {
            Player p=Bukkit.getPlayer(e.getKey());
            if (p==null || p.isDead() || p.getGameMode()!=GameMode.SURVIVAL || external()) return true;
            Pop pop=e.getValue();
            int dt=tick-pop.tick();
            if (dt<1) return false;
            if (p.getInventory().getItem(pop.hand()).getType()!=Material.TOTEM_OF_UNDYING) {
                if (dt<40) return false;
                sample(p,pop,tick,dt,false);
                plugin.analysis.totem(p,dt,false);
                if (pop.manual()) plugin.report(p,"Manual check • no same-hand refill within 40 ticks");
                return true;
            }
            plugin.timing.refill(p);
            String result=(pop.manual()?"Manual • ":"")+pop.hand()+" refill in "+dt+" ticks";
            boolean fast=Review.fast(dt,plugin.getConfig().getInt("totem-ticks",2),p.getPing(),Bukkit.getTPS()[0]);
            String pattern=plugin.analysis.totem(p,dt,fast);
            if(plugin.analysis.healthy(p))result+=" • fast refills "+plugin.analysis.refillShare(p);
            String across=sample(p,pop,tick,dt,fast);
            if(!across.isEmpty())pattern=across+(pattern.isEmpty()?"":" | "+pattern);
            if(fast && plugin.analysis.healthy(p) && plugin.enabled("AutoTotem")) plugin.flag(p.getUniqueId(),Counter.Kind.AUTOTOTEM,result,pattern);
            else if (!pattern.isEmpty()) plugin.notice(p,result+" | "+pattern,true);
            else if (pop.manual()) plugin.report(p,result+" • no flag");
            return true;
        });
    }
}
