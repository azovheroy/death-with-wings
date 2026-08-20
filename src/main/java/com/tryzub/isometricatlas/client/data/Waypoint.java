package com.tryzub.isometricatlas.client.data;

import java.util.UUID;

public record Waypoint(
        UUID id,
        String name,
        double x,
        int blockY,
        double z,
        int color,
        int shape,
        boolean hidden) {
    public static final int UNKNOWN_BLOCK_Y = Integer.MIN_VALUE;

    public boolean hasBlockY() {
        return blockY != UNKNOWN_BLOCK_Y;
    }

    public double markerY(double fallback) {
        return hasBlockY() ? blockY + 1.05D : fallback;
    }
}
