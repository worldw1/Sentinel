package dev.sentinel;

import java.util.*;

final class Trend {
    record Point(int tick,int value,boolean match) {}
    final ArrayDeque<Point> points=new ArrayDeque<>();
    final Map<Integer,Integer> frequencies=new HashMap<>();
    final Map<Integer,Integer> matches=new HashMap<>();
    int hits;
    int lastAlert;
    boolean sent;
    void trim(int now,int span) {
        while (!points.isEmpty() && now-points.peek().tick()>=span) remove();
    }
    private void remove() {
        Point old=points.remove();
        if(old.match()) {hits--;matches.compute(old.value(),(k,n)->n==1?null:n-1);}
        frequencies.compute(old.value(),(k,n)->n==1?null:n-1);
    }
    void add(int now,int span,int value,boolean match) {
        trim(now,span);
        if(points.size()>=2048) remove();
        points.add(new Point(now,value,match));
        if(match) {hits++;matches.merge(value,1,Integer::sum);}
        frequencies.merge(value,1,Integer::sum);
    }
    record Recent(int fast,int total){
        boolean rapid(){return total==10&&fast>=8;}
        String display(){return fast+"/"+total+" fast";}
    }
    Recent recent(int now){
        int n=0,fast=0;
        Integer last=null;
        for(var it=points.descendingIterator();it.hasNext()&&n<10;){
            var p=it.next();
            if(now-p.tick()>=600)break;
            if(last!=null&&last==p.tick())continue;
            last=p.tick();n++;
            if(p.match())fast++;
        }
        return new Recent(fast,n);
    }
    int total(){return points.size();}
    int matching(int v){return matches.getOrDefault(v,0);}
    int count(int v){return frequencies.getOrDefault(v,0);}
    boolean frequent(int n,int minimum,int percent) {
        return total()>=minimum && n*100>=percent*total();
    }
    boolean due(int now,int cooldown) {
        if(sent && now-lastAlert<cooldown) return false;
        sent=true; lastAlert=now; return true;
    }
    static String share(int hits,int total){
        return total<=0?"no samples":String.format(Locale.ROOT,"%d/%d (%.1f%%)",hits,total,100.0*hits/total);
    }
    String ratio(){return hits+"/"+total()+" ("+(total()==0?0:100*hits/total())+"%)";}
}
