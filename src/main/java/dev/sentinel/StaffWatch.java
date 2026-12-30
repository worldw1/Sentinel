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
        var policy=new NetworkPolicy.Gate(c.getBoolean("vpn.enabled",true),bundled,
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
        gate=policy;alts=c.getBoolean("alt.enabled",true);
        retention=Math.clamp(c.getInt("alt.days",30),1,90)*86400000L;
        active=Math.clamp(c.getInt("flags.active-minutes",10),1,1440)*60000L;
        expire();
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void login(AsyncPlayerPreLoginEvent e){
        var g=gate;
        if(g!=null&&e.getLoginResult()==AsyncPlayerPreLoginEvent.Result.ALLOWED&&g.block(e.getUniqueId(),e.getAddress())){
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
        rows.removeIf(x->x.startsWith(token+" "));
        rows.addFirst(token+" "+System.currentTimeMillis());
        app.data.set(root+"links",new ArrayList<>(rows.subList(0,Math.min(5,rows.size()))));app.dirty=true;
    }
    void expire(){
        long now=System.currentTimeMillis();
        if(flags.prune(now-30L*86400000))changed=true;
        var section=app.data.getConfigurationSection("altLinks");
        if(section==null)return;
        for(String id:section.getKeys(false)){
            String path=id+".links";var links=section.getStringList(path);
            boolean removed=links.removeIf(x->{
                try{return Long.parseLong(x.substring(x.indexOf(' ')+1))<=now-retention;}
                catch(RuntimeException ex){return true;}
            });
            if(links.isEmpty()){section.set(id,null);app.dirty=true;}
            else if(removed){section.set(path,links);app.dirty=true;}
        }
    }
    void flush(){
        for(FlagLog.Row row;(row=refusals.poll())!=null;){flags.add(row);changed=true;}
        if(changed){app.data.set("flag-log",flags.save());app.dirty=true;changed=false;}
    }
    void flag(Player p,String detail,String type){
        flags.add(new FlagLog.Row(System.currentTimeMillis(),p.getUniqueId(),p.getName(),FlagLog.rule(detail),type));changed=true;
    }
    private boolean visible(CommandSender s,UUID id){
        var p=Bukkit.getPlayer(id);return p==null||!(s instanceof Player viewer)||viewer.canSee(p);
    }
    void linked(CommandSender s,String[] args){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.alt")){s.sendMessage("Requires sentinel.alt");return;}
        if(args.length!=2){s.sendMessage("/sentinel alt <username>");return;}
        if(!alts){s.sendMessage("Network linking is disabled.");return;}
        expire();
        var sec=app.data.getConfigurationSection("altLinks");
        if(sec==null){s.sendMessage("No eligible joins recorded.");return;}
        var candidates=sec.getKeys(false).stream().filter(id->args[1].equalsIgnoreCase(sec.getString(id+".name"))).toList();
        if(candidates.size()!=1||!visible(s,UUID.fromString(candidates.getFirst()))){s.sendMessage("No unique visible join record.");return;}
        String target=candidates.getFirst();
        var networks=sec.getStringList(target+".links");
        List<String> matches=new ArrayList<>();
        for(String id:sec.getKeys(false)){
            if(id.equals(target)||!visible(s,UUID.fromString(id)))continue;
            long count=NetworkPolicy.shared(networks,sec.getStringList(id+".links"));
            if(count>0)matches.add(sec.getString(id+".name")+" ("+count+")");
        }
        s.sendMessage("Sentinel • "+args[1]+" • "+matches.size()+" possible links • shared network counts • last "+retention/86400000+" days");
        if(!matches.isEmpty())s.sendMessage(String.join(", ",matches.stream().sorted().limit(30).toList()));
        s.sendMessage("Shared connections can belong to different people. No punishment applied.");
    }
    void vpn(CommandSender s){
        if(!app.allowed(s,"admin")&&!s.hasPermission("sentinel.alt")){s.sendMessage("Requires sentinel.alt");return;}
        s.sendMessage("Sentinel • local VPN blocking "+gate.enabled()+" • login refusals since startup "+blocked.get()+" • alt lookup "+alts);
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
