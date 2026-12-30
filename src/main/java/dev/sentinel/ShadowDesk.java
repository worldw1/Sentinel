package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class ShadowDesk {
    private final Sentinel app;

    private final Map<UUID,Long> until=new HashMap<>();
    ShadowDesk(Sentinel app){this.app=app;}
    void clear(UUID id){until.remove(id);}
    boolean silent(){return app.getConfig().getBoolean("shadow-mode.enabled",true);}
    int minimum(){return Math.clamp(app.getConfig().getInt("shadow-mode.minimum-samples",app.getConfig().getInt("shadow-mode.minimum",100)),12,160);}
    private long day(){return System.currentTimeMillis()/86400000;}
    private String bucket(Player p,long d){return p.getUniqueId()+".lab.d"+(d%30)+".";}
    void sample(Player p,String key,FightSeries.Report r,int tick,int fight,int skipped,boolean aligned){
        UUID id=p.getUniqueId();
        long d=day();String base=bucket(p,d);
        if(app.data.getLong(base+"date")!=d){
            app.data.set(base+"date",d);app.data.set(base+"total",0);app.data.set(base+"hits",0);
        }
        inc(base+"total");
        if(!r.qualifies())return;
        inc(base+"hits");
        String msg=app.lab.capture(p,key,r,tick,fight,skipped,aligned);
        if(msg==null)return;
        app.data.set(id+".lab.latest",null);
        app.data.set(id+".lab.key",key);app.data.set(id+".lab.label",null);
        if(app.lab.mode(key).equals("review")&&ReviewPolicy.eligible(r.count(),minimum(),aligned,key)){
            app.staffWatch.flag(p,key,"review");
            app.desk.freeze(p,msg);
            for(Player staff:Bukkit.getOnlinePlayers())
                if(staff.canSee(p)&&!app.muted.contains(staff.getUniqueId())&&app.allowed(staff,"review"))
                    staff.sendMessage("Sentinel review • "+p.getName()+" • "+msg);
        }
    }
    private void inc(String k){app.data.set(k,app.data.getLong(k)+1);app.dirty=true;}
    String stats(Player p,int days){
        long n=0,h=0,now=day();
        for(long d=now;d>now-days;d--){
            String path=bucket(p,d);
            if(app.data.getLong(path+"date")==d){n+=app.data.getLong(path+"total");h+=app.data.getLong(path+"hits");}
        }
        return days+"d • "+ShadowRules.bar(h,n);
    }
    void start(Player p){until.put(p.getUniqueId(),System.nanoTime()+5_000_000_000L);app.data.set(p.getUniqueId()+".after",null);}
    void record(Player p,String line){
        UUID id=p.getUniqueId();Long end=until.get(id);if(end==null)return;
        long left=end-System.nanoTime();if(left<0){until.remove(id);return;}
        var rows=app.data.getStringList(id+".after");
        if(rows.size()<40){rows.add("+"+(5000-left/1000000)+"ms "+line);app.data.set(id+".after",rows);app.dirty=true;}
    }
    List<String> replay(Player p){
        String id=p.getUniqueId().toString();
        var rows=new ArrayList<>(app.data.getStringList(id+".lastTimeline"));rows.addAll(app.data.getStringList(id+".after"));return rows;
    }
    boolean command(CommandSender s,String cmd,String[] a,boolean admin){
        if(!Set.of("confidence","health","reconstruct","bookmark","assign","search","shadow").contains(cmd))return false;
        if(!admin&&!s.hasPermission("sentinel.check")){s.sendMessage("Requires sentinel.check");return true;}
        if(cmd.equals("health")){
            s.sendMessage("Shadow mode "+silent()+" • minimum "+minimum()+" • TPS "+Bukkit.getTPS()[0]+" • ms/tick "+Bukkit.getAverageTickTime()+" • online "+Bukkit.getOnlinePlayers().size());
            app.desk.compatibility().forEach(s::sendMessage);return true;
        }
        Player p=a.length<2?null:Bukkit.getPlayerExact(a[1]);
        if(p==null||s instanceof Player v&&!v.canSee(p)){s.sendMessage("Choose a visible online player.");return true;}
        String id=p.getUniqueId().toString(),lab=id+".lab.";
        if(cmd.equals("confidence")){
            s.sendMessage(app.quality.describe(p)+" • "+app.fights.verdict(p));
            s.sendMessage("Qualifying windows • "+stats(p,7)+" • "+stats(p,30));return true;
        }
        if(cmd.equals("shadow")&&a.length==2){
            s.sendMessage("Shadow mode "+silent()+" • latest qualifying window • "+app.lab.cases(p).stream().findFirst().map(app.lab::describe).orElse("none"));
            app.fights.lines(p,12000,"forensic").stream().filter(l->ShadowRules.KEYS.stream().anyMatch(l::startsWith)).forEach(s::sendMessage);return true;
        }
        if(cmd.equals("reconstruct")||cmd.equals("search")){
            var rows=replay(p);
            if(cmd.equals("search")){
                if(a.length<3){s.sendMessage("/sentinel search <player> <text>");return true;}
                app.lab.cases(p).stream().map(app.lab::describe).forEach(rows::add);rows.addAll(app.data.getStringList(id+".history"));rows.addAll(app.data.getStringList(id+".bookmark"));
                String term=String.join(" ",Arrays.copyOfRange(a,2,a.length)).toLowerCase(Locale.ROOT);
                rows.removeIf(x->!x.toLowerCase(Locale.ROOT).contains(term));
            }
            if(rows.isEmpty())s.sendMessage("No matching evidence.");
            rows.forEach(s::sendMessage);return true;
        }
        if(!admin&&!s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator access required.");return true;}
        if(cmd.equals("bookmark")){
            var rows=app.desk.timeline(p);if(rows.isEmpty()){s.sendMessage("No live events.");return true;}
            app.data.set(id+".bookmark",rows);s.sendMessage("Latest bookmark saved.");
        }else if(cmd.equals("assign")){
            Player owner=a.length==3?Bukkit.getPlayerExact(a[2]):null;
            if(owner==null||(!owner.hasPermission("sentinel.check")&&!app.allowed(owner,"admin"))||s instanceof Player v&&!v.canSee(owner)){s.sendMessage("Choose online staff with check access.");return true;}
            app.data.set(id+".owner",owner.getName());s.sendMessage("Assigned to "+owner.getName());
        }
        app.dirty=true;return true;
    }
}
