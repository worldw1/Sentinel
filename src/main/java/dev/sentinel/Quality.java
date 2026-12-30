package dev.sentinel;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import java.util.*;
import java.lang.reflect.Method;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

final class Quality implements Listener {
    private final Sentinel app;
    private final Map<UUID,Accuracy.Network> links=new HashMap<>();
    private final Map<UUID,Integer> pauses=new HashMap<>(),lastTick=new HashMap<>(),events=new HashMap<>();
    private final Set<UUID> bedrock=new HashSet<>();
    private final List<Bridge> bridges=new ArrayList<>();
    private record Bridge(Object api,Method method){}
    private int slowAt=-100000,grace=40,maxJitter=55,maxTick=85;
    private double lastMs;
    private boolean skip;
    Quality(Sentinel app){this.app=app;}
    void configure(){
        var c=app.getConfig();
        grace=Math.clamp(c.getInt("quality.grace-ticks",40),1,600);
        maxJitter=Math.clamp(c.getInt("quality.jitter-ms",55),1,500);
        maxTick=Math.clamp(c.getInt("quality.slow-tick-ms",85),50,1000);
        skip=c.getBoolean("quality.skip-bedrock",true);
        bridges.clear();
        bridge("floodgate","org.geysermc.floodgate.api.FloodgateApi","getInstance","isFloodgatePlayer");
        bridge("Geyser-Spigot","org.geysermc.geyser.api.GeyserApi","api","isBedrockPlayer");
        for(Player p:Bukkit.getOnlinePlayers())identify(p);
    }
    private void bridge(String name,String clazz,String getter,String method){
        var plugin=Bukkit.getPluginManager().getPlugin(name);
        if(plugin==null || !plugin.isEnabled())return;
        try{
            Class<?> type=Class.forName(clazz,true,plugin.getClass().getClassLoader());
            bridges.add(new Bridge(type.getMethod(getter).invoke(null),type.getMethod(method,UUID.class)));
        }catch(ReflectiveOperationException|LinkageError ex){app.getLogger().warning("Cannot read "+name+" identity API");}
    }
    private void identify(Player p){
        UUID id=p.getUniqueId();
        for(Bridge b:bridges)try{
            if(Boolean.TRUE.equals(b.method.invoke(b.api,id)))bedrock.add(id);
        }catch(ReflectiveOperationException ignored){}
    }
    String status(){return "Bedrock identity APIs "+bridges.size()+" • skip "+skip;}
    void tick(int now){
        if(now%20==0) for(Player p:Bukkit.getOnlinePlayers()){
            var network=links.computeIfAbsent(p.getUniqueId(),k->new Accuracy.Network());
            if(network.spike(p.getPing(),maxJitter))pause(p);
            network.sample(p.getPing());
            if(now%100==0)identify(p);
        }
    }
    void pause(Player p){
        int now=Bukkit.getCurrentTick();
        UUID id=p.getUniqueId();
        if(!Objects.equals(pauses.put(id,now),now)) {
            app.timing.invalidate(id);app.analysis.clear(id);
            app.weakness.discard(id);
            app.totems.discard(id);
        }
    }
    private void action(Player p){
        UUID id=p.getUniqueId(); int now=Bukkit.getCurrentTick();
        Integer prev=lastTick.put(id,now);
        int count=prev!=null && prev==now?events.getOrDefault(id,0)+1:1;
        events.put(id,count);
        if(count>=7)pause(p);
    }
    String reason(Player p){
        int now=Bukkit.getCurrentTick();UUID id=p.getUniqueId();
        if(p.getGameMode()!=GameMode.SURVIVAL)return "non-survival";
        if(skip && bedrock.contains(id))return "Bedrock";
        if(app.tools.frozen(p))return "staff freeze";
        if(now-slowAt<grace || Bukkit.getTPS()[0]<18.5)return "server lag";
        if(now-pauses.getOrDefault(id,now-grace)<grace)return "join / teleport / action burst";
        if(p.getPing()<0 || p.getPing()>180)return "ping";
        Accuracy.Network n=links.get(id);
        if(n!=null && n.spike(p.getPing(),maxJitter))return "ping spike";
        if(n!=null && n.jitter()>maxJitter)return "jitter";
        return "";
    }
    String average(Player p){
        var net=links.get(p.getUniqueId());
        return net==null?"—":String.format(Locale.ROOT,"%.1f",net.pings.stream().mapToInt(x->x).average().orElse(0));
    }
    int jitter(Player p){var n=links.get(p.getUniqueId());return n==null?0:n.jitter();}
    String describe(Player p){
        Accuracy.Network n=links.get(p.getUniqueId());
        String reason=reason(p);
        return String.format(Locale.ROOT,"Ping %d ms • jitter %d ms • last tick %.1f ms • TPS %.1f • %s",p.getPing(),n==null?0:n.jitter(),lastMs,Bukkit.getTPS()[0],reason.isEmpty()?"stable":"paused: "+reason);
    }
    @EventHandler public void end(ServerTickEndEvent e){lastMs=e.getTickDuration();if(lastMs>=maxTick){
        int now=Bukkit.getCurrentTick();
        if(now-slowAt>=grace)for(Player p:Bukkit.getOnlinePlayers())pause(p);
        slowAt=now;
    }}
    @EventHandler public void join(PlayerJoinEvent e){pause(e.getPlayer());identify(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){pause(e.getPlayer());}
    @EventHandler(priority=EventPriority.LOWEST) public void use(PlayerInteractEvent e){if(e.getHand()==org.bukkit.inventory.EquipmentSlot.HAND)action(e.getPlayer());}
    @EventHandler(priority=EventPriority.LOWEST) public void slot(PlayerItemHeldEvent e){action(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){
        UUID id=e.getPlayer().getUniqueId();
        links.remove(id);pauses.remove(id);lastTick.remove(id);events.remove(id);bedrock.remove(id);
    }
}
