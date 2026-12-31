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
    static final List<String> EXTRA=List.of("adaptive","sequence","geometry","chain","damage","defensive","interruption","extended");
    private record Cycle(long at,long previous,long obsidian,Location base){}
    private final Sentinel app;
    private final Map<UUID,State> states=new HashMap<>();
    private final Map<UUID,Watch> watches=new HashMap<>();
    static final List<String> AUDITS=List.of("tickgrid","fightcheck","spread","holds","phasepairs","drift","spacing","runs","balance","cyclecost","phasegrid","handoff","totalgrid","livepvp");
    private static final class Network {
        final Map<String,Integer> reasons=new TreeMap<>();
        final Deque<String> sequence=new ArrayDeque<>();
        int count,paused,peak;final Map<String,Integer> observed=new TreeMap<>();long total;
        void sample(Player p,boolean clean){count++;total+=p.getPing();peak=Math.max(peak,p.getPing());if(!clean)paused++;}
    }
    private record Watch(UUID target,String mode,int start,int duration,int good,int bad,int skipped,Network network){}
    private record Candidate(String key,FightSeries.Point row){}
    private static final class State {
        final Map<String,FightSeries> series=new LinkedHashMap<>();
        final Map<String,Integer> active=new HashMap<>();
        final List<Candidate> pending=new ArrayList<>();
        int fight,lastCombat,ok,failed,skipped,returnSlot=-1;
        final Map<String,Integer> cooldowns=new HashMap<>();
        long blast,damage,hit,change,move,swap,click,transition,firstSlot,webMove;
        long failedCrystal,failedAnchor;
        String previous="",slots="";
        UUID victim,opponent;
        final Map<UUID,Cycle> places=new LinkedHashMap<>();
        long dealt,weapon,xp,potion,shield,lastTrap,obsTime,disruption,crystalDenied;
        String trapSide="";
        org.bukkit.Location obsidian;
        int covered,anchors;
        int previousSlot=-1,anchorSlot=-1;
        long anchor,received,inventory,enemyPearl,combo;
        String earlier="";long oldest;
        String prior="",incoming="";
        Location base;
        final Deque<Long> blasts=new ArrayDeque<>();
    }
    private int min,percent,width;
    FightReview(Sentinel app){this.app=app;}
    void configure(){
        states.keySet().forEach(app.lab::clear);states.clear();watches.clear();
        var c=app.getConfig();
        min=Math.clamp(c.getInt("fight-review.minimum",20),12,140);
        percent=Math.clamp(c.getInt("fight-review.percent",90),75,100);
        width=Math.clamp(c.getInt("fight-review.width-micros",2000),100,5000);
    }
    private boolean enabled(String k){return (!ShadowRules.KEYS.contains(k)||!app.lab.mode(k).equals("disabled"))&&app.enabled(k)&&!((k.equals("InventoryRhythm")||k.equals("CrystalInventorySync"))&&app.totems.external());}
    private boolean healthy(Player p){return !Set.of("spawn","excluded").contains(app.desk.context(p))&&!p.isDead()&&app.analysis.healthy(p)&&!app.manualWeakness.running(p);}
    private State recent(Player p){
        State s=states.get(p.getUniqueId());
        return s!=null&&s.fight>0&&Bukkit.getCurrentTick()-s.lastCombat<=200?s:null;
    }
    private State engage(Player p,Player other){
        State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
        int t=Bukkit.getCurrentTick();
        if(s.fight==0||t-s.lastCombat>200){
            s.anchorSlot=-1;s.anchor=s.received=s.inventory=s.enemyPearl=s.combo=0;
            s.earlier="";s.oldest=0;s.prior="";s.base=null;s.blasts.clear();s.places.clear();s.obsidian=null;
            s.dealt=s.weapon=s.xp=s.potion=s.shield=s.lastTrap=s.disruption=s.crystalDenied=0;
            s.fight++;s.victim=null;s.previous="";s.slots="";s.returnSlot=-1;
            s.failedCrystal=s.failedAnchor=s.blast=s.damage=s.change=s.click=s.firstSlot=s.transition=s.hit=s.swap=s.move=0;
        }
        s.lastCombat=t;s.opponent=other.getUniqueId();return s;
    }
    private void add(State s,String k,String action,long delta){
        if(s==null||app.lab.busy||!enabled(k)||delta<0||delta>2_000_000_000L||s.pending.size()>=48)return;
        s.pending.add(new Candidate(k,new FightSeries.Point(Bukkit.getCurrentTick(),s.fight,action,delta/1000)));
    }
    private void pair(State s,String key,String path,long first,long second){
        if(!enabled(key)||app.lab.busy||first<0||second<0||first>2000000000L||second>2000000000L||s.pending.size()>=48)return;
        long firstUs=first/1000;
        String action=path+" first band "+(firstUs/width)*width+"µs";
        s.pending.add(new Candidate(key,new FightSeries.Point(Bukkit.getCurrentTick(),s.fight,action,second/1000,firstUs)));
    }
    private String band(Player p){return p.getHealth()<10?"low HP":"normal HP";}
    private void transition(State s,String kind,long at){
        if(s.disruption!=0){add(s,"CombatRecovery","denied to "+kind,at-s.disruption);s.disruption=0;}
        if(!s.previous.isEmpty()&&!kind.equals(s.previous)&&!kind.equals("apple")&&!kind.equals("pearl"))add(s,"CombatTransitions",s.previous+" to "+kind,at-s.transition);
        if(!s.prior.isEmpty()&&!kind.equals(s.previous))
            add(s,"CombatSequenceB",s.prior+">"+s.previous+">"+kind,at-s.combo);
        if(!s.earlier.isEmpty()&&!kind.equals(s.previous))add(s,"CombatSequenceC",s.earlier+">"+s.prior+">"+s.previous+">"+kind,at-s.oldest);
        s.earlier=s.prior;s.oldest=s.combo;
        s.combo=s.transition;s.prior=s.previous;
        s.previous=kind;s.transition=at;
        if(s.damage!=0){if(!kind.equals("apple")&&!kind.equals("pearl"))add(s,"ReactionPrecision",kind,at-s.damage);s.damage=0;}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e){
        if(!(e.getDamager() instanceof Player p)||!(e.getEntity() instanceof Player v)||p==v||e.getFinalDamage()<=0)return;
        long now=System.nanoTime();
        if(healthy(v)){
            State b=engage(v,p);b.received=now;b.incoming=p.getInventory().getItemInMainHand().getType().name();b.damage=now;b.hit=now;b.potion=now;b.shield=now;
        }
        if(!healthy(p))return;
        State a=engage(p,v);a.dealt=now;
        String weapon=p.getInventory().getItemInMainHand().getType().name();
        if(weapon.endsWith("_SWORD")||weapon.endsWith("_AXE")||weapon.equals("MACE"))a.weapon=now;
        if(a.victim!=null&&!a.victim.equals(v.getUniqueId()))a.change=now;
        a.victim=v.getUniqueId();transition(a,"melee",now);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(!e.hasChangedBlock()||e instanceof PlayerTeleportEvent)return;
        State s=recent(e.getPlayer());if(s!=null)s.move=System.nanoTime();
    }
    void placement(Player p,UUID id,org.bukkit.Location position,long at){
        State s=recent(p);if(s==null||!healthy(p))return;
        if(s.places.size()>=32)s.places.remove(s.places.keySet().iterator().next());
        long baseTime=0;
        if(s.obsidian!=null&&position.getBlock().getRelative(0,-1,0).getLocation().equals(s.obsidian)){
            if(at>=s.obsTime&&at-s.obsTime<=2_000_000_000L)baseTime=s.obsTime;
            s.obsidian=null;
        }
        s.places.put(id,new Cycle(at,s.blast,baseTime,position.getBlock().getLocation()));
        if(s.base!=null&&s.base.equals(position.getBlock().getLocation()))add(s,"CrystalReplace","same base",at-s.blast);
        if(s.base!=null&&s.base.equals(position.getBlock().getLocation()))add(s,"CrystalReplaceB",band(p),at-s.blast);
        if(s.change!=0)add(s,"CrystalTargetSync","target to placement",at-s.change);
        s.base=null;
        if(s.received!=0)add(s,"CrystalDamageResponse","hit to place",at-s.received);
        if(s.inventory!=0)add(s,"CrystalInventorySync","click to place",at-s.inventory);
        s.received=s.inventory=0;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void trap(BlockPlaceEvent e){
        Player p=e.getPlayer();State s=recent(p);
        if(s==null||!healthy(p)||!e.canBuild())return;
        var b=e.getBlockPlaced();
        if(b.getType()!=Material.OBSIDIAN&&b.getType()!=Material.CRYING_OBSIDIAN)return;
        long now=System.nanoTime();
        if(b.getType()==Material.OBSIDIAN){s.obsTime=now;s.obsidian=b.getLocation();}
        Player v=Bukkit.getPlayer(s.opponent);if(v==null||v.getWorld()!=b.getWorld())return;
        var offset=b.getLocation().subtract(v.getLocation().getBlock().getLocation());
        int x=offset.getBlockX(),y=offset.getBlockY(),z=offset.getBlockZ();
        if(Math.abs(x)+Math.abs(z)>1||y<0||y>2)return;
        String side=x+","+y+","+z;
        if(s.lastTrap!=0&&!side.equals(s.trapSide))add(s,"AutoTrapPrecision",s.trapSide+">"+side,now-s.lastTrap);
        s.trapSide=side;s.lastTrap=now;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void defensive(ProjectileLaunchEvent e){
        if(!(e.getEntity().getShooter() instanceof Player p))return;
        State s=recent(p);if(s==null||!healthy(p))return;
        if(e.getEntity() instanceof ThrownExpBottle)s.xp=System.nanoTime();
        if(e.getEntity() instanceof ThrownPotion&&s.potion!=0){
            add(s,"AutoPotionPrecision","throw after damage",System.nanoTime()-s.potion);s.potion=0;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void repair(PlayerItemMendEvent e){
        Player p=e.getPlayer();State s=recent(p);
        if(s!=null&&s.xp!=0&&healthy(p)&&e.getRepairAmount()>0){
            add(s,"AutoMendPrecision","bottle to repair",System.nanoTime()-s.xp);s.xp=0;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void shield(PlayerInteractEvent e){
        if(e.getMaterial()!=Material.SHIELD||!e.getAction().isRightClick()||e.useItemInHand()==Event.Result.DENY)return;
        Player p=e.getPlayer();State s=recent(p);
        if(s==null||!healthy(p)||s.shield==0||p.isBlocking())return;
        add(s,"AutoShieldC",s.incoming+" "+band(p),System.nanoTime()-s.shield);
        add(s,"AutoShieldB",s.incoming,System.nanoTime()-s.shield);
        add(s,"AutoShield","damage to shield input",System.nanoTime()-s.shield);s.shield=0;
    }
    String remaining(Player viewer,Player target){
        Watch w=watches.get(viewer.getUniqueId());
        if(w==null)return "No running sample";
        if(!w.target.equals(target.getUniqueId()))return "Sampling another player";
        return w.mode+" • "+Math.max(0,(w.duration-(Bukkit.getCurrentTick()-w.start)+19)/20)+"s at 20 TPS";
    }
    void crystal(Player p,UUID id,long elapsed){
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        Cycle cycle=s.places.remove(id);
        s.base=null;
        if(cycle!=null){
            s.base=cycle.base;
            if(cycle.previous!=0&&cycle.previous==s.blast&&s.previous.equals("crystal"))
                pair(s,"CrystalPhasePair","replace / hit",cycle.at-cycle.previous,elapsed);
            if(s.previous.equals("anchor")&&s.transition==s.anchor&&cycle.at>=s.anchor){
                pair(s,"AnchorToCrystalPhasePair","trigger / crystal / hit",cycle.at-s.anchor,elapsed);
                add(s,"AnchorToCrystal","hit "+Math.round(elapsed/5e6)*5+"ms",cycle.at-s.anchor);
            }
            add(s,"CrystalPredictC","after "+s.previous,elapsed);
            if(cycle.previous!=0&&cycle.previous==s.blast&&cycle.at>=cycle.previous)
                add(s,"CrystalChainC","replace "+Math.round((cycle.at-cycle.previous)/5e6)*5+"ms",now-cycle.previous);
            if(cycle.obsidian!=0)pair(s,"CrystalBasePhasePair","base / place / hit",cycle.at-cycle.obsidian,elapsed);
            if(cycle.obsidian!=0)add(s,"AutoObsidianC","attack "+Math.round(elapsed/5e6)*5+"ms",cycle.at-cycle.obsidian);
            add(s,"CrystalPredictionB","attack slot "+p.getInventory().getHeldItemSlot(),elapsed);
            if(cycle.obsidian!=0)add(s,"AutoObsidianB","base-place-blast",now-cycle.obsidian);
            s.blasts.addLast(now);
            if(s.blasts.size()==4){add(s,"CrystalBurstC","four blasts",now-s.blasts.getFirst());s.blasts.clear();}
            add(s,"CrystalAdaptive","place to hit",elapsed);
            if(cycle.previous!=0&&cycle.previous==s.blast&&cycle.at>=cycle.previous)
                add(s,"CrystalChainAdvanced","blast-place-hit "+Math.round(elapsed/5e6)*5+"ms",cycle.at-cycle.previous);
            if(cycle.obsidian!=0)add(s,"AutoObsidian","base to crystal",cycle.at-cycle.obsidian);
        }
        if(s.dealt!=0){add(s,"CrystalDamageSync","melee to blast",now-s.dealt);s.dealt=0;}
        if(s.crystalDenied!=0){add(s,"CrystalInterrupt","denial to blast",now-s.crystalDenied);s.crystalDenied=0;}
        if(s.blast!=0)add(s,"CrystalRhythm","blast interval",now-s.blast);
        if(s.change!=0)add(s,"CrystalMultiTarget","opponent change to blast",now-s.change);
        s.change=0;s.blast=now;
        s.returnSlot=now-s.swap<=1_000_000_000L?s.previousSlot:-1;
        transition(s,"crystal",now);
    }
    void anchor(Player p,long start,long charge,long trigger,long cover,String side,org.bukkit.Location at){
        State s=recent(p);if(s==null||!healthy(p))return;
        if(charge<start||trigger<charge)return;
        if(cover<start||cover>trigger)cover=0;
        String path=cover==0?"charge-trigger":cover<charge?"cover-charge-trigger":"charge-cover-trigger";
        pair(s,"AnchorPhasePair",path,charge-start,trigger-charge);
        if(cover>=start&&cover<=trigger&&cover!=0)
            pair(s,"SafeAnchorPhasePair",path,cover-start,trigger-cover);
        if(s.previous.equals("crystal")&&s.transition==s.blast&&start>=s.blast){
            pair(s,"CrystalToAnchorPhasePair",path,start-s.blast,trigger-start);
            add(s,"CrystalToAnchor",path,start-s.blast);
        }
        if(s.anchor!=0)add(s,"AnchorChain","trigger-place",start-s.anchor);
        if(s.anchor!=0&&start>=s.anchor)add(s,"AnchorChainB",path,trigger-s.anchor);
        if(cover!=0)add(s,"SafeAnchorB",side+" "+path,cover-start);
        add(s,"AnchorMacroC",path+" slot "+p.getInventory().getHeldItemSlot()+" charge "+Math.round((charge-start)/5e6)*5+"ms",trigger-charge);
        s.anchor=trigger;s.anchorSlot=-1;
        if(s.swap>=start&&s.swap<=trigger){
            s.anchorSlot=s.previousSlot;
            add(s,"AnchorMacroB",path+(s.swap<charge?" swap before charge":" swap after charge")+" "+Math.round((s.swap-start)/5e6)*5+"ms",trigger-s.swap);
        }
        if(cover!=0)add(s,"SafeAnchorAdaptive",path+(p.getHealth()<10?" low HP":" normal HP"),trigger-start);
        s.anchors++;
        add(s,"AnchorAdaptive","place to trigger",trigger-start);
        add(s,"AnchorChargePrecision","placement to charge",charge-start);
        add(s,"AnchorDetonatePrecision","charge to trigger",trigger-charge);
        if(cover!=0){
            s.covered++;
            String swap=s.swap<start?"no swap":s.swap<Math.min(cover,charge)?"swap first":s.swap<Math.max(cover,charge)?"swap between":"swap last";
            add(s,"SafeAnchorSequence",path+" "+swap,trigger-start);
            Player enemy=Bukkit.getPlayer(s.opponent);
            if(enemy!=null&&enemy.getWorld()==at.getWorld()&&enemy.getLocation().distanceSquared(at)<144){
                var delta=enemy.getLocation().subtract(at.clone().add(.5,.5,.5)).toVector();
                String[] v=side.split(",");
                var normal=new org.bukkit.util.Vector(Integer.parseInt(v[0]),Integer.parseInt(v[1]),Integer.parseInt(v[2]));
                if(delta.lengthSquared()>.01){
                    double dot=delta.normalize().dot(normal);
                    add(s,"SafeAnchorGeometry",dot>.5?"toward":dot<-.5?"away":"side",cover-start);
                }
            }
        }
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
        if(denied)app.desk.record(p,(crystal?"crystal":"anchor")+" placement denied");
        if(denied){s.failed++;s.disruption=now;if(crystal)s.crystalDenied=now;}else{
            s.ok++;
            if(previous!=0)add(s,crystal?"CrystalRecoveryB":"AnchorRecoveryB","after "+s.previous,now-previous);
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
        add(s,"AutoWebC",p.getLocation().distanceSquared(v.getLocation())<4?"close":"distant",System.nanoTime()-other.move);
        add(s,"AutoWebB",v.isSprinting()?"sprinting":"walking",System.nanoTime()-other.move);
        s.webMove=other.move;add(s,"AutoWebPrecision","opponent move to web",System.nanoTime()-other.move);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        Player p=e.getPlayer();State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.anchorSlot==e.getNewSlot())add(s,"AnchorSwapBack","slot "+s.anchorSlot,now-s.anchor);
        s.anchorSlot=-1;
        if(s.weapon!=0){
            var item=p.getInventory().getItem(e.getNewSlot());
            if(item!=null)add(s,"CombatSwapPrecision","weapon to "+item.getType(),now-s.weapon);
            s.weapon=0;
        }
        if(s.returnSlot==e.getNewSlot())add(s,"CrystalSwapBack","return after blast",now-s.blast);
        s.returnSlot=-1;s.previousSlot=e.getPreviousSlot();s.swap=now;
        if(s.slots.isEmpty()||now-s.firstSlot>1_000_000_000L){s.slots=""+e.getPreviousSlot();s.firstSlot=now;}
        s.slots+=e.getNewSlot();
        if(s.slots.length()==4){add(s,"HotbarPatternB",s.previous+" "+s.slots,now-s.firstSlot);add(s,"HotbarMacro","slots "+s.slots,now-s.firstSlot);s.slots="";}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(app.totems.external()||Panel.isPanel(e.getView())||!(e.getWhoClicked() instanceof Player p)
            ||e.getAction()==InventoryAction.NOTHING)return;
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.click!=0)add(s,"InventoryRhythm",e.getClick().name(),now-s.click);
        s.inventory=s.click=now;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pearl(ProjectileLaunchEvent e){
        if(!(e.getEntity() instanceof EnderPearl pearl)||!(pearl.getShooter() instanceof Player p))return;
        State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        Player opponent=Bukkit.getPlayer(s.opponent);
        if(opponent!=null&&opponent.getWorld()==p.getWorld()&&opponent.getLocation().distanceSquared(p.getLocation())<=256){
            State other=recent(opponent);
            if(other!=null&&p.getUniqueId().equals(other.opponent)&&healthy(opponent))other.enemyPearl=now;
            if(s.enemyPearl!=0)add(s,"AutoPearlCatch","nearby follow throw",now-s.enemyPearl);
        }
        s.enemyPearl=0;
        if(s.hit!=0)add(s,"AutoPearlPrecision","damage to pearl",now-s.hit);
        s.hit=0;transition(s,"pearl",now);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void apple(PlayerItemConsumeEvent e){
        if(e.getItem().getType()==Material.POTION){
            State a=recent(e.getPlayer());
            if(a!=null&&a.potion!=0&&healthy(e.getPlayer())){add(a,"AutoPotionPrecision","drink after damage",System.nanoTime()-a.potion);a.potion=0;}
        }
        if(e.getItem().getType()!=Material.GOLDEN_APPLE&&e.getItem().getType()!=Material.ENCHANTED_GOLDEN_APPLE)return;
        Player p=e.getPlayer();State s=recent(p);if(s==null||!healthy(p))return;
        long now=System.nanoTime();
        if(s.hit!=0)add(s,"AutoGapC",band(p)+" "+e.getItem().getType(),now-s.hit);
        if(s.hit!=0)add(s,"AutoGapPrecision","finish at "+Math.round(p.getHealth())+" HP",now-s.hit);
        s.hit=0;
        transition(s,"apple",now);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void tool(BlockDamageEvent e){
        Player p=e.getPlayer();State s=recent(p);
        if(s==null||s.swap==0||!healthy(p))return;
        String tool=e.getItemInHand().getType().name();
        if(tool.matches(".*_(PICKAXE|AXE|SHOVEL|HOE)"))add(s,"AutoToolB",tool+" on "+e.getBlock().getType(),System.nanoTime()-s.swap);
    }
    private int required(Player p){
        return FightSeries.required(min+(app.desk.context(p).equals("practice")?10:0),app.quality.jitter(p),p.getPing(),Bukkit.getTPS()[0]);
    }
    private static String family(String k){
        if(k.startsWith("Crystal")||k.contains("Anchor")||k.equals("HotbarMacro")||k.equals("CombatTransitions")||k.equals("ReactionPrecision"))return "combat";
        return k.equals("InventoryRhythm")?"inventory":"utility";
    }
    private int groups(State s,int tick){
        s.active.entrySet().removeIf(e->tick-e.getValue()>=1200||!enabled(e.getKey()));
        return FightSeries.groups(s.active.keySet().stream().map(k->Map.entry(family(k),s.active.get(k))).toList());
    }
    void live(Player p,String detail){
        for(var entry:watches.entrySet()){
            Watch w=entry.getValue();
            if(!w.mode.equals("livepvp")||!w.target.equals(p.getUniqueId()))continue;
            Player staff=Bukkit.getPlayer(entry.getKey());
            if(staff!=null&&access(staff)&&staff.canSee(p))
                staff.sendMessage("Sentinel live • "+p.getName()+" • "+detail+" • "+p.getPing()+"ms ping");
        }
    }
    private final Map<String,long[]> times=new TreeMap<>();
    List<String> costs(){
        List<String> lines=new ArrayList<>();
        times.forEach((key,t)->lines.add(String.format(Locale.ROOT,"%s • %d samples • mean %.1fµs • peak %.1fµs",key,t[0],t[1]/(1000.0*t[0]),t[2]/1000.0)));
        return lines;
    }
    void watching(CommandSender s){
        watches.forEach((id,w)->{
            Player staff=Bukkit.getPlayer(id),subject=Bukkit.getPlayer(w.target);
            if(staff!=null&&subject!=null&&(!(s instanceof Player v)||v.canSee(subject)&&v.canSee(staff)))
                s.sendMessage(staff.getName()+" → "+subject.getName()+" • "+remaining(staff,subject));
        });
    }
    void tick(int tick){
        boolean external=app.totems.external();
        for(var entry:states.entrySet()){
            State s=entry.getValue();
            if(external){s.inventory=s.click=0;s.series.remove("CrystalInventorySync");s.series.remove("InventoryRhythm");s.active.remove("InventoryRhythm");}
            if(s.pending.isEmpty())continue;
            Player p=Bukkit.getPlayer(entry.getKey());if(p==null)continue;
            if(app.lab.busy||!healthy(p)||app.diagnostics.grouped(entry.getKey())){app.lab.skipped+=s.pending.size();s.skipped+=s.pending.size();s.pending.clear();continue;}
            int minimum=required(p);List<String> alerts=new ArrayList<>();
            for(var it=s.pending.iterator();it.hasNext();){
                var c=it.next();if(tick-c.row.tick()<2)break;
                it.remove();if(!enabled(c.key))continue;
                long began=System.nanoTime();
                try{
                var series=s.series.computeIfAbsent(c.key,k->new FightSeries());
                if(!series.add(c.row))continue;
                for(Watch w:watches.values())if(w.target.equals(entry.getKey())&&w.mode.equals("session")&&c.row.tick()-w.start>=0)
                    w.network.observed.merge(c.key,1,Integer::sum);
                for(Watch w:watches.values())if(w.target.equals(entry.getKey())&&w.mode.equals("sequence")&&c.row.tick()-w.start>=0){
                    var q=w.network.sequence;
                    if(q.size()==24)q.removeFirst();
                    q.addLast("t+"+(c.row.tick()-w.start)+" "+c.key+" • "+c.row.action()+" • "+BehaviourAnalysis.num(c.row.us()/1000.0)+"ms");
                }
                if(ShadowRules.KEYS.contains(c.key)){
                    var sample=series.report(tick,12000,minimum,percent,width);
                    if(c.key.equals("SafeAnchorAdaptive")&&!series.adaptive(tick,minimum))continue;
                    app.shadow.sample(p,c.key,sample,tick,c.row.fight(),s.skipped,series.aligned(tick));
                    continue;
                }
                app.desk.observe(entry.getKey(),c.key,c.row.us());
                var r=series.report(tick,12000,minimum,percent,width);
                if(c.key.endsWith("Adaptive")){
                    if(!series.adaptive(tick,minimum))continue;
                    if(!r.qualifies())continue;
                }
                if(Set.of("CrystalInterrupt","CombatRecovery","AnchorRecovery","CrystalRecovery").contains(c.key))continue;
                if(!r.qualifies()||series.aligned(tick))continue;
                s.active.put(c.key,tick);
                Integer last=s.cooldowns.get(c.key);
                if(last==null||tick-last>=app.analysis.cooldown){
                    s.cooldowns.put(c.key,tick);
                    alerts.add(c.key+" • "+r.display());
                }
                }finally{
                    long elapsed=System.nanoTime()-began;
                    long[] t=times.computeIfAbsent(c.key,k->new long[3]);
                    t[0]++;t[1]+=elapsed;t[2]=Math.max(t[2],elapsed);
                }
            }
            for(String alert:alerts){
                int count=groups(s,tick);
                app.notice(p,alert+" • "+app.desk.context(p)+" • skipped "+s.skipped+" • covered "+s.covered+"/"+s.anchors+
                    " • related "+String.join(", ",new TreeSet<>(s.active.keySet()))+" • denied placements "+s.failed+" • "+count+" evidence groups • "+
                    (count>=2?"priority review":"observe")+" • check plugin cancellations and lag",true);
            }
        }
        for(var it=watches.entrySet().iterator();it.hasNext();){
            var e=it.next();Watch w=e.getValue();
            Player subject=Bukkit.getPlayer(w.target);
            if(subject!=null){
                String reason=app.quality.reason(subject);
                if(reason.isEmpty()&&app.lab.busy)reason="server load";
                if(reason.isEmpty()&&app.diagnostics.grouped(w.target))reason="grouped actions";
                if(reason.isEmpty()&&!healthy(subject))reason="context / death / test";
                if(!reason.isEmpty())w.network.reasons.merge(reason,1,Integer::sum);
                w.network.sample(subject,reason.isEmpty());
            }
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
            case "crystaldeep" -> key.startsWith("Crystal")||key.contains("Obsidian");
            case "anchordeep" -> key.contains("Anchor");
            case "hotbarpattern" -> key.startsWith("Hotbar")||key.contains("Swap");
            case "recoverydeep" -> key.contains("Recovery")||key.contains("Interrupt");
            case "reactiondeep" -> key.contains("Response")||key.contains("Reaction")||key.startsWith("Auto");
            case "networkdeep" -> false;
            case "prediction" -> key.equals("CrystalPredictionB")||key.equals("CrystalBurstC");
            case "replacement" -> key.equals("CrystalReplace")||key.equals("AutoObsidianB");
            case "macro" -> key.contains("Anchor")||key.equals("CombatSequenceB");
            case "swap" -> key.contains("Swap")||key.contains("InventorySync");
            case "pearl" -> key.contains("Pearl");
            case "shield" -> key.contains("Shield");
            case "itemuse" -> key.startsWith("Auto");
            case "adaptive" -> key.endsWith("Adaptive");
            case "sequence" -> key.contains("Sequence")||key.equals("CombatTransitions")||key.equals("HotbarMacro");
            case "geometry" -> key.contains("Geometry")||key.equals("AutoTrapPrecision");
            case "chain" -> key.startsWith("Crystal")||key.equals("AutoObsidian");
            case "damage" -> key.contains("Damage")||key.equals("ReactionPrecision")||key.equals("CombatSwapPrecision");
            case "defensive" -> key.startsWith("Auto")||key.equals("SafeAnchorSequence");
            case "interruption" -> key.endsWith("Recovery")||key.endsWith("Interrupt");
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
            if(r.count()>0)out.add(k+" • "+r.display()+(k.endsWith("Adaptive")?" • similar fights="+v.adaptive(tick,required(p)):""));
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
        if(Set.of("compare","forensic","session").contains(mode)){
            staff.sendMessage("Previous session • "+app.data.getString(p.getUniqueId()+".baseline","none"));
            app.lab.history(staff,p);
        }
        if(mode.equals("session"))staff.sendMessage("Full observation counts "+w.network.observed+" • timing below covers the last ten minutes");
        if(mode.equals("networkdeep"))staff.sendMessage(app.quality.describe(p));
        if(mode.equals("lag"))staff.sendMessage("Current extra sample requirement • "+(required(p)-min));
        if(AUDITS.contains(mode)){
            staff.sendMessage("Hold reasons (ticks) • "+w.network.reasons);
            if(mode.equals("livepvp")){
                app.recorder.show(p,staff);
                staff.sendMessage("Recent eligible history • "+app.analysis.summary(p.getUniqueId()));
            }else if(!mode.equals("holds")){
                int now=Bukkit.getCurrentTick();List<String> audit=new ArrayList<>();
                if(s!=null)s.series.forEach((key,series)->{
                    if(!enabled(key))return;
                    if(Set.of("phasepairs","cyclecost","phasegrid","handoff","totalgrid").contains(mode)?!key.endsWith("PhasePair"):!Set.of("CrystalAdaptive","AnchorAdaptive","SafeAnchorSequence").contains(key))return;
                    if(mode.equals("handoff")&&!Set.of("AnchorToCrystalPhasePair","CrystalToAnchorPhasePair").contains(key))return;
                    String line=series.audit(now,now-w.start+1,mode);
                    if(!line.isEmpty())audit.add(key+" • "+line);
                });
                if(audit.isEmpty())staff.sendMessage("No eligible combat samples. Inconclusive.");
                audit.forEach(staff::sendMessage);
            }
            staff.sendMessage("Passive timing review only. No verdict.");return;
        }
        var list=lines(p,w==null?12000:w.duration,mode);
        list.forEach(staff::sendMessage);
        if(list.isEmpty()&&!mode.equals("networkdeep")&&!mode.equals("lag")&&!mode.equals("baseline"))staff.sendMessage("No eligible observations for this report.");
        if(Set.of("case","deep","silent","baseline","extended").contains(mode))app.precision.lines(p,"patterns").forEach(staff::sendMessage);
        if(mode.equals("sequence"))w.network.sequence.forEach(staff::sendMessage);
        if(mode.equals("sequence")||mode.equals("extended"))staff.sendMessage("Recent event order • /sentinel timeline "+p.getName());
        if(w==null)app.recorder.show(p,staff);
        if(w==null)app.data.getStringList(p.getUniqueId()+".snapshots").stream().limit(3).forEach(staff::sendMessage);
        staff.sendMessage("Current priority • "+verdict(p));
    }
    boolean command(CommandSender staff,String sub,String[] args){
        String mode=args.length==3?args[2].toLowerCase(Locale.ROOT):"";
        boolean check=sub.equals("check")&&(AUDITS.contains(mode)||MODES.contains(mode)||ShadowRules.DEEP.contains(mode)||(ShadowRules.MODES.contains(mode)&&!mode.equals("consistency"))||EXTRA.contains(mode)||mode.equals("stop"));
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
            int duration=AUDITS.contains(mode)?1800:mode.equals("session")?36000:mode.equals("forensic")?12000:ShadowRules.DEEP.contains(mode)?1200:mode.equals("extended")?6000:Set.of("deep","silent").contains(mode)?2400:300;
            State s=states.computeIfAbsent(p.getUniqueId(),k->new State());
            watches.put(id,new Watch(p.getUniqueId(),mode,Bukkit.getCurrentTick(),duration,s.ok,s.failed,s.skipped,new Network()));
            staff.sendMessage("Passive "+mode+" observation for "+p.getName()+" • "+duration+" ticks. /sentinel check "+p.getName()+" stop");
        }
        return true;
    }
    private void clear(Player p){
        UUID id=p.getUniqueId();states.remove(id);app.shadow.clear(id);app.lab.clear(id);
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
