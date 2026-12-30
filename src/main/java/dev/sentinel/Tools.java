package dev.sentinel;

import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;

final class Tools implements Listener {
    private final Sentinel app;
    private final Map<UUID,Integer> freezes=new HashMap<>();
    private final Map<UUID,UUID> observing=new HashMap<>();
    Tools(Sentinel app){this.app=app;}
    boolean frozen(Player p){return freezes.containsKey(p.getUniqueId());}
    private void thaw(Player p){
        if(freezes.remove(p.getUniqueId())!=null)p.sendMessage("Sentinel • Movement restored.");
    }
    void tick(int now){
        for(UUID id:List.copyOf(freezes.keySet())) if(now-freezes.get(id)>=600){
            Player p=Bukkit.getPlayer(id);
            if(p!=null) thaw(p);else freezes.remove(id);
        }
    }
    private String key(Player p){return "return."+p.getUniqueId();}
    private void restore(Player p){
        String k=key(p);
        if(!app.data.contains(k))return;
        observing.remove(p.getUniqueId());
        if(p.getGameMode()==GameMode.SPECTATOR)p.setSpectatorTarget(null);
        Location place=app.data.getLocation(k+".place");
        GameMode mode=GameMode.valueOf(app.data.getString(k+".mode","SURVIVAL"));
        if(place==null || !place.isWorldLoaded())place=p.getWorld().getSpawnLocation();
        boolean back=p.teleport(place);
        p.setGameMode(mode);
        if(back && p.getGameMode()==mode)app.data.set(k,null);
        else p.sendMessage("Could not fully restore. Retry /sentinel return.");
        app.dirty=true;
        app.save();
    }
    void close(){
        for(Player p:Bukkit.getOnlinePlayers()){thaw(p);restore(p);}
    }
    @EventHandler public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(app.data.contains(key(p)))Bukkit.getScheduler().runTask(app,()->{if(p.isOnline())restore(p);});
    }
    @EventHandler public void leave(PlayerQuitEvent e){
        Player p=e.getPlayer();
        thaw(p);restore(p);
        for(var entry:Map.copyOf(observing).entrySet())if(entry.getValue().equals(p.getUniqueId())){
            Player staff=Bukkit.getPlayer(entry.getKey()); if(staff!=null)restore(staff);
        }
    }
    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e){
        if(frozen(e.getPlayer()) && e.hasChangedPosition() && !(e instanceof PlayerTeleportEvent))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void click(InventoryClickEvent e){
        if(e.getWhoClicked() instanceof Player p && frozen(p))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void interact(PlayerInteractEvent e){if(frozen(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void damage(EntityDamageByEntityEvent e){
        if(e.getDamager() instanceof Player a && frozen(a) || e.getEntity() instanceof Player b && frozen(b))e.setCancelled(true);
    }
    List<String> top(){
        return app.data.getKeys(false).stream().filter(k->app.data.contains(k+".name") && app.data.getInt(k+".requests")>0)
            .sorted(Comparator.comparingInt((String k)->app.data.getInt(k+".requests")).reversed())
            .limit(10).map(k->app.data.getString(k+".name")+" | "+app.data.getInt(k+".requests")+" reviews").toList();
    }
    List<String> watchlist(){
        var section=app.data.getConfigurationSection("watchlist");
        if(section==null)return List.of();
        return section.getKeys(false).stream().map(section::getString).toList();
    }
    boolean run(CommandSender s,String sub,String[] args,boolean admin){
        if(!Set.of("watchlist","spectate","freeze","unfreeze","return","evidence","export","top","reset").contains(sub))return false;
        boolean mod=admin || s.hasPermission("sentinel.moderate");
        if(sub.equals("return") && s instanceof Player staff){restore(staff);return true;}
        if(!mod && !(Set.of("top","evidence").contains(sub) && (app.allowed(s,"review")||app.allowed(s,"progress")))){
            s.sendMessage("Staff permission required.");return true;
        }
        if(sub.equals("top")){s.sendMessage("Review totals • "+top());return true;}
        if(sub.equals("watchlist") && args.length==1){s.sendMessage("Watchlist • "+watchlist());return true;}
        if(args.length<2){s.sendMessage("Specify a player.");return true;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p!=null&&s instanceof Player viewer&&!viewer.canSee(p)){s.sendMessage("Unknown player.");return true;}
        String id=p!=null?p.getUniqueId().toString():app.data.getKeys(false).stream()
            .filter(k->args[1].equalsIgnoreCase(app.data.getString(k+".name"))).findFirst().orElse(null);
        if(id==null){s.sendMessage("Unknown player.");return true;}
        UUID uuid=UUID.fromString(id);
        if(sub.equals("export")||sub.equals("evidence")){
            var lines=new ArrayList<String>();
            lines.add(args[1]+" • "+id);lines.add(app.analysis.summary(uuid));lines.addAll(app.data.getStringList(id+".history"));
            if(sub.equals("export")){
                lines.add("Owner "+app.data.getString(id+".owner","unassigned"));
                lines.add("Bookmark");lines.addAll(app.data.getStringList(id+".bookmark"));
                lines.add("Saved review timeline");lines.addAll(app.data.getStringList(id+".lastTimeline"));lines.addAll(app.data.getStringList(id+".after"));
                lines.addAll(app.desk.timing(uuid));lines.addAll(app.data.getStringList(id+".combatSessions"));
                app.staffWatch.history(uuid).forEach(lines::add);
                if(p!=null){
                    lines.add(app.quality.describe(p));lines.add("Last 180 seconds");lines.addAll(app.desk.timeline(p,180));
                    app.lab.cases(p).stream().limit(20).map(app.lab::describe).forEach(lines::add);
                }
            }
            if(sub.equals("export")&&p!=null)lines.addAll(app.fights.lines(p,12000,"case"));
            if(sub.equals("export")&&p!=null)lines.addAll(app.precision.lines(p,"patterns"));
            if(sub.equals("evidence"))lines.stream().limit(10).forEach(s::sendMessage);
            else app.lab.export(s,id+"-evidence",lines);
            return true;
        }
        if(sub.equals("reset")){
            if(!admin || args.length!=3 || !args[2].equals("confirm")){
                s.sendMessage("Admin only. Reset counters with /sentinel reset "+args[1]+" confirm");return true;
            }
            for(Counter.Kind kind:Counter.Kind.values()){
                app.data.set(id+"."+kind,null);app.data.set(id+"."+kind+"-last",null);
            }
            app.analysis.clear(uuid);app.monitor.clear(uuid);app.data.set(id+".signals",null);
            app.dirty=true;s.sendMessage("Counters reset. Review history retained.");
        }else if(sub.equals("watchlist")){
            if(args.length!=3 || !List.of("add","remove").contains(args[2])){
                s.sendMessage("/sentinel watchlist <player> add|remove");return true;
            }
            app.data.set(id+".name",args[1]);
            app.data.set("watchlist."+id,args[2].equals("add")?args[1]:null);app.dirty=true;
            s.sendMessage("Watchlist • "+watchlist());
        }else if(p==null || p==s){s.sendMessage("Choose another online player.");return true;}
        else if(sub.equals("spectate") && s instanceof Player staff){
            if(app.data.contains(key(staff)) || staff.getGameMode()==GameMode.SPECTATOR){
                staff.sendMessage("Return from spectator mode first.");return true;
            }
            app.data.set(key(staff)+".place",staff.getLocation());
            app.data.set(key(staff)+".mode",staff.getGameMode().name());
            app.dirty=true;app.save();
            if(app.dirty){app.data.set(key(staff),null);staff.sendMessage("Return point was not saved.");return true;}
            staff.setGameMode(GameMode.SPECTATOR);
            if(staff.getGameMode()!=GameMode.SPECTATOR || !staff.teleport(p)){restore(staff);return true;}
            observing.put(staff.getUniqueId(),uuid);
            staff.setSpectatorTarget(p);staff.sendMessage("Use /sentinel return to exit.");
        }else if(sub.equals("freeze")){
            if(p.isOp() || p.hasPermission("sentinel.exempt.freeze") || !p.isOnGround() || p.isInsideVehicle()){
                s.sendMessage("Player exempt, airborne or riding.");return true;
            }
            freezes.put(uuid,Bukkit.getCurrentTick());p.sendMessage("Staff temporarily paused movement for up to 30 seconds.");
            s.sendMessage("Temporary freeze applied.");
        }else if(sub.equals("unfreeze")){thaw(p);s.sendMessage("Freeze cleared.");}
        else {s.sendMessage("Run this in game.");return true;}
        app.getLogger().info(s.getName()+" used "+sub+" on "+args[1]);
        return true;
    }
}
