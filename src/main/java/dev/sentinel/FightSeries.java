package dev.sentinel;

import java.util.*;

final class FightSeries {
    record Point(int tick,int fight,String action,long us){}
    record Report(int count,int matches,int fights,int streak,String action,double mean,double spread,boolean qualifies){
        String display(){
            if(count==0)return "no eligible samples";
            return String.format(Locale.ROOT,"%s • %d/%d (%.1f%%) • streak %d • %d fights • mean %.2fms • spread %.2fms",
                action,matches,count,100.0*matches/count,streak,fights,mean,spread);
        }
        String graph(){
            int bars=count==0?0:10*matches/count;
            return "▰".repeat(bars)+"▱".repeat(10-bars)+" "+matches+"/"+count;
        }
    }
    private final ArrayDeque<Point> rows=new ArrayDeque<>();
    boolean add(Point row){
        if(row.us<0||(!rows.isEmpty()&&rows.getLast().tick==row.tick))return false;
        if(rows.size()==160)rows.removeFirst();
        rows.addLast(row);return true;
    }
    Report report(int now,int span,int minimum,int percent,int width){
        while(!rows.isEmpty()&&now-rows.getFirst().tick>=12000)rows.removeFirst();
        var sample=rows.stream().filter(r->now-r.tick<span).toList();
        if(sample.isEmpty())return new Report(0,0,0,0,"",0,0,false);
        var sorted=sample.stream().sorted(Comparator.comparing(Point::action).thenComparingLong(Point::us)).toList();
        int best=0;long lo=0,hi=0;String mode="";
        for(int i=0,j=0;i<sorted.size();i++){
            Point q=sorted.get(i);
            while(!sorted.get(j).action.equals(q.action)||q.us-sorted.get(j).us>width)j++;
            if(i-j+1>best){best=i-j+1;lo=sorted.get(j).us;hi=q.us;mode=q.action;}
        }
        Map<Integer,Integer> fights=new HashMap<>();
        int run=0;double sum=0;
        for(var r:sample){
            sum+=r.us/1000.0;
            if(r.action.equals(mode)&&r.us>=lo&&r.us<=hi){
                run++;fights.merge(r.fight,1,Integer::sum);
            }else run=0;
        }
        int independent=(int)fights.values().stream().filter(n->n>=3).count();
        return new Report(sample.size(),best,independent,run,mode,sum/sample.size(),(hi-lo)/1000.0,
            run>0&&independent>=2&&sample.size()>=minimum&&best*100>=percent*sample.size());
    }
    boolean aligned(int now){
        int n=0,aligned=0;
        for(Point row:rows)if(now-row.tick<12000){
            n++;long remainder=row.us%50000;
            if(remainder<=1500||remainder>=48500)aligned++;
        }
        return n>0&&aligned*100>=90*n;
    }
    boolean adaptive(int tick,int minimum){
        var valid=rows.stream().filter(x->tick-x.tick<12000).toList();
        if(valid.size()<minimum)return false;
        int current=valid.getLast().fight;
        var before=valid.stream().filter(x->x.fight!=current).mapToDouble(x->x.us/1000.0).toArray();
        var after=valid.stream().filter(x->x.fight==current).mapToDouble(x->x.us/1000.0).toArray();
        return CombatLog.comparable(before,after);
    }
    static int groups(List<Map.Entry<String,Integer>> signals){
        Set<String> seen=new HashSet<>();List<Integer> ticks=new ArrayList<>();
        for(var e:signals.stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).toList()){
            if(seen.contains(e.getKey())||ticks.stream().anyMatch(t->Math.abs(t-e.getValue())<=2))continue;
            seen.add(e.getKey());ticks.add(e.getValue());
        }
        return seen.size();
    }
    static int required(int base,int jitter,int ping,double tps){
        return base+(jitter>=25||ping>=120||tps<19.5?10:0);
    }
}
