package com.tryzub.deathwithwings.artillery;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class ArtilleryStrikeService {
    private static final int BOMB_COUNT = 20;
    private static final int FLIGHT_TICKS = 200;
    private static final double IMPACT_RADIUS =
            12.0D * Math.sqrt(1.5D);
    private static final int ANGLE_SAMPLES = 32;
    private static final Map<UUID, ActiveStrike> ACTIVE = new HashMap<>();

    private ArtilleryStrikeService() {
    }

    public static void request(
            ServerPlayer player,
            double targetX,
            int targetY,
            double targetZ) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() == Level.NETHER || isUnderground(player)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.artillery.unavailable"),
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

        StrikePlan strikePlan = createPlans(player, targetX, targetZ);
        if (strikePlan == null) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.artillery.path_unloaded"),
                    true);
            return;
        }
        if (!StrikeCoordinator.tryBegin(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.already_active"),
                    true);
            return;
        }
        if (!EconomyService.spendStrikePoints(player)) {
            StrikeCoordinator.finish(player.getUUID());
            return;
        }
        if (!StrikeChunkTickets.acquire(
                level,
                player.getUUID(),
                strikePlan.chunks)) {
            StrikeCoordinator.finish(player.getUUID());
            EconomyService.addPoints(
                    player,
                    EconomyService.STRIKE_POINT_COST);
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.artillery.ticket_failed"),
                    true);
            return;
        }

        ActiveStrike strike = new ActiveStrike(
                player.getUUID(),
                level,
                level.getGameTime(),
                strikePlan.plans,
                strikePlan.chunks);
        ACTIVE.put(player.getUUID(), strike);
        ModNetworking.sendArtilleryState(
                player,
                FLIGHT_TICKS + strikePlan.lastLaunchDelay,
                FLIGHT_TICKS);
        player.displayClientMessage(
                Component.translatable("message.deathwithwings.strike.artillery.confirmed"),
                true);
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        Iterator<ActiveStrike> iterator = ACTIVE.values().iterator();
        while (iterator.hasNext()) {
            ActiveStrike strike = iterator.next();
            if (strike.level != level) {
                continue;
            }
            ServerPlayer owner = level.getServer()
                    .getPlayerList()
                    .getPlayer(strike.owner);
            if (owner == null) {
                iterator.remove();
                strike.launchedBombs.forEach(DroneBombEntity::discard);
                StrikeChunkTickets.release(
                        strike.level,
                        strike.owner,
                        strike.chunks);
                StrikeCoordinator.finish(strike.owner);
                continue;
            }

            int elapsed = (int) (now - strike.startTick);
            while (strike.nextPlan < strike.plans.size()
                    && strike.plans.get(strike.nextPlan).delay <= elapsed) {
                DroneBombEntity bomb = spawnBomb(
                        level,
                        owner,
                        strike.plans.get(strike.nextPlan));
                if (bomb != null) {
                    strike.launchedBombs.add(bomb);
                }
                strike.nextPlan++;
            }

            Iterator<DroneBombEntity> bombs =
                    strike.launchedBombs.iterator();
            while (bombs.hasNext()) {
                DroneBombEntity bomb = bombs.next();
                if (!bomb.isRemoved()) {
                    bomb.ensureServerStrikeTick(now);
                }
                if (bomb.isRemoved()) {
                    if (!bomb.hasStrikeDetonated()) {
                        bomb.forceCompleteStrike();
                    }
                    bombs.remove();
                }
            }
            if (strike.nextPlan >= strike.plans.size()
                    && strike.launchedBombs.isEmpty()) {
                iterator.remove();
                StrikeChunkTickets.release(
                        strike.level,
                        strike.owner,
                        strike.chunks);
                StrikeCoordinator.finish(strike.owner);
                ModNetworking.sendArtilleryState(owner, 0, 0);
            }
        }
    }

    public static void reset() {
        for (ActiveStrike strike : ACTIVE.values()) {
            strike.launchedBombs.forEach(DroneBombEntity::discard);
            StrikeChunkTickets.release(
                    strike.level,
                    strike.owner,
                    strike.chunks);
        }
        ACTIVE.clear();
    }

    private static StrikePlan createPlans(
            ServerPlayer player,
            double centerX,
            double centerZ) {
        ServerLevel level = player.serverLevel();
        Random random = new Random(level.getGameTime() ^ player.getUUID().getLeastSignificantBits());
        int[] launchDelays = createLaunchDelays(random);
        List<Vec3> impacts = new ArrayList<>(BOMB_COUNT);
        for (int index = 0; index < BOMB_COUNT; index++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(random.nextDouble()) * IMPACT_RADIUS;
            double x = centerX + Math.cos(angle) * radius;
            double z = centerZ + Math.sin(angle) * radius;
            BlockPos column = BlockPos.containing(x, player.getY(), z);
            if (!level.hasChunkAt(column)) {
                return null;
            }
            int surfaceY = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x),
                    (int) Math.floor(z));
            impacts.add(new Vec3(x, surfaceY + 0.15D, z));
        }

        double launchY = Math.min(
                level.getMaxBuildHeight() - 2.0D,
                player.getY() + 200.0D);
        double phase = random.nextDouble() * Math.PI * 2.0D;
        for (int sample = 0; sample < ANGLE_SAMPLES; sample++) {
            double angle = phase + sample * Math.PI * 2.0D / ANGLE_SAMPLES;
            List<FlightPlan> plans = new ArrayList<>(BOMB_COUNT);
            Set<ChunkPos> chunks = new HashSet<>();
            boolean clear = true;
            for (int index = 0; index < impacts.size(); index++) {
                Vec3 impact = impacts.get(index);
                double vertical = Math.max(32.0D, launchY - impact.y);
                Vec3 launch = new Vec3(
                        impact.x + Math.cos(angle) * vertical,
                        launchY,
                        impact.z + Math.sin(angle) * vertical);
                if (!StrikeChunkTickets.appendLoadedPath(
                        level,
                        launch,
                        impact,
                        chunks)) {
                    clear = false;
                    break;
                }
                plans.add(new FlightPlan(
                        launchDelays[index],
                        launch,
                        impact));
            }
            if (clear) {
                return new StrikePlan(
                        plans,
                        launchDelays[launchDelays.length - 1],
                        Set.copyOf(chunks));
            }
        }
        return null;
    }

    private static int[] createLaunchDelays(Random random) {
        int batchCount = 5 + random.nextInt(6);
        int[] batchSizes = new int[batchCount];
        for (int index = 0; index < batchSizes.length; index++) {
            batchSizes[index] = 2;
        }

        int remaining = BOMB_COUNT - batchCount * 2;
        while (remaining > 0) {
            int batch = random.nextInt(batchCount);
            if (batchSizes[batch] < 4) {
                batchSizes[batch]++;
                remaining--;
            }
        }

        int[] delays = new int[BOMB_COUNT];
        int delay = 0;
        int bomb = 0;
        for (int batch = 0; batch < batchCount; batch++) {
            if (batch > 0) {
                // Random spacing deliberately avoids imposing one fixed total
                // barrage duration while retaining readable waves.
                delay += 8 + random.nextInt(45);
            }
            for (int index = 0; index < batchSizes[batch]; index++) {
                delays[bomb++] = delay;
            }
        }
        return delays;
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

    private static DroneBombEntity spawnBomb(
            ServerLevel level,
            ServerPlayer owner,
            FlightPlan plan) {
        DroneBombEntity bomb = new DroneBombEntity(
                ModEntities.DRONE_BOMB.get(),
                level);
        bomb.setOwner(owner);
        bomb.setExplosionPower(6.0F);
        bomb.configureArtillery(plan.target, FLIGHT_TICKS);
        Vec3 direction = plan.target.subtract(plan.launch);
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) Math.toDegrees(Math.atan2(
                -direction.y,
                Math.sqrt(direction.x * direction.x + direction.z * direction.z)));
        bomb.moveTo(plan.launch.x, plan.launch.y, plan.launch.z, yaw, pitch);
        bomb.yRotO = yaw;
        bomb.xRotO = pitch;
        if (level.addFreshEntity(bomb)) {
            return bomb;
        }
        bomb.forceCompleteStrike();
        return null;
    }

    private record FlightPlan(int delay, Vec3 launch, Vec3 target) {
    }

    private record StrikePlan(
            List<FlightPlan> plans,
            int lastLaunchDelay,
            Set<ChunkPos> chunks) {
    }

    private static final class ActiveStrike {
        private final UUID owner;
        private final ServerLevel level;
        private final long startTick;
        private final List<FlightPlan> plans;
        private final Set<ChunkPos> chunks;
        private final List<DroneBombEntity> launchedBombs =
                new ArrayList<>();
        private int nextPlan;

        private ActiveStrike(
                UUID owner,
                ServerLevel level,
                long startTick,
                List<FlightPlan> plans,
                Set<ChunkPos> chunks) {
            this.owner = owner;
            this.level = level;
            this.startTick = startTick;
            this.plans = plans;
            this.chunks = chunks;
        }
    }
}
