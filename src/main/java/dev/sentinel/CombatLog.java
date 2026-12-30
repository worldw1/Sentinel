package dev.sentinel;

import java.util.*;

final class CombatLog {
    record Event(long time,int tick,String label){}
    private final ArrayDeque<Event> events=new ArrayDeque<>();
    private final long span;
    private final int cap;
    CombatLog(){this(30,1024);}
    CombatLog(int seconds,int cap){this.span=seconds*1000000000L;this.cap=cap;}
    private void prune(long now){
        while(!events.isEmpty()&&now-events.getFirst().time>=span)events.removeFirst();
    }
    boolean empty(long now){prune(now);return events.isEmpty();}
    void record(long now,int tick,String label){
        prune(now);
        if(events.size()>=cap)events.removeFirst();
        events.addLast(new Event(now,tick,label));
    }
    List<String> snapshot(long now){return snapshot(now,30);}
    List<String> snapshot(long now,int seconds){
        prune(now);
        List<String> out=new ArrayList<>();
        for(var e:events)if(now-e.time<seconds*1000000000L)out.add("-"+(now-e.time)/1000000+"ms t"+e.tick+" • "+e.label);
        return out;
    }
    static boolean comparable(double[] before,double[] after){
        if(before.length<8||after.length<8)return false;
        var a=BehaviourAnalysis.stats(before);var b=BehaviourAnalysis.stats(after);
        if(a.p90()-a.p10()>25||b.p90()-b.p10()>25)return false;
        return Math.abs(a.median()-b.median())<=2&&Math.abs(a.mad()-b.mad())<=1.5
            &&Math.abs(a.p10()-b.p10())<=3&&Math.abs(a.p90()-b.p90())<=3;
    }
    static String bar(int hits,int n){
        if(n==0)return "Waiting for samples";
        int filled=10*hits/n;
        return "▰".repeat(filled)+"▱".repeat(10-filled)+" "+hits+"/"+n+" ("+Math.round(100.0*hits/n)+"%)";
    }
    static String context(String world,Map<String,String> names){
        return names.getOrDefault(world,"survival");
    }
}
