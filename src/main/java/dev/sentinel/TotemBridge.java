package dev.sentinel;

import java.util.*;
import java.lang.reflect.Method;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;

final class TotemBridge implements Listener {
    private final Sentinel app;
    private final Map<UUID,Integer> seen=new HashMap<>();
    volatile boolean connected;
    TotemBridge(Sentinel app){this.app=app;}
    void start(){
        var tg=Bukkit.getPluginManager().getPlugin("TotemGuard");
        if(tg==null || !tg.isEnabled())return;
        try{
            var type=Class.forName("com.deathmotion.totemguard.api.events.FlagEvent",true,tg.getClass().getClassLoader()).asSubclass(Event.class);
            Method check=type.getMethod("getCheck"), user=type.getMethod("getTotemUser");
            Method uuid=user.getReturnType().getMethod("getUniqueId");
            Method name=check.getReturnType().getMethod("getCheckName"), vl=check.getReturnType().getMethod("getViolations");
            Bukkit.getPluginManager().registerEvent(type,this,EventPriority.MONITOR,(listener,event)->{
                if(!type.isInstance(event) || !connected)return;
                try{
                    Object detector=check.invoke(event);
                    if(!"AutoTotemF".equals(name.invoke(detector)))return;
                    UUID id=(UUID)uuid.invoke(user.invoke(event));
                    // Read the actual counter after TotemGuard processes the event.
                    Bukkit.getScheduler().runTask(app,()->{
                        try {update(id,(int)vl.invoke(detector));}
                        catch(ReflectiveOperationException ex){connected=false;app.getLogger().warning("F counter unavailable");}
                    });
                }catch(ReflectiveOperationException ex){throw new EventException(ex);}
            },app,true);
            connected=true;
        }catch(ReflectiveOperationException|LinkageError ex){app.getLogger().warning("TotemGuard API unavailable. No F alerts.");}
    }
    void update(UUID id,int count){
        Player p=Bukkit.getPlayer(id);
        if(p==null)return;
        int previous=seen.getOrDefault(id,0);
        seen.put(id,count);
        if(!Accuracy.warnF(previous,count) || !app.enabled("AutoTotemF"))return;
        app.data.set(id+".fResult","pending");
        app.notice(p,"AutoTotemF 10K+ • POSSIBLE FALSE POSITIVE • experimental • /totemguard check "+p.getName()+" • no punishment from F alone",true);
    }
    String info(UUID id){return "AutoTotemF VL "+seen.getOrDefault(id,0)+" • staff result "+app.data.getString(id+".fResult","unrecorded");}
    @EventHandler public void quit(org.bukkit.event.player.PlayerQuitEvent e){seen.remove(e.getPlayer().getUniqueId());}
}
