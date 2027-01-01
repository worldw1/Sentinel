package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;

final class FightDesk implements Listener {
    private final Sentinel app;
    private final Map<UUID,Map<String,FightSlice>> active=new HashMap<>();
    FightDesk(Sentinel app){this.app=app;}

    void record(Player p,String key,int duration,boolean fast){
        if(p==null)return;
        if(!app.analysis.healthy(p)||app.manualWeakness.running(p)){
            active.remove(p.getUniqueId());
            return;
        }
        int tick=Bukkit.getCurrentTick();
        var slice=active.computeIfAbsent(p.getUniqueId(),id->new TreeMap<>())
            .computeIfAbsent(key,id->new FightSlice());
        if(!slice.add(new FightSlice.Point(tick,duration,p.getPing(),(int)(Bukkit.getTPS()[0]*10),fast)))return;
        if(app.getConfig().getBoolean("session-review.enabled",false) && fast){
            String summary=slice.summary(tick);
            if(slice.review(tick))app.notice(p,"Session review "+key+" | "+summary+" | inspect before action",true);
        }
    }

    private final Map<UUID,ArrayDeque<String>> recent=new LinkedHashMap<>();
    void remember(Player p,String detail){
        if(recent.size()>=500 && !recent.containsKey(p.getUniqueId()))recent.remove(recent.keySet().iterator().next());
        var rows=recent.computeIfAbsent(p.getUniqueId(),k->new ArrayDeque<>());
        while(rows.size()>=8)rows.removeFirst();
        rows.addLast(java.time.Instant.now()+" "+detail.substring(0,Math.min(detail.length(),240)));
    }

    void command(org.bukkit.command.CommandSender staff,String[] args,boolean admin){
        if(!admin && !app.allowed(staff,"review")){staff.sendMessage("Review role required.");return;}
        if(args.length<2){staff.sendMessage("/sentinel session <player>");return;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null || (staff instanceof Player viewer && !viewer.canSee(p))){
            staff.sendMessage("Choose a visible online player.");return;
        }
        var map=active.get(p.getUniqueId());
        if(args.length>2 && args[2].equalsIgnoreCase("history")){
            var rows=recent.get(p.getUniqueId());
            if(rows==null)staff.sendMessage("No reviews retained.");
            else rows.forEach(row->staff.sendMessage(row));
            return;
        }
        if(map==null){staff.sendMessage("No eligible samples.");return;}
        int now=Bukkit.getCurrentTick();
        staff.sendMessage("Session / "+p.getName()+" / last 600 ticks");
        map.forEach((key,slice)->staff.sendMessage(key+" | "+slice.summary(now)));
    }

    @EventHandler public void quit(PlayerQuitEvent e){active.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){active.remove(e.getEntity().getUniqueId());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){active.remove(e.getPlayer().getUniqueId());}
}
