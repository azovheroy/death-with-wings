package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.world.InvaderSpawnUnlockData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;

public final class InvaderDaySpawner {
    private static final int CHECK_INTERVAL_TICKS = 600;
    private static final int MIN_PLAYER_DISTANCE = 28;
    private static final int MAX_PLAYER_DISTANCE = 64;
    private static final int POSITION_ATTEMPTS = 8;
    private static final int MEMBER_POSITION_ATTEMPTS = 6;
    private static final int LOCAL_CAP = 16;
    private static final double LOCAL_CAP_RADIUS = 96.0D;

    private InvaderDaySpawner() {
    }

    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        long timeOfDay = Math.floorMod(event.level.getDayTime(), 24000L);
        if (!(event.level instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD
                || timeOfDay >= 12000L
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || !InvaderSpawnUnlockData.get(level.getServer()).isUnlocked()
                || level.getGameTime() % CHECK_INTERVAL_TICKS != 0L) {
            return;
        }

        RandomSource random = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (countNearbyInvaders(level, player) >= LOCAL_CAP) {
                continue;
            }
            trySpawnGroup(level, player, random);
        }
    }

    private static int countNearbyInvaders(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(LOCAL_CAP_RADIUS);
        return level.getEntitiesOfClass(InvaderEntity.class, area,
                invader -> invader.isAlive() && invader.getType() == ModEntities.INVADER.get()).size();
    }

    private static void trySpawnGroup(ServerLevel level, ServerPlayer player, RandomSource random) {
        BlockPos origin = null;
        for (int attempt = 0; attempt < POSITION_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double distance = Mth.lerp(random.nextDouble(), MIN_PLAYER_DISTANCE, MAX_PLAYER_DISTANCE);
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos candidate = new BlockPos(x, y, z);
            if (isValidNaturalPosition(level, player, candidate)) {
                origin = candidate;
                break;
            }
        }

        if (origin == null) {
            return;
        }

        int groupSize = level.getBiome(origin).is(Biomes.SUNFLOWER_PLAINS) ? 4 : 2;
        SpawnGroupData groupData = null;
        for (int member = 0; member < groupSize; member++) {
            InvaderEntity invader = null;
            BlockPos memberPos = null;
            for (int attempt = 0; attempt < MEMBER_POSITION_ATTEMPTS; attempt++) {
                int spread = member == 0 ? 0 : 4;
                int x = origin.getX() + (spread == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread);
                int z = origin.getZ() + (spread == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos candidate = new BlockPos(x, y, z);
                if (!isValidNaturalPosition(level, player, candidate)) {
                    continue;
                }

                invader = ModEntities.INVADER.get().create(level);
                if (invader == null) {
                    return;
                }
                invader.moveTo(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360.0F, 0.0F);
                if (!invader.checkSpawnRules(level, MobSpawnType.NATURAL)
                        || !invader.checkSpawnObstruction(level)) {
                    invader = null;
                    continue;
                }
                memberPos = candidate;
                break;
            }

            if (invader == null || memberPos == null) {
                continue;
            }

            groupData = invader.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(memberPos),
                    MobSpawnType.NATURAL,
                    groupData,
                    null);
            level.addFreshEntityWithPassengers(invader);
        }
    }

    private static boolean isValidNaturalPosition(ServerLevel level, ServerPlayer player, BlockPos pos) {
        EntityType<InvaderEntity> type = ModEntities.INVADER.get();
        BlockPos groundPos = pos.below();
        if (!level.hasChunkAt(pos)
                || player.distanceToSqr(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D)
                < MIN_PLAYER_DISTANCE * MIN_PLAYER_DISTANCE
                || !DeathWithWingsMod.isInvaderSpawnBiome(level.getBiome(pos))
                || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getBlockState(groundPos).isFaceSturdy(level, groundPos, Direction.UP)
                || !level.getFluidState(pos).isEmpty()
                || !level.getFluidState(pos.above()).isEmpty()) {
            return false;
        }

        return level.noCollision(type.getDimensions().makeBoundingBox(
                pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D));
    }
}
