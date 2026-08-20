package cn.tryzub.mig29.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class MissileEntity extends Projectile {
    /** 100 metres per second at Minecraft's fixed 20 ticks per second. */
    private static final double FLIGHT_SPEED = 5.0;
    private static final double HALF_LENGTH = 1.435;
    private static final double BODY_RADIUS = 0.34;
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(MissileEntity.class, EntityDataSerializers.INT);
    private int life;
    private double closestTargetDistanceSqr = Double.POSITIVE_INFINITY;
    private boolean approachEstablished;

    public MissileEntity(EntityType<? extends MissileEntity> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(TARGET, -1); }

    public void launch(Entity owner, Vector3f direction, Entity target) {
        setOwner(owner); entityData.set(TARGET, target == null ? -1 : target.getId());
        closestTargetDistanceSqr = Double.POSITIVE_INFINITY;
        approachEstablished = false;
        Vec3 initialVelocity = new Vec3(direction.x, direction.y, direction.z).normalize().scale(FLIGHT_SPEED);
        setDeltaMovement(initialVelocity);
        updateRotation(initialVelocity);
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement();
        Entity target = entityData.get(TARGET) < 0 ? null : level().getEntity(entityData.get(TARGET));
        if (target instanceof LivingEntity living && living.isAlive()) {
            Vec3 targetDelta = living.getEyePosition().subtract(position());
            Vec3 targetDirection = targetDelta.normalize();
            double forwardAlignment = velocity.normalize().dot(targetDirection);
            // Guidance is deliberately single-pass. Once a target that was in
            // front crosses behind the missile, the intercept has failed;
            // dropping TARGET here prevents a 100 m/s missile from orbiting
            // and attempting repeated attacks.
            if (approachEstablished && forwardAlignment <= 0.0D) {
                disengageGuidance();
            } else {
                if (forwardAlignment > 0.0D) approachEstablished = true;
                closestTargetDistanceSqr = Math.min(closestTargetDistanceSqr, targetDelta.lengthSqr());
                Vec3 desired = targetDirection.scale(FLIGHT_SPEED);
                velocity = velocity.scale(0.86).add(desired.scale(0.14)).normalize().scale(FLIGHT_SPEED);
                setDeltaMovement(velocity);
            }
        } else if (!level().isClientSide && entityData.get(TARGET) >= 0) {
            disengageGuidance();
        }

        Vec3 start = position();
        Vec3 end = start.add(velocity);
        HitResult hit = firstSweptHit(start, end, velocity);
        if (hit != null) {
            setPos(hit.getLocation());
            onHit(hit);
            return;
        }

        setPos(end);
        updateRotation(velocity);
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            emitEngineTrail(server, velocity);
            if (++life > 240 || !level().hasChunkAt(blockPosition())) discard();
        }
    }

    private void updateRotation(Vec3 velocity) {
        setYRot((float)Math.toDegrees(Math.atan2(-velocity.x, -velocity.z)));
        setXRot((float)Math.toDegrees(Math.atan2(velocity.y, velocity.horizontalDistance())));
    }

    private void disengageGuidance() {
        entityData.set(TARGET, -1);
        closestTargetDistanceSqr = Double.POSITIVE_INFINITY;
        approachEstablished = false;
    }

    /**
     * Sweeps the complete 2.87-block missile body, not merely its centre.
     * OUTLINE plus Fluid.ANY makes slabs, trapdoors, plants, fluids and other
     * non-full blocks just as terminal as a full cube, while the long sweep
     * prevents tunnelling at five blocks per tick.
     */
    private HitResult firstSweptHit(Vec3 start, Vec3 end, Vec3 velocity) {
        Vec3 direction = velocity.normalize();
        Vec3 side = direction.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-6) side = direction.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(BODY_RADIUS);
        Vec3 vertical = side.normalize().cross(direction).normalize().scale(BODY_RADIUS);
        Vec3 tail = start.subtract(direction.scale(HALF_LENGTH));
        Vec3 newNose = end.add(direction.scale(HALF_LENGTH));

        BlockHitResult nearestBlock = null;
        double nearestBlockDistance = Double.MAX_VALUE;
        Vec3[] offsets = {Vec3.ZERO, side, side.scale(-1), vertical, vertical.scale(-1)};
        for (Vec3 offset : offsets) {
            BlockHitResult candidate = level().clip(new ClipContext(
                    tail.add(offset), newNose.add(offset),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, this));
            if (candidate.getType() == HitResult.Type.MISS) continue;
            double distance = tail.distanceToSqr(candidate.getLocation().subtract(offset));
            if (distance < nearestBlockDistance) {
                nearestBlock = candidate;
                nearestBlockDistance = distance;
            }
        }

        AABB sweptBody = new AABB(tail, newNose).inflate(BODY_RADIUS);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level(), this, tail, newNose, sweptBody, this::canHitEntity);
        if (entityHit == null) return nearestBlock;
        if (nearestBlock == null) return entityHit;
        return tail.distanceToSqr(entityHit.getLocation()) < nearestBlockDistance ? entityHit : nearestBlock;
    }

    private void emitEngineTrail(ServerLevel server, Vec3 velocity) {
        Vec3 rear = position().subtract(velocity.normalize().scale(HALF_LENGTH + 0.10));
        server.sendParticles(ParticleTypes.FLAME, rear.x, rear.y, rear.z,
                3, 0.045, 0.045, 0.045, 0.008);
        server.sendParticles(ParticleTypes.SMOKE, rear.x, rear.y, rear.z,
                2, 0.065, 0.065, 0.065, 0.012);
    }

    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            Entity source = getOwner();
            server.explode(this, source == null ? null : source.damageSources().explosion(this, source), null,
                    getX(), getY(), getZ(), 10.0F, false, Level.ExplosionInteraction.MOB);
            discard();
        }
    }

    @Override protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && entity != getOwner() && !(entity instanceof Mig29Entity);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        life = tag.getInt("Life");
        entityData.set(TARGET, tag.getInt("Target"));
        closestTargetDistanceSqr = tag.contains("ClosestTargetDistanceSqr")
                ? tag.getDouble("ClosestTargetDistanceSqr") : Double.POSITIVE_INFINITY;
        approachEstablished = tag.getBoolean("ApproachEstablished");
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Life", life);
        tag.putInt("Target", entityData.get(TARGET));
        if (Double.isFinite(closestTargetDistanceSqr)) {
            tag.putDouble("ClosestTargetDistanceSqr", closestTargetDistanceSqr);
        }
        tag.putBoolean("ApproachEstablished", approachEstablished);
    }
}
