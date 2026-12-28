package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;

final class CombatBursts implements Listener {
    private final Sentinel app;
    private final Map<UUID,State> states=new HashMap<>();
    private static final Material TOTEM=Material.TOTEM_OF_UNDYING;
    private static final class State {
        final Map<String,BurstWindow> windows=new TreeMap<>();
        final Map<String,Integer> cooldown=new HashMap<>();
        final ArrayDeque<String> history=new ArrayDeque<>();
        Integer click, close, slot, pop, watch;
        int lastReport; boolean reported;
        boolean startedMain, startedOff, mainDone, offDone;
        int last;
    }
    CombatBursts(Sentinel app){this.app=app;}
    void clear(){states.clear();}
    private State state(Player p){
        if(!app.analysis.healthy(p)||app.manualWeakness.running(p))return null;
        return states.computeIfAbsent(p.getUniqueId(),k->new State());
    }
    private void sample(Player p,State s,String key,String value,boolean fast,int count,int span){
        if(!app.enabled(key))return;
        int now=Bukkit.getCurrentTick();
        s.last=now;
        if(key.startsWith("Totem")||key.equals("DoubleHand")||key.equals("InventoryClose")||key.equals("SlotPlace"))app.sessions.context(p,key+" "+value);
        if(s.history.size()>=12)s.history.removeFirst();
        s.history.addLast(now+"t "+key+" "+value);
        if(s.watch!=null && (!s.reported || now-s.lastReport>=10)){
            s.reported=true;s.lastReport=now;
            app.report(p,"Manual burst • "+key+" "+value);
        }
        if(count==0)return;
        BurstWindow window=s.windows.computeIfAbsent(key,k->new BurstWindow());
        if(!window.add(now,fast,count,span))return;
        Integer prior=s.cooldown.get(key);
        if(prior!=null && now-prior<app.analysis.cooldown)return;
        s.cooldown.put(key,now);
        app.sessions.burst(p,key);
        app.notice(p,key+" • two bursts of "+count+" qualifying ticks in "+span+"t each • latest "+value+" • counted in last "+span+"t "+window.share(),true);
    }
    void crystal(Player p,long nanos){
        State s=state(p);if(s==null)return;
        sample(p,s,"CrystalBurst",String.format(Locale.ROOT,"%.3f ms place to hit",nanos/1e6),nanos>=0&&nanos<=100000000L,6,20);
    }
    void anchor(Player p,int ticks){
        if(p==null)return;
        State s=state(p);if(s==null)return;
        sample(p,s,"AnchorBurst",ticks+"t inclusive",ticks>=1&&ticks<=3,4,40);
    }
    void place(Player p,String type){
        State s=state(p);if(s==null)return;
        int now=Bukkit.getCurrentTick();
        if(s.slot!=null && now-s.slot<=10)
            sample(p,s,"SlotPlace",type+" "+(now-s.slot)+"t after slot change",false,0,0);
        if(s.close!=null && now-s.close<=10)
            sample(p,s,"ClosePlace",type+" "+(now-s.close)+"t after close",now-s.close<=1,5,200);
        s.slot=s.close=null;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void slot(PlayerItemHeldEvent e){
        State s=state(e.getPlayer());if(s!=null)s.slot=Bukkit.getCurrentTick();
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||Panel.isPanel(e.getView()))return;
        State s=state(p);if(s==null)return;
        s.click=e.getClickedInventory()!=null&&e.getAction()!=InventoryAction.NOTHING?Bukkit.getCurrentTick():null;
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void close(InventoryCloseEvent e){
        if(!(e.getPlayer() instanceof Player p))return;
        State s=states.get(p.getUniqueId());if(s==null)return;
        int now=Bukkit.getCurrentTick();
        Integer click=s.click;s.click=s.close=null;
        if(click==null||now-click>40||Panel.isPanel(e.getView())||state(p)==null||
           e.getReason()!=InventoryCloseEvent.Reason.PLAYER)return;
        s.close=now;
        sample(p,s,"InventoryClose",(now-click)+"t since click",false,0,0);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pop(EntityResurrectEvent e){
        if(!(e.getEntity() instanceof Player p)||e.getHand()==null||app.totems.external())return;
        State s=state(p);if(s==null)return;
        var inv=p.getInventory();
        if(inv.getItem(e.getHand()).getType()!=TOTEM)return;
        s.pop=Bukkit.getCurrentTick();
        s.mainDone=s.offDone=false;
        s.startedMain=e.getHand()!=EquipmentSlot.HAND&&inv.getItemInMainHand().getType()==TOTEM;
        s.startedOff=e.getHand()!=EquipmentSlot.OFF_HAND&&inv.getItemInOffHand().getType()==TOTEM;
    }
    private void hands(Player p,State s,int now){
        if(s.pop==null)return;
        int dt=now-s.pop;
        if(dt>40||app.totems.external()){s.pop=null;return;}
        if(dt<1)return;
        var inv=p.getInventory();
        boolean main=inv.getItemInMainHand().getType()==TOTEM,off=inv.getItemInOffHand().getType()==TOTEM;
        if(main&&!s.startedMain&&!s.mainDone){
            s.mainDone=true;sample(p,s,"TotemMain",dt+"t after pop",false,0,0);
        }
        if(off&&!s.startedOff&&!s.offDone){
            s.offDone=true;sample(p,s,"TotemOff",dt+"t after pop",false,0,0);
        }
        if(main&&off){
            sample(p,s,"DoubleHand",dt+"t to totems in both hands"+(s.startedOff||s.startedMain?" (one pre-held)":""),dt<=3&&!s.startedMain&&!s.startedOff,3,300);
            s.pop=null;
        }
    }
    void tick(int now){
        states.entrySet().removeIf(entry->{
            Player p=Bukkit.getPlayer(entry.getKey());State s=entry.getValue();
            if(p==null)return true;
            if(s.slot!=null&&now-s.slot>10)s.slot=null;
            if(s.close!=null&&now-s.close>10)s.close=null;
            if(s.click!=null&&now-s.click>40)s.click=null;
            if(s.watch!=null&&now-s.watch>=300){s.watch=null;app.report(p,"Manual burst ended");}
            if(!app.analysis.healthy(p)||app.manualWeakness.running(p)){
                s.windows.clear();s.click=s.slot=s.close=s.pop=null;
            }else hands(p,s,now);
            return s.watch==null&&s.pop==null&&now-s.last>Math.max(1200,app.analysis.cooldown)&&s.slot==null&&s.click==null&&s.close==null;
        });
    }
    boolean command(CommandSender sender,String sub,String[] args,boolean admin){
        if(!sub.equals("check")||args.length!=3||(!admin&&!sender.hasPermission("sentinel.check")))return false;
        String mode=args[2].toLowerCase(Locale.ROOT);
        if(!Set.of("burst","recent","stop").contains(mode))return false;
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null||(sender instanceof Player viewer&&!viewer.canSee(p))){
            if(mode.equals("stop"))return false;
            sender.sendMessage("Choose a visible online player.");return true;
        }
        State s=states.get(p.getUniqueId());
        if(mode.equals("stop")){
            if(s==null||s.watch==null)return false;
            s.watch=null;sender.sendMessage("Burst watch stopped.");return true;
        }
        if(mode.equals("recent")){
            if(s==null||s.history.isEmpty())sender.sendMessage("No recent eligible actions.");
            else for(String row:s.history)sender.sendMessage(p.getName()+" • "+row);
        }else{
            s=state(p);
            if(s==null)sender.sendMessage("Timing paused. Check connection, Survival and active tests.");
            else {s.reported=false;s.watch=Bukkit.getCurrentTick();sender.sendMessage("Watching eligible actions for 300 ticks.");}
        }
        return true;
    }
    @EventHandler public void quit(PlayerQuitEvent e){states.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){states.remove(e.getEntity().getUniqueId());}
    @EventHandler(ignoreCancelled=true) public void teleport(PlayerTeleportEvent e){states.remove(e.getPlayer().getUniqueId());}
}
