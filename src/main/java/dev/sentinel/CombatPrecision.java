package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

final class CombatPrecision implements Listener {
    static final List<String> CRYSTAL=List.of("CrystalPrecision","CrystalChain","CrystalSwitch","CrystalBurstB","CrystalRotation","CrystalTarget","CrystalPredict");
    static final List<String> TOTEM=List.of("TotemPrecision","DoubleHandPrecision","TotemSlot","TotemReaction","TotemSwapBack","InventoryClosePrecision","TotemSequence");
    private final Sentinel app;
    private final Map<UUID,State> players=new HashMap<>();
    private final Map<String,Rule> rules=new HashMap<>();
    private long width;
    record Rule(int min,int percent){}
    record Placement(long at,String slots,String rotation,long chain,long target){}
    record Observation(int tick,long at,String key,long value,String path){}
    static final class Pop {
        int tick,slot,actions;
        long start,first,last,refill,close,back;
        boolean spare,both,returned,closed;
        EquipmentSlot hand;
        String source="",path="";
    }
    static final class State {
        final Map<String,PrecisionSeries> series=new LinkedHashMap<>();
        final Map<UUID,Placement> placed=new LinkedHashMap<>();
        final ArrayDeque<Long> burst=new ArrayDeque<>();
        final List<Observation> queue=new ArrayList<>();
        final Map<String,Integer> signals=new HashMap<>();
        long blast,switched,slotTime,turned;
        Integer review,otherCrystal,otherTotem;
        UUID victim;
        String slots="",rotation="";
        int last,skipped,cycles,pops,alerts;
        int lastTarget;
        Pop pop;
    }
    CombatPrecision(Sentinel app){this.app=app;}
    void configure(){
        shutdown();
        var c=app.getConfig();
        width=Math.clamp(Math.round(c.getDouble("combat-precision.width-ms",.5)*1e6),10000L,5000000L);
        for(String k:CRYSTAL)rule(k,k.equals("CrystalChain")?25:30,90);
        for(String k:TOTEM)rule(k,k.equals("DoubleHandPrecision")?10:15,k.equals("DoubleHandPrecision")?90:85);
    }
    private void rule(String k,int min,int percent){
        var c=app.getConfig();String path="combat-precision."+k+".";
        rules.put(k,new Rule(Math.clamp(c.getInt(path+"minimum",min),10,200),
            Math.clamp(c.getInt(path+"percent",percent),60,100)));
    }
    private boolean ok(Player p){
        return !p.isDead()&&app.analysis.healthy(p)&&!app.manualWeakness.running(p);
    }
    private State state(Player p){
        return players.computeIfAbsent(p.getUniqueId(),id->new State());
    }
    private void add(State s,String key,long ns,String path){
        if(ns<0||s.queue.size()>=48||!app.enabled(key))return;
        s.queue.add(new Observation(Bukkit.getCurrentTick(),System.nanoTime(),key,ns,path));
    }
    private void time(State s,String key,long ns){add(s,key,ns,null);}
    private void pattern(State s,String key,String path){if(!path.isEmpty())add(s,key,0,path);}
    private PrecisionSeries.Result read(String key,PrecisionSeries series,long now){
        Rule r=rules.get(key);return series.report(now,r.min,r.percent,width);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(!e.hasChangedOrientation())return;
        State s=players.get(e.getPlayer().getUniqueId());if(s==null)return;
        int yaw=Math.round(Location.normalizeYaw(e.getTo().getYaw()-e.getFrom().getYaw())*2);
        int pitch=Math.round((e.getTo().getPitch()-e.getFrom().getPitch())*2);
        if(Math.abs(yaw)+Math.abs(pitch)<4)return;
        s.rotation="turn "+yaw/2.0+"/"+pitch/2.0+"deg";s.turned=System.nanoTime();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void target(EntityDamageByEntityEvent e){
        if(!(e.getDamager() instanceof Player p)||!(e.getEntity() instanceof Player v)||
            e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK||!ok(p))return;
        State s=state(p);
        if(s.victim!=null&&!s.victim.equals(v.getUniqueId()))s.switched=Bukkit.getCurrentTick()-s.lastTarget<=100?System.nanoTime():0;
        s.lastTarget=Bukkit.getCurrentTick();
        s.victim=v.getUniqueId();
    }
    void place(Player p,UUID id,long at){
        if(!ok(p))return;
        State s=state(p);
        if(s.placed.size()>=64)s.placed.remove(s.placed.keySet().iterator().next());
        long gap=s.blast!=0&&at-s.blast<=2_000_000_000L?at-s.blast:-1;
        long target=s.switched!=0&&at-s.switched<=2_000_000_000L?at-s.switched:-1;
        s.placed.put(id,new Placement(at,at-s.slotTime<1_000_000_000L?s.slots:"",
            at-s.turned<250_000_000L?s.rotation:"",gap,target));
        s.slots="";s.rotation="";s.blast=0;s.switched=0;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void attempt(PrePlayerAttackEntityEvent e){
        if(!(e.getAttacked() instanceof EnderCrystal c)||!e.willAttack()||!ok(e.getPlayer()))return;
        var s=players.get(e.getPlayer().getUniqueId());if(s==null)return;
        var pl=s.placed.get(c.getUniqueId());
        if(pl!=null)pattern(s,"CrystalPredict",System.nanoTime()-pl.at<=50_000_000L?"fresh":"later");
    }
    void confirmed(Player p,UUID id,long elapsed){
        State s=players.get(p.getUniqueId());if(s==null)return;
        Placement pl=s.placed.remove(id);if(pl==null||!ok(p))return;
        long now=System.nanoTime();s.blast=now;s.cycles++;
        time(s,"CrystalPrecision",elapsed);
        time(s,"CrystalChain",pl.chain);time(s,"CrystalTarget",pl.target);
        pattern(s,"CrystalSwitch",pl.slots);pattern(s,"CrystalRotation",pl.rotation);
        while(!s.burst.isEmpty()&&now-s.burst.peekFirst()>=1_000_000_000L)s.burst.removeFirst();
        if(s.burst.size()>=64)s.burst.removeFirst();
        s.burst.addLast(now);
        pattern(s,"CrystalBurstB",s.burst.size()>=6?"6+/s":"slower");
    }
    void pop(Player p,EquipmentSlot hand){
        if(app.totems.external()||!ok(p)){State old=players.get(p.getUniqueId());if(old!=null)old.pop=null;return;}
        State s=state(p);Pop a=new Pop();s.pop=a;s.pops++;
        a.start=System.nanoTime();a.tick=Bukkit.getCurrentTick();a.hand=hand;
        a.slot=p.getInventory().getHeldItemSlot();
        a.spare=totem(p,hand==EquipmentSlot.HAND?EquipmentSlot.OFF_HAND:EquipmentSlot.HAND);
    }
    private boolean totem(Player p,EquipmentSlot slot){
        return p.getInventory().getItem(slot).getType()==Material.TOTEM_OF_UNDYING;
    }
    private void action(Player p,String code){
        State s=players.get(p.getUniqueId());
        if(s==null||s.pop==null||app.totems.external())return;
        Pop a=s.pop;if(!ok(p)||++a.actions>12){s.pop=null;return;}
        long now=System.nanoTime();
        if(a.first==0){a.first=now;a.source=code;}
        a.last=now;if(a.actions<=6)a.path+=(a.path.isEmpty()?"":">")+code;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        Player p=e.getPlayer();if(!ok(p))return;
        State s=state(p);long now=System.nanoTime();
        if(now-s.slotTime>1_000_000_000L||s.slots.length()>12)s.slots="";
        s.slotTime=now;s.slots+=e.getPreviousSlot()+"-"+e.getNewSlot()+"/";
        action(p,"H"+e.getNewSlot());
        if(s.pop!=null&&s.pop.slot==e.getNewSlot())s.pop.back=System.nanoTime();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(e.getWhoClicked() instanceof Player p&&!Panel.isPanel(e.getView())&&p.getInventory().equals(e.getClickedInventory())
            &&e.getAction()!=InventoryAction.NOTHING)action(p,"C"+e.getSlot());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void swap(PlayerSwapHandItemsEvent e){action(e.getPlayer(),"swap");}
    @EventHandler(priority=EventPriority.MONITOR)
    public void close(InventoryCloseEvent e){
        if(e.getPlayer() instanceof Player p&&!Panel.isPanel(e.getView())){
            State s=players.get(p.getUniqueId());
            if(s!=null&&s.pop!=null&&s.pop.close==0)s.pop.close=System.nanoTime();
        }
    }
    private void observe(Player p,State s,int tick){
        Pop a=s.pop;if(a==null)return;
        if(tick-a.tick>40||app.totems.external()||!ok(p)){s.pop=null;return;}
        if(tick==a.tick||a.first==0)return;
        if(a.refill==0&&totem(p,a.hand)){
            if(System.nanoTime()-a.last>150_000_000L){s.pop=null;return;}
            a.refill=a.last;
            time(s,"TotemPrecision",a.refill-a.start);
            time(s,"TotemReaction",a.first-a.start);
            pattern(s,"TotemSlot",a.source);
            if(a.actions>=2)pattern(s,"TotemSequence",a.path);
        }
        if(a.refill==0)return;
        if(!a.spare&&!a.both&&a.actions>=2&&System.nanoTime()-a.last<=150_000_000L&&totem(p,EquipmentSlot.HAND)&&totem(p,EquipmentSlot.OFF_HAND)){
            a.both=true;time(s,"DoubleHandPrecision",a.last-a.start);
        }
        if(!a.closed&&a.close>=a.refill){a.closed=true;time(s,"InventoryClosePrecision",a.close-a.refill);}
        if(!a.returned&&a.back>a.refill){a.returned=true;time(s,"TotemSwapBack",a.back-a.refill);}
    }
    private boolean active(String key){return app.enabled(key)&&(!TOTEM.contains(key)||!app.totems.external());}
    private String base(UUID id){return id+".precision.";}
    private String baseline(UUID id,String key,PrecisionSeries.Result r){
        String path=base(id)+key;
        long count=app.data.getLong(path+".count");
        if(count<10)return "baseline building";
        double old=app.data.getDouble(path+".mean");
        return String.format(Locale.ROOT,"previous mean %.3fms (%d), change %+.3fms",old,count,r.average()-old);
    }
    private void archive(UUID id,State s){
        long now=System.nanoTime();
        for(var e:s.series.entrySet()){
            String k=e.getKey();
            if(!active(k)||!Set.of("CrystalPrecision","TotemPrecision","DoubleHandPrecision","CrystalChain").contains(k))continue;
            var r=read(k,e.getValue(),now);if(r.count()<3)continue;
            String path=base(id)+k;
            long n=Math.clamp(app.data.getLong(path+".count"),0,1000);
            double mean=(app.data.getDouble(path+".mean")*n+r.average()*r.count())/(n+r.count());
            app.data.set(path+".mean",mean);app.data.set(path+".count",n+r.count());app.dirty=true;
        }
        s.series.clear();s.burst.clear();s.placed.clear();s.pop=null;s.blast=s.switched=0;s.victim=null;
    }
    private int families(State s,int tick){
        s.signals.entrySet().removeIf(e->tick-e.getValue()>=1200||!active(e.getKey()));
        return (int)s.signals.keySet().stream().map(TOTEM::contains).distinct().count();
    }
    void existingReview(Player p,String lower){
        State s=players.get(p.getUniqueId());if(s==null)return;
        if(lower.startsWith("crystal"))s.otherCrystal=Bukkit.getCurrentTick();
        if(lower.startsWith("autototem")||lower.startsWith("doublehand")||lower.startsWith("totem"))s.otherTotem=Bukkit.getCurrentTick();
    }
    void tick(int tick){
        for(var entry:players.entrySet()){
            UUID id=entry.getKey();Player p=Bukkit.getPlayer(id);if(p==null)continue;
            State s=entry.getValue();
            if(app.totems.external()){s.pop=null;s.series.keySet().removeIf(TOTEM::contains);}
            observe(p,s,tick);
            if(!s.queue.isEmpty()&&!ok(p)){s.skipped+=s.queue.size();s.queue.clear();continue;}
            if(s.queue.isEmpty()){
                if(!s.series.isEmpty()&&tick-s.last>300)archive(id,s);
                continue;
            }
            if(tick-s.queue.getFirst().tick<2)continue;
            boolean clean=ok(p)&&!app.diagnostics.grouped(id);
            String trigger=null,details=null;
            for(var it=s.queue.iterator();it.hasNext();){
                var o=it.next();if(tick-o.tick<2)break;it.remove();
                if(!active(o.key))continue;
                if(!clean){s.skipped++;continue;}
                s.last=tick;
                var series=s.series.computeIfAbsent(o.key,k->new PrecisionSeries());
                if(!series.add(o.tick,o.at,o.value,o.path))continue;
                var r=read(o.key,series,o.at);
                if(!r.strong()||"slower".equals(o.path)||"later".equals(o.path))continue;
                if(o.path==null&&o.value>750_000_000L)continue;
                if(o.path!=null)continue;
                s.signals.put(o.key,tick);
                if(trigger==null||o.key.equals("DoubleHandPrecision")){
                    trigger=o.key;details=r.evidence();
                    if(Set.of("CrystalPrecision","TotemPrecision","DoubleHandPrecision","CrystalChain").contains(o.key))
                        details+=" • "+baseline(id,o.key,r);
                }
            }
            int n=families(s,tick);
            if(trigger==null||s.review!=null&&tick-s.review<app.analysis.cooldown)continue;
            Integer prior=TOTEM.contains(trigger)?s.otherTotem:s.otherCrystal;
            if(n==0||prior!=null&&tick-prior<20)continue;
            List<String> context=new ArrayList<>();
            for(String key:TOTEM.contains(trigger)?TOTEM:CRYSTAL){
                if(!active(key)||!s.series.containsKey(key)||!Set.of("CrystalSwitch","CrystalBurstB","CrystalRotation","CrystalPredict","TotemSlot","TotemSequence").contains(key))continue;
                var r=read(key,s.series.get(key),System.nanoTime());
                if(r.strong()&&!r.evidence().startsWith("slower")&&!r.evidence().startsWith("later"))context.add(key);
            }
            if(!context.isEmpty())details+=" • related "+String.join(", ",context);
            s.review=tick;s.alerts++;
            app.notice(p,trigger+" • "+details+" • "+(n==2?"HIGH review":"review")+
                " • prior reviews "+app.data.getInt(id+".requests")+" • server observations only",true);
        }
    }
    String graph(Player p,String key){
        if(!active(key))return "Paused";
        State s=players.get(p.getUniqueId());
        if(s==null||!s.series.containsKey(key))return "Waiting for samples";
        var r=read(key,s.series.get(key),System.nanoTime());
        return CombatLog.bar(r.matches(),r.count());
    }
    List<String> lines(Player p,String filter){
        State s=players.getOrDefault(p.getUniqueId(),new State());
        int n=families(s,Bukkit.getCurrentTick());
        var out=new ArrayList<String>();
        out.add("Precision • "+app.quality.describe(p));
        out.add("Session • cycles "+s.cycles+" • pops "+s.pops+" • excluded observations "+s.skipped+" • reviews "+s.alerts);
        out.add("Recent families "+n+"/2 • "+(n==2?"high review priority":n==1?"watch":"no recent pattern")+" • expires after 60s at 20 TPS");
        if(app.totems.external())out.add("TotemGuard active • Sentinel refill group paused");
        if(filter.equals("session")||filter.equals("risk"))return out;
        long now=System.nanoTime();
        for(var e:s.series.entrySet()){
            String k=e.getKey();
            if(!active(k)||filter.equals("crystal")&&!CRYSTAL.contains(k)||filter.equals("totem")&&!TOTEM.contains(k)
                ||filter.equals("doublehand")&&!k.equals("DoubleHandPrecision"))continue;
            var r=read(k,e.getValue(),now);
            out.add(k+" • "+r.evidence()+(Set.of("CrystalPrecision","TotemPrecision","DoubleHandPrecision","CrystalChain").contains(k)?
                " • "+baseline(p.getUniqueId(),k,r):""));
        }
        if(out.size()==(app.totems.external()?4:3))out.add("Waiting for eligible observations.");
        return out;
    }
    boolean command(CommandSender sender,String sub,String[] args,boolean admin){
        boolean precision=Set.of("crystal","totem").contains(sub)&&args.length==3&&args[2].equalsIgnoreCase("precision");
        if(!precision&&!Set.of("doublehand","patterns","consistency","session","risk").contains(sub))return false;
        if(!admin&&!sender.hasPermission("sentinel.check")){sender.sendMessage("Requires sentinel.check.");return true;}
        if(!precision&&args.length!=2){sender.sendMessage("/sentinel "+sub+" <player>");return true;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null||sender instanceof Player staff&&!staff.canSee(p)){sender.sendMessage("No visible online player.");return true;}
        if(sub.equals("consistency"))app.recorder.show(p,sender);
        lines(p,sub).forEach(sender::sendMessage);return true;
    }
    void shutdown(){players.forEach(this::archive);players.clear();}
    private void reset(Player p){
        State s=players.remove(p.getUniqueId());if(s!=null)archive(p.getUniqueId(),s);
    }
    @EventHandler public void quit(PlayerQuitEvent e){reset(e.getPlayer());}
    @EventHandler public void death(PlayerDeathEvent e){reset(e.getEntity());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){reset(e.getPlayer());}
}
