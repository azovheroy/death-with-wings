package com.tryzub.deathwithwings.strike;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class StrikeCoordinator {
    private static final Set<UUID> ACTIVE = new HashSet<>();

    private StrikeCoordinator() {
    }

    public static boolean tryBegin(UUID owner) {
        if (ACTIVE.contains(owner)) {
            return false;
        }
        ACTIVE.add(owner);
        return true;
    }

    public static boolean isActive(UUID owner) {
        return ACTIVE.contains(owner);
    }

    public static void finish(UUID owner) {
        ACTIVE.remove(owner);
    }

    public static void reset() {
        ACTIVE.clear();
    }
}
