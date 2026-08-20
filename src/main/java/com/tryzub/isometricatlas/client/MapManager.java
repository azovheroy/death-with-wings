package com.tryzub.isometricatlas.client;

import com.mojang.logging.LogUtils;
import com.tryzub.isometricatlas.client.data.ChunkSnapshot;
import com.tryzub.isometricatlas.client.data.MapArchive;
import com.tryzub.isometricatlas.client.data.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import org.slf4j.Logger;

public final class MapManager {
    public static final MapManager INSTANCE = new MapManager();
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int DISCOVERY_INTERVAL = 5;
    private static final int UNDERGROUND_MINIMUM_DEPTH = 8;
    private static final int UNDERGROUND_SAMPLE_RADIUS = 6;
    private static final int UNDERGROUND_SAMPLE_STEP = 3;
    private static final int UNDERGROUND_MINIMUM_ROOF_COVERAGE_PERCENT = 60;
    private static final int UNDERGROUND_MAXIMUM_SKY_LIGHT = 4;
    private static final int UNDERGROUND_ENTER_TICKS = 6;
    private static final int UNDERGROUND_EXIT_TICKS = 10;
    private final List<Waypoint> waypoints = new ArrayList<>();
    private final Set<Long> liveChunks = new HashSet<>();

    private String activeWorldKey;
    private Path activeArchive;
    private long ticks;
    private boolean dirty;
    private int minimapZoomLevel;
    private float mapYawDegrees = 45.0F;
    private int liveRadius = 2;
    private ClientLevel verticalModeLevel;
    private boolean verticalModeKnown;
    private boolean underground;
    private int playerSurfaceY;
    private int undergroundEnterTicks;
    private int undergroundExitTicks;

    private MapManager() {
    }

