package com.tryzub.deathwithwings.strike;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class StrikeChunkTickets {
    private static final double PATH_SAMPLE_SPACING = 8.0D;
    private static final TicketController CONTROLLER = new TicketController(
            DeathWithWingsMod.id("strike_chunks"),
            (level, helper) -> {
                for (UUID owner : new ArrayList<>(helper.getEntityTickets().keySet())) {
                    helper.removeAllTickets(owner);
                }
            });

    private StrikeChunkTickets() {
    }

    public static void registerTicketController(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    public static Set<ChunkPos> loadedPath(
            ServerLevel level,
            Vec3 start,
            Vec3 end) {
        Set<ChunkPos> chunks = new HashSet<>();
        if (!appendLoadedPath(level, start, end, chunks)) {
            return null;
        }
        return chunks;
    }

    public static boolean appendLoadedPath(
            ServerLevel level,
            Vec3 start,
            Vec3 end,
            Set<ChunkPos> chunks) {
        double distance = start.distanceTo(end);
        int samples = Math.max(
                1,
                (int) Math.ceil(distance / PATH_SAMPLE_SPACING));
        for (int index = 0; index <= samples; index++) {
            Vec3 point = start.lerp(end, index / (double) samples);
            BlockPos blockPos = BlockPos.containing(point);
            if (!level.hasChunkAt(blockPos)) {
                return false;
            }
            chunks.add(new ChunkPos(blockPos));
        }
        return true;
    }

    public static boolean acquire(
            ServerLevel level,
            UUID owner,
            Set<ChunkPos> chunks) {
        Set<ChunkPos> acquired = new HashSet<>();
        for (ChunkPos chunk : chunks) {
            if (!CONTROLLER.forceChunk(
                    level,
                    owner,
                    chunk.x,
                    chunk.z,
                    true,
                    true)) {
                release(level, owner, acquired);
                return false;
            }
            acquired.add(chunk);
        }
        return true;
    }

    public static void release(
            ServerLevel level,
            UUID owner,
            Set<ChunkPos> chunks) {
        for (ChunkPos chunk : chunks) {
            CONTROLLER.forceChunk(
                    level,
                    owner,
                    chunk.x,
                    chunk.z,
                    false,
                    true);
        }
    }
}
