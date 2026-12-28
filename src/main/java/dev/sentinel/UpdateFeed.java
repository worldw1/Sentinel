package dev.sentinel;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.jar.JarFile;

/** GitHub release metadata and artifacts are a single trust boundary. */
final class UpdateFeed {
    static final String PROJECT="worldw1/Sentinel";
    static final URI LATEST=URI.create("https://api.github.com/repos/"+PROJECT+"/releases/latest");
    static final int MAX=8*1024*1024;
    record Asset(String version,String sha,int size) {
        String name(){return "Sentinel-"+version+".jar";}
        URI url(){return URI.create("https://github.com/"+PROJECT+"/releases/download/v"+version+"/"+name());}
    }
    static int[] version(String v){
        if(!v.matches("(0|[1-9][0-9]{0,5})([.](0|[1-9][0-9]{0,5})){2}"))throw new IllegalArgumentException("Stable version required");
        return Arrays.stream(v.split("[.]")).mapToInt(Integer::parseInt).toArray();
    }
    static boolean newer(String current,String next){
        int[] a=version(current), b=version(next);
        return a[0]==b[0] && Arrays.compare(b,a)>0;
    }
    static Asset parse(String json) throws IOException {
        var release=JsonParser.parseString(json).getAsJsonObject();
        String tag=release.get("tag_name").getAsString();
        if(!tag.startsWith("v") || release.get("draft").getAsBoolean() || release.get("prerelease").getAsBoolean())
            throw new IOException("Not a stable release");
        String v=tag.substring(1);version(v);
        for(var item:release.getAsJsonArray("assets")){
            var a=item.getAsJsonObject();
            if(!a.get("name").getAsString().equals("Sentinel-"+v+".jar"))continue;
            String digest=a.get("digest").getAsString();
            long size=a.get("size").getAsLong();
            if(!digest.matches("sha256:[0-9a-f]{64}") || size<=0 || size>MAX)throw new IOException("Invalid release metadata");
            Asset result=new Asset(v,digest.substring(7),(int)size);
            if(!result.url().toString().equals(a.get("browser_download_url").getAsString()))throw new IOException("Unexpected download URL");
            return result;
        }
        throw new IOException("Release JAR missing");
    }
    static byte[] fetch(HttpClient client, URI uri, int max) throws Exception {
        for(int redirects=0;redirects<4;redirects++){
            if(!"https".equals(uri.getScheme()) || uri.getUserInfo()!=null || uri.getPort()!=-1 ||
                !Set.of("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(uri.getHost()))
                throw new IOException("Unexpected host");
            var req=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(25)).header("User-Agent","Sentinel-Paper-Updater").build();
            var res=client.send(req,HttpResponse.BodyHandlers.ofInputStream());
            try(InputStream in=res.body()){
                if(res.statusCode()==302 || res.statusCode()==307){
                    uri=uri.resolve(res.headers().firstValue("location").orElseThrow());
                    continue;
                }
                if(res.statusCode()!=200)throw new IOException("GitHub HTTP "+res.statusCode());
                byte[] bytes=in.readNBytes(max+1);
                if(bytes.length>max)throw new IOException("Oversized response");
                return bytes;
            }
        }
        throw new IOException("Too many redirects");
    }
    static String hash(byte[] bytes) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    static void verify(Path jar,Asset asset)throws Exception{
        if(Files.size(jar)!=asset.size() || !hash(Files.readAllBytes(jar)).equals(asset.sha()))throw new IOException("Digest mismatch");
        try(var zip=new JarFile(jar.toFile())){
            var meta=zip.getJarEntry("plugin.yml");
            if(meta==null || meta.getSize()>65536 || zip.getJarEntry("dev/sentinel/Sentinel.class")==null)throw new IOException("Invalid plugin");
            String text=new String(zip.getInputStream(meta).readNBytes(65536),StandardCharsets.UTF_8);
            var lines=text.lines().map(String::trim).toList();
            if(!lines.containsAll(List.of("name: Sentinel","main: dev.sentinel.Sentinel","version: "+asset.version(),"api-version: '1.21.11'")))
                throw new IOException("Incompatible plugin metadata");
        }
    }
    static void stage(Path dir,Asset asset,byte[] bytes)throws Exception{
        Files.createDirectories(dir);
        try(var list=Files.list(dir)){
            if(list.anyMatch(p->p.getFileName().toString().toLowerCase(Locale.ROOT).matches("sentinel(-[0-9].*)?[.]jar")))
                throw new IOException("A Sentinel update is already staged");
        }
        Path temp=Files.createTempFile(dir,".sentinel-",".part");
        try{
            Files.write(temp,bytes);
            verify(temp,asset);
            Files.move(temp,dir.resolve(asset.name()));
        }finally{Files.deleteIfExists(temp);}
    }
}
