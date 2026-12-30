package dev.sentinel;

import java.util.*;

final class AnchorPrecision {
    record Sample(long time,long elapsed,boolean cover){}
    record Band(int matches,int total,long low,long high,int streak,int rate){
        boolean strong(long latest,int minimum,int percent){
            return total>=minimum&&matches*100>=total*percent&&latest>=low&&latest<=high;
        }
        String display(){
            if(total==0)return "no eligible cycles";
            return String.format(Locale.ROOT,"%d/%d (%.1f%%) in %.3f–%.3f ms • streak %d • %d/min",
                matches,total,100.0*matches/total,low/1e6,high/1e6,streak,rate);
        }
    }
    final Deque<Sample> rows=new ArrayDeque<>();
    private Integer lastTick;
    boolean add(int tick,long time,long duration,boolean cover){
        if(Objects.equals(lastTick,tick)||duration<0)return false;
        lastTick=tick;
        if(rows.size()>=200)rows.removeFirst();
        rows.addLast(new Sample(time,duration,cover));
        return true;
    }
    Band band(long now,boolean safe,long width){
        while(!rows.isEmpty()&&now-rows.getFirst().time>=300_000_000_000L)rows.removeFirst();
        var list=rows.stream().filter(r->!safe||r.cover).toList();
        long[] times=list.stream().mapToLong(Sample::elapsed).sorted().toArray();
        int best=0,rate=0,streak=0;
        long low=0,high=0;
        for(int left=0,right=0;right<times.length;right++){
            while(times[right]-times[left]>width)left++;
            if(right-left+1>best){
                best=right-left+1;low=times[left];high=times[right];
            }
        }
        for(var r:list){
            if(now-r.time<60_000_000_000L)rate++;
            streak=r.elapsed>=low&&r.elapsed<=high?streak+1:0;
        }
        return new Band(best,times.length,low,high,streak,rate);
    }
}
