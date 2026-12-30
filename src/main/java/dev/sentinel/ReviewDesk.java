package dev.sentinel;

import java.time.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.command.CommandSender;

final class ReviewDesk {
    private final Sentinel app;
    final Map<UUID,CombatLog> logs=new HashMap<>();
    final Map<String,String> worlds=new HashMap<>();
    final Map<String,String> help=new LinkedHashMap<>();
    final Map<UUID,Map<String,DoubleSummaryStatistics>> sessions=new HashMap<>();
    ReviewDesk(Sentinel app){
        this.app=app;
        help.put("CrystalAdaptive","Similar crystal timing distributions across fights. Tick grouping can repeat.");
        help.put("CrystalChainAdvanced","Blast to placement to hit rhythm. Compare server batching.");
        help.put("CrystalInterrupt","Denied crystal placement to confirmed blast. Check protection plugins.");
        help.put("CrystalDamageSync","Melee damage dealt to subsequent own crystal blast. Combos are common.");
        help.put("AnchorAdaptive","Similar anchor timing distributions. Check normal player rhythm.");
        help.put("AnchorChargePrecision","Placement to charge interval. Tick grouping may dominate.");
        help.put("AnchorDetonatePrecision","Charge to trigger interval. Check server scheduling.");
        help.put("SafeAnchorGeometry","Cover direction relative to opponent. Terrain constrains placement.");
        help.put("SafeAnchorSequence","Cover, charge, latest slot and trigger order. Hotkeys can repeat.");
        help.put("CombatSwapPrecision","Weapon hit to item selection. Normal hotkeys can be quick.");
        help.put("AutoTrapPrecision","Multiple nearby trap blocks. Check confined terrain.");
        help.put("AutoObsidian","Own obsidian to crystal on that block. Building can repeat.");
        help.put("AutoMendPrecision","XP bottle to repair event. Nearby XP can be unrelated.");
        help.put("AutoPotionPrecision","Damage to potion use. Compare health and item use duration.");
        help.put("AutoShield","Damage to shield use. The player might already be blocking.");
        help.put("CombatRecovery","Denied placement to another combat action. Region rules may interfere.");
        help.put("CrystalPrecision","Confirmed placement to direct hit. Check grouped packets.");
        help.put("TotemPrecision","Action preceding observed refill. A nearby action may be unrelated.");
        help.put("AnchorPrecision","Placement to confirmed trigger. Repeated intervals may reflect ticks.");
        help.put("SafeAnchorPrecision","Quick adjacent cover. It does not prove damage protection.");
    }
    void configure(){
        flush();worlds.clear();logs.clear();
        var section=app.getConfig().getConfigurationSection("fight-review.worlds");
        if(section!=null)for(String k:section.getKeys(false))worlds.put(k,section.getString(k,"survival").toLowerCase(Locale.ROOT));
    }
    String context(Player p){return CombatLog.context(p.getWorld().getName(),worlds);}
    void expire(){
        long now=System.nanoTime();
        logs.values().removeIf(log->log.empty(now));
    }
    void record(Player p,String line){
        app.shadow.record(p,line);
        logs.computeIfAbsent(p.getUniqueId(),k->new CombatLog(180,Math.clamp(app.getConfig().getInt("shadow-mode.timeline-cap",2048),128,4096))).record(System.nanoTime(),Bukkit.getCurrentTick(),line);
    }
    List<String> timeline(Player p){return timeline(p,30);}
    List<String> timeline(Player p,int seconds){
        CombatLog log=logs.get(p.getUniqueId());
        return log==null?List.of():log.snapshot(System.nanoTime(),seconds);
    }
    void freeze(Player p,String alert){
        app.shadow.start(p);
        var rows=timeline(p);
        var copy=new ArrayList<>(rows.subList(Math.max(0,rows.size()-80),rows.size()));
        copy.add(0,Instant.now()+" • "+alert);
        app.data.set(p.getUniqueId()+".lastTimeline",copy);app.dirty=true;
    }
    private final Map<UUID,Map<String,int[]>> heat=new HashMap<>();
    List<String> timing(UUID id){
        var lines=new ArrayList<String>();
        lines.add("Timing heatmap • <50 / 50–99 / 100–149 / 150–199 / 200–249 / 250+ ms");
        heat.getOrDefault(id,Map.of()).forEach((key,bins)->{
            int peak=Arrays.stream(bins).max().orElse(1);
            StringBuilder bars=new StringBuilder();
            for(int n:bins)bars.append("·▁▂▃▄▅▆▇█".charAt(n==0?0:Math.max(1,(int)(8L*n/peak))));
            lines.add(key+" "+bars+" "+Arrays.toString(bins));
        });
        sessions.getOrDefault(id,Map.of()).forEach((key,stats)->{
            var previous=app.data.getDoubleList(id+".means."+key);
            double avg=previous.stream().mapToDouble(x->x).average().orElse(0);
            lines.add(String.format(Locale.ROOT,"%s • now %.1fms (%d) • prior sessions %d%s",key,stats.getAverage(),stats.getCount(),previous.size(),
                previous.isEmpty()?"":String.format(Locale.ROOT," • mean %.1fms • difference %+.1fms",avg,stats.getAverage()-avg)));
        });
        if(lines.size()==1)lines.add("No eligible timings this session");
        return lines;
    }
    void observe(UUID id,String key,long us){
        if(!key.equals("CrystalAdaptive")&&!key.equals("AnchorAdaptive"))return;
        heat.computeIfAbsent(id,x->new TreeMap<>()).computeIfAbsent(key,x->new int[6])[(int)Math.min(5,us/50000)]++;
        sessions.computeIfAbsent(id,k->new HashMap<>()).computeIfAbsent(key,k->new DoubleSummaryStatistics()).accept(us/1000.0);
    }
    void archive(UUID id){
        heat.remove(id);Map<String,DoubleSummaryStatistics> values=sessions.remove(id);if(values==null)return;
        String path=id+".combatSessions";var saved=new ArrayList<>(app.data.getStringList(path));
        values.forEach((k,v)->{
            if(v.getCount()>=3){
                String kpath=id+".means."+k;
                var prior=app.data.getDoubleList(kpath);prior.addFirst(v.getAverage());
                app.data.set(kpath,new ArrayList<>(prior.subList(0,Math.min(10,prior.size()))));
            }
            if(v.getCount()>=3)saved.add(0,String.format(Locale.ROOT,"%s %s • %d samples • %.2fms mean",Instant.now(),k,v.getCount(),v.getAverage()));
        });
        app.data.set(path,new ArrayList<>(saved.subList(0,Math.min(saved.size(),30))));app.dirty=true;
    }
    void flush(){for(UUID id:new ArrayList<>(sessions.keySet()))archive(id);}
    String calibration(String key){
        String path="calibration."+key+".";
        long yes=app.data.getLong(path+"valid"),no=app.data.getLong(path+"false");
        return (no+yes>=5&&no*3>=yes+no?"Check noise • ":"")+"false labels "+no+"/"+(yes+no);
    }
    List<String> compatibility(){
        return List.of(app.monitor.status(),"Grim owns movement, reach and packet legality.",
            app.totems.external()?"TotemGuard ON • refill, doublehand and inventory rhythm paused":"TotemGuard absent • local refill checks available",
            "Packet quality filter • "+(app.diagnostics.online()?"attached":"offline, Paper only"));
    }
    boolean command(CommandSender s,String sub,String[] args,boolean admin){
        if(!Set.of("timeline","notes","explain","compatibility","compare").contains(sub))return false;
        if(sub.equals("compare")&&(args.length!=3||!args[2].equalsIgnoreCase("sessions")))return false;
        if(sub.equals("timeline")&&args.length==3&&args[2].equalsIgnoreCase("saved"))return false;
        boolean check=admin||s.hasPermission("sentinel.check");
        if(!check&&!app.allowed(s,"review")&&!app.allowed(s,"progress")&&!s.hasPermission("sentinel.moderate")){
            s.sendMessage("Staff permission required.");return true;
        }
        if(sub.equals("compatibility")){
            for(String name:List.of("GrimAC","TotemGuard","Geyser-Spigot","floodgate")){
                var plugin=Bukkit.getPluginManager().getPlugin(name);
                s.sendMessage(name+" • "+(plugin==null?"absent":plugin.getPluginMeta().getVersion()+" enabled="+plugin.isEnabled()));
            }
            compatibility().forEach(s::sendMessage);s.sendMessage(app.quality.status()+" • F listener "+app.tg.connected);return true;
        }
        if(args.length<2){s.sendMessage("/sentinel "+sub+" "+(sub.equals("explain")?"<check>":"<player>"));return true;}
        if(sub.equals("explain")){
            String k=Casebook.checks.stream().filter(x->x.equalsIgnoreCase(args[1])).findFirst().orElse(null);
            if(k==null){s.sendMessage("Unknown check.");return true;}
            if(ShadowRules.KEYS.contains(k)){s.sendMessage(k+" • "+ShadowRules.HELP.get(ShadowRules.KEYS.indexOf(k))+" • review only");return true;}
            s.sendMessage(k+" • "+help.getOrDefault(k,"See COVERAGE.md for this legacy rule. Verify ping and plugin interference.")+" • "+calibration(k));return true;
        }
        Player p=Bukkit.getPlayerExact(args[1]);
        if(p==null||s instanceof Player viewer&&!viewer.canSee(p)){s.sendMessage("Choose a visible online player.");return true;}
        String id=p.getUniqueId().toString();
        if(sub.equals("timeline")){
            boolean last=args.length>2&&args[2].equalsIgnoreCase("last");
            List<String> rows=last?app.data.getStringList(id+".lastTimeline"):timeline(p);
            if(rows.isEmpty()){s.sendMessage("No recorded events.");return true;}
            int pages=(rows.size()+11)/12,page=1;
            int index=last?3:2;
            if(args.length>index)try{page=Integer.parseInt(args[index]);}catch(NumberFormatException e){page=0;}
            if(page<1||page>pages){s.sendMessage("Choose a page from 1 to "+pages);return true;}
            int end=rows.size()-(page-1)*12;
            s.sendMessage((last?"Latest review":"Last 30s")+" • "+page+"/"+pages+" • page 1 is newest");
            rows.subList(Math.max(0,end-12),end).forEach(s::sendMessage);
        }else if(sub.equals("notes")){
            if(!admin&&!s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator access required.");return true;}
            var notes=new ArrayList<>(app.data.getStringList(id+".notes"));
            if(args.length>2){
                String note=String.join(" ",Arrays.copyOfRange(args,2,args.length));
                notes.add(0,Instant.now()+" "+s.getName()+" "+note.substring(0,Math.min(300,note.length())));
                app.data.set(id+".notes",new ArrayList<>(notes.subList(0,Math.min(10,notes.size()))));app.dirty=true;
            }
            if(notes.isEmpty())s.sendMessage("No notes. /sentinel notes "+p.getName()+" <text>");
            notes.stream().limit(10).forEach(s::sendMessage);
        }else{
            s.sendMessage("Active • "+context(p));
            sessions.getOrDefault(p.getUniqueId(),Map.of()).forEach((k,v)->s.sendMessage(k+" • "+v.getCount()+" samples • "+BehaviourAnalysis.num(v.getAverage())+"ms mean"));
            var past=app.data.getStringList(id+".combatSessions");
            if(past.isEmpty())s.sendMessage("No saved comparison yet.");
            past.stream().limit(10).forEach(s::sendMessage);
        }
        return true;
    }
}
