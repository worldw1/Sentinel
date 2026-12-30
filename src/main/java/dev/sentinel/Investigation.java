package dev.sentinel;

import java.util.*;
import java.time.Instant;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.block.*;
import org.bukkit.event.inventory.*;
import org.bukkit.util.Vector;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

final class Investigation implements Listener {
    private final Sentinel app;
    private int window,minimum,lines;
    private final Map<UUID,State> states=new HashMap<>();
    private static final Set<String> commands=Set.of("mining","client","combat","crystal","anchor","totem","clicks","cps","packets","timing","network","rotation","aim","reach","movement","velocity","inventory","violations","debug","history","coverage");
    private record Row(int tick,long nanos,String category,String action,String text,boolean healthy,double value){}
    private record Pair(int tick,double turn,double target,double error){}
    private static final class State {
        final Deque<Row> rows=new ArrayDeque<>();
        final Deque<Pair> pairs=new ArrayDeque<>();
        final Map<String,Integer> signals=new TreeMap<>();
        final Deque<Integer> encounters=new ArrayDeque<>();
        UUID target;Vector look,bearing;
        Integer debug,lastHit,lastMove;
        int lastPair,activeHits,switches;
        double sumError;
        Location mining;
        float progress;
        int start;
        Material block,tool;
        int lastSelect,consumeStart;
        Material consuming;
        boolean selected;
        final Deque<Integer> criticals=new ArrayDeque<>();
        final Deque<Integer> misses=new ArrayDeque<>();
    }
    Investigation(Sentinel app){this.app=app;}
    void configure(){
        flush();states.clear();
        var c=app.getConfig();
        window=Math.clamp(c.getInt("investigation.window-seconds",120),10,600)*20;
        minimum=Math.clamp(c.getInt("investigation.minimum",20),8,200);
        lines=Math.clamp(c.getInt("investigation.lines",6),1,20);
    }
    private State state(Player p){
        State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
        int t=Bukkit.getCurrentTick();
        while(!s.rows.isEmpty()&&t-s.rows.getFirst().tick>=window)s.rows.removeFirst();
        while(!s.pairs.isEmpty()&&t-s.pairs.getFirst().tick>=window)s.pairs.removeFirst();
        while(!s.encounters.isEmpty()&&t-s.encounters.getFirst()>=window)s.encounters.removeFirst();
        s.signals.values().removeIf(x->t-x>=window);
        if(s.debug!=null&&t-s.debug>=1200)s.debug=null;
        return s;
    }
    private void row(Player p,String cat,String action,String text,double value){
        State s=state(p);
        if(!cat.equals("movement")&&!cat.equals("geometry"))app.desk.record(p,cat+" "+action+" • "+text);
        if(s.rows.size()>=512)s.rows.removeFirst();
        s.rows.addLast(new Row(Bukkit.getCurrentTick(),System.nanoTime(),cat,action,text,app.analysis.healthy(p)&&!app.manualWeakness.running(p),value));
    }
    void event(Player p,String cat,String text){if(p!=null)row(p,cat,cat,text,0);}
    @EventHandler(priority=EventPriority.MONITOR)
    public void swing(PlayerAnimationEvent e){
        if(e.getAnimationType()==PlayerAnimationType.ARM_SWING)event(e.getPlayer(),"swing",e.isCancelled()?"cancelled":"animation");
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void pre(PrePlayerAttackEntityEvent e){
        Player p=e.getPlayer();
        boolean rejected=e.isCancelled()||!e.willAttack();
        row(p,"attack",rejected?"denied":"attempt",e.getAttacked().getType()+" "+(rejected?"blocked or ineligible":"attempt"),0);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void damage(EntityDamageByEntityEvent e){
        if(e.getEntity() instanceof Player v&&!e.isCancelled())
            event(v,"damage",e.getCause()+" final HP "+BehaviourAnalysis.num(e.getFinalDamage()));
        if(!(e.getDamager() instanceof Player p)||e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK)return;
        Entity target=e.getEntity();
        if(e.isCancelled()){event(p,"cancelled","damage cancelled by server or plugin");return;}
        if(!(target instanceof Player victim))return;
        State s=state(p);int now=Bukkit.getCurrentTick();
        boolean gap=s.lastHit==null||now-s.lastHit>100;
        if(gap){
            archive(p,s);
            if(s.encounters.size()>=32)s.encounters.removeFirst();
            s.encounters.addLast(now);
        }
        var eye=p.getEyeLocation();Vector look=eye.getDirection(),bearing=victim.getEyeLocation().toVector().subtract(eye.toVector());
        if(bearing.lengthSquared()<1e-8)return;
        bearing.normalize();
        boolean same=!gap&&victim.getUniqueId().equals(s.target);
        double error=Math.toDegrees(look.angle(bearing));
        s.activeHits++;s.sumError+=error;if(!gap&&!same)s.switches++;
        if(same&&s.lastPair!=now&&app.analysis.healthy(p)&&!app.manualWeakness.running(p)){
            if(s.pairs.size()>=128)s.pairs.removeFirst();
            s.pairs.addLast(new Pair(now,Math.toDegrees(s.look.angle(look)),Math.toDegrees(s.bearing.angle(bearing)),error));
            s.lastPair=now;
        }
        s.target=victim.getUniqueId();s.look=look;s.bearing=bearing;s.lastHit=now;
        var box=victim.getBoundingBox();
        var origin=eye.toVector();
        double nearest=origin.distance(new Vector(Math.clamp(origin.getX(),box.getMinX(),box.getMaxX()),
            Math.clamp(origin.getY(),box.getMinY(),box.getMaxY()),Math.clamp(origin.getZ(),box.getMinZ(),box.getMaxZ())));
        var range=p.getAttribute(org.bukkit.attribute.Attribute.ENTITY_INTERACTION_RANGE);
        double limit=range==null?3:range.getValue();
        boolean intersects=box.contains(origin)||box.expand(.1).rayTrace(origin,look,limit+.1)!=null;
        boolean crit=e.isCritical();
        if(app.analysis.healthy(p)&&!app.manualWeakness.running(p)){
            if(s.criticals.size()>=64){s.criticals.removeFirst();s.misses.removeFirst();}
            s.criticals.add(crit?1:0);s.misses.add(intersects?0:1);
        }
        row(p,"geometry","ray",String.format(Locale.ROOT,"nearest %.2fm range %.2fm current ray=%s critical=%s fall=%.2f",
            nearest,limit,intersects,crit,p.getFallDistance())+" • "+(app.analysis.healthy(p)?
            app.diagnostics.rewind.describe(p,victim,origin,look,limit):"rewind paused"),nearest);
        row(p,"hit",gap?"acquire":same?"track":"switch",String.format(Locale.ROOT,
            "%s eye error %.1f° distance %.2fm cooldown %.2f %s sprint=%s shield=%s",gap?"acquire":same?"track":"switch",error,
            eye.distance(victim.getEyeLocation()),p.getAttackCooldown(),p.getInventory().getItemInMainHand().getType(),p.isSprinting(),victim.isBlocking()),error);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void place(EntityPlaceEvent e){
        if(e.getPlayer()==null||!(e.getEntity() instanceof EnderCrystal c))return;
        Material base=c.getLocation().subtract(0,1,0).getBlock().getType();
        row(e.getPlayer(),"crystal",e.isCancelled()?"blocked":"place","support "+base+" "+(e.isCancelled()?"cancelled":base==Material.OBSIDIAN||base==Material.BEDROCK?"expected":"check custom rules"),0);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void block(BlockPlaceEvent e){
        if(!e.canBuild())return;
        Material m=e.getBlockPlaced().getType();
        event(e.getPlayer(),m==Material.RESPAWN_ANCHOR?"anchor":"block","placed "+m+" against "+e.getBlockAgainst().getType());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void startMine(BlockDamageEvent e){
        Player p=e.getPlayer();State s=state(p);
        s.mining=e.getBlock().getLocation();s.start=Bukkit.getCurrentTick();
        s.progress=e.getBlock().getBreakSpeed(p);s.block=e.getBlock().getType();
        s.tool=p.getInventory().getItemInMainHand().getType();
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void abortMine(BlockDamageAbortEvent e){state(e.getPlayer()).mining=null;}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mine(BlockBreakEvent e){
        Player p=e.getPlayer();State s=state(p);var b=e.getBlock();
        int ticks=Bukkit.getCurrentTick()-s.start+1;
        boolean stable=b.getLocation().equals(s.mining)&&s.block==b.getType()&&ticks>0&&ticks<=400
            &&s.tool==p.getInventory().getItemInMainHand().getType()&&s.progress>0&&s.progress==b.getBreakSpeed(p);
        s.mining=null;
        int expected=stable?(int)Math.ceil(1.0/s.progress):0;
        row(p,"block",stable&&ticks+2<expected?"early":"break","broke "+b.getType()+
            (stable?" observed "+ticks+"t estimate "+expected+"t "+s.tool:" unpaired or changed conditions"),ticks);
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void click(InventoryClickEvent e){
        if(e.getWhoClicked() instanceof Player p&&!Panel.isPanel(e.getView()))
            row(p,"inventory",e.getAction().name(),e.getAction()+" slot "+e.getRawSlot()+" cancelled="+e.isCancelled(),0);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void swap(PlayerSwapHandItemsEvent e){event(e.getPlayer(),"inventory","hand swap");}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void select(PlayerItemHeldEvent e){
        State s=state(e.getPlayer());s.selected=true;s.lastSelect=Bukkit.getCurrentTick();s.consuming=null;
        event(e.getPlayer(),"inventory","hotbar "+e.getPreviousSlot()+" to "+e.getNewSlot());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void use(PlayerInteractEvent e){
        if(!e.getAction().isRightClick()||e.getItem()==null)return;
        Material m=e.getItem().getType();
        if(!m.isEdible()&&m!=Material.POTION&&m!=Material.MILK_BUCKET)return;
        State s=state(e.getPlayer());s.consuming=m;s.consumeStart=Bukkit.getCurrentTick();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void food(PlayerItemConsumeEvent e){
        State s=state(e.getPlayer());int ticks=Bukkit.getCurrentTick()-s.consumeStart;
        String label=s.consuming==e.getItem().getType()&&ticks>=0&&ticks<=80?" last use to finish "+ticks+"t":" unpaired";
        event(e.getPlayer(),"inventory","consumed "+e.getItem().getType()+label);s.consuming=null;
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void equip(com.destroystokyo.paper.event.player.PlayerArmorChangeEvent e){
        State s=state(e.getPlayer());int ticks=Bukkit.getCurrentTick()-s.lastSelect;
        event(e.getPlayer(),"inventory","equipment "+e.getSlotType()+" to "+e.getNewItem().getType()+
            (s.selected&&ticks>=0&&ticks<=40?" after selection "+ticks+"t":""));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pop(EntityResurrectEvent e){if(e.getEntity() instanceof Player p&&e.getHand()!=null)event(p,"totem","activation "+e.getHand());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void launch(ProjectileLaunchEvent e){if(e.getEntity().getShooter() instanceof Player p)event(p,"projectile","launched "+e.getEntityType());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void land(ProjectileHitEvent e){if(e.getEntity().getShooter() instanceof Player p)event(p,"projectile",e.getEntityType()+" hit "+(e.getHitBlock()==null?"entity or unknown":e.getHitBlock().getType()));}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void velocity(PlayerVelocityEvent e){event(e.getPlayer(),"velocity","velocity magnitude "+BehaviourAnalysis.num(e.getVelocity().length()));}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        Player p=e.getPlayer();State s=states.get(p.getUniqueId());
        if(s==null||e instanceof PlayerTeleportEvent||e.getTo()==null)return;
        int now=Bukkit.getCurrentTick();
        if(s.debug==null&&(s.lastHit==null||now-s.lastHit>100))return;
        if(s.lastMove!=null&&now-s.lastMove<(s.debug==null?5:1))return;
        s.lastMove=now;
        double d=e.getFrom().distance(e.getTo());
        row(p,"movement","move",String.format(Locale.ROOT,"step %.2fm yaw %.1f ground=%s wet=%s vehicle=%s glide=%s",d,e.getTo().getYaw(),p.isOnGround(),p.isInWater(),p.isInsideVehicle(),p.isGliding()),d);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){
        State s=states.get(e.getPlayer().getUniqueId());
        if(s!=null){archive(e.getPlayer(),s);s.consuming=null;s.selected=false;s.mining=null;s.criticals.clear();s.misses.clear();s.lastHit=null;s.signals.clear();s.pairs.clear();}
        event(e.getPlayer(),"movement","teleport "+e.getCause());
    }
    private void archive(Player p,State s){
        if(s.activeHits>0){
            String key=p.getUniqueId()+".encounters";
            var history=new ArrayList<>(app.data.getStringList(key));
            history.add(0,Instant.now()+" • PvP hits "+s.activeHits+" switches "+s.switches+" mean eye error "+BehaviourAnalysis.num(s.sumError/s.activeHits)+"°");
            app.data.set(key,new ArrayList<>(history.subList(0,Math.min(12,history.size()))));app.dirty=true;
            s.activeHits=s.switches=0;s.sumError=0;
        }
    }
    void flush(){
        for(Player p:Bukkit.getOnlinePlayers()){State s=states.get(p.getUniqueId());if(s!=null)archive(p,s);}
    }
    @EventHandler public void quit(PlayerQuitEvent e){app.desk.logs.remove(e.getPlayer().getUniqueId());app.desk.archive(e.getPlayer().getUniqueId());State s=states.remove(e.getPlayer().getUniqueId());if(s!=null)archive(e.getPlayer(),s);}
    @EventHandler public void death(PlayerDeathEvent e){State s=states.remove(e.getEntity().getUniqueId());if(s!=null)archive(e.getEntity(),s);}
    String describe(Player p,String detail,boolean review){
        int now=Bukkit.getCurrentTick();State s=state(p);
        String a=detail.toLowerCase(Locale.ROOT);
        if(a.startsWith("packet observation"))return Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" • packet context only";
        String family=a.startsWith("grim")||a.startsWith("airborne")?"bridge":
            a.contains("totem")||a.contains("refill")||a.contains("inventory")||a.contains("doublehand")?"inventory":
            a.contains("crystal")||a.contains("anchor")||a.contains("place")||a.contains("macro")||a.contains("weakness")?"explosive":"other";
        boolean ok=app.analysis.healthy(p)&&!app.manualWeakness.running(p);
        if(ok&&review&&!a.startsWith("manual")&&!a.contains("autototemf")&&!family.equals("other")&&!family.equals("bridge")){
            if(s.signals.values().stream().noneMatch(t->now-t<20))s.signals.put(family,now);
        }
        int level=BehaviourAnalysis.level(ok,s.signals.size(),s.encounters.size());
        String rank=!ok?"inconclusive":!review?"observation":level>=3?"L3 multiple encounters":level==2?"L2 multiple families":"L1 observation";
        return Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" t"+now+" "+family+" "+rank+" • "+p.getGameMode()+" • "+(family.equals("bridge")?"external signal":"event evidence only")+" • check lag, plugins and manual play";
    }
    private static boolean relevant(String cmd,Row r){
        return switch(cmd){
            case "mining" -> r.category.equals("block");
            case "reach" -> r.category.equals("geometry");
            case "aim","rotation" -> r.category.equals("hit");
            case "combat" -> Set.of("damage","hit","attack","cancelled","projectile","block").contains(r.category);
            case "inventory" -> r.category.equals("inventory")||r.category.equals("totem");
            case "clicks","cps" -> Set.of("attack","swing","hit","cancelled").contains(r.category);
            case "packets" -> r.category.equals("attack");
            case "timing","debug" -> true;
            default -> cmd.equals(r.category);
        };
    }
    boolean command(CommandSender sender,String sub,String[] args,boolean admin){
        if(!commands.contains(sub))return false;
        if(!admin&&!sender.hasPermission("sentinel.check")){sender.sendMessage("Requires sentinel.check.");return true;}
        if(sub.equals("coverage")){sender.sendMessage("Optional Grim packet trace and clear-air estimates. Grim validates physics. ESP and keybinds unavailable. See COVERAGE.md.");return true;}
        if(args.length<2||args.length>3){sender.sendMessage("/sentinel "+sub+" <player> [detail]");return true;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null||(sender instanceof Player viewer&&!viewer.canSee(p))){sender.sendMessage("No visible online player. For saved evidence use /sentinel evidence <name> with staff access.");return true;}
        State s=state(p);
        if(sub.equals("anchor")&&args.length==3&&args[2].equalsIgnoreCase("history")){
            app.recorder.show(p,sender);
            var recent=app.data.getStringList(p.getUniqueId()+".anchorPrecision.recent");
            if(recent.isEmpty())sender.sendMessage("No saved anchor cycles.");
            recent.forEach(sender::sendMessage);return true;
        }
        if(sub.equals("debug")){
            if(!admin){sender.sendMessage("Admin required.");return true;}
            if(args.length==3&&args[2].equalsIgnoreCase("stop")){s.debug=null;sender.sendMessage("Diagnostics stopped.");return true;}
            s.debug=Bukkit.getCurrentTick();sender.sendMessage("Passive movement sampling for 1200 ticks. /sentinel debug "+p.getName()+" stop");
        }
        sender.sendMessage(p.getName()+" • "+app.quality.describe(p)+" • avg "+app.quality.average(p)+" ms");
        if(Set.of("client","packets","movement","network").contains(sub)){
            app.diagnostics.show(sender,p,sub,args.length==3&&args[2].equalsIgnoreCase("detail"));
            if(!sub.equals("movement"))return true;
        }
        int limit=args.length==3&&args[2].equalsIgnoreCase("detail")?20:lines;
        if(sub.equals("violations")||sub.equals("history")){
            var saved=app.data.getStringList(p.getUniqueId()+(sub.equals("history")?".encounters":".history"));
            if(saved.isEmpty())sender.sendMessage("No saved reports.");
            saved.stream().limit(limit).forEach(sender::sendMessage);return true;
        }

        if(sub.equals("reach")||sub.equals("velocity"))sender.sendMessage("Context only. Check Grim for validation."+app.combat.context(p));
        var rows=s.rows.stream().filter(r->relevant(sub,r)).toList();
        if(rows.isEmpty()){sender.sendMessage("No matching observations in buffer.");return true;}
        long now=System.nanoTime();
        if(Set.of("clicks","cps","packets","timing","combat").contains(sub)){
            var attacks=s.rows.stream().filter(r->r.category.equals("attack")).toList();
            List<Double> intervals=new ArrayList<>();int grouped=0,burst=0,peak=0,left=0;
            for(int i=0;i<attacks.size();i++){
                Row r=attacks.get(i);
                while(r.nanos-attacks.get(left).nanos>=1000000000L)left++;
                peak=Math.max(peak,i-left+1);
                if(i==0)continue;
                Row a=attacks.get(i-1);
                if(a.tick==r.tick){grouped++;continue;}
                if(a.healthy&&r.healthy&&r.tick-a.tick<=40){
                    double dt=(r.nanos-a.nanos)/1e6;intervals.add(dt);if(dt<=50)burst++;
                }
            }
            sender.sendMessage("Paper attempts "+attacks.size()+" • last second "+attacks.stream().filter(r->now-r.nanos<1000000000L).count()+" peak "+peak+" • grouped "+grouped+" • denied "+attacks.stream().filter(r->r.action.equals("denied")).count()+" • cancelled damage "+s.rows.stream().filter(r->r.category.equals("cancelled")).count()+" • PvP hits "+s.rows.stream().filter(r->r.category.equals("hit")).count()+" • swings "+s.rows.stream().filter(r->r.category.equals("swing")).count());
            sender.sendMessage("Eligible gaps "+intervals.size()+" • <=50ms "+burst+" • four-action repeats "+BehaviourAnalysis.repeats(s.rows.stream().filter(r->r.healthy&&!r.category.equals("movement")).map(Row::action).toList()));
            if(intervals.size()>=minimum)sender.sendMessage("Processing gaps (ms) "+BehaviourAnalysis.stats(intervals.stream().mapToDouble(x->x).toArray()).display());
            else sender.sendMessage("Need "+minimum+" eligible gaps. No timing conclusion.");
        }
        if(sub.equals("mining"))sender.sendMessage("Early estimates "+rows.stream().filter(r->r.healthy&&r.action.equals("early")).count()+" • check effects, mining plugins and tick batching");
        if(sub.equals("reach")||sub.equals("combat"))sender.sendMessage("Recent eligible hits since reset "+s.misses.size()+" • current ray misses "+Collections.frequency(s.misses,1)+" • criticals "+Collections.frequency(s.criticals,1)+" • rewind shown separately, verify in Grim");
        if(sub.equals("rotation")||sub.equals("aim")){
            sender.sendMessage("Target switches "+rows.stream().filter(r->r.action.equals("switch")).count()+" • same-target pairs "+s.pairs.size());
            if(s.pairs.size()>=minimum){
                sender.sendMessage("View turn vs target bearing r="+BehaviourAnalysis.num(BehaviourAnalysis.correlation(s.pairs.stream().mapToDouble(Pair::turn).toArray(),s.pairs.stream().mapToDouble(Pair::target).toArray()))+" • eye error (degrees) "+BehaviourAnalysis.stats(s.pairs.stream().mapToDouble(Pair::error).toArray()).display());
            }else sender.sendMessage("Insufficient paired turns for correlation.");
        }
        if(sub.equals("anchor"))app.recorder.show(p,sender);
        if(sub.equals("crystal"))sender.sendMessage("Uncancelled placements "+rows.stream().filter(r->r.action.equals("place")).count()+" • matched own breaks "+rows.stream().filter(r->r.action.equals("break")).count()+" • buffer may start mid-cycle");
        for(Row r:rows.subList(Math.max(0,rows.size()-limit),rows.size()))sender.sendMessage("t"+r.tick+" "+r.category+" "+r.text+(r.healthy?"":" [timing paused]"));
        return true;
    }
    void broken(Player p,long nanos){row(p,"crystal","break","confirmed own hit and explosion "+BehaviourAnalysis.num(nanos/1e6)+" ms",0);}
}
