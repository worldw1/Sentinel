package dev.sentinel;

import java.util.*;

final class FightSeries {
    record Point(int tick,int fight,String action,long us,long firstUs){
        Point(int tick,int fight,String action,long us){this(tick,fight,action,us,-1);}
    }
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
        Map<Integer,Integer> fights=new HashMap<>(),totals=new HashMap<>();
        int run=0,previousFight=-1;double sum=0;
        for(var r:sample){
            if(previousFight!=r.fight)run=0;
            previousFight=r.fight;
            totals.merge(r.fight,1,Integer::sum);sum+=r.us/1000.0;
            if(r.action.equals(mode)&&r.us>=lo&&r.us<=hi){
                run++;fights.merge(r.fight,1,Integer::sum);
            }else run=0;
        }
        fights.entrySet().removeIf(e->e.getValue()<3||e.getValue()*100<percent*totals.get(e.getKey()));
        int independent=fights.size();
        return new Report(sample.size(),best,independent,run,mode,sum/sample.size(),(hi-lo)/1000.0,
            run>=3&&fights.getOrDefault(sample.getLast().fight,0)>=3&&independent>=2&&sample.size()>=minimum&&best*100>=percent*sample.size());
    }
    String audit(int now,int span,String mode){
        var samples=rows.stream().filter(r->now-r.tick>=0&&now-r.tick<span).toList();
        if(samples.isEmpty())return "";
        var values=samples.stream().mapToLong(Point::us).sorted().toArray();
        int n=values.length;
        if(mode.equals("handoff")||mode.equals("totalgrid")){
            if(samples.stream().anyMatch(p->p.firstUs<0))return "";
            if(mode.equals("totalgrid")){
                long count=samples.stream().filter(p->nearTick(p.firstUs+p.us)).count();
                return count+"/"+n+" complete cycles near tick boundaries"+(n<6?" • small sample":"");
            }
            if(n<6)return "Need 6 transitions • "+n+" collected";
            long[] first=samples.stream().mapToLong(Point::firstUs).sorted().toArray();
            double before=median(first),after=median(values);
            long joint=samples.stream().filter(p->Math.abs(p.firstUs-before)<=500&&Math.abs(p.us-after)<=500).count();
            return String.format(Locale.ROOT,"Switch %.2fms • finish %.2fms • %d/%d near both medians (±0.5ms)",before/1000,after/1000,joint,n);
        }
        if(mode.equals("cyclecost")||mode.equals("phasegrid")){
            if(samples.stream().anyMatch(p->p.firstUs<0))return "";
            if(mode.equals("phasegrid")){
                long first=samples.stream().filter(p->nearTick(p.firstUs)).count();
                long second=samples.stream().filter(p->nearTick(p.us)).count();
                return "Near 50ms grid • first "+first+"/"+n+" • second "+second+"/"+n;
            }
            if(n<6)return "Need 6 complete cycles • "+n+" collected";
            long[] totals=samples.stream().mapToLong(p->p.firstUs+p.us).sorted().toArray();
            double center=median(totals);
            long close=Arrays.stream(totals).filter(t->Math.abs(t-center)<=500).count();
            return String.format(Locale.ROOT,"Total median %.2fms • %d/%d within ±0.5ms",center/1000,close,n);
        }
        if(mode.equals("phasepairs")){
            if(samples.getFirst().firstUs<0)return "";
            long[] first=samples.stream().mapToLong(Point::firstUs).sorted().toArray();
            return String.format(Locale.ROOT,"n=%d • phase medians %.2f / %.2fms • %d tick-aligned pairs%s",n,
                median(first)/1000.0,median(values)/1000.0,samples.stream().filter(FightSeries::alignedPoint).count(),n<10?" • small sample":"");
        }
        if(mode.equals("drift")){
            if(n<12)return "Need 12 samples for drift • "+n+" collected";
            int half=n/2;
            double early=median(samples.subList(0,half).stream().mapToLong(Point::us).sorted().toArray());
            double late=median(samples.subList(n-half,n).stream().mapToLong(Point::us).sorted().toArray());
            return String.format(Locale.ROOT,"%d per half • %.2fms → %.2fms • change %+.2fms",half,early/1000,late/1000,(late-early)/1000);
        }
        if(mode.equals("runs")){
            int longest=1,run=1,eligible=0;
            for(int i=1;i<n;i++){
                Point a=samples.get(i-1),b=samples.get(i);
                if(a.fight!=b.fight||!a.action.equals(b.action)){run=1;continue;}
                eligible++;
                run=Math.abs(a.us-b.us)<=500?run+1:1;
                longest=Math.max(longest,run);
            }
            return eligible==0?"No consecutive comparable actions":
                "Longest run "+longest+" actions within 0.5ms of previous • "+eligible+" comparisons";
        }
        if(mode.equals("balance")){
            Map<Integer,Integer> counts=new HashMap<>();
            for(Point point:samples)counts.merge(point.fight,1,Integer::sum);
            int largest=Collections.max(counts.values());
            return largest+"/"+n+" from largest fight • "+counts.size()+" fights"+
                (largest*4>n*3?" • dominated by one fight":"");
        }
        if(mode.equals("spacing")){
            int same=0,within=0,previous=-1;
            for(int i=1;i<n;i++){
                Point a=samples.get(i-1),b=samples.get(i);
                if(a.fight!=b.fight){previous=-1;continue;}
                int gap=b.tick-a.tick;
                if(previous>=0){within++;if(previous==gap)same++;}
                previous=gap;
            }
            return within==0?"Need three actions in one fight":same+"/"+within+" adjacent tick gaps repeated within fights";
        }
        if(mode.equals("tickgrid")){
            long aligned=Arrays.stream(values).filter(FightSeries::nearTick).count();
            return aligned+"/"+n+" near 50ms boundaries • "+(aligned*10>=9L*n?"tick dominated":"mixed timing");
        }
        if(mode.equals("fightcheck")){
            Map<Integer,Integer> counts=new LinkedHashMap<>();
            samples.forEach(r->counts.merge(r.fight,1,Integer::sum));
            return counts.size()+" fights • "+counts.values().stream().filter(v->v>=3).count()+" with 3+ samples • latest "+counts.get(samples.getLast().fight);
        }
        return String.format(Locale.ROOT,"n=%d • median %.2fms • middle 50%% %.2f–%.2fms%s",n,
            (values[(n-1)/2]+values[n/2])/2000.0,values[(n-1)/4]/1000.0,values[3*(n-1)/4]/1000.0,n<10?" • small sample":"");
    }
    private static double median(long[] sorted){return (sorted[(sorted.length-1)/2]+sorted[sorted.length/2])/2.0;}
    private static boolean alignedPoint(Point p){return nearTick(p.us)||p.firstUs>=0&&(nearTick(p.firstUs)||nearTick(p.firstUs+p.us));}
    private static boolean nearTick(long us){
        long remainder=us%50000;
        return remainder<=1500||remainder>=48500;
    }
    boolean aligned(int now){
        int n=0,aligned=0;
        for(Point row:rows)if(now-row.tick<12000){
            n++;if(alignedPoint(row))aligned++;
        }
        if(n==0||aligned*100>=90*n)return n>0;
        int recent=0,onGrid=0;
        for(var it=rows.descendingIterator();it.hasNext();){
            Point point=it.next();
            if(point.fight!=rows.getLast().fight||now-point.tick>=12000)break;
            recent++;
            if(alignedPoint(point))onGrid++;
        }
        return recent>=3&&onGrid*100>=90*recent;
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
