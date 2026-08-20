package com.tryzub.deathwithwings.rocket;

import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.strike.StrikeChunkTickets;
import com.tryzub.deathwithwings.strike.StrikeCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class RocketStrikeService {
    private static final int ROCKET_COUNT = 6;
    private static final int FLIGHT_TICKS = 100;
    private static final double IMPACT_RADIUS = 14.0D;
    private static final double BEHIND_PLAYER_DISTANCE = 48.0D;
    private static final double LAUNCH_HEIGHT_OFFSET = 300.0D;
    private static final float EXPLOSION_POWER = 12.0F;
    private static final Map<UUID, ActiveStrike> ACTIVE = new HashMap<>();

    private RocketStrikeService() {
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
                    Component.translatable("message.deathwithwings.strike.mlrs.unavailable"),
                    true);
            return;
        }
        BlockPos targetColumn = BlockPos.containing(targetX, targetY, targetZ);
        if (!level.hasChunkAt(targetColumn)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.target_unloaded"),
                    true);
            return;
        }

        StrikePlan strikePlan = createPlans(player, targetX, targetZ);
        if (strikePlan == null) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.mlrs.path_unloaded"),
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
        if (!EconomyService.spendStrikePoints(
                player,
                EconomyService.ROCKET_STRIKE_POINT_COST)) {
            StrikeCoordinator.finish(ownerId);
            return;
        }
        if (!StrikeChunkTickets.acquire(level, ownerId, strikePlan.chunks)) {
            StrikeCoordinator.finish(ownerId);
            EconomyService.addPoints(player, EconomyService.ROCKET_STRIKE_POINT_COST);
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.strike.mlrs.ticket_failed"),
                    true);
            return;
        }

        ACTIVE.put(ownerId, new ActiveStrike(
                ownerId,
                level,
                level.getGameTime(),
                strikePlan.plans,
                strikePlan.chunks,
                dropDestroyedBlocks));
        ModNetworking.sendRocketState(
                player,
                FLIGHT_TICKS + strikePlan.lastLaunchDelay,
                FLIGHT_TICKS);
        player.displayClientMessage(
                Component.translatable("message.deathwithwings.strike.mlrs.confirmed"),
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
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(strike.owner);
            if (owner == null) {
                iterator.remove();
                strike.launchedRockets.forEach(DroneBombEntity::discard);
                StrikeChunkTickets.release(strike.level, strike.owner, strike.chunks);
                StrikeCoordinator.finish(strike.owner);
                continue;
            }

            int elapsed = (int) (now - strike.startTick);
            while (strike.nextPlan < strike.plans.size()
                    && strike.plans.get(strike.nextPlan).delay <= elapsed) {
                DroneBombEntity rocket = spawnRocket(
                        level,
                        owner,
                        strike.plans.get(strike.nextPlan),
                        strike.dropDestroyedBlocks);
                if (rocket != null) {
                    strike.launchedRockets.add(rocket);
                }
                strike.nextPlan++;
            }

            Iterator<DroneBombEntity> rockets = strike.launchedRockets.iterator();
            while (rockets.hasNext()) {
                DroneBombEntity rocket = rockets.next();
                if (!rocket.isRemoved()) {
                    rocket.ensureServerStrikeTick(now);
                }
                if (rocket.isRemoved()) {
                    if (!rocket.hasStrikeDetonated()) {
                        rocket.forceCompleteStrike();
                    }
                    rockets.remove();
                }
            }

            if (strike.nextPlan >= strike.plans.size()
                    && strike.launchedRockets.isEmpty()) {
                iterator.remove();
                StrikeChunkTickets.release(strike.level, strike.owner, strike.chunks);
                StrikeCoordinator.finish(strike.owner);
                ModNetworking.sendRocketState(owner, 0, 0);
            }
        }
    }

    public static void reset() {
        for (ActiveStrike strike : ACTIVE.values()) {
            strike.launchedRockets.forEach(DroneBombEntity::discard);
            StrikeChunkTickets.release(strike.level, strike.owner, strike.chunks);
        }
        ACTIVE.clear();
    }

    private static StrikePlan createPlans(
            ServerPlayer player,
            double centerX,
            double centerZ) {
        ServerLevel level = player.serverLevel();
        Random random = new Random(
                level.getGameTime() ^ player.getUUID().getMostSignificantBits());
        int[] delays = createLaunchDelays(random);
        double yaw = Math.toRadians(player.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = forwardZ;
        double rightZ = -forwardX;
        Vec3 baseLaunch = new Vec3(
                player.getX() - forwardX * BEHIND_PLAYER_DISTANCE,
                player.getY() + LAUNCH_HEIGHT_OFFSET,
                player.getZ() - forwardZ * BEHIND_PLAYER_DISTANCE);

        List<FlightPlan> plans = new ArrayList<>(ROCKET_COUNT);
        Set<ChunkPos> chunks = new HashSet<>();
        for (int index = 0; index < ROCKET_COUNT; index++) {
            double impactAngle = random.nextDouble() * Math.PI * 2.0D;
            double impactRadius = Math.sqrt(random.nextDouble()) * IMPACT_RADIUS;
            double impactX = centerX + Math.cos(impactAngle) * impactRadius;
            double impactZ = centerZ + Math.sin(impactAngle) * impactRadius;
            BlockPos column = BlockPos.containing(impactX, player.getY(), impactZ);
            if (!level.hasChunkAt(column)) {
                return null;
            }
            int surfaceY = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(impactX),
                    (int) Math.floor(impactZ));
            Vec3 impact = new Vec3(impactX, surfaceY + 0.35D, impactZ);

            double lateral = (index - (ROCKET_COUNT - 1) * 0.5D) * 1.45D;
            Vec3 launch = baseLaunch.add(
                    rightX * lateral,
                    (index % 3 - 1) * 1.2D,
                    rightZ * lateral);
            if (!StrikeChunkTickets.appendLoadedPath(level, launch, impact, chunks)) {
                return null;
            }
            plans.add(new FlightPlan(delays[index], launch, impact));
        }
        return new StrikePlan(
                List.copyOf(plans),
                delays[delays.length - 1],
                Set.copyOf(chunks));
    }

    private static int[] createLaunchDelays(Random random) {
        int batchCount = 2 + random.nextInt(2);
        int batchSize = ROCKET_COUNT / batchCount;
        int[] delays = new int[ROCKET_COUNT];
        int delay = 0;
        int rocket = 0;
        for (int batch = 0; batch < batchCount; batch++) {
            if (batch > 0) {
                delay += 24 + random.nextInt(37);
            }
            for (int index = 0; index < batchSize; index++) {
                delays[rocket++] = delay;
            }
        }
        return delays;
    }

    private static DroneBombEntity spawnRocket(
            ServerLevel level,
            ServerPlayer owner,
            FlightPlan plan,
            boolean dropDestroyedBlocks) {
        DroneBombEntity rocket = new DroneBombEntity(ModEntities.DRONE_BOMB.get(), level);
        rocket.setOwner(owner);
        rocket.setExplosionPower(EXPLOSION_POWER);
        rocket.configureRocket(plan.target, FLIGHT_TICKS);
        rocket.setSuppressBlockDrops(!dropDestroyedBlocks);
        Vec3 direction = plan.target.subtract(plan.launch);
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) Math.toDegrees(Math.atan2(
                -direction.y,
                Math.sqrt(direction.x * direction.x + direction.z * direction.z)));
        rocket.moveTo(plan.launch.x, plan.launch.y, plan.launch.z, yaw, pitch);
        rocket.yRotO = yaw;
        rocket.xRotO = pitch;
        if (level.addFreshEntity(rocket)) {
            return rocket;
        }
        rocket.forceCompleteStrike();
        return null;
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
        private final List<DroneBombEntity> launchedRockets = new ArrayList<>();
        private final boolean dropDestroyedBlocks;
        private int nextPlan;

        private ActiveStrike(
                UUID owner,
                ServerLevel level,
                long startTick,
                List<FlightPlan> plans,
                Set<ChunkPos> chunks,
                boolean dropDestroyedBlocks) {
            this.owner = owner;
            this.level = level;
            this.startTick = startTick;
            this.plans = plans;
            this.chunks = chunks;
            this.dropDestroyedBlocks = dropDestroyedBlocks;
        }
    }
}
