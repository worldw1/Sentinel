package dev.sentinel;

import java.util.*;

final class PunchWindow {
    private UUID target;
    private final Deque<Integer> events = new ArrayDeque<>();
    boolean punch(UUID crystal, int now) {
        if (!crystal.equals(target)) {
            target = crystal;
            events.clear();
        }
        while (!events.isEmpty() && now - events.peekFirst() >= 20) events.removeFirst();
        if (!events.isEmpty() && events.peekLast() == now) return false;
        events.addLast(now);
        return events.size() == 8;
    }
}
