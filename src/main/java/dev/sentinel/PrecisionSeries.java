package dev.sentinel;

import java.util.*;

final class PrecisionSeries {
    record Entry(long at,long value,String path){}
    record Result(int count,int matches,double average,String evidence,boolean strong){}
    private final ArrayDeque<Entry> samples=new ArrayDeque<>();
    private final AnchorPrecision timing=new AnchorPrecision();
    private Integer last;
    private boolean signature;
    boolean add(int tick,long now,long value,String path){
        if(value<0||Objects.equals(last,tick))return false;
        last=tick;
        signature=path!=null;
        if(samples.size()>=200)samples.removeFirst();
        samples.add(new Entry(now,value,path));
        if(!signature)timing.add(tick,now,value,false);
        return true;
    }
    Result report(long now,int min,int percent,long width){
        while(!samples.isEmpty()&&now-samples.getFirst().at>=300_000_000_000L)samples.removeFirst();
        int size=samples.size();
        if(size==0)return new Result(0,0,0,"no recent samples",false);
        double mean=samples.stream().mapToLong(Entry::value).average().orElseThrow()/1e6;
        if(!signature){
            var b=timing.band(now,false,width);
            return new Result(size,b.matches(),mean,b.display()+String.format(Locale.ROOT," • mean %.3fms",mean),
                b.strong(samples.getLast().value,min,percent));
        }
        Map<String,Integer> counts=new HashMap<>();
        String mode="";int best=0,run=0;
        for(var e:samples){
            int n=counts.merge(e.path,1,Integer::sum);
            if(n>best){best=n;mode=e.path;}
        }
        for(var e:samples)run=e.path.equals(mode)?run+1:0;
        return new Result(size,best,mean,String.format(Locale.ROOT,"%s • %d/%d (%.1f%%) • streak %d",
            mode,best,size,100.0*best/size,run),size>=min&&best*100>=size*percent&&run>0);
    }
    static boolean grouped(Trace.Frame frame,long previous){
        return frame.cancelled()>0||frame.hits()>1||frame.clicks()>2||frame.moves()>2||
            (previous!=0&&(frame.time()-previous<10_000_000L||frame.time()-previous>125_000_000L));
    }
}
