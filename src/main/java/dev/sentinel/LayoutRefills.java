package dev.sentinel;

import java.util.ArrayDeque;
import java.util.HashSet;

/** Bit masks describe totem positions only. Never retain inventory contents. */
final class LayoutRefills {
    private record Sample(int tick,long layout,int delay) {}
    private final ArrayDeque<Sample> samples=new ArrayDeque<>();
    private Integer last;
    String record(int tick,long layout,int delay,boolean fast,int span,int minimum,int percent,int cooldown) {
        if(layout==0 || (!samples.isEmpty() && tick==samples.getLast().tick()))return "";
        while(!samples.isEmpty() && (tick-samples.peek().tick()>=span || samples.size()>=2048))samples.remove();
        samples.add(new Sample(tick,layout,fast?delay:-1));
        if(!fast || samples.size()<minimum || (last!=null && tick-last<cooldown))return "";
        var layouts=new HashSet<Long>();
        int matching=0;
        for(Sample s:samples)if(s.delay()==delay){layouts.add(s.layout());matching++;}
        if(layouts.size()<3 || matching*100<samples.size()*percent)return "";
        last=tick;
        return "AutoTotemH • "+delay+"t across "+layouts.size()+" layouts • "+matching+"/"+samples.size();
    }
}
