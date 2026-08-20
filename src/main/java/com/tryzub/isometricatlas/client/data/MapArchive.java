package com.tryzub.isometricatlas.client.data;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class MapArchive {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAGIC = 0x4941544c;
    private static final int VERSION = 4;
    private static final int FIRST_SUPPORTED_VERSION = 1;
    private static final int MAX_CHUNKS = 1_000_000;
    private static final int MAX_WAYPOINTS = 100_000;
    private static final ExecutorService SAVE_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "UAV Reconnaissance save worker");
        thread.setDaemon(true);
        return thread;
    });

    private MapArchive() {
    }

    public static ArchiveData load(Path file) {
        return load(file, true);
    }

    public static List<Waypoint> loadWaypoints(Path file) {
        return load(file, false).waypoints();
    }

    private static ArchiveData load(Path file, boolean includeChunks) {
        if (!Files.isRegularFile(file)) {
            return ArchiveData.empty();
        }

        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(file))))) {
            if (input.readInt() != MAGIC) {
                throw new IOException("Unknown atlas file header");
            }
            int version = input.readInt();
            if (version < FIRST_SUPPORTED_VERSION || version > VERSION) {
                throw new IOException("Unsupported atlas format version " + version);
            }

            int chunkCount = checkedCount(input.readInt(), MAX_CHUNKS, "chunk");
            Map<Long, ChunkSnapshot> chunks = includeChunks
                    ? new HashMap<>(Math.max(16, chunkCount * 4 / 3))
                    : new HashMap<>();
            for (int chunkIndex = 0; chunkIndex < chunkCount; chunkIndex++) {
                int chunkX = input.readInt();
                int chunkZ = input.readInt();
                long capturedAt = input.readLong();
                if (includeChunks) {
                    int[] colors = new int[ChunkSnapshot.CELL_COUNT];
                    short[] heights = new short[ChunkSnapshot.CELL_COUNT];
                    int[] stateIds = new int[ChunkSnapshot.CELL_COUNT];
                    Arrays.fill(stateIds, -1);
                    for (int cell = 0; cell < ChunkSnapshot.CELL_COUNT; cell++) {
                        colors[cell] = input.readInt();
                        heights[cell] = input.readShort();
                        if (version >= 2) {
                            stateIds[cell] = input.readInt();
                        }
                    }
                    chunks.put(ChunkSnapshot.key(chunkX, chunkZ),
                            new ChunkSnapshot(
                                    chunkX,
                                    chunkZ,
                                    colors,
                                    heights,
                                    stateIds,
                                    capturedAt));
                } else {
                    for (int cell = 0; cell < ChunkSnapshot.CELL_COUNT; cell++) {
                        input.readInt();
                        input.readShort();
                        if (version >= 2) {
                            input.readInt();
                        }
                    }
                }
            }

            int waypointCount = checkedCount(input.readInt(), MAX_WAYPOINTS, "waypoint");
            List<Waypoint> waypoints = new ArrayList<>(waypointCount);
            for (int index = 0; index < waypointCount; index++) {
                waypoints.add(new Waypoint(
                        new java.util.UUID(input.readLong(), input.readLong()),
                        input.readUTF(),
                        input.readDouble(),
                        version >= 4
                                ? input.readInt()
                                : Waypoint.UNKNOWN_BLOCK_Y,
                        input.readDouble(),
                        input.readInt(),
                        version >= 3 ? input.readUnsignedByte() : index % 3,
                        version >= 3 && input.readBoolean()));
            }
            return new ArchiveData(chunks, waypoints);
        } catch (EOFException exception) {
            LOGGER.warn("Atlas file is truncated and will be ignored: {}", file, exception);
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not load atlas file {}", file, exception);
        }
        return ArchiveData.empty();
    }

    public static void saveAsync(Path file, ArchiveData data) {
        SAVE_EXECUTOR.execute(() -> save(file, data));
    }

    private static void save(Path file, ArchiveData data) {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(
                    new GZIPOutputStream(Files.newOutputStream(temporary))))) {
                output.writeInt(MAGIC);
                output.writeInt(VERSION);
                output.writeInt(data.chunks().size());
                for (ChunkSnapshot chunk : data.chunks().values()) {
                    output.writeInt(chunk.chunkX());
                    output.writeInt(chunk.chunkZ());
                    output.writeLong(chunk.capturedAt());
                    int[] colors = chunk.copyColors();
                    short[] heights = chunk.copyHeights();
                    int[] stateIds = chunk.copyStateIds();
                    for (int cell = 0; cell < ChunkSnapshot.CELL_COUNT; cell++) {
                        output.writeInt(colors[cell]);
                        output.writeShort(heights[cell]);
                        output.writeInt(stateIds[cell]);
                    }
                }

                output.writeInt(data.waypoints().size());
                for (Waypoint waypoint : data.waypoints()) {
                    output.writeLong(waypoint.id().getMostSignificantBits());
                    output.writeLong(waypoint.id().getLeastSignificantBits());
                    output.writeUTF(waypoint.name());
                    output.writeDouble(waypoint.x());
                    output.writeInt(waypoint.blockY());
                    output.writeDouble(waypoint.z());
                    output.writeInt(waypoint.color());
                    output.writeByte(waypoint.shape());
                    output.writeBoolean(waypoint.hidden());
                }
            }

            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.error("Could not save atlas file {}", file, exception);
        }
    }

    private static int checkedCount(int count, int maximum, String type) throws IOException {
        if (count < 0 || count > maximum) {
            throw new IOException("Invalid " + type + " count: " + count);
        }
        return count;
    }

    public record ArchiveData(Map<Long, ChunkSnapshot> chunks, List<Waypoint> waypoints) {
        public static ArchiveData empty() {
            return new ArchiveData(new HashMap<>(), new ArrayList<>());
        }
    }
}
