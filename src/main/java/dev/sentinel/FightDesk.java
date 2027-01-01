package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;

final class FightDesk implements Listener {
    private final Sentinel app;
    private final Map<UUID,Map<String,FightSlice>> active=new HashMap<>();
    FightDesk(Sentinel app){this.app=app;}

    void audit(){
        active.keySet().removeIf(id->{
            Player p=Bukkit.getPlayer(id);
            return p==null || !app.analysis.healthy(p) || app.manualWeakness.running(p);
        });
    }

    void record(Player p,String key,int duration,boolean fast){
        if(p==null)return;
        if(!app.analysis.healthy(p)||app.manualWeakness.running(p)){
            active.remove(p.getUniqueId());
            return;
        }
        int tick=Bukkit.getCurrentTick();
        var slice=active.computeIfAbsent(p.getUniqueId(),id->new TreeMap<>())
            .computeIfAbsent(key,id->new FightSlice());
        if(!slice.add(new FightSlice.Point(tick,duration,p.getPing(),(int)(Bukkit.getTPS()[0]*10),fast)))return;
        if(app.getConfig().getBoolean("session-review.enabled",false) && fast){

            if(slice.review(tick))app.notice(p,"Session review "+key+" | "+slice.summary(tick)+" | inspect before action",true);
        }
    }

    private final Map<UUID,ArrayDeque<String>> recent=new LinkedHashMap<>();
    void remember(Player p,String detail){
        if(recent.size()>=500 && !recent.containsKey(p.getUniqueId()))recent.remove(recent.keySet().iterator().next());
        var rows=recent.computeIfAbsent(p.getUniqueId(),k->new ArrayDeque<>());
        while(rows.size()>=8)rows.removeFirst();
        rows.addLast(java.time.Instant.now()+" "+detail.substring(0,Math.min(detail.length(),240)));
    }

    private void dashboard(Player staff,Player target,Map<String,FightSlice> map,int tick,boolean admin){
        var aqua=net.kyori.adventure.text.format.NamedTextColor.AQUA;
        staff.sendMessage(net.kyori.adventure.text.Component.text("SENTINEL   /   "+target.getName()+"   /   600 ticks",aqua));
        map.forEach((key,slice)->staff.sendMessage(key+"   "+slice.summary(tick)));
        var controls=net.kyori.adventure.text.Component.empty();
        for(String action:List.of("refresh","history","export")){
            if(action.equals("export")&&!admin)continue;
            String cmd="/sentinel session "+target.getName()+" "+action;
            controls=controls.append(net.kyori.adventure.text.Component.text("["+action+"]  ",aqua)
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(cmd)));
        }
        staff.sendMessage(controls);
    }

    private final Map<UUID,Integer> exportAt=new HashMap<>();

    void command(org.bukkit.command.CommandSender staff,String[] args,boolean admin){
        if(!admin && !app.allowed(staff,"review")){staff.sendMessage("Review role required.");return;}
        if(args.length<2){staff.sendMessage("/sentinel session <player>");return;}
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null || (staff instanceof Player viewer && !viewer.canSee(p))){
            staff.sendMessage("Choose a visible online player.");return;
        }
        var map=active.get(p.getUniqueId());
        if(args.length>2 && args[2].equalsIgnoreCase("history")){
            var rows=recent.get(p.getUniqueId());
            if(rows==null)staff.sendMessage("No reviews retained.");
            else rows.forEach(row->staff.sendMessage(row));
            return;
        }
        if(map==null){staff.sendMessage("No eligible samples.");return;}
        int now=Bukkit.getCurrentTick();
        if(args.length>2 && args[2].equalsIgnoreCase("export")){
            if(!admin){staff.sendMessage("Admin role required.");return;}
            if(map.values().stream().allMatch(slice->slice.rows(now).isEmpty())){
                staff.sendMessage("No current samples to export.");return;
            }
            Integer last=exportAt.get(p.getUniqueId());
            if(last!=null && now-last<200){
                staff.sendMessage("Please wait ten seconds between exports for the same player.");return;
            }
            exportAt.put(p.getUniqueId(),now);
            var csv=new StringBuilder("mechanic,age_ticks,duration,ping_ms,tps_tenths,fast\n");
            map.forEach((key,slice)->slice.rows(now).forEach(row->csv.append(key).append(",")
                .append(now-row.tick()).append(",").append(row.duration()).append(",")
                .append(row.ping()).append(",").append(row.tps()).append(",").append(row.fast()).append("\n")));
            var folder=app.getDataFolder().toPath().resolve("exports");
            String filename=p.getUniqueId()+"-"+UUID.randomUUID()+".csv";
            String snapshot=csv.toString();
            Bukkit.getScheduler().runTaskAsynchronously(app,()->{
                try{
                    java.nio.file.Files.createDirectories(folder);
                    java.nio.file.Files.writeString(folder.resolve(filename),snapshot,java.nio.file.StandardOpenOption.CREATE_NEW);
                    Bukkit.getScheduler().runTask(app,()->staff.sendMessage("Saved exports/"+filename));
                }catch(java.io.IOException ex){
                    Bukkit.getScheduler().runTask(app,()->staff.sendMessage("Export failed. Check directory access."));
                }
            });
            return;
        }
        if(staff instanceof Player viewer){
            dashboard(viewer,p,map,now,admin);
            return;
        }
        staff.sendMessage("Session / "+p.getName()+" / last 600 ticks");
        map.forEach((key,slice)->staff.sendMessage(key+" | "+slice.summary(now)));
    }

    @EventHandler public void quit(PlayerQuitEvent e){exportAt.remove(e.getPlayer().getUniqueId());active.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){active.remove(e.getEntity().getUniqueId());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e){active.remove(e.getPlayer().getUniqueId());}
}
