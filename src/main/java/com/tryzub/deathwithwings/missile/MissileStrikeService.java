package com.tryzub.deathwithwings.missile;

import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.strike.StrikeCoordinator;
import com.tryzub.deathwithwings.strike.StrikeChunkTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MissileStrikeService {
    private static final int FLIGHT_TICKS = 100;
    private static final int FAILSAFE_TICKS = FLIGHT_TICKS + 40;
    private static final double BEHIND_PLAYER_DISTANCE = 48.0D;
    private static final double LAUNCH_HEIGHT_OFFSET = 300.0D;
    private static final float EXPLOSION_POWER = 20.0F;
    private static final Map<UUID, ActiveMissile> ACTIVE = new HashMap<>();

    private MissileStrikeService() {
    }

    public static void request(
            ServerPlayer player,
            double targetX,
            int targetY,
            double targetZ,
            boolean dropDestroyedBlocks) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() == Level.NETHER || isUnderground(player)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.missile.unavailable"),
                    true);
            return;
        }

        BlockPos targetColumn = BlockPos.containing(
                targetX,
                targetY,
                targetZ);
        if (!level.hasChunkAt(targetColumn)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.target_unloaded"),
                    true);
            return;
        }

        int clampedTargetY = Math.max(
                level.getMinBuildHeight(),
                Math.min(level.getMaxBuildHeight() - 1, targetY));
        Vec3 target = new Vec3(
                targetX,
                clampedTargetY + 1.0D,
                targetZ);
        double yaw = Math.toRadians(player.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        Vec3 launch = new Vec3(
                player.getX() - forwardX * BEHIND_PLAYER_DISTANCE,
                player.getY() + LAUNCH_HEIGHT_OFFSET,
                player.getZ() - forwardZ * BEHIND_PLAYER_DISTANCE);
        Set<ChunkPos> pathChunks =
                StrikeChunkTickets.loadedPath(level, launch, target);
        if (pathChunks == null) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.missile.path_unloaded"),
                    true);
            return;
        }

        UUID ownerId = player.getUUID();
        if (!StrikeCoordinator.tryBegin(ownerId)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.already_active"),
                    true);
            return;
        }
        if (!EconomyService.spendStrikePoints(player)) {
            StrikeCoordinator.finish(ownerId);
            return;
        }
        if (!StrikeChunkTickets.acquire(
                level,
                ownerId,
                pathChunks)) {
            StrikeCoordinator.finish(ownerId);
            EconomyService.addPoints(
                    player,
                    EconomyService.STRIKE_POINT_COST);
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.missile.ticket_failed"),
                    true);
            return;
        }

        DroneBombEntity missile = new DroneBombEntity(
                ModEntities.DRONE_BOMB.get(),
                level);
        missile.setOwner(player);
        missile.setExplosionPower(EXPLOSION_POWER);
        missile.configureMissile(target, FLIGHT_TICKS);
        missile.setSuppressBlockDrops(!dropDestroyedBlocks);
        Vec3 direction = target.subtract(launch);
        float missileYaw = (float) Math.toDegrees(
                Math.atan2(-direction.x, direction.z));
        float missilePitch = (float) Math.toDegrees(
                Math.atan2(
                        -direction.y,
                        Math.sqrt(
                                direction.x * direction.x
                                        + direction.z * direction.z)));
        missile.moveTo(
                launch.x,
                launch.y,
                launch.z,
                missileYaw,
                missilePitch);
        missile.yRotO = missileYaw;
        missile.xRotO = missilePitch;
        if (!level.addFreshEntity(missile)) {
            StrikeChunkTickets.release(
                    level,
                    ownerId,
                    pathChunks);
            StrikeCoordinator.finish(ownerId);
            EconomyService.addPoints(
                    player,
                    EconomyService.STRIKE_POINT_COST);
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.missile.launch_failed"),
                    true);
            return;
        }

        ACTIVE.put(
                ownerId,
                new ActiveMissile(
                        level,
                        level.getGameTime(),
                        pathChunks,
                        missile));
        ModNetworking.sendMissileState(player, FLIGHT_TICKS);
        player.displayClientMessage(
                Component.translatable("message.deathwithwings.strike.missile.confirmed"),
                true);
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        Iterator<Map.Entry<UUID, ActiveMissile>> iterator =
                ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ActiveMissile> entry = iterator.next();
            ActiveMissile active = entry.getValue();
            if (active.level != level) {
                continue;
            }
            ServerPlayer owner = level.getServer()
                    .getPlayerList()
                    .getPlayer(entry.getKey());
            if (owner != null && !active.missile.isRemoved()) {
                active.missile.ensureServerStrikeTick(now);
            }
            boolean timedOut = now - active.startTick > FAILSAFE_TICKS;
            if (owner != null
                    && !active.finished
                    && (active.missile.isRemoved() || timedOut)) {
                active.missile.forceCompleteStrike();
            }
            if (owner == null
                    || active.finished
                    || active.missile.isRemoved()
                    || timedOut) {
                iterator.remove();
                if (!active.missile.isRemoved()) {
                    active.missile.discard();
                }
                StrikeChunkTickets.release(
                        active.level,
                        entry.getKey(),
                        active.chunks);
                StrikeCoordinator.finish(entry.getKey());
                if (owner != null) {
                    ModNetworking.sendMissileState(owner, 0);
                }
            }
        }
    }

    public static void missileFinished(UUID ownerId) {
        ActiveMissile active = ACTIVE.get(ownerId);
        if (active != null) {
            active.finished = true;
        }
    }

    public static void reset() {
        for (Map.Entry<UUID, ActiveMissile> entry : ACTIVE.entrySet()) {
            entry.getValue().missile.discard();
            StrikeChunkTickets.release(
                    entry.getValue().level,
                    entry.getKey(),
                    entry.getValue().chunks);
        }
        ACTIVE.clear();
    }

    private static boolean isUnderground(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() == Level.END) {
            return false;
        }
        BlockPos pos = player.blockPosition();
        int surfaceY = level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                pos.getX(),
                pos.getZ());
        return !level.canSeeSky(pos.above())
                && player.getY() < surfaceY - 8.0D;
    }

    private static final class ActiveMissile {
        private final ServerLevel level;
        private final long startTick;
        private final Set<ChunkPos> chunks;
        private final DroneBombEntity missile;
        private boolean finished;

        private ActiveMissile(
                ServerLevel level,
                long startTick,
                Set<ChunkPos> chunks,
                DroneBombEntity missile) {
            this.level = level;
            this.startTick = startTick;
            this.chunks = chunks;
            this.missile = missile;
        }
    }
}
