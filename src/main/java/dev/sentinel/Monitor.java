package dev.sentinel;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.potion.PotionEffectType;
import java.util.*;
import java.util.concurrent.*;

final class Monitor implements Listener {
    private final Sentinel plugin;
    private final Map<UUID,FlightWindow> windows=new HashMap<>();
    private final Map<UUID,Integer> grace=new HashMap<>();
    private final Map<UUID,Watch> watches=new HashMap<>();
    private final Set<UUID> observed=ConcurrentHashMap.newKeySet();
    private final ArrayBlockingQueue<Signal> queue=new ArrayBlockingQueue<>(4096);
    private record Signal(UUID id,String name,int tick) {}
    private volatile int clock;
    private int target, span;
    private boolean kick, connected;
    static class Watch {
        final String mode;
        final int start;
        int swings,hits,clicks,swaps,air,streak,longest,flags;
        final Map<String,Integer> breakdown=new TreeMap<>();
        double rise,fall,travel,anchorTotal,crystalTotal,rotation;
        int anchors,crystals,turns,repeat,lastTurn=-1;
        Location last;
        Watch(String mode,int start) {this.mode=mode;this.start=start;}
    }
    Monitor(Sentinel plugin) { this.plugin=plugin; }
    void configure() {
        var cfg=plugin.getConfig();
        int configured=cfg.getInt("flight.threshold",50);
        int seconds=cfg.getInt("flight.window-seconds",15);
        if(seconds<3 || seconds>120 || configured<10 || configured>seconds*20) throw new IllegalArgumentException();
        target=configured;
        span=seconds*20;
        kick=cfg.getBoolean("flight.kick",false);
        windows.clear();
        queue.clear();
    }
    void start() {
        var manager=Bukkit.getPluginManager();
        manager.registerEvents(this,plugin);
        if(manager.isPluginEnabled("GrimAC")) {
            try {
                manager.registerEvents(new GrimEvents(this),plugin);
                connected=true;
            } catch (LinkageError | RuntimeException e) {
                plugin.getLogger().warning("Grim event bridge unavailable. Flight kicks disabled.");
            }
        }
        plugin.getLogger().info(status());
    }
    String status() {
        return "Grim events "+(connected && Bukkit.getPluginManager().isPluginEnabled("GrimAC")?"ON":"OFF")+
            " | airborne Simulation "+target+" in "+span/20+"s | policy "+(kick?"kick":"review");
    }
    // Called from Grim packet threads. No access to Bukkit players or worlds here.
    void flag(UUID id,String check) {
        if ("Simulation".equalsIgnoreCase(check) || knockback(check) || observed.contains(id))
            queue.offer(new Signal(id,check,clock));
    }
    private static boolean knockback(String name){
        if(name==null)return false;
        String key=name.toLowerCase(Locale.ROOT);
        return key.contains("knockback")||key.contains("velocity")||key.contains("antikb");
    }
    private boolean eligible(Player p,int now) {
        return plugin.quality.reason(p).isEmpty() && p.getGameMode()==GameMode.SURVIVAL && !p.isDead() && !p.isOp()
            && !p.hasPermission("sentinel.exempt.flight") && !p.getAllowFlight() && !p.isFlying()
            && !p.isOnGround() && !p.isGliding() && !p.isRiptiding() && !p.isInsideVehicle()
            && !p.isInWater() && !p.isInLava() && !p.isClimbing()
            && !p.hasPotionEffect(PotionEffectType.LEVITATION) && !p.hasPotionEffect(PotionEffectType.SLOW_FALLING)
            && p.getPing()>=0 && p.getPing()<=180 && Bukkit.getTPS()[0]>=18.5
            && now-grace.getOrDefault(p.getUniqueId(),now-100)>=60;
    }
    void tick(int now) {
        clock=now;
        watches.entrySet().removeIf(entry -> {
            Player p=Bukkit.getPlayer(entry.getKey());
            Watch w=entry.getValue();
            if(p!=null) sample(p,w);
            if(p!=null && now-w.start<(w.mode.equals("full")?1200:300)) return false;
            if(p!=null) finish(p,w);
            observed.remove(entry.getKey());
            return true;
        });
        windows.entrySet().removeIf(entry -> {
            Player p=Bukkit.getPlayer(entry.getKey());
            return p==null || !eligible(p,now) || entry.getValue().size(now,span)==0;
        });
        Set<UUID> seen=new HashSet<>();
        for(int i=0;i<4096;i++) {
            Signal signal=queue.poll();
            if(signal==null) break;
            if(now-signal.tick()>2) continue;
            UUID id=signal.id();
            if(knockback(signal.name()))plugin.sessions.velocity(Bukkit.getPlayer(id),signal.name());
            Watch watch=watches.get(id);
            if(watch!=null) {
                watch.flags++;
                watch.breakdown.merge(signal.name(),1,Integer::sum);
            }
            if(!"Simulation".equalsIgnoreCase(signal.name()) || !seen.add(id)) continue;
            Player p=Bukkit.getPlayer(id);
            if(p==null || !eligible(p,now)) continue;
            FlightWindow window=windows.computeIfAbsent(id,k->new FlightWindow());
            if(window.record(now,span,target)) {
                reset(p);
                boolean enforce=kick && Bukkit.getPluginManager().isPluginEnabled("GrimAC");
                if(!enforce) plugin.getLogger().info("Airborne threshold observed for "+p.getName()+"; staff alerts owned by Grim routing.");
                if(enforce) plugin.notice(p,"Airborne Simulation | "+target+" flagged ticks in "+span/20+"s | "+
                    (enforce?"kick requested":"review only"),true);
                if(enforce && p.isOnline())
                    p.kick(net.kyori.adventure.text.Component.text("Repeated airborne movement violations. Please reconnect or contact staff."));
            }
        }
    }
    void clear(UUID id){windows.remove(id);}
    void action(Player p,String name,double value){
        Watch w=watches.get(p.getUniqueId());
        if(w==null)return;
        if(name.equals("anchor")){w.anchors++;w.anchorTotal+=value;}
        else {w.crystals++;w.crystalTotal+=value;}
    }
    private void sample(Player p,Watch w) {
        Location current=p.getLocation();
        if(w.last!=null && w.last.getWorld()==current.getWorld()) {
            int turn=Math.round(10*Math.abs(Location.normalizeYaw(current.getYaw()-w.last.getYaw())));
            if(turn>0){
                w.turns++; w.rotation+=turn/10.0;
                if(w.lastTurn==turn)w.repeat++;
                w.lastTurn=turn;
            }
            double dy=current.getY()-w.last.getY();
            w.rise=Math.max(w.rise,dy); w.fall=Math.min(w.fall,dy);
            w.travel+=Math.hypot(current.getX()-w.last.getX(),current.getZ()-w.last.getZ());
        }
        w.last=current;
        if(p.isOnGround()) w.streak=0;
        else { w.air++; w.longest=Math.max(w.longest,++w.streak); }
    }
    private void finish(Player p,Watch w) {
        String message="Manual "+w.mode+" • "+(w.mode.equals("full")?1200:300)+" ticks";
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("movement"))
            message+=String.format(Locale.ROOT," | air %d, longest %dt, vertical %.2f to %.2f, horizontal %.1f",w.air,w.longest,w.fall,w.rise,w.travel);
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("combat"))
            message+=" | swings "+w.swings+", hits "+w.hits+plugin.combat.context(p);
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("inventory"))
            message+=" | inventory clicks "+w.clicks+", slot changes "+w.swaps;
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("crystal"))
            message+=" | crystals "+w.crystals+(w.crystals==0?"":String.format(Locale.ROOT," mean %.2f ms",w.crystalTotal/w.crystals));
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("anchor"))
            message+=" | anchors "+w.anchors+(w.anchors==0?"":String.format(Locale.ROOT," mean %.2f ticks",w.anchorTotal/w.anchors));
        if((w.mode.equals("all")||w.mode.equals("full")) || w.mode.equals("aim"))
            message+=String.format(Locale.ROOT," | turns %d mean %.1f° repeated %d",w.turns,w.rotation/Math.max(1,w.turns),w.repeat);
        message+=" | Grim flags "+(connected?Integer.toString(w.flags):"unavailable");
        if (!w.breakdown.isEmpty()) {
            String top=w.breakdown.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
                    .limit(4).map(e->e.getKey()+" ×"+e.getValue()).collect(java.util.stream.Collectors.joining(", "));
            message+=" | "+top;
        }
        plugin.report(p,message);
    }
    String watch(Player p,String mode) {
        if(p==null) return "Choose an online player.";
        UUID id=p.getUniqueId();
        if(mode.equals("stop")) {
            observed.remove(id);
            return watches.remove(id)==null?"No active sample.":"Sample stopped.";
        }
        if(!List.of("movement","combat","inventory","packets","crystal","anchor","aim","all","full").contains(mode)) return "Choose movement, combat, inventory, packets, crystal, anchor, aim, all or stop.";
        if(watches.putIfAbsent(id,new Watch(mode,Bukkit.getCurrentTick()))!=null) return "Already sampling this player.";
        observed.add(id);
        return "Sampling "+p.getName()+" • "+mode+" for "+(mode.equals("full")?1200:300)+" ticks. See staff chat or console.";
    }
    String progress(Player p) {
        FlightWindow w=windows.get(p.getUniqueId());
        return "Airborne Simulation "+(w==null?0:w.size(clock,span))+"/"+target+" | "+status();
    }
    private void reset(Player p) {
        windows.remove(p.getUniqueId());
        grace.put(p.getUniqueId(),Bukkit.getCurrentTick());
    }
    @EventHandler public void join(PlayerJoinEvent e){reset(e.getPlayer());}
    @EventHandler public void respawn(PlayerRespawnEvent e){reset(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){
        reset(e.getPlayer());
        Watch w=watches.get(e.getPlayer().getUniqueId());
        if(w!=null) w.last=null;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void velocity(PlayerVelocityEvent e){reset(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){
        UUID id=e.getPlayer().getUniqueId();
        windows.remove(id);grace.remove(id);watches.remove(id);observed.remove(id);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void swing(PlayerAnimationEvent e){
        Watch w=watches.get(e.getPlayer().getUniqueId());
        if(w!=null && e.getAnimationType()==PlayerAnimationType.ARM_SWING) w.swings++;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        if(e.getDamager() instanceof Player p && e.getEntity() instanceof Player && e.getCause()==EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            Watch w=watches.get(p.getUniqueId()); if(w!=null) w.hits++;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){Watch w=watches.get(e.getWhoClicked().getUniqueId());if(w!=null) w.clicks++;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){Watch w=watches.get(e.getPlayer().getUniqueId());if(w!=null) w.swaps++;}
}
