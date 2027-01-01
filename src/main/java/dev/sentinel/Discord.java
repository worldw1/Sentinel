package dev.sentinel;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import org.bukkit.configuration.file.FileConfiguration;

final class Discord {
    private final Logger logger;
    private final Map<String,URI> routes=new HashMap<>();
    private final Map<String,Long> last=new HashMap<>();
    private String role;
    private boolean attachments,heads;
    private int cooldown;
    private volatile int generation;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ThreadPoolExecutor queue=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(100),r->{Thread t=new Thread(r,"Sentinel-Discord");t.setDaemon(true);return t;});
    Discord(Logger logger){this.logger=logger;}
    void configure(Path folder,FileConfiguration config)throws IOException{
        generation++;queue.getQueue().clear();routes.clear();last.clear();
        if(!config.getBoolean("discord-reviews"))return;
        role=config.getString("discord.role-id","");
        if(!role.matches("[0-9]{17,20}"))role="";
        attachments=config.getBoolean("discord.attachments");
        heads=config.getBoolean("discord.player-heads");
        cooldown=Math.clamp(config.getInt("discord.cooldown-seconds",30),0,3600);
        for(String route:List.of("default","combat","movement","punishment")){
            String suffix=route.equals("default")?"":"-"+route;
            String value=System.getenv("SENTINEL_WEBHOOK"+suffix.toUpperCase(Locale.ROOT).replace('-','_'));
            Path file=folder.resolve("webhook"+suffix+".txt");
            if((value==null||value.isBlank())&&Files.exists(file))value=Files.readString(file);
            if(value==null||value.isBlank())continue;
            if(value.trim().matches("https://discord[.]com/api/webhooks/[0-9]+/[A-Za-z0-9_-]+"))routes.put(route,URI.create(value.trim()));
            else logger.warning("Invalid webhook for "+route);
        }
    }
    boolean configured(String route){return routes.containsKey(route)||ready();}
    boolean ready(){return routes.containsKey("default");}
    boolean send(String message){return send("default",null,message,List.of(),"");}
    boolean send(String route,UUID id,String message,List<String> history,String key){
        URI target=routes.getOrDefault(route,routes.get("default"));
        if(target==null)return false;
        long now=System.currentTimeMillis();
        if(id!=null && now-last.getOrDefault(key,0L)<cooldown*1000L)return false;
        if(last.size()>4096)last.entrySet().removeIf(e->now-e.getValue()>3600000);
        var json=new JsonObject();
        var mentions=new JsonObject();mentions.add("parse",new JsonArray());
        if(id!=null&&!role.isEmpty()){
            var ids=new JsonArray();ids.add(role);mentions.add("roles",ids);
            json.addProperty("content","<@&"+role+">");
        }
        json.add("allowed_mentions",mentions);
        var embed=new JsonObject();
        embed.addProperty("title","Sentinel • "+route.toUpperCase(Locale.ROOT));
        embed.addProperty("description",message.substring(0,Math.min(3500,message.length())));
        embed.addProperty("timestamp",Instant.now().toString());
        embed.addProperty("color",route.equals("punishment")?0xd64654:0x149caa);
        if(id!=null){
            var footer=new JsonObject();
            footer.addProperty("text","Sentinel by worldw1 • Check latency, TPS and combat context");
            embed.add("footer",footer);
            if(message.contains("Session review"))embed.addProperty("color",0xeab54f);
        }
        if(heads&&id!=null){
            var thumb=new JsonObject();thumb.addProperty("url","https://mc-heads.net/avatar/"+id+"/64");embed.add("thumbnail",thumb);
        }
        var embeds=new JsonArray();embeds.add(embed);json.add("embeds",embeds);
        String content=json.toString(),type="application/json";
        if(attachments && id!=null && !history.isEmpty()){
            String boundary="Sentinel"+UUID.randomUUID();
            type="multipart/form-data; boundary="+boundary;
            content="--"+boundary+"\r\nContent-Disposition: form-data; name=\"payload_json\"\r\nContent-Type: application/json\r\n\r\n"+content+
                "\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"files[0]\"; filename=\"evidence.txt\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n"+
                String.join("\n",history)+"\r\n--"+boundary+"--\r\n";
        }
        int version=generation;
        var request=HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(8)).header("Content-Type",type)
            .POST(HttpRequest.BodyPublishers.ofString(content)).build();
        try{
            queue.execute(()->{
                try{
                    for(int i=0;i<3 && version==generation;i++){
                        var response=http.send(request,HttpResponse.BodyHandlers.discarding());
                        int status=response.statusCode();
                        if(status==429 && i<2){
                            double sec=Double.parseDouble(response.headers().firstValue("Retry-After").orElse("3"));
                            Thread.sleep(Math.max(1000,Math.min(60000,(long)Math.ceil(sec*1000))));continue;
                        }
                        if(status/100!=2)logger.warning("Discord HTTP "+status);
                        return;
                    }
                }catch(InterruptedException ex){Thread.currentThread().interrupt();}
                catch(Exception ex){logger.warning("Discord delivery failed. Check network and webhook.");}
            });
            if(id!=null)last.put(key,now);
            return true;
        }catch(RejectedExecutionException ex){logger.warning("Discord queue full.");return false;}
    }
    void close(){generation++;queue.shutdownNow();http.shutdownNow();}
}
