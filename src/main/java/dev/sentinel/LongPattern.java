package dev.sentinel;

import java.util.*;

final class LongPattern {
    // Each five-minute bucket retains the denominator and the qualifying signature counts.
    private final TreeMap<Long,int[]> bins=new TreeMap<>();
    private final int slots;
    static final long WIDTH=300_000L;
    LongPattern(int slots,List<String> saved,long now){
        this.slots=slots;
        for(String line:saved)try{
            String[] a=line.split(",");
            long k=Long.parseLong(a[0]);
            if(k<now/WIDTH-11||k>now/WIDTH||a.length!=slots+2)continue;
            int[] row=new int[slots+1];
            int hits=0;
            for(int i=0;i<row.length;i++){
                row[i]=Integer.parseInt(a[i+1]);
                if(row[i]<0||row[i]>100000)throw new IllegalArgumentException();
                if(i>0)hits+=row[i];
            }
            if(hits<=row[0])bins.put(k,row);
        }catch(IllegalArgumentException ignored){}
    }
    List<String> save(){
        List<String> out=new ArrayList<>();
        bins.forEach((k,v)->{StringBuilder line=new StringBuilder(k.toString());for(int n:v)line.append(',').append(n);out.add(line.toString());});
        return out;
    }
    void add(long now,int signature){
        prune(now);
        int[] row=bins.computeIfAbsent(now/WIDTH,k->new int[slots+1]);
        if(row[0]>=100000)return;
        row[0]++;
        if(signature>0&&signature<=slots)row[signature]++;
    }
    void prune(long now){bins.headMap(now/WIDTH-11).clear();bins.tailMap(now/WIDTH+1).clear();}
    static boolean mayBan(boolean enabled,boolean onlineMode,boolean exempt,long now,long last){
        return enabled&&onlineMode&&!exempt&&now-last>=3600000L;
    }
    static boolean combined(Result a,Result b,Integer crystal,Integer anchor,int tick){
        return a.strong()&&b.strong()&&crystal!=null&&anchor!=null&&
            tick-crystal>=0&&tick-crystal<=1200&&tick-anchor>=0&&tick-anchor<=1200;
    }
    record Result(int total,int hits,int signature,int windows,int span){
        boolean strong(){return windows>=3&&span>=3;}
        String summary(){return Trend.share(hits,total)+" match, "+windows+" strong windows";}
    }
    Result result(long now,int min,int percent){
        prune(now);
        int[] totals=new int[slots+1];
        for(int[] row:bins.values())for(int i=0;i<=slots;i++)totals[i]+=row[i];
        int best=1;
        for(int i=2;i<=slots;i++)if(totals[i]>totals[best])best=i;
        int windows=0;long first=-1,last=-1;
        for(var e:bins.entrySet()){
            int[] row=e.getValue();
            if(row[0]<min||100L*row[best]<percent*(long)row[0])continue;
            if(first<0)first=e.getKey();
            last=e.getKey(); windows++;
        }
        return new Result(totals[0],totals[best],best,windows,(int)(last-first));
    }
}
