package dev.sentinel;

import java.util.*;

final class Accuracy {
    static final int F_LIMIT=10_000;
    static boolean warnF(int previous, int current) {
        return previous<F_LIMIT && current>=F_LIMIT;
    }
    static final class Network {
        final Deque<Integer> pings=new ArrayDeque<>();
        void sample(int value){
            if(pings.size()==10)pings.removeFirst();
            pings.addLast(value);
        }
        boolean spike(int value,int limit){
            if(value<0 || value>180)return true;
            if(pings.size()<4)return false;
            int[] sorted=pings.stream().mapToInt(Integer::intValue).sorted().toArray();
            int baseline=sorted[sorted.length/2];
            return value-baseline>Math.min(limit,Math.max(25,baseline/2));
        }
        int jitter(){
            if(pings.size()<2)return 0;
            int last=pings.getFirst(), max=0;
            for(int p:pings){max=Math.max(max,Math.abs(last-p));last=p;}
            return max;
        }
    }
    static String priority(int families,boolean uncertain) {
        if(uncertain)return "INCONCLUSIVE";
        return families>=2?"HIGH • manual review":families==1?"REVIEW":"NO RECENT CORROBORATION";
    }
    static final class Sequence {
        final Deque<String> events=new ArrayDeque<>();
        int previous;
        String record(int tick,String action){
            int delay=tick-previous;
            if(delay>40 || delay<0)events.clear();
            previous=tick;
            events.addLast(action);
            if(events.size()>5)events.removeFirst();
            if(events.size()<5 || new HashSet<>(events).size()<3)return null;
            return String.join("-",events);
        }
    }
}
