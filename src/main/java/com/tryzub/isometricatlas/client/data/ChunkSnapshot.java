package com.tryzub.isometricatlas.client.data;

import java.util.Arrays;

public final class ChunkSnapshot {
    public static final int SIZE = 16;
    public static final int CELL_COUNT = SIZE * SIZE;

    private final int chunkX;
    private final int chunkZ;
    private final int[] colors;
    private final short[] heights;
    private final int[] stateIds;
    private final int averageColor;
    private final short averageHeight;
    private final long capturedAt;

    public ChunkSnapshot(
            int chunkX,
            int chunkZ,
            int[] colors,
            short[] heights,
            int[] stateIds,
            long capturedAt) {
        if (colors.length != CELL_COUNT
                || heights.length != CELL_COUNT
                || stateIds.length != CELL_COUNT) {
            throw new IllegalArgumentException("A chunk snapshot must contain exactly 256 columns");
        }
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.colors = colors;
        this.heights = heights;
        this.stateIds = stateIds;
        this.capturedAt = capturedAt;

        long red = 0;
        long green = 0;
        long blue = 0;
        long height = 0;
        for (int index = 0; index < CELL_COUNT; index++) {
            int color = colors[index];
            red += color >> 16 & 0xff;
            green += color >> 8 & 0xff;
            blue += color & 0xff;
            height += heights[index];
        }
        this.averageColor = 0xff000000
                | (int) (red / CELL_COUNT) << 16
                | (int) (green / CELL_COUNT) << 8
                | (int) (blue / CELL_COUNT);
        this.averageHeight = (short) (height / CELL_COUNT);
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    public int color(int localX, int localZ) {
        return colors[index(localX, localZ)];
    }

    public short height(int localX, int localZ) {
        return heights[index(localX, localZ)];
    }

    public int stateId(int localX, int localZ) {
        return stateIds[index(localX, localZ)];
    }

    public int averageColor() {
        return averageColor;
    }

    public short averageHeight() {
        return averageHeight;
    }

    public long capturedAt() {
        return capturedAt;
    }

    public int[] copyColors() {
        return Arrays.copyOf(colors, colors.length);
    }

    public short[] copyHeights() {
        return Arrays.copyOf(heights, heights.length);
    }

    public int[] copyStateIds() {
        return Arrays.copyOf(stateIds, stateIds.length);
    }

    public static long key(int chunkX, int chunkZ) {
        return (chunkX & 0xffffffffL) | ((long) chunkZ << 32);
    }

    public static int chunkX(long key) {
        return (int) key;
    }

    public static int chunkZ(long key) {
        return (int) (key >> 32);
    }

    private static int index(int localX, int localZ) {
        return (localZ << 4) | localX;
    }
}
