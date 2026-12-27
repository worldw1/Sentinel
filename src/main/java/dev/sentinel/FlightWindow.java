package dev.sentinel;

import java.util.ArrayDeque;

final class FlightWindow {
    private final ArrayDeque<Integer> samples = new ArrayDeque<>();
    int size(int tick, int span) {
        while (!samples.isEmpty() && tick - samples.getFirst() >= span) samples.removeFirst();
        return samples.size();
    }
    boolean record(int tick, int span, int limit) {
        size(tick,span);
        if (!samples.isEmpty() && tick == samples.getLast()) return false;
        samples.addLast(tick);
        return samples.size() >= limit;
    }
}
