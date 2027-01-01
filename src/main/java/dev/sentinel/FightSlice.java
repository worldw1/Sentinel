package dev.sentinel;

import java.util.*;

/** One independent 30 second window per mechanic. All times use the server clock. */
final class FightSlice {
    record Point(int tick, int duration, int ping, int tps, boolean fast) {}
    private final ArrayDeque<Point> points = new ArrayDeque<>();
    private int lastReview;
    private boolean reviewed;

    void trim(int now) {
        while (!points.isEmpty() && now - points.getFirst().tick() >= 600) points.removeFirst();
    }

    boolean add(Point p) {
        trim(p.tick());
        if (p.duration()<0 || p.ping()<0 || p.ping()>180 || p.tps()<185) {
            reset();
            return false;
        }
        if (!points.isEmpty() && points.getLast().tick()==p.tick()) return false;
        points.addLast(p);
        return true;
    }

    boolean review(int now) {
        trim(now);
        if (points.size()<12 || (reviewed && now-lastReview<1200)) return false;
        int early=0,late=0,fast=0;
        var ping=points.stream().mapToInt(Point::ping).summaryStatistics();
        if (ping.getMax()-ping.getMin()>40) return false;
        for (var p:points) {
            if (!p.fast()) continue;
            fast++;
            if (now-p.tick()>=100) early++; else late++;
        }
        if (early<4 || late<4 || fast*10<points.size()*9) return false;
        reviewed=true;
        lastReview=now;
        // Keep the reviewed window available for export. The cooldown outlasts it.
        return true;
    }

    void reset() { points.clear(); }
    List<Point> rows(int now) { trim(now); return List.copyOf(points); }

    String summary(int now) {
        trim(now);
        if (points.isEmpty()) return "no eligible samples";
        int[] times=points.stream().mapToInt(Point::duration).sorted().toArray();
        int count=times.length;
        var ping=points.stream().mapToInt(Point::ping).summaryStatistics();
        return "fast "+points.stream().filter(Point::fast).count()+"/"+count+
            " | p50 "+times[(count-1)/2]+" p90 "+times[(9*count-1)/10]+
            " | ping "+ping.getMin()+"-"+ping.getMax()+" ms";
    }
}