    public void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }

        String worldKey = worldKey(minecraft);
        if (!worldKey.equals(activeWorldKey)) {
            switchWorld(minecraft, worldKey);
        }

        updateVerticalMode(minecraft);
        ticks++;
        if (ticks % DISCOVERY_INTERVAL == 1) {
            discoverLoadedChunks(minecraft);
        }
        if (dirty && ticks % 200 == 0) {
            save();
        }
    }

    public void disconnect() {
        save();
        activeWorldKey = null;
        activeArchive = null;
        waypoints.clear();
        liveChunks.clear();
        ticks = 0;
        dirty = false;
        resetVerticalMode();
    }

    public Set<Long> liveChunks() {
        return liveChunks;
    }

    public float mapYawDegrees() {
        return mapYawDegrees;
    }

    public float rotateMapYaw(double deltaDegrees) {
        mapYawDegrees = (float) Mth.wrapDegrees(mapYawDegrees + deltaDegrees);
        return mapYawDegrees;
    }

    public boolean isLiveAt(double blockX, double blockZ) {
        int chunkX = Math.floorDiv((int) Math.floor(blockX), 16);
        int chunkZ = Math.floorDiv((int) Math.floor(blockZ), 16);
        return liveChunks.contains(ChunkSnapshot.key(chunkX, chunkZ));
    }

    public int heightAt(double blockX, double blockZ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        int blockXi = (int) Math.floor(blockX);
        int blockZi = (int) Math.floor(blockZ);
        int chunkX = Math.floorDiv(blockXi, 16);
        int chunkZ = Math.floorDiv(blockZi, 16);
        if (level != null && level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            LevelChunk chunk = level.getChunk(chunkX, chunkZ);
            return chunk.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Math.floorMod(blockXi, 16),
                    Math.floorMod(blockZi, 16)) - 1;
        }
        return minecraft.player == null
                ? 64
                : (int) Math.floor(minecraft.player.getY());
    }

    public int surfaceRenderFloorY(int chunkX, int chunkZ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            return level == null ? -64 : level.getMinBuildHeight();
        }
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        int minimumSurfaceY = Integer.MAX_VALUE;
        int[] samples = {0, 4, 8, 12, 15};
        for (int localZ : samples) {
            for (int localX : samples) {
                minimumSurfaceY = Math.min(
                        minimumSurfaceY,
                        chunk.getHeight(
                                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                localX,
                                localZ) - 1);
            }
        }
        int surfaceSection = Math.floorDiv(minimumSurfaceY, 16) * 16;
        // Keep the surface section and one supporting section for cliffs,
        // shorelines and shallow water, while omitting the deep cave stack.
        return surfaceSection - 16;
    }

    public int cycleMinimapZoom() {
        minimapZoomLevel = (minimapZoomLevel + 1) % 3;
        return minimapZoomLevel;
    }

    public int minimapZoomLevel() {
        return minimapZoomLevel;
    }

    public int liveRadius() {
        return liveRadius;
    }

    public boolean isUnderground() {
        return underground;
    }

    public boolean isNether() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null
                && minecraft.level.dimension() == Level.NETHER;
    }

    public boolean isEnd() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null
                && minecraft.level.dimension() == Level.END;
    }

    public int playerSurfaceY() {
        return playerSurfaceY;
    }

    public boolean isRenderReady() {
        return ticks >= 40 && !liveChunks.isEmpty();
    }

    public void chunkUnloaded(ClientLevel level, LevelChunk chunk) {
        if (Minecraft.getInstance().level == level) {
            liveChunks.remove(ChunkSnapshot.key(
                    chunk.getPos().x,
                    chunk.getPos().z));
        }
    }

    public void chunkLoaded(ClientLevel level, LevelChunk chunk) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level || minecraft.player == null) {
            return;
        }
        ChunkPos playerChunk = minecraft.player.chunkPosition();
        int deltaX = Math.abs(chunk.getPos().x - playerChunk.x);
        int deltaZ = Math.abs(chunk.getPos().z - playerChunk.z);
        if (Math.max(deltaX, deltaZ) <= liveRadius) {
            liveChunks.add(ChunkSnapshot.key(
                    chunk.getPos().x,
                    chunk.getPos().z));
        }
    }

    private void switchWorld(Minecraft minecraft, String worldKey) {
        save();
        waypoints.clear();
        liveChunks.clear();
        ticks = 0;
        resetVerticalMode();

        activeWorldKey = worldKey;
        Path root = minecraft.gameDirectory.toPath()
                .resolve("config")
                .resolve("isometricatlas")
                .resolve("maps");
        activeArchive = root.resolve(sha256(worldKey) + ".iatlas");
        migrateOwnedLegacyArchive(worldKey, activeArchive);
        waypoints.addAll(MapArchive.loadWaypoints(activeArchive));
        dirty = false;
    }

    private static void migrateOwnedLegacyArchive(
            String worldKey,
            Path destination) {
        int identityStart = worldKey.indexOf("|id:");
        int dimensionStart = worldKey.indexOf("|dimension:");
        if (!worldKey.startsWith("singleplayer:")
                || identityStart < 0
                || dimensionStart < identityStart
                || Files.exists(destination)) {
            return;
        }

        String rootText = worldKey.substring(
                "singleplayer:".length(),
                identityStart);
        String legacyKey = worldKey.substring(0, identityStart)
                + worldKey.substring(dimensionStart);
        Path legacy = destination.getParent()
                .resolve(sha256(legacyKey) + ".iatlas");
        if (!Files.isRegularFile(legacy)) {
            return;
        }

        try {
            Path worldRoot = Path.of(rootText);
            long worldCreated = Files.readAttributes(
                    worldRoot,
                    BasicFileAttributes.class)
                    .creationTime()
                    .toMillis();
            long legacyModified = Files.getLastModifiedTime(legacy).toMillis();
            if (legacyModified < worldCreated) {
                // The folder was deleted and recreated after this cache was
                // written, so the archive belongs to the previous world.
                return;
            }
            Files.createDirectories(destination.getParent());
            Files.copy(
                    legacy,
                    destination,
                    StandardCopyOption.COPY_ATTRIBUTES);
            LOGGER.info(
                    "Migrated atlas waypoints for existing world {}",
                    worldRoot);
        } catch (Exception exception) {
            LOGGER.warn(
                    "Could not verify or migrate legacy atlas archive {}",
                    legacy,
                    exception);
        }
    }

    private void updateVerticalMode(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }

        boolean levelChanged = level != verticalModeLevel;
        if (level.dimension() == Level.END) {
            boolean changed = underground || levelChanged || !verticalModeKnown;
            underground = false;
            verticalModeKnown = true;
            verticalModeLevel = level;
            undergroundEnterTicks = 0;
            undergroundExitTicks = UNDERGROUND_EXIT_TICKS;
            playerSurfaceY = loadedSurfaceHeight(
                    level,
                    Mth.floor(minecraft.player.getX()),
                    Mth.floor(minecraft.player.getZ()));
            if (changed) {
            LOGGER.info("UAV Reconnaissance vertical mode fixed to surface in the End");
            }
            return;
        }
        if (level.dimension() == Level.NETHER) {
            boolean changed = !underground || levelChanged || !verticalModeKnown;
            underground = true;
            verticalModeKnown = true;
            verticalModeLevel = level;
            undergroundEnterTicks = UNDERGROUND_ENTER_TICKS;
            undergroundExitTicks = 0;
            playerSurfaceY = Mth.floor(minecraft.player.getY());
            if (changed) {
            LOGGER.info("UAV Reconnaissance vertical mode fixed to Nether cavern slice");
            }
            return;
        }
        int blockX = (int) Math.floor(minecraft.player.getX());
        int playerY = (int) Math.floor(minecraft.player.getY());
        int blockZ = (int) Math.floor(minecraft.player.getZ());
        int[] surfaceHeights = new int[25];
        int validSamples = 0;
        int coveredSamples = 0;
        for (int deltaZ = -UNDERGROUND_SAMPLE_RADIUS;
                deltaZ <= UNDERGROUND_SAMPLE_RADIUS;
                deltaZ += UNDERGROUND_SAMPLE_STEP) {
            for (int deltaX = -UNDERGROUND_SAMPLE_RADIUS;
                    deltaX <= UNDERGROUND_SAMPLE_RADIUS;
                    deltaX += UNDERGROUND_SAMPLE_STEP) {
                int sampleHeight = loadedSurfaceHeight(
                        level,
                        blockX + deltaX,
                        blockZ + deltaZ);
                if (sampleHeight == Integer.MIN_VALUE) {
                    continue;
                }
                surfaceHeights[validSamples++] = sampleHeight;
                if (sampleHeight - playerY >= UNDERGROUND_MINIMUM_DEPTH) {
                    coveredSamples++;
                }
            }
        }
        if (validSamples == 0) {
            if (level.dimensionType().hasCeiling()) {
                underground = true;
                verticalModeKnown = true;
                verticalModeLevel = level;
            }
            return;
        }

        Arrays.sort(surfaceHeights, 0, validSamples);
        int neighborhoodSurfaceY = surfaceHeights[validSamples / 2];
        int centerSurfaceY = loadedSurfaceHeight(level, blockX, blockZ);
        int chunkX = Math.floorDiv(blockX, 16);
        int chunkZ = Math.floorDiv(blockZ, 16);
        int worldSurfaceY = neighborhoodSurfaceY;
        if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            LevelChunk centerChunk = level.getChunk(chunkX, chunkZ);
            worldSurfaceY = centerChunk.getHeight(
                    Heightmap.Types.WORLD_SURFACE,
                    Math.floorMod(blockX, 16),
                    Math.floorMod(blockZ, 16)) - 1;
        }
        if (centerSurfaceY == Integer.MIN_VALUE) {
            centerSurfaceY = neighborhoodSurfaceY;
        }
        BlockPos eyePosition = BlockPos.containing(
                minecraft.player.getX(),
                minecraft.player.getEyeY(),
                minecraft.player.getZ());
        boolean skyVisible = level.canSeeSky(eyePosition);
        int skyLight = level.getBrightness(LightLayer.SKY, eyePosition);
        int depth = neighborhoodSurfaceY - playerY;
        int roofCoveragePercent = coveredSamples * 100 / validSamples;
        boolean broadRoof = roofCoveragePercent
                >= UNDERGROUND_MINIMUM_ROOF_COVERAGE_PERCENT;
        boolean candidate = level.dimensionType().hasCeiling()
                || depth >= UNDERGROUND_MINIMUM_DEPTH
                && broadRoof
                && !skyVisible
                && skyLight <= UNDERGROUND_MAXIMUM_SKY_LIGHT;

        boolean previousUnderground = underground;
        if (levelChanged || !verticalModeKnown) {
            underground = candidate;
            undergroundEnterTicks = candidate ? UNDERGROUND_ENTER_TICKS : 0;
            undergroundExitTicks = candidate ? 0 : UNDERGROUND_EXIT_TICKS;
        } else if (level.dimensionType().hasCeiling()) {
            underground = true;
            undergroundEnterTicks = UNDERGROUND_ENTER_TICKS;
            undergroundExitTicks = 0;
        } else if (candidate) {
            undergroundExitTicks = 0;
            undergroundEnterTicks = Math.min(
                    UNDERGROUND_ENTER_TICKS,
                    undergroundEnterTicks + 1);
            if (undergroundEnterTicks >= UNDERGROUND_ENTER_TICKS) {
                underground = true;
            }
        } else {
            undergroundEnterTicks = 0;
            undergroundExitTicks = Math.min(
                    UNDERGROUND_EXIT_TICKS,
                    undergroundExitTicks + 1);
            if (undergroundExitTicks >= UNDERGROUND_EXIT_TICKS) {
                underground = false;
            }
        }

        if (levelChanged || !verticalModeKnown || underground != previousUnderground) {
            LOGGER.info(
                    "UAV Reconnaissance vertical mode changed to {} "
                            + "(playerY={}, centerSurfaceY={}, neighborhoodSurfaceY={}, "
                            + "worldSurfaceY={}, roofCoverage={}%, skyVisible={}, skyLight={})",
                    underground ? "underground" : "surface",
                    playerY,
                    centerSurfaceY,
                    neighborhoodSurfaceY,
                    worldSurfaceY,
                    roofCoveragePercent,
                    skyVisible,
                    skyLight);
        }
        verticalModeLevel = level;
        verticalModeKnown = true;
        playerSurfaceY = neighborhoodSurfaceY;
    }

    private static int loadedSurfaceHeight(
            ClientLevel level,
            int blockX,
            int blockZ) {
        int chunkX = Math.floorDiv(blockX, 16);
        int chunkZ = Math.floorDiv(blockZ, 16);
        if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            return Integer.MIN_VALUE;
        }
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        int surfaceY = chunk.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Math.floorMod(blockX, 16),
                Math.floorMod(blockZ, 16)) - 1;
        if (surfaceY > level.getMinBuildHeight()) {
            return surfaceY;
        }
        return chunk.getHeight(
                Heightmap.Types.WORLD_SURFACE,
                Math.floorMod(blockX, 16),
                Math.floorMod(blockZ, 16)) - 1;
    }

    private void resetVerticalMode() {
        verticalModeLevel = null;
        verticalModeKnown = false;
        underground = false;
        playerSurfaceY = 0;
        undergroundEnterTicks = 0;
        undergroundExitTicks = 0;
    }

    private void discoverLoadedChunks(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }

        // Deliberately follows the global game settings without a mod-specific cap.
        liveRadius = Math.max(2, Math.max(
                minecraft.options.renderDistance().get(),
                minecraft.options.simulationDistance().get()));
        ChunkPos playerChunk = minecraft.player.chunkPosition();
        Set<Long> newLive = new HashSet<>();
        for (int deltaZ = -liveRadius; deltaZ <= liveRadius; deltaZ++) {
            for (int deltaX = -liveRadius; deltaX <= liveRadius; deltaX++) {
                int chunkX = playerChunk.x + deltaX;
                int chunkZ = playerChunk.z + deltaZ;
                if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                    newLive.add(ChunkSnapshot.key(chunkX, chunkZ));
                }
            }
        }
        liveChunks.clear();
        liveChunks.addAll(newLive);
    }

    private void save() {
        if (!dirty || activeArchive == null) {
            return;
        }
        MapArchive.saveAsync(
                activeArchive,
                new MapArchive.ArchiveData(
                        Map.of(),
                        List.copyOf(waypoints)));
        dirty = false;
    }

    private static String worldKey(Minecraft minecraft) {
        String serverIdentity;
        if (minecraft.hasSingleplayerServer()
                && minecraft.getSingleplayerServer() != null) {
            Path worldRoot = minecraft.getSingleplayerServer()
                    .getWorldPath(LevelResource.ROOT)
                    .toAbsolutePath()
                    .normalize();
            serverIdentity = singleplayerIdentity(worldRoot);
        } else {
            ServerData server = minecraft.getCurrentServer();
            serverIdentity = server == null
                    ? "unknown-server"
                    : "server:" + server.ip;
        }
        return serverIdentity
                + "|dimension:"
                + minecraft.level.dimension().location();
    }

    private static String singleplayerIdentity(Path worldRoot) {
        Path identityFile = worldRoot
                .resolve("data")
                .resolve("isometricatlas-world-id.txt");
        try {
            if (Files.isRegularFile(identityFile)) {
                String stored = Files.readString(
                        identityFile,
                        StandardCharsets.UTF_8).strip();
                UUID.fromString(stored);
                return "singleplayer:" + worldRoot + "|id:" + stored;
            }

            String created = UUID.randomUUID().toString();
            Files.createDirectories(identityFile.getParent());
            Files.writeString(
                    identityFile,
                    created,
                    StandardCharsets.UTF_8);
            return "singleplayer:" + worldRoot + "|id:" + created;
        } catch (Exception exception) {
            LOGGER.warn(
                    "Could not establish a unique atlas identity for {}",
                    worldRoot,
                    exception);
            return "singleplayer:" + worldRoot;
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) {
                result.append(String.format("%02x", item));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
