package dev.sentinel;

/** Count complete cycles, excluding same-tick duplicates from the denominator. */
final class CrystalCycles {
    private final Trend cycles = new Trend();
    private Integer previous;
    String record(int tick, double millis, int span, int minimum, int percent, int cooldown) {
        Integer last = previous;
        if (last != null && tick == last) return "";
        previous = tick;
        if (last == null || tick-last > 40 || tick-last < 0) return "";
        int gap = tick-last;
        // One key for the joint distribution, not two independent timing warnings.
        int key = gap*100 + (int)Math.round(millis/2);
        boolean fast = gap <= 6 && millis >= 0 && millis <= 30;
        cycles.add(tick,span,key,fast);
        int count = cycles.matching(key);
        if (!fast || !cycles.frequent(count,minimum,percent) || !cycles.due(tick,cooldown)) return "";
        return "CrystalH • cycle "+gap+"t and hit near "+Math.round(millis/2)*2+"ms • "+count+"/"+cycles.total();
    }
}
