package dev.sentinel;

import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// Built on reload and then published read-only to asynchronous login threads.
final class NetworkPolicy {
    static final class Ranges {
        private final NavigableMap<BigInteger,BigInteger> v4=new TreeMap<>(),v6=new TreeMap<>();
        Ranges(Collection<String> lines){
            for(String line:lines){
                String raw=line.strip();
                if(raw.isEmpty()||raw.startsWith("#"))continue;
                String[] parts=raw.split("/",-1);
                if(parts.length>2||!(parts[0].matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||
                    parts[0].contains(":")&&parts[0].matches("[A-Fa-f0-9:]+")))throw new IllegalArgumentException("Expected numeric CIDR");
                byte[] ip;
                try{ip=InetAddress.getByName(parts[0]).getAddress();}
                catch(UnknownHostException ex){throw new IllegalArgumentException("Invalid CIDR");}
                if(parts[0].contains(":")&&ip.length!=16)throw new IllegalArgumentException("Mapped IPv4 range");
                int bits=ip.length*8, prefix=parts.length==1?bits:Integer.parseInt(parts[1]);
                if(prefix<1||prefix>bits)throw new IllegalArgumentException("Invalid prefix");
                int suffix=bits-prefix;
                BigInteger lo=new BigInteger(1,ip).shiftRight(suffix).shiftLeft(suffix);
                BigInteger hi=lo.add(BigInteger.ONE.shiftLeft(suffix)).subtract(BigInteger.ONE);
                var map=bits==32?v4:v6;
                var prev=map.floorEntry(lo);
                if(prev!=null&&prev.getValue().compareTo(lo)>=0){
                    lo=prev.getKey();hi=hi.max(prev.getValue());map.remove(lo);
                }
                while(map.ceilingKey(lo)!=null&&map.ceilingKey(lo).compareTo(hi)<=0)
                    hi=hi.max(map.remove(map.ceilingKey(lo)));
                map.put(lo,hi);
            }
        }
        BigInteger covered(boolean six){
            BigInteger total=BigInteger.ZERO;
            for(var entry:(six?v6:v4).entrySet())
                total=total.add(entry.getValue().subtract(entry.getKey()).add(BigInteger.ONE));
            return total;
        }
        BigInteger overlap(Ranges other,boolean six){
            var reference=six?other.v6:other.v4;
            BigInteger sum=BigInteger.ZERO;
            for(var entry:(six?v6:v4).entrySet()){
                var lo=entry.getKey();
                var hi=entry.getValue();
                var current=reference.floorEntry(lo);
                if(current==null||current.getValue().compareTo(lo)<0)current=reference.ceilingEntry(lo);
                while(current!=null&&current.getKey().compareTo(hi)<=0){
                    sum=sum.add(hi.min(current.getValue()).subtract(lo.max(current.getKey())).add(BigInteger.ONE));
                    current=reference.higherEntry(current.getKey());
                }
            }
            return sum;
        }
        boolean retainsHalf(Ranges baseline){
            for(boolean six:new boolean[]{false,true})
                if(overlap(baseline,six).shiftLeft(1).compareTo(baseline.covered(six))<0)return false;
            return true;
        }
        boolean similarSize(Ranges reference){
            for(boolean six:new boolean[]{false,true}){
                BigInteger count=covered(six),baseline=reference.covered(six);
                if(count.shiftLeft(1).compareTo(baseline)<0||count.compareTo(baseline.shiftLeft(1))>0)return false;
            }
            return true;
        }
        int intervals(boolean six){return (six?v6:v4).size();}
        boolean contains(InetAddress ip){
            BigInteger n=new BigInteger(1,ip.getAddress());
            var floor=(ip instanceof Inet4Address?v4:v6).floorEntry(n);
            return floor!=null&&floor.getValue().compareTo(n)>=0;
        }
    }
    static Ranges bundled() throws IOException{
        try(var in=NetworkPolicy.class.getResourceAsStream("/vpn-networks.txt")){
            if(in==null)throw new IOException("Missing bundled network list");
            return new Ranges(new String(in.readAllBytes(),StandardCharsets.UTF_8).lines().toList());
        }
    }
    static boolean publicAddress(InetAddress ip){
        if(ip==null||ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isLinkLocalAddress()||ip.isSiteLocalAddress()||ip.isMulticastAddress())return false;
        byte[] b=ip.getAddress();
        return b.length==16?(b[0]&254)!=252:!(b[0]==100&&(b[1]&192)==64);
    }
    static String token(byte[] secret,InetAddress ip){
        try{
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret,"HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(ip.getAddress()));
        }catch(GeneralSecurityException e){throw new IllegalStateException(e);}
    }
    static long shared(List<String> first,List<String> second){
        Set<String> tokens=new HashSet<>();
        for(String row:first)tokens.add(row.split(" ")[0]);
        return second.stream().map(row->row.split(" ")[0]).distinct().filter(tokens::contains).count();
    }
    record Gate(boolean enabled,Ranges bundled,Ranges extra,Ranges allow,Set<UUID> exempt,String message){
        boolean block(UUID id,InetAddress ip){
            return enabled&&publicAddress(ip)&&!exempt.contains(id)&&!allow.contains(ip)&&(extra.contains(ip)||bundled.contains(ip));
        }
    }
}
