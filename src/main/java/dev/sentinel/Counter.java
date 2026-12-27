package dev.sentinel;

import java.util.UUID;

final class Counter {
    enum Kind { ANCHOR1TICK, ANCHOR2TICK, ANCHOR3TICK, CRYSTAL, AUTOTOTEM }

    record Anchor(UUID owner, int placed, boolean charging, boolean armed) {
        Anchor interact(UUID actor, boolean glowstone, int charges) {
            if (!owner.equals(actor)) return null;
            if (glowstone && charges == 0) return new Anchor(owner, placed, true, false);
            if (charging && charges > 0 && !glowstone) return new Anchor(owner, placed, true, true);
            return null;
        }
        Kind explosion(int now) {
            if (!armed) return null;
            return switch (now - placed) {
                case 0 -> Kind.ANCHOR1TICK;
                case 1 -> Kind.ANCHOR2TICK;
                case 2 -> Kind.ANCHOR3TICK;
                default -> null;
            };
        }
    }

    record Crystal(UUID owner, long start) {
        boolean fast(UUID hitter, long end, double limitMs) {
            return owner.equals(hitter) && end - start >= 0 && end - start <= limitMs * 1_000_000d;
        }
    }

    record Step(int count, boolean review) {}
    static Step add(int old, int target) {
        int count = old + 1;
        return new Step(count, count >= target);
    }
}
