package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.command.CommandSender;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;

final class SessionReview implements Listener {
    private final Sentinel app;
    private final Map<UUID,State> states=new HashMap<>();
    private final Map<UUID,Long> restricted=new HashMap<>();
    private int min,percent,rate,minutes;
    private boolean bans;
    private static final class State {
        final Set<String> changed=new HashSet<>();
        final BurstWindow zero=new BurstWindow(),anchorZero=new BurstWindow();
        final Map<String,LongPattern> patterns=new TreeMap<>();
        final Map<String,Integer> cooldown=new HashMap<>(),bursts=new HashMap<>();
        final ArrayDeque<String> log=new ArrayDeque<>();
        final ArrayDeque<Long> places=new ArrayDeque<>();
        final Map<String,Integer> tick=new HashMap<>();
        int peak;
        Integer damage,anchorTick,cover;
        Location anchor;
        long anchorTime;
    }
    SessionReview(Sentinel app){this.app=app;}
    void flush(){
        states.forEach(this::store);
        restricted.values().removeIf(t->t<=System.currentTimeMillis());
    }
    private void store(UUID id,State s){
        for(String key:s.changed){
            app.data.set(id+".longReview."+key,s.patterns.get(key).save());
            app.dirty=true;
        }
        s.changed.clear();
    }
    private void remove(UUID id){
        State s=states.remove(id);
        if(s!=null)store(id,s);
    }
    void configure(){
        flush();
        states.clear();
        var c=app.getConfig();
        min=Math.clamp(c.getInt("long-review.minimum",15),10,200);
        percent=Math.clamp(c.getInt("long-review.percent",95),85,100);
        rate=Math.clamp(c.getInt("long-review.placements",20),12,60);
        minutes=Math.clamp(c.getInt("long-review.ban-minutes",15),1,60);
        bans=c.getBoolean("long-review.auto-tempban",false);
    }
    private State get(Player p){
        if(p==null||p.isDead()||!app.analysis.healthy(p)||app.manualWeakness.running(p))return null;
        return states.computeIfAbsent(p.getUniqueId(),id->new State());
    }
    private void log(State s,String text){
        if(s.log.size()>=32)s.log.removeFirst();
        s.log.addLast(Bukkit.getCurrentTick()+"t "+text);
    }
    private void alert(Player p,State s,String key,String text){
        int t=Bukkit.getCurrentTick();
        Integer last=s.cooldown.get(key);
        if(last!=null&&t-last<app.analysis.cooldown)return;
        s.cooldown.put(key,t);
        app.notice(p,key+" • "+text,true);
    }
    private String path(Player p,String key){return p.getUniqueId()+".longReview."+key;}
    private LongPattern pattern(Player p,State s,String key,long now){
        return s.patterns.computeIfAbsent(key,k->new LongPattern(k.equals("AnchorLong")?3:1,app.data.getStringList(path(p,k)),now));
    }
    private static final List<String> keys=List.of("AnchorLong","CrystalZero","FastPlace","SafeAnchor","JumpReset");
    private void record(Player p,State s,String key,int signature,String detail){
        if(!app.enabled(key))return;
        int t=Bukkit.getCurrentTick();
        if(Objects.equals(s.tick.put(key,t),t))return;
        long now=System.currentTimeMillis();
        LongPattern a=pattern(p,s,key,now);
        a.add(now,signature);
        s.changed.add(key);
        log(s,key+" "+detail);
        LongPattern.Result r=a.result(now,min,percent);
        if(signature==0||signature!=r.signature())return;
        if(r.strong())alert(p,s,key,r.summary()+" • "+detail);
        if(!key.equals("AnchorLong")&&!key.equals("CrystalZero"))return;
        if(!r.strong()||!app.enabled("CombinedMacro"))return;
        String other=key.equals("AnchorLong")?"CrystalZero":"AnchorLong";
        if(!app.enabled(other)||!app.enabled("CrystalBurst")||!app.enabled("AnchorBurst"))return;
        var second=pattern(p,s,other,now).result(now,min,percent);
        if(!LongPattern.combined(r,second,
            s.bursts.get("CrystalBurst"),s.bursts.get("AnchorBurst"),t))return;
        var anchor=key.equals("AnchorLong")?r:second;
        var crystal=key.equals("CrystalZero")?r:second;
        alert(p,s,"CombinedMacro","anchor "+anchor.signature()+"t "+anchor.summary()+" • crystal <1 ms "+crystal.summary()+" • both bursts within 1200t");
        if(!LongPattern.mayBan(bans,Bukkit.getOnlineMode(),p.isOp()||p.hasPermission("sentinel.exempt.auto"),
            now,app.data.getLong(path(p,"lastBan"))))return;
        app.data.set(path(p,"lastBan"),now);app.dirty=true;
        UUID id=p.getUniqueId();
        Bukkit.getScheduler().runTask(app,()->{
            if(!bans||!app.enabled("CombinedMacro")||!p.isOnline()||p.isOp()||p.hasPermission("sentinel.exempt.auto")||states.get(id)!=s||get(p)==null)return;
            app.notice(p,"CombinedMacro • temporary ban requested for "+minutes+" minutes",true);
            p.ban("Repeated combat automation signals. Contact staff for review.",java.time.Duration.ofMinutes(minutes),"Sentinel",true);
        });
    }
    void burst(Player p,String key){
        State s=get(p);if(s!=null)s.bursts.put(key,Bukkit.getCurrentTick());
    }
    void crystal(Player p,long nanos){
        State s=get(p);if(s==null||nanos<0)return;
        if(app.enabled("CrystalZero")&&s.zero.add(Bukkit.getCurrentTick(),nanos<1000000L,4,40))
            alert(p,s,"CrystalZero",String.format(Locale.ROOT,"%.3f ms • two sub-ms bursts • counted in last 40t %s",nanos/1e6,s.zero.share()));
        record(p,s,"CrystalZero",nanos<1000000L?1:0,String.format(Locale.ROOT,"%.3f ms own place to hit",nanos/1e6));
    }
    void placed(Player p,Location at,boolean anchor){
        State s=get(p);if(s==null)return;
        long now=System.nanoTime();int t=Bukkit.getCurrentTick();
        if(anchor){s.anchor=at;s.anchorTick=t;s.anchorTime=now;s.cover=null;}
        else if(at!=null&&s.anchor!=null&&t-s.anchorTick<=5&&s.anchor.getWorld()==at.getWorld()&&at.distanceSquared(s.anchor)==1)s.cover=t;
        if(!app.enabled("FastPlace"))return;
        while(!s.places.isEmpty()&&now-s.places.peekFirst()>=1000000000L)s.places.removeFirst();
        if(s.places.size()>=128)s.places.removeFirst();
        s.places.addLast(now);
        int n=s.places.size();s.peak=Math.max(s.peak,n);
        if(n>=rate&&t-s.tick.getOrDefault("rate",t-20)>=20){
            s.tick.put("rate",t);
            int runs=s.tick.getOrDefault("runs",0);
            if(t-s.tick.getOrDefault("previous",t)>100)runs=0;
            s.tick.put("previous",t);s.tick.put("runs",runs+1);
            if(runs>=2){alert(p,s,"FastPlace",n+" placements/s • peak "+s.peak+"/s • 3 rate samples at or above "+rate+"/s");s.tick.put("runs",0);}
        }
        record(p,s,"FastPlace",n>=rate?1:0,n+" placements/s");
    }
    void anchor(Player p,Location at,int ticks){
        State s=get(p);if(s==null||!at.equals(s.anchor)||Bukkit.getCurrentTick()-s.anchorTick+1!=ticks)return;
        long elapsed=System.nanoTime()-s.anchorTime;
        boolean cover=s.cover!=null&&ticks<=5;
        s.anchor=null;
        if(app.enabled("AnchorLong")&&s.anchorZero.add(Bukkit.getCurrentTick(),elapsed>=0&&elapsed<1000000L,3,60))
            alert(p,s,"AnchorLong",String.format(Locale.ROOT,"%.3f ms • two sub-ms bursts • counted in last 60t %s",elapsed/1e6,s.anchorZero.share()));
        record(p,s,"AnchorLong",ticks>=1&&ticks<=3?ticks:0,ticks+"t "+String.format(Locale.ROOT,"%.1f ms",elapsed/1e6));
        record(p,s,"SafeAnchor",cover?1:0,cover?"adjacent block before blast":"no fast adjacent block");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void block(BlockPlaceEvent e){
        if(e.canBuild())placed(e.getPlayer(),e.getBlockPlaced().getLocation(),e.getBlockPlaced().getType()==Material.RESPAWN_ANCHOR);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void crystalPlace(EntityPlaceEvent e){
        if(!(e.getEntity() instanceof EnderCrystal)||e.getPlayer()==null)return;
        State s=get(e.getPlayer());if(s==null)return;
        Location l=e.getEntity().getLocation();
        placed(e.getPlayer(),null,false);
        Location eye=e.getPlayer().getEyeLocation();
        var vector=l.clone().subtract(0,0.5,0).toVector().subtract(eye.toVector());
        if(vector.lengthSquared()>0.0001)
            log(s,String.format(Locale.ROOT,"crystal base %.1f° from view, %.2f blocks",Math.toDegrees(eye.getDirection().angle(vector)),vector.length()));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e){
        if(!(e.getEntity() instanceof Player p)||!(e.getDamager() instanceof Player)||e.getFinalDamage()<=0)return;
        State s=get(p);if(s!=null)s.damage=Bukkit.getCurrentTick();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void jump(PlayerJumpEvent e){
        Player p=e.getPlayer();State s=get(p);if(s==null||s.damage==null)return;
        int gap=Bukkit.getCurrentTick()-s.damage;s.damage=null;
        if(gap>=0&&gap<=12)record(p,s,"JumpReset",gap<=1?1:0,gap+"t after PvP damage, context only");
    }
    void context(Player p,String text){State s=get(p);if(s!=null)log(s,text);}
    void velocity(Player p,String name){
        State s=get(p);if(s==null)return;
        log(s,"Grim "+name+" • "+app.combat.context(p));
    }
    private boolean blocked(Player p){
        Long until=restricted.get(p.getUniqueId());return until!=null&&until>System.currentTimeMillis();
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void blockRestricted(BlockPlaceEvent e){
        if(e.getBlockPlaced().getType()==Material.RESPAWN_ANCHOR&&blocked(e.getPlayer()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void crystalRestricted(EntityPlaceEvent e){
        if(e.getEntity() instanceof EnderCrystal&&e.getPlayer()!=null&&blocked(e.getPlayer()))e.setCancelled(true);
    }
    boolean command(CommandSender sender,String sub,String[] args,boolean admin){
        if(!Set.of("profile","replay","restrict","release").contains(sub))return false;
        boolean action=sub.equals("restrict")||sub.equals("release");
        if(!admin&&(action||!sender.hasPermission("sentinel.check"))){sender.sendMessage("Staff permission required.");return true;}
        Player p=args.length>=2?Bukkit.getPlayerExact(args[1]):null;
        if(p==null||(sender instanceof Player v&&!v.canSee(p))){sender.sendMessage("Choose a visible online player.");return true;}
        if(action){
            if(sub.equals("restrict")){
                if(args.length!=3||!args[2].equalsIgnoreCase("confirm")){sender.sendMessage("After review: /sentinel restrict "+p.getName()+" confirm");return true;}
                restricted.put(p.getUniqueId(),System.currentTimeMillis()+60000);
            }else restricted.remove(p.getUniqueId());
            String msg=blocked(p)?"Crystal and anchor placements paused for 60 seconds.":"Placement restriction cleared.";
            sender.sendMessage(msg);p.sendMessage(msg);app.getLogger().info(sender.getName()+" -> "+p.getName()+" "+msg);return true;
        }
        State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
        if(sub.equals("replay")){
            if(s.log.isEmpty())sender.sendMessage("No recent eligible combat events.");
            for(String row:s.log)sender.sendMessage(p.getName()+" • "+row);
        }else{
            sender.sendMessage(p.getName()+" • peak placements/s "+s.peak+" • "+app.quality.describe(p));
            long now=System.currentTimeMillis();
            for(String key:keys){
                var r=pattern(p,s,key,now).result(now,min,percent);
                sender.sendMessage(key+" "+r.summary()+(key.equals("AnchorLong")&&r.hits()>0?" at "+r.signature()+"t":""));
            }
        }
        return true;
    }
    @EventHandler public void quit(PlayerQuitEvent e){remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){remove(e.getEntity().getUniqueId());}
    @EventHandler(ignoreCancelled=true) public void teleport(PlayerTeleportEvent e){remove(e.getPlayer().getUniqueId());}
}
