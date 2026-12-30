package dev.sentinel;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.*;
import org.bukkit.command.CommandSender;
import org.bukkit.util.Vector;

final class Diagnostics implements Listener {
    private final Sentinel app;
    private final Map<UUID,Trace> traces=new ConcurrentHashMap<>();
    private final Map<UUID,Air> air=new HashMap<>();
    private final Map<UUID,Integer> reviewed=new HashMap<>();
    private Runnable detach;
    final Rewind rewind=new Rewind();
    private static final class Air {
        int grace,tick,streak,peak,count;
        Vector delta;
        int sweeps,clipped,steps;double maxClip;
        double error,input; boolean ground;
        Air(){grace=Bukkit.getCurrentTick()+40;}
    }
    Diagnostics(Sentinel app){this.app=app;}
    void start(){
        Bukkit.getPluginManager().registerEvents(this,app);
        if(app.getConfig().getBoolean("diagnostics.packets",true)&&Bukkit.getPluginManager().isPluginEnabled("GrimAC")){
            try{detach=Wire.attach(traces);}
            catch(RuntimeException|LinkageError ex){app.getLogger().warning("Packet bridge unavailable: "+ex);}
        }
        Bukkit.getOnlinePlayers().forEach(this::reset);
        Bukkit.getScheduler().runTaskTimer(app,rewind::sample,1,1);
        if(detach!=null)Bukkit.getScheduler().runTaskTimer(app,this::evaluate,20,20);
    }
    void stop(){
        traces.clear();
        if(detach!=null)try{detach.run();}catch(RuntimeException|LinkageError ex){app.getLogger().warning("Packet bridge shutdown: "+ex);}
    }
    private void reset(Player p){
        rewind.clear(p.getUniqueId());
        if(detach!=null)traces.put(p.getUniqueId(),new Trace());
        air.put(p.getUniqueId(),new Air());
    }
    @EventHandler public void join(PlayerJoinEvent e){reset(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){
        UUID id=e.getPlayer().getUniqueId();rewind.clear(id);air.remove(id);reviewed.remove(id);traces.remove(id);
    }
    @EventHandler public void teleport(PlayerTeleportEvent e){reset(e.getPlayer());}
    @EventHandler public void spawn(PlayerRespawnEvent e){reset(e.getPlayer());}
    @EventHandler public void push(PlayerVelocityEvent e){air.put(e.getPlayer().getUniqueId(),new Air());}
    @EventHandler public void damage(EntityDamageEvent e){
        if(e.getEntity() instanceof Player p)air.put(p.getUniqueId(),new Air());
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void move(PlayerMoveEvent e){
        if(!app.getConfig().getBoolean("diagnostics.air",true)||!e.hasChangedPosition())return;
        Player p=e.getPlayer();
        Air a=air.get(p.getUniqueId());
        int tick=Bukkit.getCurrentTick();
        if(a==null||tick-a.grace<0)return;
        if(e.isCancelled()||p.isFlying()||p.getAllowFlight()||p.isInsideVehicle()
            ||p.isGliding()||p.isRiptiding()||p.isSwimming()||p.isInWater()||p.isInLava()
            ||p.isClimbing()||!p.hasGravity()||!p.getActivePotionEffects().isEmpty()
            ||p.getGameMode()!=GameMode.SURVIVAL||p.getNoDamageTicks()>0
            ||!e.getFrom().getWorld().equals(e.getTo().getWorld())){
            a.delta=null;a.streak=0;return;
        }
        Vector d=e.getTo().toVector().subtract(e.getFrom().toVector());
        boolean grounded=p.isOnGround();
        if(d.lengthSquared()>4){a.delta=null;a.streak=0;return;}
        if(app.getConfig().getBoolean("diagnostics.collision",true)){
            var path=Collision.sweep(p,e.getFrom(),d,grounded||a.ground);
            if(path!=null){
                a.sweeps++;
                if(path.stepped())a.steps++;
                if(path.difference()>.035){
                    a.clipped++;a.maxClip=Math.max(a.maxClip,path.difference());
                }
            }
        }
        if(!clear(e.getFrom(),d,grounded)){
            a.delta=null;a.streak=0;return;
        }
        Vector v=a.delta;
        if(v!=null&&a.ground==grounded&&tick-a.tick==1&&app.analysis.healthy(p)){
            var input=p.getCurrentInput();
            var speed=p.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
            var result=Physics.predict(v.getX(),v.getY(),v.getZ(),d.getX(),d.getY(),d.getZ(),
                grounded,speed==null?.13:Math.max(.13,speed.getValue()),e.getTo().getYaw(),
                (input.isForward()?1:0)-(input.isBackward()?1:0),(input.isLeft()?1:0)-(input.isRight()?1:0));
            a.error=Math.max(result.horizontal(),result.vertical());a.input=result.inputError();
            a.count++;
            a.streak=result.outside()?a.streak+1:0;
            a.peak=Math.max(a.peak,a.streak);
        }else a.streak=0;
        a.ground=grounded;a.delta=tick==a.tick?null:d;a.tick=tick;
    }
    // Reject the entire swept region near non-air terrain, including webs and fluids.
    private boolean clear(Location l,Vector d,boolean grounded){
        if(grounded&&(Math.abs(d.getY())>1e-6||l.getY()!=Math.floor(l.getY())))return false;
        World w=l.getWorld();
        var box=org.bukkit.util.BoundingBox.of(l.clone().add(0,.9,0),.4,grounded?.899:1.05,.4).expandDirectional(d);
        if(box.getMinY()<w.getMinHeight()||box.getMaxY()>=w.getMaxHeight())return false;
        for(int x=(int)Math.floor(box.getMinX());x<=box.getMaxX();x++)
            for(int z=(int)Math.floor(box.getMinZ());z<=box.getMaxZ();z++){
                if(!w.isChunkLoaded(x>>4,z>>4))return false;
                if(grounded){
                    if(l.getBlockY()<=w.getMinHeight())return false;
                    switch(w.getBlockAt(x,l.getBlockY()-1,z).getType()){
                        case STONE,DIRT,GRASS_BLOCK,OBSIDIAN,BEDROCK,COBBLESTONE,DEEPSLATE,NETHERRACK,END_STONE -> {}
                        default -> {return false;}
                    }
                }
                for(int y=(int)Math.floor(box.getMinY());y<=box.getMaxY();y++)
                    if(!w.getBlockAt(x,y,z).getType().isAir())return false;
            }
        return true;
    }
    private Trace snapshot(Trace t){
        Trace copy=new Trace();
        synchronized(t){
            copy.attacks.addAll(t.attacks);copy.frames.addAll(t.frames);copy.latency.addAll(t.latency);
            copy.protocol=t.protocol;copy.errors=t.errors;copy.unmatched=t.unmatched;
        }
        return copy;
    }
    boolean online(){return detach!=null;}
    boolean grouped(UUID id){
        Trace t=traces.get(id);if(t==null)return false;
        synchronized(t){
            long now=System.nanoTime();
            var it=t.frames.descendingIterator();
            if(!it.hasNext())return false;
            var f=it.next();
            for(int i=0;i<5&&now-f.time()<300_000_000L;i++){
                var previous=it.hasNext()?it.next():null;
                if(PrecisionSeries.grouped(f,previous==null?0:previous.time()))return true;
                if(previous==null)break;
                f=previous;
            }
        }
        return false;
    }
    private void evaluate(){
        if(!app.getConfig().getBoolean("diagnostics.reviews",false))return;
        int tick=Bukkit.getCurrentTick();
        traces.forEach((id,t)->{
            Player p=Bukkit.getPlayer(id);
            if(p==null||!app.analysis.healthy(p)||app.manualWeakness.running(p)
                ||tick-reviewed.getOrDefault(id,tick-1200)<1200)return;
            Trace copy=snapshot(t);
            if(copy.errors!=0)return;
            var summary=copy.summary(System.nanoTime());
            String reason=summary.review();
            if(reason.isEmpty())return;
            reviewed.put(id,tick);
            app.notice(p,"Packet observation • "+reason+" • tick "+tick+" • "+summary+
                " • L1 only, check batching, building and protocol translation",true);
        });
    }
    void show(CommandSender s,Player p,String sub,boolean detail){
        if(sub.equals("movement")){
            Air a=air.get(p.getUniqueId());
            if(a!=null)s.sendMessage("Block sweeps "+a.sweeps+" • steps "+a.steps+" • clipped "+a.clipped+" • largest difference "+BehaviourAnalysis.num(a.maxClip)+"m");
            if(a!=null)s.sendMessage(String.format(Locale.ROOT,"Travel • samples=%d last residual=%.3f blocks input fit error=%.3f peak consecutive deviations=%d • context only",a.count,a.error,a.input,a.peak));
            return;
        }
        s.sendMessage(app.monitor.status());
        Trace current=traces.get(p.getUniqueId());
        Trace t=current==null?null:snapshot(current);
        if(sub.equals("client")){
            String brand=Objects.toString(p.getClientBrandName(),"unknown").replaceAll("[^a-zA-Z0-9_. /-]","?");
            s.sendMessage("Reported brand "+brand.substring(0,Math.min(48,brand.length()))+" • protocol "+(t==null?"unknown":t.protocol)+" • unverified, mods cannot be inferred");
            return;
        }
        if(t==null){s.sendMessage("Packet trace offline. Requires compatible GrimAC with bundled PacketEvents.");return;}
        long now=System.nanoTime();
        var stats=t.summary(now);
        s.sendMessage(t.clicks(now));
        s.sendMessage("PacketEvents • "+stats+" • decode errors "+t.errors);
        s.sendMessage("Ping/Pong matched "+t.latency.size()+" • mean RTT "+(t.latency.isEmpty()?"n/a":Math.round(t.latency.stream().mapToLong(Long::longValue).average().orElse(0))+"ms")+" • unmatched "+t.unmatched);
        if(!stats.review().isEmpty())s.sendMessage("Pattern only • "+stats.review()+" • check lag and translation");
        if(detail){
            s.sendMessage("A attack I interact M move W swing P block use U item S slot C click X close D dig ! invalid");
            t.frames.stream().skip(Math.max(0,t.frames.size()-10)).filter(f->now-f.time()<15000000000L)
                .forEach(f->s.sendMessage((now-f.time())/1000000+"ms ago • "+f.order()+" blocked="+f.cancelled()));
        }
    }
}
