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

    @EventHandler public void quit(PlayerQuitEvent e){active.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){active.remove(e.getEntity().getUniqueId());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){active.remove(e.getPlayer().getUniqueId());}
}
