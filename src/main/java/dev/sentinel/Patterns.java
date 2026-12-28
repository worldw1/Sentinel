package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.enchantments.Enchantment;

final class Patterns implements Listener {
    private final Sentinel app;
    private record Target(UUID world,int x,int y,int z) {}
    private static final class State {
        final Map<String,Integer> times=new HashMap<>();
        final Map<String,Trend> trends=new TreeMap<>();
        final CrystalCycles cycles=new CrystalCycles();
        final Accuracy.Sequence actions=new Accuracy.Sequence();
        int swaps, totemSlot=-1, lastCombat=-1, fights;
        Target last;
        int from=-1,to=-1,swapTick,returnSlot=-1,breakTick;
        int lastReview=-1;
        int refillFight=-1;
        final Map<Integer,Integer> previousFight=new HashMap<>(), thisFight=new HashMap<>();
    }
    private final Map<UUID,State> states=new HashMap<>();
    Patterns(Sentinel app){this.app=app;}
    void clear(UUID id){states.remove(id);}
    void clearAll(){states.clear();}
    String summary(UUID id){
        State state=states.get(id);
        if(state==null)return "No pattern samples";
        var message=new StringJoiner(" | ");
        state.trends.forEach((name,t)->{
            t.trim(Bukkit.getCurrentTick(),app.analysis.span);
            if(t.total()>0)message.add(name+" strongest "+Collections.max(t.matches.isEmpty()?List.of(0):t.matches.values())+"/"+t.total());
        });
        return message.length()==0?"No pattern samples":message.toString();
    }
    private State state(Player p){return states.computeIfAbsent(p.getUniqueId(),k->new State());}
    private int gap(State s,String tag){
        int now=Bukkit.getCurrentTick();
        Integer previous=s.times.put(tag,now);
        return previous==null?-1:now-previous;
    }
    private String test(Player p,State s,String name,int value,boolean match,String description){
        if(!app.enabled(name))return "";
        int now=Bukkit.getCurrentTick();
        Trend t=s.trends.computeIfAbsent(name,k->new Trend());
        t.add(now,app.analysis.span,value,match);
        if(!match || !t.frequent(t.matching(value),app.analysis.min,app.analysis.percent))return "";
        if(s.lastReview==now || !t.due(now,app.analysis.cooldown))return "";
        s.lastReview=now;
        return name+" • "+description+" • "+t.matching(value)+"/"+t.total();
    }
    private String sequence(Player p,State s,String action){
        String key=s.actions.record(Bukkit.getCurrentTick(),action);
        if(key==null)return "";
        // Compare each phase independently so rotating sequences have the same representation.
        String[] parts=key.split("-");
        String smallest=key;
        for(int i=0;i<parts.length;i++){
            String rotated=String.join("-",parts);
            if(rotated.compareTo(smallest)<0)smallest=rotated;
            Collections.rotate(Arrays.asList(parts),1);
        }
        return test(p,s,"MacroA",smallest.hashCode(),true,smallest);
    }
    String anchor(Player p,int ticks,int chargeGap){
        State s=state(p);
        int delay=gap(s,"anchor");
        int swaps=s.swaps;s.swaps=0;
        String result=sequence(p,s,"anchor");
        if(delay<1)return result;
        String d=test(p,s,"AnchorD",ticks*1000+Math.min(999,delay),ticks<=5&&delay<=30,"cycle "+delay+"t, finish "+ticks+"t");
        String e=test(p,s,"AnchorE",swaps,swaps>=2 && swaps<=8 && delay<=30,swaps+" slot changes per cycle");
        String f=test(p,s,"AnchorF",chargeGap,chargeGap>=0 && chargeGap<=1 && ticks<=4,
            "charge to blast "+chargeGap+"t");
        return result+d+e+f;
    }
    String crystal(Player p,Location at,double ms){
        State s=state(p);
        Target t=new Target(at.getWorld().getUID(),at.getBlockX(),at.getBlockY(),at.getBlockZ());
        boolean changed=s.last!=null && !s.last.equals(t) && s.last.world.equals(t.world);
        s.last=t;
        int now=Bukkit.getCurrentTick();
        int slot=p.getInventory().getHeldItemSlot();
        s.returnSlot=s.to==slot && now-s.swapTick<=1 && p.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD") ? s.from:-1;
        s.breakTick=now;
        int delay=gap(s,"crystal");
        String result=sequence(p,s,"crystal");
        if(app.enabled("CrystalH") && !app.manualWeakness.running(p)) {
            String joint=s.cycles.record(now,ms,app.analysis.span,app.analysis.min,app.analysis.percent,app.analysis.cooldown);
            if(!joint.isEmpty() && result.isEmpty()) {
                result=joint;
                s.lastReview=now;
            }
        }
        if(delay<1)return result;
        String d=test(p,s,"CrystalD",delay,delay<=8 && ms<=150,"break cycle "+delay+"t");
        String e=test(p,s,"CrystalE",changed?1:0,changed && delay<=5 && ms<=150,"rapid placement location changes");
        int bucket=(int)Math.round(ms*10);
        String f=test(p,s,"CrystalF",bucket,ms<=20 && delay<=10,"repeat "+bucket/10.0+"ms placement to hit");
        return result+d+e+f;
    }
    String totem(Player p,int ticks,boolean fast){
        State s=state(p);
        int now=Bukkit.getCurrentTick();
        int source=s.totemSlot;
        s.totemSlot=-1;
        String c=test(p,s,"AutoTotemC",source,fast && source>=0 && now-s.times.getOrDefault("click",now-100)<=ticks,"repeated source slot "+source);
        if(s.lastCombat<0 || now-s.lastCombat>200)return c;
        if(!Bukkit.getPluginManager().isPluginEnabled("TotemGuard"))
            c+=test(p,s,"AutoTotemG",source*100+ticks,fast && source>=9 && source<36 && now-s.times.getOrDefault("click",now-100)<=ticks,
                "combat slot "+source+" refill "+ticks+"t");
        if(s.refillFight!=s.fights){
            s.previousFight.clear();s.previousFight.putAll(s.thisFight);s.thisFight.clear();
            s.refillFight=s.fights;
        }
        if(fast)s.thisFight.put(ticks,now);
        Integer prior=s.previousFight.get(ticks);
        String d=test(p,s,"AutoTotemD",ticks,fast&&prior!=null&&now-prior<app.analysis.span,"same refill timing across combat sessions");
        return c+d;
    }
    private void emit(Player p,String line){if(!line.isEmpty())app.notice(p,line,true);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void combat(EntityDamageByEntityEvent e){
        if(!(e.getEntity() instanceof Player p) || !app.analysis.healthy(p))return;
        State s=state(p);
        int now=Bukkit.getCurrentTick();
        if(s.lastCombat<0 || now-s.lastCombat>200)s.fights++;
        s.lastCombat=now;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        Player p=e.getPlayer();
        if(!app.analysis.healthy(p))return;
        State s=state(p);s.swaps++;
        int now=Bukkit.getCurrentTick();
        if(s.returnSlot>=0 && !app.manualWeakness.running(p)) {
            int dt=now-s.breakTick;
            emit(p,test(p,s,"CrystalG",dt,dt>=0 && dt<=1 && e.getNewSlot()==s.returnSlot,"return to prior slot in "+dt+"t"));
        }
        s.returnSlot=-1;
        s.swapTick=now;s.from=e.getPreviousSlot();s.to=e.getNewSlot();

    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p) || !p.getInventory().equals(e.getClickedInventory())
           || e.getCurrentItem()==null || e.getCurrentItem().getType()!=Material.TOTEM_OF_UNDYING ||
           Bukkit.getPluginManager().isPluginEnabled("TotemGuard") || !app.analysis.healthy(p))return;
        State s=state(p);s.totemSlot=e.getSlot();gap(s,"click");
    }
    void refill(Player p,int slot,Material type) {
        State s=state(p);
        int dt=gap(s,"refill");
        if(dt>0)emit(p,test(p,s,"AutoRefillB",Objects.hash(slot,type,dt),dt<=12,"repeated "+type+" refill slot "+slot+" after "+dt+"t"));
    }
    boolean mending(Player p){
        if(!app.enabled("AutoMend"))return false;
        for(var armor:p.getInventory().getArmorContents())if(armor!=null && armor.containsEnchantment(Enchantment.MENDING)
                && armor.getItemMeta() instanceof Damageable meta && meta.hasDamage())return true;
        return false;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void projectile(ProjectileLaunchEvent e){
        if(!(e.getEntity().getShooter() instanceof Player p) || !app.analysis.healthy(p))return;
        State s=state(p);
        if(e.getEntity() instanceof ThrownPotion){
            int since=Bukkit.getCurrentTick()-s.lastCombat;
            if(s.lastCombat>=0 && since<=200)
                emit(p,test(p,s,"AutoPotB",since,since>=0 && since<=3,"potion "+since+"t after damage"));
        }
        if(e.getEntity() instanceof EnderPearl){
            int delay=Bukkit.getCurrentTick()-s.lastCombat;
            String note=sequence(p,s,"pearl");
            emit(p,note+test(p,s,"AutoPearl",delay,s.lastCombat>=0&&delay>=0&&delay<=5,"pearl "+delay+"t after damage"));
        }
        if(e.getEntity() instanceof ThrownExpBottle){
            boolean damaged=mending(p);
            int dt=gap(s,"mend");
            if(damaged && dt>0) emit(p,test(p,s,"AutoMend",dt,dt<=4,"XP while damaged Mending armor equipped, "+dt+"t interval"));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void eat(PlayerItemConsumeEvent e){
        Player p=e.getPlayer();
        if(!app.analysis.healthy(p) || (e.getItem().getType()!=Material.GOLDEN_APPLE && e.getItem().getType()!=Material.ENCHANTED_GOLDEN_APPLE))return;
        State s=state(p);
        String note=sequence(p,s,"apple");
        int dt=gap(s,"apple");
        emit(p,note+(dt<1?"":test(p,s,"AutoGap",dt,dt<=100,"consumption cycle "+dt+"t")));
    }
    @EventHandler public void quit(PlayerQuitEvent e){clear(e.getPlayer().getUniqueId());}
}
