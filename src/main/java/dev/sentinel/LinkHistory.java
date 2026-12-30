package dev.sentinel;

import java.util.*;

final class LinkHistory {
    static final long DAY=86400000L;
    static List<Long> days(String row,long since){
        String[] parts=row.split(" ");
        var result=new TreeSet<Long>();
        long last=Long.parseLong(parts[1]);
        if(last>since)result.add(last/DAY);
        for(int i=2;i<parts.length;i++){
            long day=Long.parseLong(parts[i]);
            if(day>since/DAY&&day<=last/DAY)result.add(day);
        }
        return List.copyOf(result);
    }
    static String record(String token,long now,long retention,List<String> rows){
        Set<Long> visits=new TreeSet<>();
        for(String row:rows)if(row.startsWith(token+" "))visits.addAll(days(row,now-retention));
        visits.add(now/DAY);
        StringJoiner result=new StringJoiner(" ");
        result.add(token).add(Long.toString(now));
        visits.forEach(d->result.add(d.toString()));
        return result.toString();
    }
    record Comparison(int networks,int dates,int repeatedNetworks){}
    static Comparison compare(List<String> first,List<String> second,long since,int minimum){
        int networks=0,repeated=0;
        Set<Long> dates=new HashSet<>();
        for(String a:first)for(String b:second){
            if(!a.split(" ")[0].equals(b.split(" ")[0]))continue;
            Set<Long> common=new HashSet<>(days(a,since));
            var peer=days(b,since);
            if(common.isEmpty()||peer.isEmpty())continue;
            networks++;
            common.retainAll(peer);dates.addAll(common);
            if(common.size()>=minimum)repeated++;
        }
        return new Comparison(networks,dates.size(),repeated);
    }
    static int sharedDays(List<String> first,List<String> second,long since){
        return compare(first,second,since,1).dates();
    }
}
