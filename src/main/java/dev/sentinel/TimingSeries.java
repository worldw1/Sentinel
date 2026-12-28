package dev.sentinel;

import java.util.*;

/** Bounded server-side measurements. Never infer client input time from network latency. */
final class TimingSeries {
    record Point(int tick,double value,int key,boolean qualifies) {}
    record Stats(int n,double last,double mean,double fastest,double median,double spread,int matches) {
        String format(String unit) {
            return String.format(Locale.ROOT,"n=%d last %.2f mean %.2f min %.2f median %.2f SD %.2f %s • strongest qualifying bucket %s",
                n,last,mean,fastest,median,spread,unit,Trend.share(matches,n));
        }
    }
    private final Deque<Point> values=new ArrayDeque<>();
    private final Map<Integer,Integer> hits=new HashMap<>();
    private Integer alerted;
    private void drop(){
        Point p=values.removeFirst();
        if(p.qualifies)hits.compute(p.key,(k,n)->n==1?null:n-1);
    }
    void trim(int now,int span) {
        while(!values.isEmpty() && now-values.peekFirst().tick>=span)drop();
    }
    boolean add(Point p,int span,int min,int percent,int cooldown) {
        return insert(p,span,min,percent,cooldown,false);
    }
    boolean addSustained(Point p,int span,int min,int percent,int cooldown) {
        return insert(p,span,min,percent,cooldown,true);
    }
    private boolean insert(Point p,int span,int min,int percent,int cooldown,boolean gate) {
        trim(p.tick,span);
        if(!Double.isFinite(p.value)||p.value<0 || (!values.isEmpty() && values.peekLast().tick==p.tick))return false;
        if(values.size()>=2048)drop();
        values.addLast(p);
        int same=p.qualifies?hits.merge(p.key,1,Integer::sum):0;
        if(values.size()<min || same*100<percent*values.size() || (gate && !sustained(p,Math.min(100,span/2)))
            || (alerted!=null && p.tick-alerted<cooldown))return false;
        alerted=p.tick;
        return true;
    }
    boolean sustained(Point current,int separation) {
        int early=0,recent=0;
        for(Point p:values)if(p.qualifies && p.key==current.key) {
            if(current.tick-p.tick>=separation)early++;
            else recent++;
        }
        return early>=2 && recent>=2;
    }
    Double last(){return values.isEmpty()?null:values.getLast().value;}
    Stats stats() {
        if(values.isEmpty())return null;
        double[] a=values.stream().mapToDouble(Point::value).sorted().toArray();
        int n=a.length;
        double mean=Arrays.stream(a).average().orElseThrow();
        double variance=Arrays.stream(a).map(x->(x-mean)*(x-mean)).average().orElseThrow();
        return new Stats(n,last(),mean,a[0],(a[(n-1)/2]+a[n/2])/2,Math.sqrt(variance),
            hits.values().stream().mapToInt(x->x).max().orElse(0));
    }
}
