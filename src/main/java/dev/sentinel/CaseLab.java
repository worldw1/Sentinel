package dev.sentinel;

import java.util.*;
import java.nio.file.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class CaseLab {
    private final Sentinel app;
    private final Map<UUID,Integer> lastFight=new HashMap<>(),lastTick=new HashMap<>();
    private final Map<UUID,String> current=new HashMap<>();
    private long start,peak,average;
    long skipped;
    boolean busy,writing;
    CaseLab(Sentinel app){this.app=app;}
    void clear(UUID id){lastFight.remove(id);lastTick.remove(id);current.remove(id);}
    void begin(int tick){
        busy=Bukkit.getAverageTickTime()>48||Bukkit.getTPS()[0]<18;
        if(tick%1200==0)prune();
        start=System.nanoTime();
    }
    void end(){long elapsed=System.nanoTime()-start;peak=Math.max(peak,elapsed);average=(average*99+elapsed)/100;}
    String performance(){
        Runtime r=Runtime.getRuntime();
        return "Fight processing • mean "+average/1000+"µs • peak "+peak/1000+"µs • excluded "+skipped+
            " • heap "+(r.totalMemory()-r.freeMemory())/1048576+" MiB • lag hold "+busy;
    }
    String mode(String key){
        String m=app.getConfig().getString("shadow-mode.checks."+key,ShadowRules.NEW.contains(key)?"shadow":app.shadow.silent()?"shadow":"review");
        if(app.data.getBoolean("labPause."+key))return "paused";
        return Set.of("shadow","review","disabled").contains(m)?m:"shadow";
    }
    void cycle(String key){
        if(!ShadowRules.KEYS.contains(key))return;
        String next=ReviewPolicy.next(mode(key));
        app.data.set("labPause."+key,null);app.dirty=true;
        app.getConfig().set("shadow-mode.checks."+key,next);app.saveConfig();
    }
    private List<String> ids(){return app.data.getStringList("labIndex");}
    private String root(String id){return "labCases."+id+".";}
    private long age(String id){return System.currentTimeMillis()-app.data.getLong(root(id)+"time");}
    private void prune(){
        var list=ids();int old=list.size();
        int cap=Math.clamp(app.getConfig().getInt("shadow-mode.case-cap",500),10,5000);
        long span=Math.clamp(app.getConfig().getInt("shadow-mode.history-days",30),1,90)*86400000L;
        while(!list.isEmpty()&&(list.size()>cap||age(list.getLast())>=span)){
            app.data.set("labCases."+list.removeLast(),null);
        }
        if(old!=list.size()){app.data.set("labIndex",list);app.dirty=true;}
    }
    String capture(Player p,String k,FightSeries.Report r,int tick,int fight,int excluded,boolean aligned){
        UUID uid=p.getUniqueId();
        if(mode(k).equals("review")&&!ReviewPolicy.eligible(r.count(),app.shadow.minimum(),aligned,k))return null;
        int prior=lastFight.getOrDefault(uid,0);
        if(!ReviewPolicy.fresh(fight,prior,tick,lastTick.getOrDefault(uid,0))){
            // Related observations cannot generate another case for the same fight.
            String id=current.get(uid);
            if(id!=null&&fight==prior&&app.data.contains(root(id)+"time")){
                String path=root(id)+"related";var related=app.data.getStringList(path);
                if(!related.contains(k)){related.add(k);app.data.set(path,related);app.dirty=true;}
            }
            return null;
        }
        lastFight.put(uid,fight);lastTick.put(uid,tick);
        String id="SNT-"+(app.data.getLong("labSerial")+1);
        app.data.set("labSerial",app.data.getLong("labSerial")+1);current.put(uid,id);
        String b=root(id);
        app.data.set(b+"time",System.currentTimeMillis());app.data.set(b+"player",uid.toString());
        app.data.set(b+"rule",k);app.data.set(b+"count",r.count());app.data.set(b+"matches",r.matches());
        app.data.set(b+"aligned",aligned);app.data.set(b+"related",List.of(k));
        boolean eligible=ReviewPolicy.eligible(r.count(),app.shadow.minimum(),aligned,k);
        String msg=id+" • "+k+" • "+r.display()+" • excluded "+excluded+" • "+app.quality.describe(p)+
            " • TPS "+Math.round(Bukkit.getTPS()[0]*10)/10.0+" • MSPT "+Math.round(Bukkit.getAverageTickTime())+
            " • "+app.desk.context(p)+" • "+mode(k)+(aligned?" • tick aligned":eligible?" • review candidate":" • context only");
        app.data.set(b+"summary",java.time.Instant.now()+" • "+msg);
        var rows=app.desk.timeline(p);app.data.set(b+"rows",new ArrayList<>(rows.subList(Math.max(0,rows.size()-40),rows.size())));
        var list=ids();list.addFirst(id);app.data.set("labIndex",list);app.dirty=true;prune();
        if(eligible&&mode(k).equals("review")&&app.getConfig().getBoolean("shadow-mode.discord",false))
            app.discord.send("combat",uid,"Sentinel • "+p.getName()+" • "+msg+" • Review evidence before acting.",List.of(),"lab:"+uid);
        return msg;
    }
    List<String> cases(Player p){
        return ids().stream().filter(i->p.getUniqueId().toString().equals(app.data.getString(root(i)+"player"))).toList();
    }
    String describe(String id){
        String b=root(id);
        return app.data.getString(b+"summary","Expired")+" • "+app.data.getString(b+"label","pending")+" • "+String.join(", ",app.data.getStringList(b+"related"));
    }
    void history(CommandSender s,Player p){
        var list=cases(p);
        if(list.isEmpty())s.sendMessage("No retained cases.");
        list.stream().limit(8).map(this::describe).forEach(s::sendMessage);
    }
    void label(CommandSender s,String id,String value){
        String b=root(id);
        if(!ids().contains(id)||app.data.contains(b+"label")||!Set.of("valid","false").contains(value)){s.sendMessage("Choose an unlabelled case and valid or false.");return;}
        String key=app.data.getString(b+"rule"),path="labRatings."+key+".";
        app.data.set(b+"label",value);app.data.set(b+"reviewer",s.getName());
        app.data.set(path+value,app.data.getLong(path+value)+1);
        if(value.equals("false")&&ReviewPolicy.noisy(app.data.getLong(path+"valid"),app.data.getLong(path+"false"))&&app.getConfig().getBoolean("shadow-mode.auto-pause",true)){
            app.data.set("labPause."+key,true);s.sendMessage("Review alerts paused for "+key);
        }
        app.dirty=true;s.sendMessage("Recorded "+value+" for "+id);
    }
    void export(CommandSender s,String name,List<String> rows){
        if(writing){s.sendMessage("An export is already running.");return;}
        var copy=List.copyOf(rows);Path folder=app.getDataFolder().toPath().resolve("exports");
        String file=name+"-"+System.currentTimeMillis()+".txt";writing=true;
        Bukkit.getScheduler().runTaskAsynchronously(app,()->{
            boolean ok=false;
            try{Files.write(Files.createDirectories(folder).resolve(file),copy,StandardOpenOption.CREATE_NEW);ok=true;}
            catch(java.io.IOException ignored){}
            String result=ok?"Saved exports/"+file:"Export failed.";
            Bukkit.getScheduler().runTask(app,()->{writing=false;s.sendMessage(result);});
        });
    }
    boolean command(CommandSender s,String cmd,String[] a,boolean admin){
        boolean shadow=cmd.equals("shadow");
        if(!shadow&&!Set.of("performance","cases","replay").contains(cmd)&&!(cmd.equals("evidence")&&a.length==2))return false;
        if(!admin&&!s.hasPermission("sentinel.check")){s.sendMessage("Requires sentinel.check");return true;}
        boolean mod=admin||s.hasPermission("sentinel.moderate");
        String op=a.length>1?a[1]:"dashboard";
        if(cmd.equals("performance")){s.sendMessage(performance());app.fights.costs().forEach(s::sendMessage);return true;}
        if(cmd.equals("cases")||shadow&&op.equals("dashboard")){
            if(s instanceof Player viewer)app.panel.lab(viewer);else s.sendMessage(performance());return true;
        }
        if(shadow&&Set.of("simulate","weekly","export").contains(op)){
            if(!mod){s.sendMessage("Moderator access required.");return true;}
            int threshold=app.shadow.minimum();
            if(a.length==3)try{threshold=Math.clamp(Integer.parseInt(a[2]),12,160);}catch(NumberFormatException ex){s.sendMessage("Use a threshold of 12 to 160.");return true;}
            Map<String,int[]> counts=new TreeMap<>();
            for(String i:ids()){
                if(op.equals("weekly")&&age(i)>=604800000L)continue;
                String b=root(i),k=app.data.getString(b+"rule");int[] n=counts.computeIfAbsent(k,x->new int[4]);n[0]++;
                if(ReviewPolicy.eligible(app.data.getInt(b+"count"),threshold,app.data.getBoolean(b+"aligned"),k))n[1]++;
                if(app.data.contains(b+"label"))n[app.data.getString(b+"label").equals("valid")?2:3]++;
            }
            List<String> rows=new ArrayList<>();rows.add("Retained primary cases • minimum "+threshold+" • total / simulated / valid / dismissed");
            counts.forEach((k,v)->rows.add(k+" "+Arrays.toString(v)));
            if(op.equals("export"))export(s,"shadow",rows);else rows.forEach(s::sendMessage);return true;
        }
        if(shadow&&op.equals("case")&&a.length>=3){
            if(!ids().contains(a[2])){s.sendMessage("Unknown case.");return true;}
            String b=root(a[2]);Player subject=Bukkit.getPlayer(UUID.fromString(app.data.getString(b+"player")));
            if(subject!=null&&s instanceof Player viewer&&!viewer.canSee(subject))return true;
            if(a.length==4&&mod)label(s,a[2],a[3]);
            else{s.sendMessage(describe(a[2]));app.data.getStringList(b+"rows").forEach(s::sendMessage);}
            return true;
        }
        if(shadow&&op.equals("versions")&&a.length==3){
            Player subject=Bukkit.getPlayerExact(a[2]);
            if(subject!=null&&(!(s instanceof Player viewer)||viewer.canSee(subject))){
                var rows=app.fights.lines(subject,12000,"forensic");
                for(String title:List.of("Earlier rules","Shadow by default")){
                    s.sendMessage(title);
                    rows.stream().filter(x->ShadowRules.NEW.stream().anyMatch(k->x.startsWith(k+" "))==title.equals("Shadow by default")).forEach(s::sendMessage);
                }
            }
            return true;
        }
        if(shadow&&!op.equals("history")&&a.length!=3)return false;
        Player p=Bukkit.getPlayerExact(shadow&&op.equals("history")&&a.length>2?a[2]:op);
        if(p==null||s instanceof Player viewer&&!viewer.canSee(p)){s.sendMessage("Choose a visible online player.");return true;}
        if(cmd.equals("replay")){
            int seconds=a.length>2&&a[2].equals("180")?180:a.length>2&&a[2].equals("120")?120:a.length>2&&a[2].equals("60")?60:30;
            if(s instanceof Player viewer)app.panel.replay(viewer,p,seconds);else app.desk.timeline(p,seconds).forEach(s::sendMessage);
        }else if(shadow&&!op.equals("history")){
            var list=cases(p);if(mod&&!list.isEmpty())label(s,list.getFirst(),a[2]);else s.sendMessage("A case and moderator access are required.");
        }else history(s,p);
        return true;
    }
}
