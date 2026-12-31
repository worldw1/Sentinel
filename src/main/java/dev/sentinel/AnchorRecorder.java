package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.command.CommandSender;

final class AnchorRecorder implements Listener {
    private final Sentinel app;
    private final Map<Location,Attempt> pending=new HashMap<>();
    private final Map<UUID,AnchorPrecision> histories=new HashMap<>();
    private final Map<UUID,Integer> alerts=new HashMap<>();
    private static final List<BlockFace> SIDES=List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,
        BlockFace.WEST,BlockFace.UP,BlockFace.DOWN);
    private static final class Attempt {
        UUID owner;
        long start,charge,click;
        int tick,clickTick;
        boolean healthy;
        long coverTime;
        Location cover;
        Material material;
    }
    private int minimum,percent;
    private long width;
    AnchorRecorder(Sentinel app){this.app=app;}
    void configure(){
        pending.clear();histories.clear();alerts.clear();
        var c=app.getConfig();
        minimum=Math.clamp(c.getInt("anchor-precision.minimum",20),10,200);
        percent=Math.clamp(c.getInt("anchor-precision.percent",85),60,100);
        width=Math.clamp(Math.round(c.getDouble("anchor-precision.width-ms",.5)*1e6),10000L,5000000L);
    }
    private boolean eligible(Player p){return app.analysis.healthy(p)&&!app.manualWeakness.running(p);}
    private String base(Player p){return p.getUniqueId()+".anchorPrecision.";}
    private void count(Player p,String field){
        String path=base(p)+field;
        app.data.set(path,app.data.getLong(path)+1);app.dirty=true;
    }
    void placed(Player p,Block b,boolean anchor,long now){
        Location at=b.getLocation();
        pending.remove(at);
        if(anchor){
            count(p,"placed");
            Attempt a=new Attempt();a.owner=p.getUniqueId();a.start=now;
            a.healthy=eligible(p);a.tick=Bukkit.getCurrentTick();
            pending.put(at,a);
        }else if(!pending.isEmpty()&&b.getType().isSolid()){
            for(BlockFace face:SIDES){
                Attempt a=pending.get(at.clone().add(face.getModX(),face.getModY(),face.getModZ()));
                if(a!=null&&a.owner.equals(p.getUniqueId())&&Bukkit.getCurrentTick()-a.tick<5){
                    a.coverTime=now;a.cover=at;a.material=b.getType();a.healthy&=eligible(p);
                }
            }
        }
    }
    void interact(Player p,Block b,boolean glow,int charges,long now){
        Location at=b.getLocation();Attempt a=pending.get(at);
        if(a==null)return;
        if(!a.owner.equals(p.getUniqueId())){pending.remove(at);return;}
        a.healthy&=eligible(p);
        if(glow&&charges==0)a.charge=now;
        else if((!glow||charges==4)&&charges>0&&a.charge!=0){
            a.click=now;a.clickTick=Bukkit.getCurrentTick();
            if(a.cover!=null&&(!a.cover.isChunkLoaded()||a.cover.getBlock().getType()!=a.material))a.cover=null;
        }
    }
    void blast(Player p,Location at){
        Attempt a=pending.remove(at);
        int tick=Bukkit.getCurrentTick();
        if(p==null||a==null||!a.owner.equals(p.getUniqueId())||a.click==0||a.clickTick!=tick)return;
        long elapsed=a.click-a.start;
        boolean cover=a.cover!=null&&tick-a.tick<5;
        count(p,"confirmed");if(cover)count(p,"covered");
        var h=histories.computeIfAbsent(p.getUniqueId(),id->new AnchorPrecision());
        boolean scored=a.healthy&&eligible(p)&&h.add(tick,a.click,elapsed,cover);
        String detail=String.format(Locale.ROOT,"%.3f ms (charge %.3f + trigger %.3f) • %dt • %s%s",
            elapsed/1e6,(a.charge-a.start)/1e6,(a.click-a.charge)/1e6,tick-a.tick+1,
            cover?"cover "+a.material:"no fast cover",scored?"":" • excluded");
        String key=base(p)+"recent";
        var recent=new ArrayList<>(app.data.getStringList(key));
        recent.add(0,java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" • "+detail+" • "+p.getPing()+"ms ping");
        app.data.set(key,new ArrayList<>(recent.subList(0,Math.min(50,recent.size()))));
        app.investigation.event(p,"anchor",detail);
        if(!scored)return;
        String side=cover?(a.cover.getBlockX()-at.getBlockX())+","+(a.cover.getBlockY()-at.getBlockY())+","+(a.cover.getBlockZ()-at.getBlockZ()):"";
        app.fights.anchor(p,a.start,a.charge,a.click,cover?a.coverTime:0,side,at);
        var all=h.band(a.click,false,width);
        var safe=h.band(a.click,true,width);
        boolean special=cover&&app.enabled("SafeAnchorPrecision")&&safe.strong(elapsed,minimum,percent);
        if(!special&&!(app.enabled("AnchorPrecision")&&all.strong(elapsed,minimum,percent)))return;
        if(tick-alerts.getOrDefault(p.getUniqueId(),tick-app.analysis.cooldown)<app.analysis.cooldown)return;
        alerts.put(p.getUniqueId(),tick);
        app.notice(p,(special?"SafeAnchorPrecision":"AnchorPrecision")+" • "+(special?safe:all).display()+
            " • covered "+safe.total()+"/"+all.total()+" • latest "+detail+" • server timing, check batching",true);
    }
    String graph(Player p){
        var h=histories.get(p.getUniqueId());
        if(h==null)return "Waiting for samples";
        var b=h.band(System.nanoTime(),false,width);
        return CombatLog.bar(b.matches(),b.total());
    }
    void show(Player p,CommandSender s){
        String path=base(p);
        s.sendMessage("Recorded • placed "+app.data.getLong(path+"placed")+" • confirmed "+app.data.getLong(path+"confirmed")+" • fast cover "+app.data.getLong(path+"covered"));
        AnchorPrecision h=histories.getOrDefault(p.getUniqueId(),new AnchorPrecision());
        long now=System.nanoTime();
        s.sendMessage("AnchorPrecision • "+h.band(now,false,width).display());
        s.sendMessage("SafeAnchorPrecision • "+h.band(now,true,width).display()+" • adjacent cover only");
    }
    void expire(int tick){pending.values().removeIf(a->tick-a.tick>200);}
    void broken(Block b){
        Location at=b.getLocation();pending.remove(at);
        if(!pending.isEmpty())for(BlockFace f:SIDES){
            Attempt a=pending.get(at.clone().add(f.getModX(),f.getModY(),f.getModZ()));
            if(a!=null&&at.equals(a.cover))a.cover=null;
        }
    }
    private void reset(Player p){
        UUID id=p.getUniqueId();pending.values().removeIf(a->id.equals(a.owner));histories.remove(id);alerts.remove(id);
    }
    @EventHandler public void quit(PlayerQuitEvent e){reset(e.getPlayer());}
    @EventHandler public void death(PlayerDeathEvent e){reset(e.getEntity());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){reset(e.getPlayer());}
}
