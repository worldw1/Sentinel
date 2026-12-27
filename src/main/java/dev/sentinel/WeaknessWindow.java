package dev.sentinel;

/** Per-session, main thread only. Subtraction tolerates tick counter rollover. */
final class WeaknessWindow {
    private Integer first, lastProbe, swap;
    private int slot;
    void select(int tick, int selected, boolean eligible) {
        slot = selected;
        swap = eligible ? tick : null;
    }
    int consume(int tick, int held) {
        Integer start = swap;
        swap = null;
        if (start == null || held != slot) return -1;
        int elapsed = tick - start;
        return elapsed >= 0 && elapsed <= 1 ? elapsed : -1;
    }
    boolean trigger(int tick) {
        if (lastProbe != null && tick - lastProbe < 1200) return false;
        if (first == null || tick - first > 200 || tick - first < 0) {
            first = tick;
            return false;
        }
        if (first == tick) return false;
        first = null;
        lastProbe = tick;
        return true;
    }
}
