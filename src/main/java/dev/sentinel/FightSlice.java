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
