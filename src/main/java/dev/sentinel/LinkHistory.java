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
    record Comparison(int networks,int dates,int repeatedNetworks,long latestDay,int consecutiveDays){}
    private static Map<String,Set<Long>> byNetwork(List<String> rows,long since){
        Map<String,Set<Long>> index=new HashMap<>();
        for(String row:rows){
            int split=row.indexOf(' ');
            if(split<1||split==row.length()-1||row.substring(split).isBlank())continue;
            try{
                var visits=days(row,since);
                if(!visits.isEmpty())index.computeIfAbsent(row.substring(0,split),k->new HashSet<>()).addAll(visits);
            }catch(NumberFormatException ignored){ /* Ignore malformed history in comparisons. */ }
        }
        return index;
    }
    static Comparison compare(List<String> first,List<String> second,long since,int minimum){
        var left=byNetwork(first,since);
        var right=byNetwork(second,since);
        int networks=0,repeated=0,longest=0;
        Set<Long> dates=new HashSet<>();
        for(var entry:left.entrySet()){
            var peer=right.get(entry.getKey());
            if(peer==null)continue;
            networks++;
            var common=entry.getValue();
            common.retainAll(peer);
            dates.addAll(common);
            int run=0;
            long previous=Long.MIN_VALUE;
            for(long day:new TreeSet<>(common)){
                run=day==previous+1?run+1:1;
                previous=day;
                longest=Math.max(longest,run);
            }
            if(common.size()>=minimum)repeated++;
        }
        return new Comparison(networks,dates.size(),repeated,Collections.max(dates.isEmpty()?Set.of(-1L):dates),longest);
    }
    static int sharedDays(List<String> first,List<String> second,long since){
        return compare(first,second,since,1).dates();
    }
}
