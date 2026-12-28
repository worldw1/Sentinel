package dev.sentinel;

import java.util.ArrayDeque;

final class AnchorPhases {
    private record Point(int tick,int phase,int encounter) {}
    private final ArrayDeque<Point> samples=new ArrayDeque<>();
    private Integer lastDamage, lastSample, lastAlert;
    private int encounter;
    void damage(int now) {
        if(lastDamage==null || now-lastDamage>200) encounter++;
        lastDamage=now;
    }
    String record(int now,int ticks,int chargeGap,int span,int min,int percent,int cooldown) {
        if(lastDamage==null || now-lastDamage>200 || chargeGap<0 || ticks<=chargeGap
                || (lastSample!=null && now==lastSample)) return "";
        lastSample=now;
        while(!samples.isEmpty() && (now-samples.peek().tick()>=span || samples.size()>=2048)) samples.remove();
        int before=ticks-1-chargeGap;
        int phase=ticks<=4 ? before*10+chargeGap : -1;
        samples.add(new Point(now,phase,encounter));
        if(phase<0 || samples.size()<min || (lastAlert!=null && now-lastAlert<cooldown))return "";
        int count=0,prior=0;
        for(Point point:samples)if(point.phase()==phase) {
            count++;
            if(point.encounter()!=encounter) prior++;
        }
        if(prior<2 || count-prior<2 || count*100<percent*samples.size())return "";
        lastAlert=now;
        return "AnchorG • placement to charge "+before+"t, charge to blast "+chargeGap+"t • "+count+"/"+samples.size()+" across encounters";
    }
}
