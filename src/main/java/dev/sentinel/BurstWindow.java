package dev.sentinel;

import java.util.ArrayDeque;

/** A second, disjoint burst must confirm the first one. Times in server ticks. */
final class BurstWindow {
    private final ArrayDeque<Integer> ticks=new ArrayDeque<>();
    private final ArrayDeque<Integer> observed=new ArrayDeque<>();
    private final ArrayDeque<Integer> qualifying=new ArrayDeque<>();
    String share(){return Trend.share(qualifying.size(),observed.size());}
    private Integer firstEnd, last;
    boolean add(int now, boolean qualifies, int count, int span) {
        if(last!=null && last==now)return false;
        last=now;
        while(!observed.isEmpty() && now-observed.peekFirst()>=span)observed.removeFirst();
        observed.addLast(now);
        if(firstEnd!=null && now-firstEnd>600)firstEnd=null;
        while(!ticks.isEmpty() && now-ticks.peekFirst()>=span)ticks.removeFirst();
        while(!qualifying.isEmpty() && now-qualifying.peekFirst()>=span)qualifying.removeFirst();
        if(!qualifies)return false;
        ticks.addLast(now);qualifying.addLast(now);
        if(ticks.size()<count)return false;
        ticks.clear();
        if(firstEnd==null){firstEnd=now;return false;}
        if(now-firstEnd<20)return false;
        firstEnd=null;
        return true;
    }
}
