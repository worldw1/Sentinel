package dev.sentinel;

import java.util.*;
import java.time.Instant;
import java.io.*;
import java.nio.file.*;
import java.security.SecureRandom;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

final class StaffWatch implements Listener {
    private final Sentinel app;
    private final FlagLog flags=new FlagLog();
    private NetworkPolicy.Ranges bundled;
    private volatile NetworkPolicy.Gate gate;
    private byte[] secret;
    private int limit;
    private long nextRefresh;
    private boolean refreshing;
    private String source="bundled";
    private long loadedAt;
    private boolean lastRefreshFailed;
    void feed(CommandSender s){
        if(!networkAccess(s)){s.sendMessage("Requires sentinel.alt");return;}
        var g=gate;
        s.sendMessage("VPN feed • "+freshness()+" • "+g.bundled().intervals(false)+" IPv4 and "+g.bundled().intervals(true)+" IPv6 intervals");
        s.sendMessage("Last refresh failed "+lastRefreshFailed+" • next check "+(!auto()?"off":refreshing?"in progress":nextRefresh<=System.currentTimeMillis()?"due":Instant.ofEpochMilli(nextRefresh))+" • audit only "+auditVpn);
        int selected=0,released=0;
        for(Player p:Bukkit.getOnlinePlayers()){
            if(!visible(s,p.getUniqueId())||!canLink(p))continue;
            var address=p.getAddress().getAddress();
            boolean original=bundled.contains(address),live=g.bundled().contains(address);
            if(original==live)continue;
            if(live)selected++;else released++;
            s.sendMessage(p.getName()+" • "+(live?"added to list":"removed from list")+" • "+reason(p));
        }
        s.sendMessage("Compared with packaged list • "+selected+" added / "+released+" removed among visible online players. No action taken.");
    }
    private volatile boolean auditVpn;
    private final java.util.concurrent.atomic.AtomicInteger auditMatches=new java.util.concurrent.atomic.AtomicInteger();
    String freshness(){
        return source+(loadedAt==0?" • packaged snapshot":" • downloaded "+Instant.ofEpochMilli(loadedAt)+
            (System.currentTimeMillis()-loadedAt>172800000L?" • older than 48h":""))+(refreshing?" • refreshing":"");
    }
    private String reason(Player p){
        var address=p.getAddress().getAddress();var g=gate;
        if(!g.enabled())return "blocking disabled";
        if(g.exempt().contains(p.getUniqueId()))return "UUID exception";
        if(g.allow().contains(address))return "address exception";
        if(!g.block(p.getUniqueId(),address))return "unlisted";
        boolean extra=g.extra().contains(address),feed=g.bundled().contains(address);
        String origin=extra&&feed?"custom and feed":extra?"custom range":"feed";
        return origin+" • "+(auditVpn?"would deny • audit only":"deny on reconnect");
    }
    void vpnAudit(CommandSender staff){
        if(!networkAccess(staff)){staff.sendMessage("Requires sentinel.alt");return;}
        int checked=0,matched=0,unknown=0;
        for(Player p:Bukkit.getOnlinePlayers()){
            if(!visible(staff,p.getUniqueId()))continue;
            if(!canLink(p)){unknown++;continue;}
            checked++;
            if(gate.block(p.getUniqueId(),p.getAddress().getAddress())){
                matched++;staff.sendMessage(p.getName()+" • "+reason(p));
            }
        }
        staff.sendMessage("Policy matches "+matched+"/"+checked+" • no public address "+unknown+" • "+freshness()+" • no players disconnected");
    }
    private Path cache(){return app.getDataFolder().toPath().resolve("vpn-cache.txt");}
    private boolean auto(){return app.getConfig().getBoolean("vpn.auto-update",false);}
    void refresh(){
        if(!auto()||refreshing||System.currentTimeMillis()<nextRefresh)return;
        refreshing=true;
        Bukkit.getScheduler().runTaskAsynchronously(app,()->{
            NetworkPolicy.Ranges result=null;
            try{result=VpnFeed.update(cache());}catch(Exception ex){app.getLogger().warning("VPN refresh failed. Keeping previous list.");}
            var ranges=result;
            Bukkit.getScheduler().runTask(app,()->{
                refreshing=false;lastRefreshFailed=ranges==null;nextRefresh=System.currentTimeMillis()+(ranges==null?3600000L:86400000L);
                if(ranges==null||!auto())return;
                var g=gate;
                gate=new NetworkPolicy.Gate(g.enabled(),ranges,g.extra(),g.allow(),g.exempt(),g.message());
                source="updated";loadedAt=System.currentTimeMillis();
            });
        });
    }
    boolean networkAccess(CommandSender s){return app.allowed(s,"admin")||s.hasPermission("sentinel.alt");}
    private boolean canLink(Player p){
        return p.getAddress()!=null&&NetworkPolicy.publicAddress(p.getAddress().getAddress());
    }
    void vpncheck(CommandSender s,String[] a){
        if(!networkAccess(s)){s.sendMessage("Requires sentinel.alt");return;}
        Player p=a.length==2?Bukkit.getPlayerExact(a[1]):null;
        if(p==null||!visible(s,p.getUniqueId())){s.sendMessage("Choose a visible online player.");return;}
        if(!canLink(p)){s.sendMessage("No public client address. Verify forwarding.");return;}
        var ip=p.getAddress().getAddress();var g=gate;
        s.sendMessage("VPN sources • packaged "+bundled.contains(ip)+" • active "+g.bundled().contains(ip)+" • custom "+g.extra().contains(ip)+" • address exception "+g.allow().contains(ip));
        s.sendMessage(p.getName()+" • "+(g.extra().contains(ip)?"custom range":g.bundled().contains(ip)?"listed VPN":"unlisted network")+
            " • current login policy "+reason(p)+" • "+freshness());
    }
    void allLinks(CommandSender s,String[] a){
        if(!networkAccess(s)){s.sendMessage("Requires sentinel.alt");return;}
        if(!alts){s.sendMessage("Network linking disabled.");return;}
        expire();
        int page=a.length==1&&a[0].matches("[1-9][0-9]{0,4}")?Integer.parseInt(a[0]):1;
        Map<String,List<String>> links=new HashMap<>();
        var sec=app.data.getConfigurationSection("altLinks");
        if(sec!=null)for(String id:sec.getKeys(false)){
            if(!visible(s,UUID.fromString(id)))continue;
            for(String row:sec.getStringList(id+".links"))links.computeIfAbsent(row.split(" ")[0],x->new ArrayList<>()).add(sec.getString(id+".name"));
        }
        var groups=links.values().stream().filter(l->l.size()>1).map(l->String.join(", ",l.stream().sorted().limit(20).toList())+" ("+l.size()+")").sorted().toList();
        s.sendMessage(groups.size()+" shared networks • page "+page+" • shared access does not establish ownership");
        groups.stream().skip((page-1)*8L).limit(8).forEach(s::sendMessage);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void capacity(PlayerLoginEvent e){
        if(limit==0||e.getResult()!=PlayerLoginEvent.Result.ALLOWED||!NetworkPolicy.publicAddress(e.getAddress())||
            gate.exempt().contains(e.getPlayer().getUniqueId())||gate.allow().contains(e.getAddress()))return;
        long count=Bukkit.getOnlinePlayers().stream().filter(p->!p.getUniqueId().equals(e.getPlayer().getUniqueId())&&canLink(p)
            &&p.getAddress().getAddress().equals(e.getAddress())).count();
        if(count>=limit)e.disallow(PlayerLoginEvent.Result.KICK_OTHER,"Connection limit reached for this network. Contact staff.");
    }
    private void warnLink(Player p,String token){
        if(!app.getConfig().getBoolean("alt.ban-alerts",false))return;
        long since=System.currentTimeMillis()-retention;
        var section=app.data.getConfigurationSection("altLinks");
        if(section==null)return;
        int limit=Math.clamp(app.getConfig().getInt("alt.shared-network-size",5),3,100);
        int minimum=Math.clamp(app.getConfig().getInt("alt.min-shared-days",2),1,90);
        int people=0;
        for(String id:section.getKeys(false)){
            if(section.getStringList(id+".links").stream().anyMatch(x->x.startsWith(token+" ")&&Long.parseLong(x.split(" ")[1])>since)&&++people>=limit)return;
        }
        var visits=section.getStringList(p.getUniqueId()+".links").stream().filter(x->x.startsWith(token+" ")).toList();
        String last="altLinks."+p.getUniqueId()+".lastHint";
        long cooldown=Math.clamp(app.getConfig().getInt("alt.hint-cooldown-minutes",60),1,1440)*60000L;
        if(System.currentTimeMillis()-app.data.getLong(last)<cooldown)return;
        for(var banned:Bukkit.getBannedPlayers()){
            if(banned.getUniqueId().equals(p.getUniqueId()))continue;
            var records=app.data.getStringList("altLinks."+banned.getUniqueId()+".links");
            if(LinkHistory.sharedDays(visits,records,since)<minimum)continue;
            for(Player staff:Bukkit.getOnlinePlayers())if(staff.canSee(p)&&networkAccess(staff)&&!app.muted.contains(staff.getUniqueId())){
                staff.sendMessage("Sentinel • "+p.getName()+" shares a past network with a banned account. Review only. Shared access is common.");
                app.data.set(last,System.currentTimeMillis());app.dirty=true;
            }
            break;
        }
    }
    private boolean changed,alts;
    private long retention,active;
    private final java.util.concurrent.ArrayBlockingQueue<FlagLog.Row> refusals=new java.util.concurrent.ArrayBlockingQueue<>(128);
    private final java.util.concurrent.atomic.AtomicInteger blocked=new java.util.concurrent.atomic.AtomicInteger();
    StaffWatch(Sentinel app){this.app=app;}
    void configure() throws IOException{
        var c=app.getConfig();
        if(bundled==null)bundled=NetworkPolicy.bundled();
        Set<UUID> exempt=new HashSet<>();
        for(String s:c.getStringList("vpn.exempt-uuids"))exempt.add(UUID.fromString(s));
        NetworkPolicy.Ranges ranges=bundled;source="bundled";loadedAt=0;
        limit=Math.clamp(c.getInt("alt.max-connections",0),0,1000);
        nextRefresh=0;
        if(auto()&&Files.isRegularFile(cache()))try{
            ranges=VpnFeed.validate(Files.readAllLines(cache()));source="cached";
            loadedAt=Files.getLastModifiedTime(cache()).toMillis();nextRefresh=loadedAt+86400000L;
        }catch(Exception ex){app.getLogger().warning("Ignoring invalid VPN cache.");}
        var policy=new NetworkPolicy.Gate(c.getBoolean("vpn.enabled",true),ranges,
            new NetworkPolicy.Ranges(c.getStringList("vpn.extra-ranges")),new NetworkPolicy.Ranges(c.getStringList("vpn.allow-ranges")),
            Set.copyOf(exempt),c.getString("vpn.message","VPN network detected. Disconnect your VPN or contact staff."));
        if(secret==null){
            Path path=app.getDataFolder().toPath().resolve("network.key");
            if(!Files.exists(path)){
                byte[] key=new byte[32];new SecureRandom().nextBytes(key);Files.write(path,key,StandardOpenOption.CREATE_NEW);
            }
            byte[] key=Files.readAllBytes(path);
            if(key.length!=32)throw new IOException("Invalid network key");
            secret=key;flags.load(app.data.getStringList("flag-log"));
        }
        auditVpn=c.getBoolean("vpn.audit-only",false);gate=policy;alts=c.getBoolean("alt.enabled",true);
        retention=Math.clamp(c.getInt("alt.days",30),1,90)*86400000L;
        active=Math.clamp(c.getInt("flags.active-minutes",10),1,1440)*60000L;
        expire();
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void login(AsyncPlayerPreLoginEvent e){
        var g=gate;
        if(g!=null&&e.getLoginResult()==AsyncPlayerPreLoginEvent.Result.ALLOWED&&g.block(e.getUniqueId(),e.getAddress())){
            if(auditVpn){auditMatches.incrementAndGet();return;}
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,net.kyori.adventure.text.Component.text(g.message()));
            blocked.incrementAndGet();
            refusals.offer(new FlagLog.Row(System.currentTimeMillis(),e.getUniqueId(),e.getName(),"VPN","login denied"));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR)
    public void joined(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(!alts||p.getAddress()==null||!NetworkPolicy.publicAddress(p.getAddress().getAddress()))return;
        String root="altLinks."+p.getUniqueId()+".";
        String token=NetworkPolicy.token(secret,p.getAddress().getAddress());

        app.data.set(root+"name",p.getName());
        var rows=app.data.getStringList(root+"links");
        String current=LinkHistory.record(token,System.currentTimeMillis(),retention,rows);
        rows.removeIf(x->x.startsWith(token+" "));
        rows.addFirst(current);
        app.data.set(root+"links",new ArrayList<>(rows.subList(0,Math.min(5,rows.size()))));app.dirty=true;
        warnLink(p,token);
    }
    void expire(){
        long now=System.currentTimeMillis();
        if(flags.prune(now-30L*86400000))changed=true;
        var section=app.data.getConfigurationSection("altLinks");
        if(section==null)return;
        for(String id:section.getKeys(false)){
            String path=id+".links";var links=section.getStringList(path);
            boolean removed=links.removeIf(x->{
                try{return Long.parseLong(x.split(" ")[1])<=now-retention;}
                catch(RuntimeException ex){return true;}
            });
            for(int i=0;i<links.size();i++){
                String row=links.get(i);
                if(row.split(" ").length<3)continue;
                var days=LinkHistory.days(row,now-retention);
                String value=row.split(" ")[0]+" "+row.split(" ")[1]+" "+String.join(" ",days.stream().map(Object::toString).toList());
                if(!value.equals(row)){links.set(i,value);removed=true;}
            }
            if(links.isEmpty()){section.set(id,null);app.dirty=true;}
            else if(removed){section.set(path,links);app.dirty=true;}
        }
    }
    void flush(){
        for(FlagLog.Row row;(row=refusals.poll())!=null;){flags.add(row);changed=true;}
        if(changed){app.data.set("flag-log",flags.save());app.dirty=true;changed=false;}
    }
    void flag(Player p,String detail,String type){
        String rule=FlagLog.rule(detail);
        boolean pause=!app.quality.reason(p).isEmpty()||app.lab.busy||app.diagnostics.grouped(p.getUniqueId());
        if(pause)held++;
        flags.add(new FlagLog.Row(System.currentTimeMillis(),p.getUniqueId(),p.getName(),rule,pause?"held":type));changed=true;
        if(!pause&&!Suspects.family(rule).isEmpty()&&app.data.contains("watchlist."+p.getUniqueId())){
            long now=System.currentTimeMillis();
            if(now-app.data.getLong(p.getUniqueId()+".watchPing")<15000)return;
            app.data.set(p.getUniqueId()+".watchPing",now);app.dirty=true;
            for(Player viewer:Bukkit.getOnlinePlayers())if(access(viewer)&&viewer.canSee(p)&&!app.muted.contains(viewer.getUniqueId())&&!app.progressChat(viewer)&&!(type.equals("review")&&app.allowed(viewer,"review")))
                viewer.sendMessage("Sentinel • watched • "+p.getName()+" • "+rule);
        }
    }
    private boolean visible(CommandSender s,UUID id){
        var p=Bukkit.getPlayer(id);return p==null||!(s instanceof Player viewer)||viewer.canSee(p);
    }
    void linked(CommandSender s,String[] args){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.alt")){s.sendMessage("Requires sentinel.alt");return;}
        if(args.length!=2&&args.length!=3){s.sendMessage("/sentinel alt <username> [other username]");return;}
        if(!alts){s.sendMessage("Network linking is disabled.");return;}
        expire();
        var sec=app.data.getConfigurationSection("altLinks");
        if(sec==null){s.sendMessage("No eligible joins recorded.");return;}
        var candidates=sec.getKeys(false).stream().filter(id->args[1].equalsIgnoreCase(sec.getString(id+".name"))).toList();
        if(candidates.size()!=1||!visible(s,UUID.fromString(candidates.getFirst()))){s.sendMessage("No unique visible join record.");return;}
        String target=candidates.getFirst();
        var networks=sec.getStringList(target+".links");
        if(args.length==3){
            var other=sec.getKeys(false).stream().filter(id->args[2].equalsIgnoreCase(sec.getString(id+".name"))).toList();
            if(other.size()!=1||other.getFirst().equals(target)||!visible(s,UUID.fromString(other.getFirst()))){
                s.sendMessage("Choose two distinct visible accounts with retained records.");return;
            }
            int minimum=Math.clamp(app.getConfig().getInt("alt.min-shared-days",2),1,90);
            var result=LinkHistory.compare(networks,sec.getStringList(other.getFirst()+".links"),System.currentTimeMillis()-retention,minimum);
            s.sendMessage(args[1]+" / "+args[2]+" • "+result.networks()+" shared networks • "+result.dates()+" common UTC dates");
            if(result.consecutiveDays()>1)s.sendMessage("Longest shared run on one network • "+result.consecutiveDays()+" consecutive UTC days. Shared homes and public networks can match.");
            if(result.latestDay()>=0)s.sendMessage("Most recent shared UTC date • "+java.time.LocalDate.ofEpochDay(result.latestDay())+" • same day does not imply simultaneous play.");
            if(result.networks()>0&&result.dates()==0)
                s.sendMessage("No shared UTC dates on those networks. Consider address reassignment.");
            s.sendMessage(result.repeatedNetworks()+" networks with at least "+minimum+" shared dates each. Shared dates cannot prove simultaneous use or identity.");
            return;
        }
        List<String> matches=new ArrayList<>();
        for(String id:sec.getKeys(false)){
            if(id.equals(target)||!visible(s,UUID.fromString(id)))continue;
            var comparison=LinkHistory.compare(networks,sec.getStringList(id+".links"),System.currentTimeMillis()-retention,1);
            if(comparison.networks()>0){
                String day=comparison.latestDay()<0?"no shared date":"last shared "+java.time.LocalDate.ofEpochDay(comparison.latestDay());
                matches.add(sec.getString(id+".name")+" ("+comparison.networks()+" network(s), "+comparison.dates()+" shared UTC days, "+day+")");
            }
        }
        s.sendMessage("Sentinel • "+args[1]+" • "+matches.size()+" possible links • shared network counts • last "+retention/86400000+" days");
        if(!matches.isEmpty())s.sendMessage(String.join(", ",matches.stream().sorted().limit(30).toList()));
        s.sendMessage("Shared connections can belong to different people. No punishment applied.");
    }
    void vpn(CommandSender s){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.alt")){s.sendMessage("Requires sentinel.alt");return;}
        s.sendMessage("Sentinel • VPN enabled "+gate.enabled()+" • audit only "+auditVpn+" • simulated denials "+auditMatches.get()+" • login refusals since startup "+blocked.get()+" • alt lookup "+alts+" • list "+freshness()+" • auto refresh "+auto()+" • connection limit "+limit);
    }
    private final Set<UUID> priority=new HashSet<>();
    private long held;
    boolean access(CommandSender s){return app.allowed(s,"admin")||app.allowed(s,"review")||s.hasPermission("sentinel.sus");}
    private int minimum(){
        return switch(app.getConfig().getString("sus.profile","custom")){
            case "competitive" -> 5;
            case "casual" -> 3;
            default -> Math.clamp(app.getConfig().getInt("sus.minimum-bursts",3),2,100);
        };
    }
    List<Suspects.Entry> queue(CommandSender s,boolean all){
        Set<UUID> online=new HashSet<>(),hidden=new HashSet<>();
        for(Player p:Bukkit.getOnlinePlayers()){
            online.add(p.getUniqueId());
            if(!visible(s,p.getUniqueId()))hidden.add(p.getUniqueId());
        }
        long now=System.currentTimeMillis();
        return Suspects.rank(flags.select(now-active,""),hidden,online,all,now,active,minimum());
    }
    void tick(){
        if(!app.getConfig().getBoolean("sus.discord",false)){priority.clear();return;}
        Set<UUID> next=new HashSet<>();
        for(var entry:queue(Bukkit.getConsoleSender(),false)){
            if(!entry.priority())continue;
            Player p=Bukkit.getPlayer(entry.id());if(p==null||!app.analysis.healthy(p)||app.lab.busy)continue;
            next.add(entry.id());
            if(!priority.contains(entry.id()))app.discord.send("combat",entry.id(),"Sentinel • priority review • "+p.getName()+
                " • "+entry.groups()+" evidence groups • "+entry.events()+" flags • "+entry.rule()+" • "+app.quality.describe(p),List.of(),"priority:"+entry.id());
        }
        priority.clear();priority.addAll(next);
    }
    List<String> history(UUID id){
        var rows=flags.select(System.currentTimeMillis()-2592000000L,"").stream()
            .filter(r->r.id().equals(id)&&!Suspects.family(r.rule()).isEmpty()&&!r.type().equals("login denied")&&!r.type().equals("held")).toList();
        Map<String,Integer> days=new LinkedHashMap<>();
        for(var row:rows)days.merge(Instant.ofEpochMilli(row.time()).toString().substring(0,10)+" • "+row.rule(),1,Integer::sum);
        return days.entrySet().stream().map(e->e.getKey()+" ×"+e.getValue()).toList();
    }
    void profile(CommandSender s,UUID id){
        s.sendMessage("Queue • owner "+app.data.getString(id+".owner","unassigned")+" • watched "+app.data.contains("watchlist."+id));
        app.desk.timing(id).forEach(s::sendMessage);
        history(id).stream().limit(5).forEach(s::sendMessage);
    }
    void feedback(CommandSender s){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.moderate")){s.sendMessage("Requires sentinel.moderate");return;}
        s.sendMessage("Staff feedback • only labelled results • unlabelled cases excluded");
        int shown=0;
        for(String rule:Calibration.TRACKED){
            for(String prefix:List.of("calibration.","labRatings.")){
                String path=prefix+rule+".";
                long yes=app.data.getLong(path+"valid"),no=app.data.getLong(path+"false");
                if(yes+no==0)continue;
                shown++;
                s.sendMessage(String.format(Locale.ROOT,"%s %s • %d confirmed / %d dismissed • %.1f%% confirmed%s",
                    rule,prefix.startsWith("lab")?"cases":"alerts",yes,no,100.0*yes/(yes+no),yes+no<10?" • small sample":""));
            }
        }
        if(shown==0)s.sendMessage("No labelled results yet.");
    }
    void assignments(CommandSender s){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.check")){s.sendMessage("Requires sentinel.check");return;}
        s.sendMessage("Active observations and online assignments • held queue events "+held);
        app.fights.watching(s);
        for(Player p:Bukkit.getOnlinePlayers())if(visible(s,p.getUniqueId())&&app.data.contains(p.getUniqueId()+".owner"))
            s.sendMessage(p.getName()+" • "+app.data.getString(p.getUniqueId()+".owner"));
    }
    String window(){return active/60000+"m • one review or "+minimum()+" bursts";}
    void explain(CommandSender s,Player p){
        if(!access(s)||!visible(s,p.getUniqueId()))return;
        var row=queue(s,false).stream().filter(x->x.id().equals(p.getUniqueId())).findFirst();
        s.sendMessage(p.getName()+" • "+window());
        if(row.isPresent()){
            var entry=row.get();
            s.sendMessage((entry.priority()?"Priority":"Observe")+" • "+entry.explanation());
            s.sendMessage("Latest "+entry.rule()+" • "+Instant.ofEpochMilli(entry.latest()));
        }else s.sendMessage("Below the current review threshold.");
        var events=flags.select(System.currentTimeMillis()-active,"").stream().filter(x->p.getUniqueId().equals(x.id())).toList();
        long held=events.stream().filter(x->x.type().equals("held")).count();
        s.sendMessage("Excluded "+held+" held signals • "+app.quality.describe(p));
    }
    void sus(CommandSender s,String[] args){
        boolean admin=app.allowed(s,"admin");
        if(!admin&&!app.allowed(s,"review")&&!s.hasPermission("sentinel.sus")){
            s.sendMessage("Requires sentinel.sus or the Sentinel review role.");return;
        }
        if(args.length>0&&args[0].equalsIgnoreCase("why")){
            Player p=args.length==2?Bukkit.getPlayerExact(args[1]):null;
            if(p==null||!visible(s,p.getUniqueId()))s.sendMessage("Use /sus why <visible online player>");
            else explain(s,p);
            return;
        }
        if(args.length>0&&args[0].equalsIgnoreCase("gui")){
            if(s instanceof Player p)app.panel.sus(p,args.length>1?args[1]:"",0);
            else s.sendMessage("Use /sus in console.");return;
        }
        if(args.length>0&&Set.of("history","watch","unwatch").contains(args[0].toLowerCase(Locale.ROOT))){
            if(args.length!=2){s.sendMessage("/sus "+args[0]+" <player>");return;}
            Player subject=Bukkit.getPlayerExact(args[1]);
            if(subject!=null&&!visible(s,subject.getUniqueId())){s.sendMessage("Unknown player.");return;}
            var ids=flags.select(0,args[1]).stream().map(FlagLog.Row::id).distinct().toList();
            UUID id=subject!=null?subject.getUniqueId():ids.size()==1?ids.getFirst():null;
            if(id==null||!visible(s,id)){s.sendMessage("No unique player record.");return;}
            if(args[0].equalsIgnoreCase("history")){
                s.sendMessage(args[1]+" • retained history by UTC day");profile(s,id);
                history(id).stream().skip(5).limit(10).forEach(s::sendMessage);
                app.data.getStringList(id+".combatSessions").stream().limit(4).forEach(s::sendMessage);return;
            }
            if(!admin&&!s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator permission required.");return;}
            boolean add=args[0].equalsIgnoreCase("watch");
            app.data.set("watchlist."+id,add?args[1]:null);app.dirty=true;
            s.sendMessage(args[1]+(add?" added to staff watchlist.":" removed from staff watchlist."));return;
        }
        boolean all=args.length>0&&args[0].equalsIgnoreCase("all");
        int offset=all?1:0;
        if(args.length>offset+1||args.length>offset&&!args[offset].matches("[1-9][0-9]{0,4}")){
            s.sendMessage("/sus [all] [page]");return;
        }
        int page=args.length>offset?Integer.parseInt(args[offset]):1;
        long now=System.currentTimeMillis();int minimum=minimum();
        var list=queue(s,all);
        int pages=Math.max(1,(list.size()+7)/8);page=Math.min(page,pages);
        s.sendMessage("Sentinel • "+list.size()+" for review • "+(all?"including offline":"online")+" • last "+active/60000+"m • "+page+"/"+pages);
        if(list.isEmpty()){s.sendMessage("No players meet the review threshold.");return;}
        for(var row:list.subList((page-1)*8,Math.min(page*8,list.size()))){
            Player p=Bukkit.getPlayer(row.id());
            String name=p==null?row.name():p.getName();
            long seconds=(now-row.latest())/1000;
            var line=net.kyori.adventure.text.Component.text((row.priority()?"Priority • ":"")+name+" • "+row.reviews()+" review bursts / "+row.events()+" flags • "+row.rule()+" • "+
                (seconds<60?seconds+"s":seconds/60+"m")+" ago • "+(p==null?"offline":p.getPing()+"ms"));
            if(p!=null&&(admin||s.hasPermission("sentinel.check"))&&name.matches("[a-zA-Z0-9_.-]{1,32}"))
                line=line.clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/sentinel investigate "+name));
            s.sendMessage(line);
        }
        s.sendMessage("Review only • one review or "+minimum+" separate flag bursts. No automatic punishment.");
    }
    void show(CommandSender s,String[] args){
        if(!app.allowed(s,"admin")&&!app.allowed(s,"review")&&!s.hasPermission("sentinel.flags")){s.sendMessage("Requires sentinel.flags");return;}
        flush();
        List<String> a=new ArrayList<>(Arrays.asList(args));
        String mode="newest",name="";int page=1;
        if(!a.isEmpty()&&Set.of("all","active","newest","types").contains(a.getFirst().toLowerCase(Locale.ROOT)))mode=a.removeFirst().toLowerCase(Locale.ROOT);
        if(!a.isEmpty()&&a.getFirst().equalsIgnoreCase("player")){a.removeFirst();if(!a.isEmpty())name=a.removeFirst();}
        else if(!a.isEmpty()&&!a.getFirst().matches("[0-9]+"))name=a.removeFirst();
        if(!a.isEmpty()&&a.getFirst().matches("[1-9][0-9]{0,4}"))page=Integer.parseInt(a.removeFirst());
        if(!a.isEmpty()){s.sendMessage("/flags [newest|active|all|types] [player <name>] [page]");return;}
        long now=System.currentTimeMillis();
        Set<UUID> hidden=new HashSet<>();
        for(Player p:Bukkit.getOnlinePlayers())if(!visible(s,p.getUniqueId()))hidden.add(p.getUniqueId());
        var list=flags.select(now-(mode.equals("active")?active:30L*86400000),name).stream().filter(x->!hidden.contains(x.id())).toList();
        var counts=FlagLog.counts(list);
        List<String> lines=new ArrayList<>();
        if(mode.equals("types"))lines.addAll(Casebook.checks);
        else if(mode.equals("active"))counts.forEach((k,n)->lines.add(k+" ×"+n));
        else for(var row:mode.equals("newest")?list.stream().limit(8).toList():list){
            String key=row.player()+" • "+row.rule()+" ["+row.type()+"]";
            lines.add(Instant.ofEpochMilli(row.time()).truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" "+key+" ×"+counts.get(key));
        }
        int pages=Math.max(1,(lines.size()+7)/8);page=Math.min(page,pages);
        s.sendMessage("Sentinel • "+mode+(mode.equals("active")?" ("+active/60000+"m)":"")+" • "+(mode.equals("types")?lines.size()+" checks":list.size()+" events")+" • page "+page+"/"+pages);
        lines.stream().skip((page-1)*8L).limit(8).forEach(s::sendMessage);
        s.sendMessage("/flags active • /flags all 2 • /flags newest Alex • /flags types");
    }
}
