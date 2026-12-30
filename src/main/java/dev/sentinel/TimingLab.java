package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;

final class TimingLab implements Listener {
    static final List<String> CHECKS=List.of("CrystalI","CrystalJ","CrystalK","AnchorH","AnchorI",
        "AutoTotemI","AutoTotemJ","AutoGapB","AutoPotC","AutoPearlB","AutoMendB","AutoToolA");
    private static final Set<String> MODES=Set.of("network","swapback","explosives","consumables","ms","reaction","consistency","hotbar","refill","full","anchor","crystal");
    private final Sentinel app;
    private record Swap(int from,int to,long at,Material item) {}
    private record Back(String check,int from,int to,long at,double lead) {}
    private record Observation(String name,TimingSeries.Point point,String detail) {}
    private static final class Trace {
        final Map<String,TimingSeries> series=new TreeMap<>();
        final Deque<String> actions=new ArrayDeque<>();
        final List<Observation> queued=new ArrayList<>();
        String damageSource="";
        long start=System.nanoTime(),lastBlast,damage,opened,click,xp,charge,apple,placed,pop;
        double health;
        Location anchor;
        int path,switches;
        Swap swap;
        Back back;
        int eventTick,events;
    }
    private record Watch(int start,String mode,Map<String,TimingSeries> series) {}
    private final Map<UUID,Trace> traces=new HashMap<>();
    private final Map<UUID,Watch> watches=new HashMap<>();
    private final Map<UUID,UUID> live=new HashMap<>();
    private final Map<UUID,Integer> notified=new HashMap<>();
    TimingLab(Sentinel app){this.app=app;}
    static double elapsed(long from,long now){return from==0?Double.NaN:(now-from)/1e6;}
    private static String unit(String key){return key.equals("AutoGapB")?"HP":"ms";}
    private static String fmt(double n){return String.format(Locale.ROOT,"%.2f",n);}
    private static int bucket(double ms){return (int)Math.round(ms/5.0);}
    private static String label(String name){
        return switch(name){
            case "CrystalI" -> "place → hit";
            case "CrystalJ" -> "blast → next place";
            case "CrystalK" -> "sword hit → return";
            case "AnchorH" -> "charge → blast";
            case "AnchorI" -> "place → blast";
            case "AutoTotemI" -> "open → refill (sampled)";
            case "AutoTotemJ" -> "click → refill (sampled)";
            case "Refill" -> "pop → refill (sampled)";
            case "Sword" -> "sword → crystal hit";
            case "Hotbar" -> "slot interval";
            case "AutoGapB" -> "apple start health";
            case "AutoPotC" -> "throw → return";
            case "AutoPearlB" -> "damage → pearl";
            case "AutoMendB" -> "repair XP interval";
            case "AutoToolA" -> "tool → block damage";
            default -> name;
        };
    }
    void reset(){traces.clear();watches.clear();live.clear();notified.clear();}
    void invalidate(UUID id){traces.remove(id);}
    private Trace trace(Player p) {
        if(p==null || p.isDead() || !app.analysis.healthy(p))return null;
        var id=p.getUniqueId();
        Trace t=traces.computeIfAbsent(id,k->new Trace());
        int tick=Bukkit.getCurrentTick();
        if(t.eventTick!=tick){t.eventTick=tick;t.events=0;}
        if(++t.events>12){app.quality.pause(p);return null;}
        return t;
    }
    private void action(Trace t,String line){
        if(t.actions.size()>=10)t.actions.removeFirst();
        t.actions.addLast(Bukkit.getCurrentTick()+" • "+line);
    }
    private void add(Trace t,String name,double value,boolean valid,int key,String detail){
        if(!Double.isFinite(value)||value<0||value>10000 || !app.enabled(name))return;
        var point=new TimingSeries.Point(Bukkit.getCurrentTick(),value,key,valid);
        t.queued.add(new Observation(name,point,detail));
        action(t,name+" "+fmt(value)+unit(name)+(detail.isEmpty()?"":" "+detail));
    }
    private void interval(Trace t,String name,long from,long to,int max){
        double ms=elapsed(from,to);
        add(t,name,ms,ms<=max,bucket(ms),"");
    }
    private static boolean relevant(String mode,String key){
        return switch(mode){
            case "network" -> false;
            case "swapback" -> key.equals("CrystalK")||key.equals("AutoPotC");
            case "explosives" -> key.startsWith("Crystal")||key.startsWith("Anchor");
            case "consumables" -> Set.of("AutoGapB","AutoPotC","AutoPearlB","AutoMendB").contains(key);
            case "refill" -> key.contains("Totem")||key.contains("Refill");
            case "hotbar" -> Set.of("Hotbar","Sword","CrystalK","AutoPotC","AutoToolA").contains(key);
            case "crystal" -> key.startsWith("Crystal")||key.equals("Sword");
            case "anchor" -> key.startsWith("Anchor");
            case "reaction" -> !key.equals("AutoGapB")&&!key.equals("Hotbar");
            default -> true;
        };
    }
    private void flush(Player p,Trace t,int now) {
        if(t.queued.isEmpty())return;
        List<Observation> batch=List.copyOf(t.queued);
        t.queued.clear();
        if(!app.analysis.healthy(p))return;
        UUID id=p.getUniqueId();
        var a=app.analysis;
        String review=null;
        for(var ob:batch) {
            if(ob.point.tick()==now){t.queued.add(ob);continue;}
            if(!app.enabled(ob.name) || (app.totems.external() && relevant("refill",ob.name)))continue;
            Watch w=watches.get(id);
            if(w!=null && ob.point.tick()-w.start>=0 && relevant(w.mode,ob.name))
                w.series.computeIfAbsent(ob.name,k->new TimingSeries()).add(ob.point,1300,2049,100,1200);
            var series=t.series.computeIfAbsent(ob.name,k->new TimingSeries());
            boolean due=series.addSustained(ob.point,a.span,a.min,a.percent,a.cooldown);
            if(due && CHECKS.contains(ob.name) && review==null && now-notified.getOrDefault(id,now-21)>20) {
                var stats=series.stats();
                review=ob.name+" | "+label(ob.name)+" "+stats.format(unit(ob.name))+" "+ob.detail;
            }
        }
        if(review!=null)app.notice(p,review,true);
    }
    void reviewed(UUID id){notified.put(id,Bukkit.getCurrentTick());}
    private String current(Trace t,String name) {
        if(t==null)return "—";
        var s=t.series.get(name);
        if(s==null)return "—";
        s.trim(Bukkit.getCurrentTick(),app.analysis.span);
        return s.last()==null?"—":fmt(s.last())+"ms";
    }
    void tick(int now){
        for(var entry:traces.entrySet()){
            if(entry.getValue().queued.isEmpty())continue;
            Player p=Bukkit.getPlayer(entry.getKey());
            if(p!=null)flush(p,entry.getValue(),now);
        }
        watches.entrySet().removeIf(entry->{
            Watch w=entry.getValue();
            Player p=Bukkit.getPlayer(entry.getKey());
            if(p!=null && w.mode.equals("network") && (now-w.start)%10==0){
                for(String key:List.of("Ping","MSPT","TPS","Paused")){
                    double value=switch(key){
                        case "Ping" -> p.getPing();
                        case "TPS" -> Bukkit.getTPS()[0];
                        case "MSPT" -> Bukkit.getAverageTickTime();
                        default -> app.quality.reason(p).isEmpty()?0:1;
                    };
                    w.series.computeIfAbsent(key,k->new TimingSeries()).add(new TimingSeries.Point(now,value,0,false),1300,2049,100,1200);
                }
            }
            if(now-w.start<(w.mode.equals("full")?1200:300))return false;
            if(p!=null) {
                app.report(p,"Manual "+w.mode+" | "+connection(p));
                List<String> rows=rows(w.series,1300);
                if(rows.isEmpty())app.report(p,"Manual "+w.mode+" | no eligible samples");
                for(String line:rows)app.report(p,"Manual "+line);
            }
            return true;
        });
        if(now%10!=0)return;
        live.entrySet().removeIf(e->{
            Player staff=Bukkit.getPlayer(e.getKey()),p=Bukkit.getPlayer(e.getValue());
            if(staff==null||p==null||!staff.canSee(p)||!access(staff))return true;
            Trace t=traces.get(e.getValue());
            String reason=app.quality.reason(p);
            staff.sendActionBar(Component.text(p.getName()+" | "+p.getPing()+"ms | "+
                (reason.isEmpty()?"Crystal "+current(t,"CrystalI")+" | Sword "+current(t,"Sword")+" | Anchor "+current(t,"AnchorH"):"Paused: "+reason)
                +" | "+fmt(Bukkit.getTPS()[0])+" TPS"));
            return false;
        });
    }
    private String connection(Player p){
        return app.quality.describe(p)+" • avg ping "+app.quality.average(p)+" ms • MSPT "+fmt(Bukkit.getAverageTickTime());
    }
    private List<String> rows(Map<String,TimingSeries> samples,int span){
        List<String> result=new ArrayList<>();
        samples.forEach((key,series)->{
            series.trim(Bukkit.getCurrentTick(),span);
            var stats=series.stats();
            if(stats!=null && Set.of("Ping","MSPT","TPS","Paused").contains(key)){
                result.add(key.equals("Paused")?"Timing paused in "+fmt(100*stats.mean())+"% of samples":
                    key+" mean "+fmt(stats.mean())+" min "+fmt(stats.fastest())+" SD "+fmt(stats.spread())+(key.equals("TPS")?"":" ms"));
            }else if(stats!=null)result.add(key+" "+label(key)+" • "+stats.format(unit(key)));
        });
        return result;
    }
    private boolean access(CommandSender s){return app.allowed(s,"admin")||s.hasPermission("sentinel.check")||app.allowed(s,"review");}
    boolean command(CommandSender s,String sub,String[] args){
        boolean check=sub.equals("check")&&args.length==3;
        String mode=check?args[2].toLowerCase(Locale.ROOT):"";
        if(!check && !sub.equals("ms") && !sub.equals("live"))return false;
        if(check && !MODES.contains(mode) && !mode.equals("stop"))return false;
        if(!access(s) || (check && !app.allowed(s,"admin")&&!s.hasPermission("sentinel.check"))){
            if(check && mode.equals("stop"))return false;
            s.sendMessage("Staff timing permission required.");return true;
        }
        if(sub.equals("live") && s instanceof Player staff && args.length==2 && args[1].equalsIgnoreCase("stop")){
            live.remove(staff.getUniqueId());s.sendMessage("Live display stopped.");return true;
        }
        Player p=args.length==(check?3:2)?Bukkit.getPlayerExact(args[1]):null;
        if(p==null || (s instanceof Player staff && !staff.canSee(p))){s.sendMessage("Choose a visible online player.");return true;}
        UUID id=p.getUniqueId();
        if(check){
            if(mode.equals("stop")){
                if(watches.remove(id)!=null){
                    app.monitor.watch(p,"stop");
                    app.totems.cancel(p);
                    s.sendMessage("Timing sample stopped.");
                    if(!app.manualWeakness.running(p))return true;
                }
                return false;
            }
            if(watches.containsKey(id)){s.sendMessage("Timing sample already running.");return true;}
            if(mode.equals("full")||mode.equals("anchor")||mode.equals("crystal")){
                String status=app.monitor.watch(p,mode);
                if(!status.startsWith("Sampling")){s.sendMessage(status);return true;}
            }
            watches.put(id,new Watch(Bukkit.getCurrentTick(),mode,new TreeMap<>()));
            s.sendMessage("Sampling "+p.getName()+" • "+mode+" for "+(mode.equals("full")?1200:300)+" ticks. Results in staff chat.");
        } else if(sub.equals("live")){
            if(s instanceof Player staff){live.put(staff.getUniqueId(),id);s.sendMessage("Live timing enabled. /sentinel live stop");}
            else s.sendMessage("Live display requires an in-game player.");
        } else {
            s.sendMessage("Sentinel • "+p.getName()+" | "+connection(p));
            Trace t=traces.get(id);
            var lines=t==null?List.<String>of():rows(t.series,app.analysis.span);
            if(lines.isEmpty())s.sendMessage("No eligible timing samples.");
            lines.forEach(s::sendMessage);
            s.sendMessage("Prior session: "+app.data.getString(id+".timingBaseline","unavailable"));
            s.sendMessage("Assessment: "+app.cases.diagnosis(p).getFirst());
        }
        return true;
    }
    String evidence(Player p,String detail){
        String lower=detail.toLowerCase(Locale.ROOT);
        String mode=lower.contains("totem")?"refill":lower.contains("anchor")?"anchor":lower.contains("crystal")?"crystal":"full";
        StringBuilder result=new StringBuilder("\nUUID "+p.getUniqueId()+"\n"+connection(p));
        var t=traces.get(p.getUniqueId());
        if(t!=null){
            for(String row:rows(t.series,app.analysis.span))if(relevant(mode,row.split(" ")[0]))result.append("\n").append(row);
        }
        result.append("\nCheck for lag, batched inputs and ordinary manual play. Try /sentinel check ").append(p.getName()).append(" ").append(mode);
        if(t!=null)result.append("\nRecent actions (server ticks)\n").append(String.join("\n",t.actions));
        return result.toString();
    }
    @EventHandler public void quit(PlayerQuitEvent e){
        var id=e.getPlayer().getUniqueId();
        Trace t=traces.remove(id);
        if(t!=null){
            var lines=rows(t.series,app.analysis.span);
            if(!lines.isEmpty()){app.data.set(id+".timingBaseline",String.join(" | ",lines));app.dirty=true;}
        }
        watches.remove(id);notified.remove(id);live.remove(id);live.values().removeIf(id::equals);
    }
    private static boolean sword(Material type){return type.name().endsWith("_SWORD");}
    private void arm(Trace t,Player p,String check,long now){
        Swap s=t.swap;
        if(s==null || s.to()!=p.getInventory().getHeldItemSlot())return;
        double lead=elapsed(s.at(),now);
        if(lead>=0 && lead<=1000)t.back=new Back(check,s.from(),s.to(),now,lead);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        Player p=e.getPlayer();Trace t=trace(p);if(t==null)return;
        long now=System.nanoTime();
        int from=e.getPreviousSlot(),to=e.getNewSlot();
        ItemStack next=p.getInventory().getItem(to);
        if(t.swap!=null)interval(t,"Hotbar",t.swap.at(),now,150);
        if(t.back!=null){
            Back b=t.back;t.back=null;
            double dt=elapsed(b.at(),now);
            boolean match=b.to()==from && b.from()==to && b.lead()<=100 && dt<=100;
            add(t,b.check(),dt,match,Objects.hash(bucket(b.lead()),bucket(dt)),"selection "+fmt(b.lead())+"ms");
        }
        t.swap=new Swap(from,to,now,next==null?Material.AIR:next.getType());
        if(t.anchor!=null && elapsed(t.placed,now)<2000 && t.switches<9){t.path=t.path*10+to+1;t.switches++;}
        action(t,"slot "+(from+1)+" → "+(to+1));
    }
    void placement(Player p){trace(p);}
    void crystal(Player p,long placed,long nanos){
        Trace t=trace(p);if(t==null || placed<t.start || app.manualWeakness.running(p))return;
        long hit=placed+nanos;
        interval(t,"CrystalI",placed,hit,50);
        if(t.lastBlast!=0 && placed>=t.lastBlast)interval(t,"CrystalJ",t.lastBlast,placed,100);
        t.lastBlast=System.nanoTime();
        if(t.swap!=null && sword(t.swap.item()) && sword(p.getInventory().getItemInMainHand().getType())
                && t.swap.to()==p.getInventory().getHeldItemSlot() && t.swap.at()<=hit){
            interval(t,"Sword",t.swap.at(),hit,100);
            arm(t,p,"CrystalK",hit);
        }
    }
    void anchorStart(Player p,Location at){
        Trace t=trace(p);if(t==null)return;
        t.anchor=at;t.placed=System.nanoTime();t.charge=0;t.path=0;t.switches=0;
    }
    void charge(Player p,Location at){
        Trace t=trace(p);
        if(t!=null && at.equals(t.anchor))t.charge=System.nanoTime();
    }
    void blast(Player p,Location at){
        Trace t=trace(p);if(t==null || !at.equals(t.anchor) || t.charge==0)return;
        long now=System.nanoTime();t.anchor=null;
        interval(t,"AnchorH",t.charge,now,100);
        double dt=elapsed(t.placed,now);
        add(t,"AnchorI",dt,t.switches>=2 && t.switches<=6 && dt<=200,t.path,"slot path "+t.path);
    }
    void pop(Player p){
        Trace t=trace(p);if(t!=null){t.pop=System.nanoTime();t.opened=0;t.click=0;}
    }
    void refill(Player p){
        Trace t=trace(p);if(t==null || t.pop==0 || app.totems.external())return;
        long now=System.nanoTime();
        interval(t,"Refill",t.pop,now,150);
        interval(t,"AutoTotemI",t.opened,now,150);
        interval(t,"AutoTotemJ",t.click,now,75);
        t.pop=t.opened=t.click=0;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void open(InventoryOpenEvent e){
        if(!(e.getPlayer() instanceof Player p))return;
        Trace t=traces.get(p.getUniqueId());if(t==null)return;
        t.swap=null;t.back=null;t.anchor=null;
        if(t.pop!=0 && !Panel.isPanel(e.getView()) && !app.totems.external())t.opened=System.nanoTime();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||Panel.isPanel(e.getView()))return;
        Trace t=traces.get(p.getUniqueId());if(t==null)return;
        t.swap=null;t.back=null;
        if(t.pop!=0 && e.getCurrentItem()!=null && e.getCurrentItem().getType()==Material.TOTEM_OF_UNDYING
            && !app.totems.external())t.click=System.nanoTime();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damage(EntityDamageByEntityEvent e){
        if(e.getEntity() instanceof Player p && e.getFinalDamage()>0){
            Trace t=trace(p);if(t!=null){t.damageSource=e.getDamager().getType().name();t.damage=System.nanoTime();action(t,"damage from "+e.getDamager().getType());}
        }
    }
    private boolean gap(Material m){return m==Material.GOLDEN_APPLE || m==Material.ENCHANTED_GOLDEN_APPLE;}
    @EventHandler(priority=EventPriority.MONITOR)
    public void eat(PlayerInteractEvent e){
        if(!e.getAction().isRightClick() || !gap(e.getMaterial()) || e.useItemInHand()==Event.Result.DENY)return;
        Player p=e.getPlayer();Trace t=trace(p);if(t!=null){t.health=p.getHealth();t.apple=System.nanoTime();}
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void consumed(PlayerItemConsumeEvent e){
        if(!gap(e.getItem().getType()))return;
        Trace t=trace(e.getPlayer());if(t==null)return;
        double duration=elapsed(t.apple,System.nanoTime());
        if(duration>=1000 && duration<4000)add(t,"AutoGapB",t.health,t.health<=12,(int)Math.round(t.health*2),"confirmed apple");
        t.apple=0;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void projectile(ProjectileLaunchEvent e){
        Projectile entity=e.getEntity();
        if(!(entity.getShooter() instanceof Player p))return;
        Trace t=trace(p);if(t==null)return;
        long now=System.nanoTime();
        if(entity instanceof EnderPearl){double ms=elapsed(t.damage,now);
            add(t,"AutoPearlB",ms,ms<=150,Objects.hash(bucket(ms),t.damageSource),"damage from "+t.damageSource);t.damage=0;}
        if(entity instanceof ThrownPotion && t.swap!=null && (t.swap.item()==Material.SPLASH_POTION || t.swap.item()==Material.LINGERING_POTION))
            arm(t,p,"AutoPotC",now);
        if(entity instanceof ThrownExpBottle && app.patterns.mending(p)){
            interval(t,"AutoMendB",t.xp,now,200);t.xp=now;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void block(BlockDamageEvent e){
        Player p=e.getPlayer();Trace t=trace(p);if(t==null || t.swap==null)return;
        var item=e.getItemInHand();
        if(item.getType()!=t.swap.item() || !e.getBlock().isPreferredTool(item) || !item.getType().name().matches(".*_(PICKAXE|AXE|SHOVEL|HOE)"))return;
        interval(t,"AutoToolA",t.swap.at(),System.nanoTime(),75);t.swap=null;
    }
    @EventHandler public void respawn(PlayerRespawnEvent e){app.quality.pause(e.getPlayer());}
    @EventHandler public void death(PlayerDeathEvent e){invalidate(e.getEntity().getUniqueId());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void effect(EntityPotionEffectEvent e){
        if(e.getEntity() instanceof Player p) {
            Trace t=traces.get(p.getUniqueId());
            if(t!=null){t.swap=null;t.back=null;t.damage=0;t.apple=0;t.xp=0;}
        }
    }
}
