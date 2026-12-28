package dev.sentinel;

import com.google.gson.JsonObject;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.command.CommandSender;

/** Local config is the only authority that can opt a server into either service. */
final class ServerServices {
    private final Sentinel app;
    private BukkitTask timer;
    private ScheduledExecutorService pool;
    private HttpClient http;
    private volatile String updates="off",partners="off";
    private volatile int generation;
    private volatile boolean busy;
    private int minutes;
    private boolean enabled;
    private Path folder;
    private String version;
    private record Partner(URI url,String name,String address,String token){}
    private Partner partner;
    private long nextReport;
    private int reviews;
    ServerServices(Sentinel app){this.app=app;}
    void review(){reviews++;}
    void close(){
        generation++;
        if(timer!=null)timer.cancel();
        if(pool!=null)pool.shutdownNow();
        timer=null;pool=null;partner=null;busy=false;enabled=false;
        updates=partners="off";
    }
    void start(){
        close();
        var cfg=app.getConfig();
        version=app.getPluginMeta().getVersion();
        enabled=cfg.getBoolean("updates.enabled",false);
        boolean reporting=cfg.getBoolean("partners.enabled",false);
        if(!enabled && !reporting)return;
        int gen=generation;
        minutes=Math.clamp(cfg.getInt("updates.interval-minutes",360),30,1440);
        folder=app.getServer().getUpdateFolderFile().toPath().toAbsolutePath().normalize();
        if(enabled && (app.getServer().getUpdateFolder().isBlank() ||
                !folder.getParent().equals(app.getDataFolder().toPath().toAbsolutePath().normalize().getParent()) ||
                !Bukkit.getMinecraftVersion().equals("1.21.11"))){
            enabled=false;updates="unsupported server or update folder";
        }
        pool=Executors.newScheduledThreadPool(2,r->{Thread t=new Thread(r,"Sentinel-services");t.setDaemon(true);return t;});
        http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        if(enabled){
            updates="scheduled";
            pool.scheduleWithFixedDelay(()->check(gen),1,minutes,TimeUnit.MINUTES);
        }
        if(reporting)try{
            URI url=URI.create(cfg.getString("partners.endpoint",""));
            String name=cfg.getString("partners.name","").strip();
            String address=cfg.getString("partners.public-address","").strip();
            String token=Files.readString(app.getDataFolder().toPath().resolve("partner-token.txt")).strip();
            if(!"https".equals(url.getScheme()) || url.getHost()==null || url.getUserInfo()!=null ||
                url.getQuery()!=null || url.getFragment()!=null || !"/api/report".equals(url.getPath()) ||
                name.isBlank() || name.length()>64 || !address.matches("[A-Za-z0-9.:_-]{0,100}") ||
                !token.matches("[A-Za-z0-9_-]{32,128}"))throw new IllegalArgumentException();
            partner=new Partner(url,name,address,token);
            partners="scheduled";
            nextReport=0;
            timer=Bukkit.getScheduler().runTaskTimer(app,()->report(gen),200L,6000L);
        }catch(Exception e){
            partners="configuration incomplete";
            app.getLogger().warning("Partner reporting disabled. Check HTTPS endpoint, server name and partner-token.txt.");
        }
    }
    private void report(int gen){
        Partner info=partner;
        if(info==null || gen!=generation)return;
        nextReport=System.nanoTime()+60_000_000_000L;
        partners="sending";
        var data=new JsonObject();
        data.addProperty("name",info.name());data.addProperty("address",info.address());
        data.addProperty("version",version);data.addProperty("reviews",reviews);
        data.addProperty("tps",Math.round(Bukkit.getTPS()[0]*10)/10.0);
        Path jar=app.runningJar();
        pool.submit(()->{
            try{
                if(gen!=generation)return;
                if(Files.size(jar)>UpdateFeed.MAX)throw new java.io.IOException();
                data.addProperty("sha256",UpdateFeed.hash(Files.readAllBytes(jar)));
                var request=HttpRequest.newBuilder(info.url()).timeout(Duration.ofSeconds(15))
                    .header("Authorization","Bearer "+info.token()).header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(data.toString())).build();
                if(gen!=generation)return;
                int code=http.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                if(gen==generation)partners="HTTP "+code+switch(code){
                    case 204 -> " accepted";
                    case 401,403 -> " check partner token";
                    case 429 -> " rate limited";
                    default -> " unexpected response";
                }+" at "+Instant.now();
            }catch(Exception ex){if(gen==generation)partners="delivery failed";}
        });
    }
    private synchronized boolean claim(int gen){
        if(busy || gen!=generation || !enabled)return false;
        busy=true;return true;
    }
    private void check(int gen){
        if(!claim(gen))return;
        String result;
        try{
            var release=UpdateFeed.parse(new String(UpdateFeed.fetch(http,UpdateFeed.LATEST,524288),StandardCharsets.UTF_8));
            if(!UpdateFeed.newer(version,release.version()))result="No newer same-major release. Latest "+release.version();
            else {
                byte[] bytes=UpdateFeed.fetch(http,release.url(),release.size());
                if(gen!=generation)return;
                UpdateFeed.stage(folder,release,bytes);
                result="Verified "+release.version()+" staged for next Paper restart";
            }
        }catch(Exception ex){result="Check skipped: "+(ex instanceof java.io.IOException?ex.getMessage():ex.getClass().getSimpleName());}
        finally{if(gen==generation)busy=false;}
        if(gen==generation){updates=result;app.getLogger().info("Updater • "+result);}
    }
    boolean command(CommandSender sender,String sub,String[] args,boolean admin){
        if(!sub.equals("updates")&&!sub.equals("partners"))return false;
        if(!admin){sender.sendMessage("Admin access required.");return true;}
        if(sub.equals("partners")){
            if(args.length==2 && args[1].equalsIgnoreCase("send")){
                if(sender!=Bukkit.getConsoleSender())sender.sendMessage("Use the server console to send a report.");
                else if(partner==null)sender.sendMessage("Reporting unavailable. Check partners.enabled, HTTPS endpoint and token.");
                else if(nextReport!=0 && System.nanoTime()-nextReport<0)sender.sendMessage("Wait one minute between manual reports.");
                else report(generation);
            }
            sender.sendMessage("Partner reporting • "+partners);
            if(partner!=null){
                sender.sendMessage("Server: "+partner.name()+" • Address: "+(partner.address().isBlank()?"withheld":partner.address()));
                sender.sendMessage("Destination: "+partner.url().getHost()+" • 204 means accepted. Console: sentinel partners send");
            }
        }
        else if(enabled && args.length==2 && args[1].equalsIgnoreCase("check") && sender==Bukkit.getConsoleSender()){
            int gen=generation;pool.submit(()->check(gen));sender.sendMessage("Update check requested. See console.");
        }else sender.sendMessage("Sentinel "+version+" • updater "+updates);
        return true;
    }
}
