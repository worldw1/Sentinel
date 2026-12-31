package dev.sentinel;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import java.util.*;

final class Analysis implements Listener {
    private final Sentinel app;
    private final Map<UUID,AnchorPhases> phases=new HashMap<>();
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void damaged(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if(event.getEntity() instanceof Player p && healthy(p) && event.getFinalDamage()>0)
            phases.computeIfAbsent(p.getUniqueId(),k->new AnchorPhases()).damage(Bukkit.getCurrentTick());
    }
    private final Map<UUID,Map<String,Trend>> samples=new HashMap<>();
    private final Map<UUID,Map<String,Integer>> previous=new HashMap<>();
    private final Map<UUID,Integer> moved=new HashMap<>();
    int span,min,percent,cooldown;
    final Set<String> disabled=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    Analysis(Sentinel app){this.app=app;}
    void configure(){
        var c=app.getConfig();
        disabled.clear();disabled.addAll(c.getStringList("disabled-checks"));
        phases.clear();samples.clear();previous.clear();app.patterns.clearAll();
        span=Math.clamp(c.getInt("analysis.window-seconds",300),10,3600)*20;
        min=Math.clamp(c.getInt("analysis.minimum",20),5,2048);
        percent=Math.clamp(c.getInt("analysis.percent",80),50,100);
        cooldown=Math.clamp(c.getInt("analysis.cooldown-seconds",60),5,3600)*20;
    }
    boolean promote(UUID id,Counter.Kind kind) {
        if(kind!=Counter.Kind.ANCHOR3TICK && kind!=Counter.Kind.CRYSTAL)return true;
        boolean crystal=kind==Counter.Kind.CRYSTAL;
        Trend t=samples.getOrDefault(id,Map.of()).get(crystal?"Crystal":"Anchor");
        return t!=null && t.frequent(crystal?t.hits:t.count(3),min,percent);
    }
    boolean healthy(Player p){
        return p!=null && p.getGameMode()==GameMode.SURVIVAL && p.getPing()>=0 && p.getPing()<=180
            && Bukkit.getTPS()[0]>=18.5 && app.quality.reason(p).isEmpty();
    }
    void clear(UUID id){phases.remove(id);app.patterns.clear(id);samples.remove(id);previous.remove(id);moved.remove(id);}
    private Trend sample(Player p,String name,int value,boolean match) {
        Trend t=samples.computeIfAbsent(p.getUniqueId(),k->new TreeMap<>()).computeIfAbsent(name,k->new Trend());
        t.add(Bukkit.getCurrentTick(),span,value,match);
        return t;
    }
    String summary(UUID id){
        StringJoiner result=new StringJoiner(" | ");
        for(var entry:samples.getOrDefault(id,Map.of()).entrySet()){
            Trend t=entry.getValue();
            t.trim(Bukkit.getCurrentTick(),span);
            if(t.total()==0) continue;
            String info=entry.getKey()+" "+t.ratio();
            if(entry.getKey().equals("Anchor")) info+=" [1t "+t.count(1)+", 2t "+t.count(2)+", 3t "+t.count(3)+"]";
            result.add(info);
        }
        return result.length()==0?"No recent eligible samples":result.toString();
    }
    private String pattern(Trend t,String check,boolean qualifies){
        return qualifies && t.due(Bukkit.getCurrentTick(),cooldown)?check+" • "+t.ratio():"";
    }
    private void cycle(Player p,String key,String detail,boolean quick){
        String hold=app.quality.reason(p);
        if(!healthy(p)&&hold.isEmpty())hold="game mode, ping or TPS";
        if(hold.isEmpty()&&(app.lab.busy||app.diagnostics.grouped(p.getUniqueId())||app.manualWeakness.running(p)))hold="load, grouped actions or test";
        if(!app.enabled(key))hold=key+" disabled";
        if(!hold.isEmpty()){
            app.fights.live(p,detail+" • rapid check held: "+hold);
            return;
        }
        int now=Bukkit.getCurrentTick();
        Trend window=sample(p,key,0,quick);
        var recent=window.recent(now);
        String limits=key.equals("AnchorRapid")?"≤2t":"≤10ms";
        boolean due=quick&&recent.rapid()&&window.due(now,cooldown);
        app.fights.live(p,detail+" • "+recent.display()+" "+limits+(due?" • alert":quick&&recent.rapid()?" • cooldown":""));
        if(due)app.report(p,key+" • "+recent.display()+" "+limits+" on distinct ticks • "+detail+" • observe only");
    }
    void anchor(Player p,int ticks,Counter.Kind kind,int chargeGap){
        if(p==null)return;
        app.monitor.action(p,"anchor",ticks);
        cycle(p,"AnchorRapid","anchor "+ticks+"t • charge to blast "+chargeGap+"t",ticks>=1&&ticks<=2);
        if(!healthy(p))return;
        Trend t=sample(p,"Anchor",ticks,ticks<=3);
        String extra=app.patterns.anchor(p,ticks,chargeGap);
        AnchorPhases trace=phases.get(p.getUniqueId());
        if(trace!=null && app.enabled("AnchorG")){
            String cross=trace.record(Bukkit.getCurrentTick(),ticks,chargeGap,span,min,percent,cooldown);
            if(!cross.isEmpty()) extra=cross+(extra.isEmpty()?"":" | "+extra);
        }
        if(kind!=null && app.enabled("AnchorConsistency") && extra.isEmpty())
            extra=pattern(t,"AnchorConsistency "+ticks+"t ×"+t.count(ticks),t.frequent(t.count(ticks),min,percent));
        if(kind!=null && app.enabled(kind.name())) app.flag(p.getUniqueId(),kind,"anchor "+ticks+"t • same duration "+Trend.share(t.count(ticks),t.total()),extra);
        else if(!extra.isEmpty())app.notice(p,extra,true);
    }
    void crystal(Player p,Location at,long nanos,double limit,double angle){
        if(p==null)return;
        double ms=nanos/1e6;
        app.monitor.action(p,"crystal",ms);
        cycle(p,"CrystalRapid",String.format(Locale.ROOT,"crystal %.3fms",ms),ms>=0&&ms<=10);
        if(!healthy(p))return;
        int bucket=(int)Math.round(ms);
        boolean quick=ms<=limit && app.enabled("CrystalA");
        Trend t=sample(p,"Crystal",bucket,quick);
        Trend aim=sample(p,"CrystalTurn",0,angle>100 && ms<=100);
        boolean cadence=app.enabled("CrystalB") && ms<=150 && t.frequent(t.count(bucket),min,percent);
        boolean turns=app.enabled("CrystalC") && aim.frequent(aim.hits,min,percent) && angle>100 && ms<=100;
        String extra=app.patterns.crystal(p,at,ms);
        if(extra.isEmpty())extra=pattern(t,turns?"CrystalC rapid turn "+aim.ratio():"CrystalB repeated "+bucket+"ms ×"+t.count(bucket),cadence||turns);
        String timing=String.format(Locale.ROOT,"%.3f ms • %.1f° • fast %s • same rounded ms %s",ms,angle,Trend.share(t.hits,t.total()),Trend.share(t.count(bucket),t.total()));
        if(quick) app.flag(p.getUniqueId(),Counter.Kind.CRYSTAL,"CrystalA "+timing,extra);
        else if(!extra.isEmpty()) app.notice(p,extra+" | "+timing,true);
        app.weakness.confirmed(p,quick);
    }
    String refillShare(Player p){
        Trend t=samples.getOrDefault(p.getUniqueId(),Map.of()).get("Totem");
        return t==null?"no samples":Trend.share(t.hits,t.total());
    }
    String totem(Player p,int ticks,boolean fast){
        if(!healthy(p))return "";
        Trend t=sample(p,"Totem",ticks,fast);
        int now=Bukkit.getCurrentTick();
        int click=previous.getOrDefault(p.getUniqueId(),Map.of()).getOrDefault("totem-click",now-100);
        Trend inputs=sample(p,"TotemClick",now-click,fast && now-click<=ticks);
        boolean repeated=inputs.frequent(inputs.hits,min,percent);
        String extra=app.patterns.totem(p,ticks,fast);
        if(!extra.isEmpty() || !app.enabled("AutoTotemB"))return extra;
        return pattern(t,"AutoTotemB "+ticks+"t ×"+t.count(ticks)+" inventory "+inputs.ratio(),
            fast && (repeated || t.frequent(t.count(ticks),min,percent)));
    }
    private void interval(Player p,String name,int max) {
        if(!healthy(p) || !app.enabled(name))return;
        int now=Bukkit.getCurrentTick();
        Integer then=previous.computeIfAbsent(p.getUniqueId(),k->new HashMap<>()).put(name,now);
        if(then==null || now-then>=span)return;
        int dt=now-then;
        Trend t=sample(p,name,dt,dt<=max);
        String note=pattern(t,name+" • repeated interval "+dt+"t",dt<=max && t.frequent(t.count(dt),min,percent));
        if(!note.isEmpty())app.notice(p,note,true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void use(ProjectileLaunchEvent event){
        if(!(event.getEntity().getShooter() instanceof Player p))return;
        if(event.getEntity() instanceof ThrownExpBottle && !app.patterns.mending(p))interval(p,"AutoXP",4);
        if(event.getEntity() instanceof ThrownPotion)interval(p,"AutoPot",12);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void move(PlayerMoveEvent e){
        if(e.hasChangedPosition() && !e.getPlayer().isInsideVehicle())
            moved.put(e.getPlayer().getUniqueId(),Bukkit.getCurrentTick());
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p) || !healthy(p) || Panel.isPanel(e.getView()))return;
        int slot=e.getHotbarButton();
        ItemStack from=e.getCurrentItem();
        if(!Bukkit.getPluginManager().isPluginEnabled("TotemGuard") && from!=null
            && from.getType()==Material.TOTEM_OF_UNDYING) {
            previous.computeIfAbsent(p.getUniqueId(),k->new HashMap<>()).put("totem-click",Bukkit.getCurrentTick());
            return;
        }
        if(slot>=0 && slot<9 && from!=null && !from.getType().isAir() && from.getType()!=Material.TOTEM_OF_UNDYING
           && p.getInventory().getItem(slot)==null) {
            Material type=from.getType();
            Bukkit.getScheduler().runTask(app,()->{
                if(!p.isOnline())return;
                ItemStack item=p.getInventory().getItem(slot);
                if(item!=null && item.getType()==type && healthy(p)) {
                    interval(p,"AutoRefill",12);
                    app.patterns.refill(p,slot,type);
                }
            });
            return;
        }
        if(!app.enabled("InventoryMove") || Bukkit.getPluginManager().isPluginEnabled("GrimAC"))return;
        int now=Bukkit.getCurrentTick();
        boolean walking=now-moved.getOrDefault(p.getUniqueId(),now-10)<=1;
        Trend t=sample(p,"InventoryMove",0,walking);
        String note=pattern(t,"InventoryMove",walking && t.frequent(t.hits,min,percent));
        if(!note.isEmpty())app.notice(p,note,true);
    }
    @EventHandler public void quit(PlayerQuitEvent e){app.cases.baseline(e.getPlayer());clear(e.getPlayer().getUniqueId());}
}
