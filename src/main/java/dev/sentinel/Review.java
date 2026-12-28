package dev.sentinel;

import java.util.*;
import java.util.regex.*;

final class Review {
    static boolean fast(int ticks, int limit, int ping, double tps) {
        return ticks >= 1 && ticks <= limit && ping >= 0 && ping <= 180 && tps >= 18.5;
    }
    static int current(int count, long last, long now, int minutes) {
        return minutes > 0 && last > 0 && now-last >= minutes*60_000L ? 0 : count;
    }
    static int decay(int count,long last,long now,int minutes) {
        if(count<=0 || minutes<=0 || last<=0 || now<=last)return count;
        long periods=(now-last)/(minutes*60_000L);
        return count >> Math.min(31L,periods);
    }
    static final Pattern ALERT = Pattern.compile("([0-9]+:[0-9]+) +\\[alert\\]");
    static List<String> routes(List<String> actions) {
        List<String> result = new ArrayList<>();
        boolean found = false;
        for (String action : actions) {
            Matcher m = ALERT.matcher(action.trim());
            if (m.matches()) {
                if (found) throw new IllegalArgumentException("Multiple alerts");
                found = true;
                result.add(m.group(1)+" sentinel grimflag %player% %vl% %check_name%");
            } else if (!action.trim().matches("[0-9]+:[0-9]+ +\\[(webhook|proxy)\\]")) {
                if (!action.trim().matches("[0-9]+:[0-9]+ +\\[log\\]"))
                    throw new IllegalArgumentException("Custom commands present");
                result.add(action);
            }
        }
        if (!found) throw new IllegalArgumentException("Missing alert");
        return result;
    }
}
