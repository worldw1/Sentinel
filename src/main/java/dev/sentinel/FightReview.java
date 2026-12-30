package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;

final class FightReview implements Listener {
    static final List<String> MODES=List.of("deep","rhythm","recovery","hotbar","safeanchor","reaction","accuracy","baseline","lag","silent");
    private final Sentinel app;
    private final Map<UUID,State> states=new HashMap<>();
    private final Map<UUID,Watch> watches=new HashMap<>();
    private static final class Network {
        int count,paused,peak;long total;
        void sample(Player p,boolean clean){count++;total+=p.getPing();peak=Math.max(peak,p.getPing());if(!clean)paused++;}
    }
    private record Watch(UUID target,String mode,int start,int duration,int good,int bad,int skipped,Network network){}
    private record Candidate(String key,FightSeries.Point row){}
    private static final class State {
        final Map<String,FightSeries> series=new LinkedHashMap<>();
        final Map<String,Integer> active=new HashMap<>();
        final List<Candidate> pending=new ArrayList<>();
        int fight,lastCombat,ok,failed,skipped,returnSlot=-1;
        Integer cooldown;
        long blast,damage,hit,change,move,swap,click,transition,firstSlot,webMove;
        long failedCrystal,failedAnchor;
        String previous="",slots="";
        UUID victim,opponent;
        int previousSlot=-1;
    }
    private int min,percent,width;
    FightReview(Sentinel app){this.app=app;}
    void configure(){
        states.clear();watches.clear();
        var c=app.getConfig();
        min=Math.clamp(c.getInt("fight-review.minimum",20),12,140);
        percent=Math.clamp(c.getInt("fight-review.percent",90),75,100);
        width=Math.clamp(c.getInt("fight-review.width-micros",2000),100,5000);
    }
    private boolean enabled(String k){return app.enabled(k)&&!(k.equals("InventoryRhythm")&&app.totems.external());}
    private boolean healthy(Player p){return !p.isDead()&&app.analysis.healthy(p)&&!app.manualWeakness.running(p);}
    private State recent(Player p){
        State s=states.get(p.getUniqueId());
        return s!=null&&s.fight>0&&Bukkit.getCurrentTick()-s.lastCombat<=200?s:null;
    }
    private State engage(Player p,Player other){
        State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
        int t=Bukkit.getCurrentTick();
        if(s.fight==0||t-s.lastCombat>200){
            s.fight++;s.victim=null;s.previous="";s.slots="";s.returnSlot=-1;
            s.failedCrystal=s.failedAnchor=s.blast=s.damage=s.change=s.click=s.firstSlot=s.transition=s.hit=s.swap=s.move=0;
        }
        s.lastCombat=t;s.opponent=other.getUniqueId();return s;
    }
    private void add(State s,String k,String action,long delta){
        if(s==null||!enabled(k)||delta<0||delta>2_000_000_000L||s.pending.size()>=48)return;
        s.pending.add(new Candidate(k,new FightSeries.Point(Bukkit.getCurrentTick(),s.fight,action,delta/1000)));
    }
    private void transition(State s,String kind,long at){
        if(!s.previous.isEmpty()&&!kind.equals(s.previous)&&!kind.equals("apple")&&!kind.equals("pearl"))add(s,"CombatTransitions",s.previous+" to "+kind,at-s.transition);
        s.previous=kind;s.transition=at;
        if(s.damage!=0){if(!kind.equals("apple")&&!kind.equals("pearl"))add(s,"ReactionPrecision",kind,at-s.damage);s.damage=0;}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        if(!(e.getDamager() instanceof Player p)||!(e.getEntity() instanceof Player v)||p==v||e.getFinalDamage()<=0)return;
        long now=System.nanoTime();
        if(healthy(v)){
            State b=engage(v,p);b.damage=now;b.hit=now;
        }
        if(!healthy(p))return;
        State a=engage(p,v);
        if(a.victim!=null&&!a.victim.equals(v.getUniqueId()))a.change=now;
        a.victim=v.getUniqueId();transition(a,"melee",now);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(!e.hasChangedBlock()||e instanceof PlayerTeleportEvent)return;
        State s=recent(e.getPlayer());if(s!=null)s.move=System.nanoTime();
    }
    void crystal(Player p){
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.blast!=0)add(s,"CrystalRhythm","blast interval",now-s.blast);
        if(s.change!=0)add(s,"CrystalMultiTarget","opponent change to blast",now-s.change);
        s.change=0;s.blast=now;
        s.returnSlot=now-s.swap<=1_000_000_000L?s.previousSlot:-1;
        transition(s,"crystal",now);
    }
    void anchor(Player p,long start,long charge,long trigger,long cover,String side){
        State s=recent(p);if(s==null||!healthy(p))return;
        String path=cover==0?"charge-trigger":cover<charge?"cover-charge-trigger":"charge-cover-trigger";
        add(s,"AnchorSequence",path+" charge "+Math.round((charge-start)/5e6)*5+"ms",trigger-start);
        if(cover!=0)add(s,"SafeAnchorAdvanced",side,cover-start);
        transition(s,"anchor",trigger);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void place(EntityPlaceEvent e){
        if(e.getPlayer()!=null&&e.getEntity() instanceof EnderCrystal)attempt(e.getPlayer(),true,e.isCancelled());
    }
    private void attempt(Player p,boolean crystal,boolean denied){
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime(),previous=crystal?s.failedCrystal:s.failedAnchor;
        if(denied)s.failed++;else{
            s.ok++;
            if(previous!=0)add(s,crystal?"CrystalRecovery":"AnchorRecovery","cancel to accepted",now-previous);
        }
        if(crystal)s.failedCrystal=denied?now:0;else s.failedAnchor=denied?now:0;
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void block(BlockPlaceEvent e){
        Block b=e.getBlockPlaced();Player p=e.getPlayer();
        if(b.getType()==Material.RESPAWN_ANCHOR)attempt(p,false,e.isCancelled()||!e.canBuild());
        if(b.getType()!=Material.COBWEB||e.isCancelled()||!e.canBuild())return;
        State s=recent(p);if(s==null||!healthy(p))return;
        Player v=Bukkit.getPlayer(s.opponent);
        if(v==null||v.getWorld()!=b.getWorld()||v.getLocation().distanceSquared(b.getLocation().add(.5,.5,.5))>4)return;
        State other=recent(v);if(other==null||other.move==0||s.webMove==other.move)return;
        s.webMove=other.move;add(s,"AutoWebPrecision","opponent move to web",System.nanoTime()-other.move);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        Player p=e.getPlayer();State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.returnSlot==e.getNewSlot())add(s,"CrystalSwapBack","return after blast",now-s.blast);
        s.returnSlot=-1;s.previousSlot=e.getPreviousSlot();s.swap=now;
        if(s.slots.isEmpty()||now-s.firstSlot>1_000_000_000L){s.slots=""+e.getPreviousSlot();s.firstSlot=now;}
        s.slots+=e.getNewSlot();
        if(s.slots.length()==4){add(s,"HotbarMacro","slots "+s.slots,now-s.firstSlot);s.slots="";}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(app.totems.external()||Panel.isPanel(e.getView())||!(e.getWhoClicked() instanceof Player p)
            ||e.getAction()==InventoryAction.NOTHING)return;
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.click!=0)add(s,"InventoryRhythm",e.getClick().name(),now-s.click);
        s.click=now;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pearl(ProjectileLaunchEvent e){
        if(!(e.getEntity() instanceof EnderPearl pearl)||!(pearl.getShooter() instanceof Player p))return;
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.hit!=0)add(s,"AutoPearlPrecision","damage to pearl",now-s.hit);
        s.hit=0;transition(s,"pearl",now);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void apple(PlayerItemConsumeEvent e){
        if(e.getItem().getType()!=Material.GOLDEN_APPLE&&e.getItem().getType()!=Material.ENCHANTED_GOLDEN_APPLE)return;
        Player p=e.getPlayer();State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.hit!=0)add(s,"AutoGapPrecision","finish at "+Math.round(p.getHealth())+" HP",now-s.hit);
        s.hit=0;
        transition(s,"apple",now);
    }
    private int required(Player p){
        return FightSeries.required(min,app.quality.jitter(p),p.getPing(),Bukkit.getTPS()[0]);
    }
    private static String family(String k){
        if(k.startsWith("Crystal")||k.contains("Anchor")||k.equals("HotbarMacro")||k.equals("CombatTransitions")||k.equals("ReactionPrecision"))return "combat";
        return k.equals("InventoryRhythm")?"inventory":"utility";
    }
    private int groups(State s,int tick){
        s.active.entrySet().removeIf(e->tick-e.getValue()>=1200||!enabled(e.getKey()));
        return FightSeries.groups(s.active.keySet().stream().map(k->Map.entry(family(k),s.active.get(k))).toList());
    }
    void prior(Player p){
        State s=states.get(p.getUniqueId());if(s!=null)s.cooldown=Bukkit.getCurrentTick();
    }
    void tick(int tick){
        boolean external=app.totems.external();
        for(var entry:states.entrySet()){
            State s=entry.getValue();
            if(external){s.click=0;s.series.remove("InventoryRhythm");s.active.remove("InventoryRhythm");}
            if(s.pending.isEmpty())continue;
            Player p=Bukkit.getPlayer(entry.getKey());if(p==null)continue;
            if(!healthy(p)||app.diagnostics.grouped(entry.getKey())){s.skipped+=s.pending.size();s.pending.clear();continue;}
            int minimum=required(p);String alert=null;
            for(var it=s.pending.iterator();it.hasNext();){
                var c=it.next();if(tick-c.row.tick()<2)break;
                it.remove();if(!enabled(c.key))continue;
                var series=s.series.computeIfAbsent(c.key,k->new FightSeries());
                if(!series.add(c.row))continue;
                var r=series.report(tick,12000,minimum,percent,width);
                if(!r.qualifies())continue;
                s.active.put(c.key,tick);
                if(alert==null)alert=c.key+" • "+r.display();
            }
            if(alert!=null&&(s.cooldown==null||tick-s.cooldown>=app.analysis.cooldown)){
                s.cooldown=tick;
                int count=groups(s,tick);
                app.notice(p,alert+" • denied placements "+s.failed+" • "+count+" evidence groups • "+
                    (count>=2?"priority review":"observe")+" • check plugin cancellations and lag",true);
            }
        }
        for(var it=watches.entrySet().iterator();it.hasNext();){
            var e=it.next();Watch w=e.getValue();
            Player subject=Bukkit.getPlayer(w.target);
            if(subject!=null)w.network.sample(subject,healthy(subject)&&!app.diagnostics.grouped(w.target));
            if(tick-w.start<w.duration)continue;
            it.remove();Player staff=Bukkit.getPlayer(e.getKey()),p=Bukkit.getPlayer(w.target);
            if(staff==null||!access(staff))continue;
            if(p==null||!staff.canSee(p)){staff.sendMessage("Observation ended. Target unavailable.");continue;}
            report(staff,p,w);
        }
    }
    private boolean access(CommandSender s){return app.allowed(s,"admin")||s.hasPermission("sentinel.check");}
    private static boolean relevant(String mode,String key){
        return switch(mode){
            case "rhythm" -> key.contains("Rhythm")||key.equals("CombatTransitions");
            case "recovery","accuracy" -> key.endsWith("Recovery");
            case "safeanchor" -> key.contains("Anchor");
            case "hotbar" -> key.equals("HotbarMacro")||key.equals("CrystalSwapBack");
            case "reaction" -> key.endsWith("Precision")||key.equals("CrystalMultiTarget");
            case "lag","baseline" -> false;
            default -> true;
        };
    }
    List<String> lines(Player p,int span,String mode){
        List<String> out=new ArrayList<>();State s=states.get(p.getUniqueId());
        if(s==null)return out;
        int tick=Bukkit.getCurrentTick();
        s.series.forEach((k,v)->{
            if(!enabled(k)||!relevant(mode,k))return;
            var r=v.report(tick,span,required(p),percent,width);
            if(r.count()>0)out.add(k+" • "+r.display());
        });
        return out;
    }
    String verdict(Player p){
        State s=states.get(p.getUniqueId());int n=s==null?0:groups(s,Bukkit.getCurrentTick());
        return (!healthy(p)?"Timing paused":n>=2?"Priority review":n==1?"Observe":"Insufficient active evidence")+" • "+n+" recent groups • no automatic punishment";
    }
    List<String> graph(Player p){
        State s=states.get(p.getUniqueId());List<String> out=new ArrayList<>();
        if(s!=null)s.series.forEach((k,v)->{
            var r=v.report(Bukkit.getCurrentTick(),12000,required(p),percent,width);
            if(enabled(k)&&r.count()>0)out.add(k+" "+r.graph());
        });
        return out;
    }
    private void report(CommandSender staff,Player p,Watch w){
        String mode=w==null?"case":w.mode;
        State s=states.get(p.getUniqueId());
        staff.sendMessage(p.getName()+" • "+mode+" • "+app.quality.describe(p));
        if(s!=null){
            int yes=s.ok-(w==null?0:w.good),no=s.failed-(w==null?0:w.bad);
            staff.sendMessage("Placement events • accepted "+yes+" • denied "+no+" • excluded observations "+(s.skipped-(w==null?0:w.skipped)));
        }
        if(w!=null&&w.network.count>0){
            Network n=w.network;
            staff.sendMessage("Sample ping • mean "+n.total/n.count+"ms • peak "+n.peak+"ms • quality holds "+n.paused+"/"+n.count+" ticks");
        }
        if(mode.equals("lag"))staff.sendMessage("Current extra sample requirement • "+(required(p)-min));
        var list=lines(p,w==null?12000:w.duration,mode);
        list.forEach(staff::sendMessage);
        if(list.isEmpty()&&!mode.equals("lag")&&!mode.equals("baseline"))staff.sendMessage("No eligible observations for this report.");
        if(Set.of("case","deep","silent","baseline").contains(mode))app.precision.lines(p,"patterns").forEach(staff::sendMessage);
        if(w==null)app.recorder.show(p,staff);
        if(w==null)app.data.getStringList(p.getUniqueId()+".snapshots").stream().limit(3).forEach(staff::sendMessage);
        staff.sendMessage("Current priority • "+verdict(p));
    }
    boolean command(CommandSender staff,String sub,String[] args){
        String mode=args.length==3?args[2].toLowerCase(Locale.ROOT):"";
        boolean check=sub.equals("check")&&(MODES.contains(mode)||mode.equals("stop"));
        if(!check&&!Set.of("investigate","verdict","case").contains(sub))return false;
        if(!access(staff)){if(mode.equals("stop"))return false;staff.sendMessage("Requires sentinel.check.");return true;}
        if(args.length!=(check?3:2)){staff.sendMessage("/sentinel "+sub+" <player>");return true;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null||staff instanceof Player viewer&&!viewer.canSee(p)){staff.sendMessage("Choose a visible online player.");return true;}
        if(sub.equals("verdict"))staff.sendMessage(verdict(p));
        else if(sub.equals("case"))report(staff,p,null);
        else if(!(staff instanceof Player viewer))staff.sendMessage("Use an in-game staff account for this observation.");
        else if(sub.equals("investigate"))app.panel.investigate(viewer,p,null);
        else{
            UUID id=viewer.getUniqueId();Watch old=watches.get(id);
            if(mode.equals("stop")){
                if(old==null||!old.target.equals(p.getUniqueId()))return false;
                watches.remove(id);staff.sendMessage("Observation stopped.");return true;
            }
            if(old!=null){staff.sendMessage("An observation is active. Stop it before starting another.");return true;}
            int duration=Set.of("deep","silent").contains(mode)?2400:300;
            State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
            watches.put(id,new Watch(p.getUniqueId(),mode,Bukkit.getCurrentTick(),duration,s.ok,s.failed,s.skipped,new Network()));
            staff.sendMessage("Passive "+mode+" observation for "+p.getName()+" • "+duration+" ticks. /sentinel check "+p.getName()+" stop");
        }
        return true;
    }
    private void clear(Player p){
        UUID id=p.getUniqueId();states.remove(id);
        watches.entrySet().removeIf(e->{
            if(!id.equals(e.getValue().target))return false;
            Player viewer=Bukkit.getPlayer(e.getKey());if(viewer!=null)viewer.sendMessage("Observation interrupted by player reset.");
            return true;
        });
    }
    @EventHandler public void quit(PlayerQuitEvent e){watches.remove(e.getPlayer().getUniqueId());clear(e.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){clear(e.getPlayer());}
    @EventHandler public void death(PlayerDeathEvent e){
        State s=states.get(e.getEntity().getUniqueId());
        if(s!=null){s.pending.clear();s.lastCombat=Bukkit.getCurrentTick()-201;}
    }
}
