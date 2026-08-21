package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.missile.MissileStrikeService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class DroneBombEntity extends PrimedTnt {
    public static final int GROUND_IMPACT_FUSE = 1200;
    public static final float COLLISION_WIDTH = 0.34F;
    public static final float COLLISION_HEIGHT = 0.82F;
    private static final EntityDataAccessor<Boolean> BLANK =
            SynchedEntityData.defineId(DroneBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARTILLERY =
            SynchedEntityData.defineId(DroneBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> MISSILE =
            SynchedEntityData.defineId(DroneBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ROCKET =
            SynchedEntityData.defineId(DroneBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double VANILLA_EXPLOSION_SOUND_RANGE = 64.0D;

    private UUID ownerId;
    private float explosionPower = 6.0F;
    private Vec3 artilleryTarget = Vec3.ZERO;
    private int artilleryFlightTicks;
    private int artilleryElapsedTicks;
    private long lastServerStrikeTick = Long.MIN_VALUE;
    private boolean strikeDetonated;
    private boolean suppressBlockDrops;

    public DroneBombEntity(EntityType<? extends PrimedTnt> type, Level level) {
        super(type, level);
        setFuse(GROUND_IMPACT_FUSE);
    }

    public void setOwner(LivingEntity owner) {
        ownerId = owner.getUUID();
    }

    public void setExplosionPower(float explosionPower) {
        this.explosionPower = Math.max(0.0F, explosionPower);
    }

    public void setSuppressBlockDrops(boolean suppressBlockDrops) {
        this.suppressBlockDrops = suppressBlockDrops;
    }

    public boolean suppressesBlockDrops() {
        return suppressBlockDrops && (isMissile() || isRocket());
    }

    public void setBlank(boolean blank) {
        entityData.set(BLANK, blank);
    }

    public boolean isBlank() {
        return entityData.get(BLANK);
    }

    public boolean isArtillery() {
        return entityData.get(ARTILLERY);
    }

    public boolean isMissile() {
        return entityData.get(MISSILE);
    }

    public boolean isRocket() {
        return entityData.get(ROCKET);
    }

    public void configureArtillery(Vec3 target, int flightTicks) {
        entityData.set(ARTILLERY, true);
        entityData.set(MISSILE, false);
        entityData.set(ROCKET, false);
        artilleryTarget = target;
        artilleryFlightTicks = Math.max(1, flightTicks);
        artilleryElapsedTicks = 0;
        setNoGravity(true);
        setFuse(GROUND_IMPACT_FUSE);
    }

    public void configureMissile(Vec3 target, int flightTicks) {
        configureArtillery(target, flightTicks);
        entityData.set(MISSILE, true);
        noPhysics = true;
    }

    public void configureRocket(Vec3 target, int flightTicks) {
        configureArtillery(target, flightTicks);
        entityData.set(ROCKET, true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BLANK, false);
        entityData.define(ARTILLERY, false);
        entityData.define(MISSILE, false);
        entityData.define(ROCKET, false);
    }

    @Override
    public void tick() {
        if (isArtillery()) {
            tickArtillery();
            return;
        }
        if (isBlank()) {
            tickPropaganda();
            return;
        }

        super.tick();
        if (!level().isClientSide && onGround()) {
            ServerPlayer owner = getBombOwner();
            double explosionX = getX();
            double explosionY = getY(0.0625D);
            double explosionZ = getZ();
            if (isBlank()) {
                detonateBlank(owner, explosionX, explosionY, explosionZ);
                discard();
                return;
            }
            level().explode(
                    this,
                    level().damageSources().explosion(this, owner),
                    null,
                    explosionX,
                    explosionY,
                    explosionZ,
                    explosionPower,
                    false,
                    Level.ExplosionInteraction.TNT);
            sendDistantExplosionSound(owner, explosionX, explosionY, explosionZ);
            discard();
        }
    }

    private void tickArtillery() {
        if (!level().isClientSide) {
            lastServerStrikeTick = level().getGameTime();
        }
        baseTick();
        if (level().isClientSide) {
            move(MoverType.SELF, getDeltaMovement());
            faceMovement(getDeltaMovement());
            if (isMissile() || isRocket()) {
                spawnMissileTrail();
            }
            return;
        }

        int remaining = Math.max(
                1,
                artilleryFlightTicks - artilleryElapsedTicks);
        Vec3 movement = artilleryTarget.subtract(position())
                .scale(1.0D / remaining);
        setDeltaMovement(movement);
        faceMovement(movement);
        move(MoverType.SELF, movement);
        artilleryElapsedTicks++;

        if (artilleryElapsedTicks >= artilleryFlightTicks
                || (!isMissile()
                && (onGround()
                || horizontalCollision
                || verticalCollision))) {
            detonate();
        }
    }

    /**
     * Keeps a strike projectile moving even when Minecraft temporarily stops
     * ticking the entity section that contains it. A normally ticked entity has
     * already recorded the current game time, so this never advances it twice.
     */
    public void ensureServerStrikeTick(long gameTime) {
        if (level().isClientSide
                || !isArtillery()
                || isRemoved()
                || lastServerStrikeTick == gameTime) {
            return;
        }
        tickArtillery();
    }

    public boolean hasStrikeDetonated() {
        return strikeDetonated;
    }

    /**
     * Completes a strike at its precomputed impact point if Minecraft removed
     * the travelling entity before its normal final tick.
     */
    public void forceCompleteStrike() {
        if (level().isClientSide
                || !isArtillery()
                || strikeDetonated) {
            return;
        }
        setPos(artilleryTarget);
        detonate();
    }

    private void spawnMissileTrail() {
        Vec3 movement = getDeltaMovement();
        if (movement.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 direction = movement.normalize();
        Vec3 tail = position()
                .subtract(direction.scale(1.35D))
                .add(
                        (random.nextDouble() - 0.5D) * 0.08D,
                        (random.nextDouble() - 0.5D) * 0.08D,
                        (random.nextDouble() - 0.5D) * 0.08D);
        Vec3 exhaust = direction.scale(-0.12D);
        level().addParticle(
                ParticleTypes.LARGE_SMOKE,
                tail.x,
                tail.y,
                tail.z,
                exhaust.x + random.nextGaussian() * 0.012D,
                exhaust.y + random.nextGaussian() * 0.012D,
                exhaust.z + random.nextGaussian() * 0.012D);
        level().addParticle(
                ParticleTypes.LARGE_SMOKE,
                tail.x,
                tail.y,
                tail.z,
                exhaust.x * 0.65D + random.nextGaussian() * 0.018D,
                exhaust.y * 0.65D + random.nextGaussian() * 0.018D,
                exhaust.z * 0.65D + random.nextGaussian() * 0.018D);
        for (int index = 0; index < 3; index++) {
            double flameDistance = 0.18D + random.nextDouble() * 0.38D;
            Vec3 flame = tail.subtract(direction.scale(flameDistance));
            level().addParticle(
                    ParticleTypes.FLAME,
                    flame.x + random.nextGaussian() * 0.035D,
                    flame.y + random.nextGaussian() * 0.035D,
                    flame.z + random.nextGaussian() * 0.035D,
                    exhaust.x * 0.35D,
                    exhaust.y * 0.35D,
                    exhaust.z * 0.35D);
        }
    }

    private void faceMovement(Vec3 movement) {
        double horizontal = Math.sqrt(
                movement.x * movement.x + movement.z * movement.z);
        float yaw = (float) Math.toDegrees(
                Math.atan2(-movement.x, movement.z));
        float pitch = (float) Math.toDegrees(
                Math.atan2(-movement.y, horizontal));
        setYRot(yaw);
        setXRot(pitch);
    }

    private void tickPropaganda() {
        baseTick();
        if (!isNoGravity()) {
            setDeltaMovement(getDeltaMovement().add(0.0D, -0.035D, 0.0D));
        }

        move(MoverType.SELF, getDeltaMovement());
        Vec3 slowed = getDeltaMovement().scale(0.985D);
        if (onGround()) {
            slowed = new Vec3(slowed.x * 0.7D, slowed.y * -0.35D, slowed.z * 0.7D);
        }
        setDeltaMovement(slowed);

        if (level().isClientSide) {
            if (tickCount % 9 == 0) {
                level().addParticle(com.tryzub.deathwithwings.particle.ModParticles.SMALL_GUST.get(),
                        getX(), getY() + 0.08D, getZ(),
                        0.0D,
                        0.0D,
                        0.0D);
            }
            return;
        }

        if (onGround()) {
            ServerPlayer owner = getBombOwner();
            detonateBlank(owner, getX(), getY(0.0625D), getZ());
            discard();
        } else {
            setFuse(getFuse() - 1);
            if (getFuse() <= 0) {
                discard();
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }
        tag.putFloat("ExplosionPower", explosionPower);
        tag.putBoolean("Blank", isBlank());
        tag.putBoolean("Artillery", isArtillery());
        tag.putBoolean("Missile", isMissile());
        tag.putBoolean("Rocket", isRocket());
        tag.putBoolean("SuppressBlockDrops", suppressBlockDrops);
        if (isArtillery()) {
            tag.putDouble("ArtilleryTargetX", artilleryTarget.x);
            tag.putDouble("ArtilleryTargetY", artilleryTarget.y);
            tag.putDouble("ArtilleryTargetZ", artilleryTarget.z);
            tag.putInt("ArtilleryFlightTicks", artilleryFlightTicks);
            tag.putInt("ArtilleryElapsedTicks", artilleryElapsedTicks);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        explosionPower = tag.contains("ExplosionPower") ? tag.getFloat("ExplosionPower") : 6.0F;
        setBlank(tag.getBoolean("Blank"));
        suppressBlockDrops = tag.getBoolean("SuppressBlockDrops");
        if (tag.getBoolean("Artillery")) {
            Vec3 target = new Vec3(
                    tag.getDouble("ArtilleryTargetX"),
                    tag.getDouble("ArtilleryTargetY"),
                    tag.getDouble("ArtilleryTargetZ"));
            int flightTicks = tag.getInt("ArtilleryFlightTicks");
            if (tag.getBoolean("Missile")) {
                configureMissile(target, flightTicks);
            } else if (tag.getBoolean("Rocket")) {
                configureRocket(target, flightTicks);
            } else {
                configureArtillery(target, flightTicks);
            }
            artilleryElapsedTicks = tag.getInt("ArtilleryElapsedTicks");
        }
    }

    private void detonateBlank(ServerPlayer owner, double x, double y, double z) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        sendPropagandaLandingParticles(serverLevel, x, y, z);

        AABB fearBox = new AABB(x - 10.0D, y - 10.0D, z - 10.0D, x + 10.0D, y + 10.0D, z + 10.0D);
        for (InvaderEntity invader : level().getEntitiesOfClass(InvaderEntity.class, fearBox, invader -> invader.isAlive() && !invader.isDeserter())) {
            invader.tryIntimidate(owner);
        }
    }

    private void sendPropagandaLandingParticles(ServerLevel serverLevel, double x, double y, double z) {
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(x, y, z) <= 256.0D * 256.0D) {
                serverLevel.sendParticles(player, ParticleTypes.POOF, true,
                        x, y + 0.10D, z,
                        24, 0.36D, 0.16D, 0.36D, 0.035D);
                serverLevel.sendParticles(player, ParticleTypes.CLOUD, true,
                        x, y + 0.12D, z,
                        10, 0.28D, 0.12D, 0.28D, 0.018D);
            }
        }
    }

    private ServerPlayer getBombOwner() {
        if (ownerId == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }

        ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
        return player != null ? player : null;
    }

    private void detonate() {
        if (level().isClientSide || strikeDetonated) {
            return;
        }
        strikeDetonated = true;
        ServerPlayer owner = getBombOwner();
        double explosionX = getX();
        double explosionY = getY(0.0625D);
        double explosionZ = getZ();
        level().explode(
                this,
                level().damageSources().explosion(this, owner),
                null,
                explosionX,
                explosionY,
                explosionZ,
                explosionPower,
                false,
                Level.ExplosionInteraction.TNT);
        if (level() instanceof ServerLevel serverLevel) {
            if (isMissile()) {
                sendMissileExplosionParticles(
                        serverLevel,
                        explosionX,
                        explosionY,
                        explosionZ);
            } else if (isRocket()) {
                sendRocketExplosionParticles(
                        serverLevel,
                        explosionX,
                        explosionY,
                        explosionZ);
            } else {
                sendArtilleryExplosionParticles(
                        serverLevel,
                        explosionX,
                        explosionY,
                        explosionZ);
            }
        }
        sendDistantExplosionSound(
                owner,
                explosionX,
                explosionY,
                explosionZ);
        if (isMissile() && ownerId != null) {
            MissileStrikeService.missileFinished(ownerId);
            if (owner != null) {
                ModNetworking.sendMissileState(owner, 0);
            }
        }
        discard();
    }

    private void sendRocketExplosionParticles(
            ServerLevel serverLevel,
            double x,
            double y,
            double z) {
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(x, y, z) > 224.0D * 224.0D) {
                continue;
            }
            serverLevel.sendParticles(player, ParticleTypes.EXPLOSION_EMITTER, true,
                    x, y + 0.6D, z, 3, 0.9D, 0.55D, 0.9D, 0.025D);
            serverLevel.sendParticles(player, ParticleTypes.EXPLOSION, true,
                    x, y + 0.8D, z, 48, 2.8D, 1.55D, 2.8D, 0.13D);
            serverLevel.sendParticles(player, ParticleTypes.LARGE_SMOKE, true,
                    x, y + 1.1D, z, 72, 3.2D, 2.0D, 3.2D, 0.085D);
            serverLevel.sendParticles(player, ParticleTypes.FLAME, true,
                    x, y + 0.7D, z, 60, 2.9D, 1.45D, 2.9D, 0.15D);
            serverLevel.sendParticles(player, ParticleTypes.CLOUD, true,
                    x, y + 0.8D, z, 38, 3.35D, 1.55D, 3.35D, 0.075D);
        }
    }

    private void sendMissileExplosionParticles(
            ServerLevel serverLevel,
            double x,
            double y,
            double z) {
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(x, y, z) > 512.0D * 512.0D) {
                continue;
            }
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.EXPLOSION_EMITTER,
                    true,
                    x,
                    y + 1.0D,
                    z,
                    10,
                    3.5D,
                    2.0D,
                    3.5D,
                    0.04D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.EXPLOSION,
                    true,
                    x,
                    y + 1.5D,
                    z,
                    160,
                    6.0D,
                    3.5D,
                    6.0D,
                    0.18D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.LARGE_SMOKE,
                    true,
                    x,
                    y + 2.0D,
                    z,
                    220,
                    7.0D,
                    4.5D,
                    7.0D,
                    0.12D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.FLAME,
                    true,
                    x,
                    y + 1.0D,
                    z,
                    180,
                    6.5D,
                    3.0D,
                    6.5D,
                    0.20D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.CLOUD,
                    true,
                    x,
                    y + 1.0D,
                    z,
                    120,
                    7.5D,
                    3.0D,
                    7.5D,
                    0.10D);
        }
    }

    private void sendArtilleryExplosionParticles(
            ServerLevel serverLevel,
            double x,
            double y,
            double z) {
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(x, y, z) > 192.0D * 192.0D) {
                continue;
            }
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.EXPLOSION_EMITTER,
                    true,
                    x,
                    y + 0.45D,
                    z,
                    2,
                    0.65D,
                    0.45D,
                    0.65D,
                    0.02D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.EXPLOSION,
                    true,
                    x,
                    y + 0.65D,
                    z,
                    36,
                    2.15D,
                    1.25D,
                    2.15D,
                    0.11D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.LARGE_SMOKE,
                    true,
                    x,
                    y + 0.9D,
                    z,
                    52,
                    2.55D,
                    1.7D,
                    2.55D,
                    0.075D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.FLAME,
                    true,
                    x,
                    y + 0.55D,
                    z,
                    42,
                    2.25D,
                    1.15D,
                    2.25D,
                    0.13D);
            serverLevel.sendParticles(
                    player,
                    ParticleTypes.CLOUD,
                    true,
                    x,
                    y + 0.65D,
                    z,
                    28,
                    2.7D,
                    1.25D,
                    2.7D,
                    0.065D);
        }
    }

    private void sendDistantExplosionSound(ServerPlayer owner, double x, double y, double z) {
        if (owner == null) {
            return;
        }

        double range = VANILLA_EXPLOSION_SOUND_RANGE;
        if (owner.distanceToSqr(x, y, z) > range * range) {
            ModNetworking.sendExplosionSound(owner, x, y, z, explosionPower);
        }
    }
}
