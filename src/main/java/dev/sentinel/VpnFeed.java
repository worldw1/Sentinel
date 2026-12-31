package dev.sentinel;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

final class VpnFeed {
    private static final String BASE="https://raw.githubusercontent.com/X4BNet/lists_vpn/main/output/vpn/";
    static NetworkPolicy.Ranges validate(List<String> lines){
        if(lines.size()>60000)throw new IllegalArgumentException();
        int v4=0,v6=0;
        for(String line:lines){
            if(!line.matches("[0-9a-fA-F.:]+/[0-9]{1,3}"))throw new IllegalArgumentException();
            boolean six=line.contains(":");
            int prefix=Integer.parseInt(line.substring(line.indexOf('/')+1));
            if(prefix<(six?24:16))throw new IllegalArgumentException();
            if(six)v6++;else v4++;
        }
        if(v4<1000||v6<100)throw new IllegalArgumentException();
        var candidate=new NetworkPolicy.Ranges(lines);
        try{
            if(candidate.intervals(false)<1000||candidate.intervals(true)<100)
                throw new IllegalArgumentException("Too few independent VPN ranges");
            var baseline=NetworkPolicy.bundled();
            if(!baseline.retainsHalf(candidate))throw new IllegalArgumentException("Most candidate VPN addresses are new");
            if(!candidate.retainsHalf(baseline))throw new IllegalArgumentException("VPN list overlap too low");
            if(!candidate.similarSize(baseline))throw new IllegalArgumentException("Unexpected address coverage");
        }catch(IOException e){throw new UncheckedIOException(e);}
        return candidate;
    }
    static NetworkPolicy.Ranges update(Path file)throws Exception{
        List<String> rows=new ArrayList<>();
        try(HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()){
            for(String version:List.of("ipv4","ipv6")){
                var req=HttpRequest.newBuilder(URI.create(BASE+version+".txt")).timeout(Duration.ofSeconds(15)).build();
                var res=client.send(req,HttpResponse.BodyHandlers.ofInputStream());
                try(var body=res.body()){
                    if(res.statusCode()!=200)throw new IOException();
                    byte[] bytes=body.readNBytes(2000001);
                    if(bytes.length>2000000)throw new IOException();
                    String text=new String(bytes,StandardCharsets.US_ASCII);
                    if(text.lines().filter(x->!x.isBlank()).anyMatch(x->x.contains(":")!=version.equals("ipv6")))throw new IOException();
                    text.lines().map(String::strip).filter(x->!x.isEmpty()).forEach(rows::add);
                }
            }
        }
        var result=validate(rows);
        Path tmp=Files.createTempFile(file.getParent(),"vpn-cache",".tmp");
        try{
            Files.write(tmp,rows);
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
        return result;
    }
}
