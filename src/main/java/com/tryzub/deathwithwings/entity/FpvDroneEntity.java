package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.ModGameRules;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class FpvDroneEntity extends Entity {
    public static final float MAX_HEALTH = 15.0F;
    public static final int MAX_BATTERY_TICKS = 20 * 30;
    public static final double BASE_SPEED = 1.0D;
    public static final double BOOST_MULTIPLIER = 1.5D;
    public static final double FASTER_BOOST_MULTIPLIER = 3.0D;
    public static final float EXPLOSION_POWER = 6.0F;
    public static final float COLLISION_WIDTH = 1.32F;
    public static final float COLLISION_HEIGHT = 0.52F;
    private static final double TARGET_RANGE = 20.0D;
    private static final float MAX_YAW_RATE = 8.0F;
    private static final float MAX_PITCH_RATE = 6.5F;
    private static final float YAW_ACCELERATION = 1.15F;
    private static final float PITCH_ACCELERATION = 0.95F;
    private static final float MIN_CAMERA_PITCH = -85.0F;
    private static final float MAX_CAMERA_PITCH = 85.0F;

    private static final EntityDataAccessor<Float> HEALTH =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> BATTERY =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CONTROLLED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BOOSTING =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> CAMERA_PITCH =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BODY_PITCH =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BODY_ROLL =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HORIZONTAL_SPEED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VERTICAL_SPEED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOTAL_SPEED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.24F;
    }
    private static final EntityDataAccessor<Boolean> INFINITE_POWER =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FASTER_FPV =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID controllerId;
    private float requestedYaw;
    private float requestedPitch;
    private float yawRate;
    private float pitchRate;
    private boolean detonating;
    private boolean clientHasControlInput;
    private boolean clientFlightAnglesInitialized;
    private float clientPreviousYaw;
    private float clientFlightYaw;
    private float clientPreviousPitch;
    private float clientFlightPitch;
    private String lastTargetName = "";

    public FpvDroneEntity(EntityType<? extends FpvDroneEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.requestedYaw = getYRot();
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEALTH, MAX_HEALTH);
        entityData.define(BATTERY, MAX_BATTERY_TICKS);
        entityData.define(CONTROLLED, false);
        entityData.define(BOOSTING, false);
        entityData.define(CAMERA_PITCH, 0.0F);
        entityData.define(BODY_PITCH, 0.0F);
        entityData.define(BODY_ROLL, 0.0F);
        entityData.define(HORIZONTAL_SPEED, 0.0F);
        entityData.define(VERTICAL_SPEED, 0.0F);
        entityData.define(TOTAL_SPEED, 0.0F);
        entityData.define(INFINITE_POWER, false);
        entityData.define(FASTER_FPV, false);
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        fallDistance = 0.0F;

        if (!level().isClientSide) {
            boolean infinitePower = isInfinitePowerRuleEnabled();
            setInfinitePower(infinitePower);
            setFasterFpv(infinitePower && isFasterFpvRuleEnabled());
            if (!checkController()) {
                terminateControl();
                return;
            }
            updateTargetMarker();

            if (!infinitePower) {
                int drain = isBoosting() ? 2 : 1;
                setBatteryTicks(getBatteryTicks() - drain);
                if (getBatteryTicks() <= 0) {
                    terminateControl();
                    return;
                }
            }
        }

        tickFlight();
    }

    private void tickFlight() {
        float oldYaw = level().isClientSide && clientFlightAnglesInitialized ? clientFlightYaw : getYRot();
        float oldPitch = level().isClientSide && clientFlightAnglesInitialized ? clientFlightPitch : getCameraPitch();
        if (!level().isClientSide || clientHasControlInput) {
            updateFlightAngles();
        } else {
            requestedYaw = getYRot();
            requestedPitch = getCameraPitch();
            yawRate = 0.0F;
            pitchRate = 0.0F;
        }
        setXRot(getCameraPitch());
        yRotO = oldYaw;
        xRotO = oldPitch;

        Vec3 wantedDirection = Vec3.directionFromRotation(getCameraPitch(), getYRot()).normalize();
        double boostMultiplier = hasFasterFpv() ? FASTER_BOOST_MULTIPLIER : BOOST_MULTIPLIER;
        double targetSpeed = BASE_SPEED * (isBoosting() ? boostMultiplier : 1.0D);
        Vec3 current = getDeltaMovement();
        double currentSpeed = current.length();
        if (currentSpeed < 0.05D) {
            current = wantedDirection.scale(0.18D);
            currentSpeed = 0.18D;
        }

        double nextSpeed = Mth.clamp(currentSpeed + Mth.clamp(targetSpeed - currentSpeed, -0.07D, 0.055D),
                0.18D, BASE_SPEED * boostMultiplier);
        Vec3 movement = wantedDirection.scale(nextSpeed);
        if (!level().isClientSide && willImpact(movement)) {
            explodeAndDiscard();
            return;
        }

        setDeltaMovement(movement);
        move(MoverType.SELF, movement);
        if (!level().isClientSide && (horizontalCollision || verticalCollision)) {
            explodeAndDiscard();
            return;
        }

        setTelemetrySpeeds(movement);
        setBodyPitch(Mth.lerp(0.35F, getBodyPitch(), getCameraPitch()));
        setBodyRoll(Mth.lerp(0.34F, getBodyRoll(), Mth.clamp(-yawRate * 3.2F, -28.0F, 28.0F)));
    }

    private void updateFlightAngles() {
        float currentYaw = level().isClientSide && clientFlightAnglesInitialized ? clientFlightYaw : getYRot();
        float yawError = Mth.wrapDegrees(requestedYaw - currentYaw);
        float yawAcceleration = Mth.clamp(yawError * 0.11F - yawRate * 0.32F,
                -YAW_ACCELERATION, YAW_ACCELERATION);
        yawRate = Mth.clamp(yawRate + yawAcceleration, -MAX_YAW_RATE, MAX_YAW_RATE);
        float nextYaw;
        if (Math.abs(yawError) < 0.08F && Math.abs(yawRate) < 0.08F) {
            yawRate = 0.0F;
            nextYaw = requestedYaw;
        } else {
            nextYaw = Mth.wrapDegrees(currentYaw + yawRate);
        }
        setYRot(nextYaw);

        float currentPitch = level().isClientSide && clientFlightAnglesInitialized
                ? clientFlightPitch
                : getCameraPitch();
        float pitchError = requestedPitch - currentPitch;
        float pitchAcceleration = Mth.clamp(pitchError * 0.13F - pitchRate * 0.38F,
                -PITCH_ACCELERATION, PITCH_ACCELERATION);
        pitchRate = Mth.clamp(pitchRate + pitchAcceleration, -MAX_PITCH_RATE, MAX_PITCH_RATE);
        float nextPitch;
        if (Math.abs(pitchError) < 0.06F && Math.abs(pitchRate) < 0.06F) {
            pitchRate = 0.0F;
            nextPitch = requestedPitch;
        } else {
            nextPitch = currentPitch + pitchRate;
        }
        float clampedPitch = Mth.clamp(nextPitch, MIN_CAMERA_PITCH, MAX_CAMERA_PITCH);
        if (clampedPitch != nextPitch) {
            nextPitch = clampedPitch;
            pitchRate = 0.0F;
        }
        setActualCameraPitch(nextPitch);

        if (level().isClientSide) {
            clientPreviousYaw = currentYaw;
            clientFlightYaw = nextYaw;
            clientPreviousPitch = currentPitch;
            clientFlightPitch = getCameraPitch();
        }
    }

    private boolean willImpact(Vec3 movement) {
        Vec3 start = position().add(0.0D, getBbHeight() * 0.5D, 0.0D);
        Vec3 end = start.add(movement);
        HitResult blockHit = level().clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY,
                this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            return true;
        }

        AABB swept = getBoundingBox().expandTowards(movement).inflate(0.08D);
        for (Entity entity : level().getEntities(this, swept, this::canImpact)) {
            if (entity.getBoundingBox().inflate(0.08D).clip(start, end).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private boolean canImpact(Entity entity) {
        if (entity.isRemoved() || entity.isSpectator()) {
            return false;
        }
        return tickCount >= 8 || controllerId == null || !controllerId.equals(entity.getUUID());
    }

    public void beginControl(ServerPlayer player) {
        controllerId = player.getUUID();
        stabilizeControllerPlayer(player);
        setControlled(true);
        requestedYaw = getYRot();
        requestedPitch = getCameraPitch();
        yawRate = 0.0F;
        pitchRate = 0.0F;
        ModNetworking.sendStartControl(player, this);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return super.interact(player, hand);
        }
        if (player.getItemInHand(hand).is(ModItems.DRONE_REPAIR_KIT.get())) {
            if (isControlled()) {
                return InteractionResult.FAIL;
            }
            if (!level().isClientSide) {
                float missing = MAX_HEALTH - getDroneHealth();
                int available = player.getItemInHand(hand).getMaxDamage() - player.getItemInHand(hand).getDamageValue();
                int repair = Math.min(Mth.ceil(missing), available);
                if (repair > 0) {
                    setDroneHealth(getDroneHealth() + repair);
                    if (!player.getAbilities().instabuild) {
                        player.getItemInHand(hand).hurtAndBreak(repair, player,
                                living -> living.broadcastBreakEvent(hand));
                    }
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.deathwithwings.drone_repaired"),
                            true);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (RemoteControlHeadgear.isWearing(player)) {
            if (!level().isClientSide && player instanceof ServerPlayer serverPlayer && !isControlled()) {
                beginControl(serverPlayer);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }

    private static void stabilizeControllerPlayer(ServerPlayer player) {
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.setSwimming(false);
        player.stopFallFlying();
        player.stopUsingItem();
        player.setPose(Pose.STANDING);
        player.refreshDimensions();
    }

    public void applyControlInput(ServerPlayer player, int forward, float yaw, float pitch) {
        if (!isControlledBy(player)) {
            return;
        }
        requestedYaw = Mth.wrapDegrees(yaw);
        requestedPitch = Mth.clamp(pitch, MIN_CAMERA_PITCH, MAX_CAMERA_PITCH);
        setBoosting(forward > 0);
    }

    public void applyClientControl(float yaw, float pitch, boolean boosting) {
        if (!level().isClientSide) {
            return;
        }
        if (!clientFlightAnglesInitialized) {
            clientFlightYaw = getYRot();
            clientPreviousYaw = clientFlightYaw;
            clientFlightPitch = getCameraPitch();
            clientPreviousPitch = clientFlightPitch;
            yawRate = 0.0F;
            pitchRate = 0.0F;
            clientFlightAnglesInitialized = true;
        }
        requestedYaw = Mth.wrapDegrees(yaw);
        requestedPitch = Mth.clamp(pitch, MIN_CAMERA_PITCH, MAX_CAMERA_PITCH);
        setBoosting(boosting);
        clientHasControlInput = true;
    }

    private boolean checkController() {
        if (controllerId == null || level().getServer() == null) {
            return false;
        }
        ServerPlayer player = level().getServer().getPlayerList().getPlayer(controllerId);
        return player != null && player.isAlive() && !player.isDeadOrDying();
    }

    private boolean isControlledBy(ServerPlayer player) {
        return controllerId != null && controllerId.equals(player.getUUID());
    }

    private ServerPlayer getController() {
        if (controllerId == null || level().getServer() == null) {
            return null;
        }
        return level().getServer().getPlayerList().getPlayer(controllerId);
    }

    public ServerPlayer getControllerForRewards() {
        return getController();
    }

    private void terminateControl() {
        if (level().isClientSide || isRemoved()) {
            return;
        }
        ServerPlayer controller = getController();
        if (controller != null) {
            ModNetworking.sendTargetMarker(controller, getId(), "");
            ModNetworking.sendStopControl(controller, getId(), true);
        }
        setControlled(false);
        controllerId = null;
        discard();
    }

    private void explodeAndDiscard() {
        if (level().isClientSide || detonating || isRemoved()) {
            return;
        }
        detonating = true;
        ServerPlayer controller = getController();
        setControlled(false);
        level().explode(
                this,
                level().damageSources().explosion(this, controller != null ? controller : this),
                null,
                getX(),
                getY(),
                getZ(),
                EXPLOSION_POWER,
                false,
                Level.ExplosionInteraction.TNT);
        if (controller != null) {
            ModNetworking.sendTargetMarker(controller, getId(), "");
            ModNetworking.sendStopControl(controller, getId(), true);
        }
        controllerId = null;
        discard();
    }

    private void updateTargetMarker() {
        ServerPlayer controller = getController();
        if (controller == null) {
            return;
        }

        String targetName = findTargetName();
        if (!targetName.equals(lastTargetName) || tickCount % 20 == 0) {
            lastTargetName = targetName;
            ModNetworking.sendTargetMarker(controller, getId(), targetName);
        }
    }

    private String findTargetName() {
        Vec3 start = getEyePosition();
        Vec3 view = Vec3.directionFromRotation(getCameraPitch(), getYRot());
        Vec3 end = start.add(view.scale(TARGET_RANGE));

        HitResult blockHit = level().clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }

        AABB box = getBoundingBox().expandTowards(view.scale(TARGET_RANGE)).inflate(1.75D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                this,
                start,
                end,
                box,
                entity -> entity instanceof LivingEntity living && living.isAlive() && entity.isPickable(),
                TARGET_RANGE * TARGET_RANGE);
        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return living.getDisplayName().getString();
        }
        return "";
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (detonating || isInvulnerableTo(source) || amount <= 0.0F) {
            return false;
        }
        if (level().isClientSide) {
            return true;
        }
        markHurt();
        float damageSoundPitch = 0.98F + random.nextFloat() * 0.14F;
        ServerPlayer controller = getController();
        level().playSound(controller, getX(), getY(), getZ(), ModSounds.DRONE_DAMAGE.get(),
                SoundSource.NEUTRAL, 0.65F, damageSoundPitch);
        if (controller != null) {
            ModNetworking.sendDroneDamageFeedback(controller, getId(), getX(), getY(), getZ(), damageSoundPitch);
        }
        if (level().getGameRules().getBoolean(ModGameRules.INVINCIBLE_DRONE)) {
            return true;
        }
        setDroneHealth(getDroneHealth() - amount);
        if (getDroneHealth() <= 0.0F) {
            explodeAndDiscard();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setDroneHealth(tag.contains("Health") ? tag.getFloat("Health") : MAX_HEALTH);
        setBatteryTicks(tag.contains("Battery") ? tag.getInt("Battery") : MAX_BATTERY_TICKS);
        setControlled(false);
        controllerId = null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Health", getDroneHealth());
        tag.putInt("Battery", getBatteryTicks());
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
    }

    public float getDroneHealth() {
        return entityData.get(HEALTH);
    }

    private void setDroneHealth(float health) {
        entityData.set(HEALTH, Mth.clamp(health, 0.0F, MAX_HEALTH));
    }

    public int getBatteryTicks() {
        return entityData.get(BATTERY);
    }

    private void setBatteryTicks(int ticks) {
        entityData.set(BATTERY, Mth.clamp(ticks, 0, MAX_BATTERY_TICKS));
    }

    public float getBatteryPercent() {
        return getBatteryTicks() * 100.0F / MAX_BATTERY_TICKS;
    }

    public boolean hasInfinitePower() {
        return entityData.get(INFINITE_POWER);
    }

    private void setInfinitePower(boolean infinitePower) {
        entityData.set(INFINITE_POWER, infinitePower);
    }

    private boolean isInfinitePowerRuleEnabled() {
        return level().getGameRules().getBoolean(ModGameRules.INFINITE_POWER);
    }

    public boolean hasFasterFpv() {
        return entityData.get(FASTER_FPV);
    }

    private void setFasterFpv(boolean fasterFpv) {
        entityData.set(FASTER_FPV, fasterFpv);
    }

    private boolean isFasterFpvRuleEnabled() {
        return level().getGameRules().getBoolean(ModGameRules.FASTER_FPV);
    }

    public boolean isBoosting() {
        return entityData.get(BOOSTING);
    }

    private void setBoosting(boolean boosting) {
        entityData.set(BOOSTING, boosting);
    }

    public boolean isControlled() {
        return entityData.get(CONTROLLED);
    }

    private void setControlled(boolean controlled) {
        entityData.set(CONTROLLED, controlled);
    }

    public float getCameraPitch() {
        return entityData.get(CAMERA_PITCH);
    }

    public float getClientViewYaw(float partialTick) {
        return clientFlightAnglesInitialized
                ? Mth.rotLerp(partialTick, clientPreviousYaw, clientFlightYaw)
                : Mth.rotLerp(partialTick, yRotO, getYRot());
    }

    public float getClientViewPitch(float partialTick) {
        return clientFlightAnglesInitialized
                ? Mth.lerp(partialTick, clientPreviousPitch, clientFlightPitch)
                : Mth.lerp(partialTick, xRotO, getCameraPitch());
    }

    public void setCameraPitch(float pitch) {
        requestedPitch = Mth.clamp(pitch, MIN_CAMERA_PITCH, MAX_CAMERA_PITCH);
        setActualCameraPitch(requestedPitch);
    }

    private void setActualCameraPitch(float pitch) {
        entityData.set(CAMERA_PITCH, Mth.clamp(pitch, MIN_CAMERA_PITCH, MAX_CAMERA_PITCH));
    }

    public float getBodyPitch() {
        return entityData.get(BODY_PITCH);
    }

    private void setBodyPitch(float pitch) {
        entityData.set(BODY_PITCH, pitch);
    }

    public float getBodyRoll() {
        return entityData.get(BODY_ROLL);
    }

    private void setBodyRoll(float roll) {
        entityData.set(BODY_ROLL, roll);
    }

    public float getHorizontalSpeed() {
        return entityData.get(HORIZONTAL_SPEED);
    }

    public float getVerticalSpeed() {
        return entityData.get(VERTICAL_SPEED);
    }

    public float getTotalSpeed() {
        return entityData.get(TOTAL_SPEED);
    }

    private void setTelemetrySpeeds(Vec3 velocity) {
        entityData.set(HORIZONTAL_SPEED, (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z));
        entityData.set(VERTICAL_SPEED, (float) velocity.y);
        entityData.set(TOTAL_SPEED, (float) velocity.length());
    }

    @Override
    public float getViewXRot(float partialTicks) {
        return getCameraPitch();
    }

    @Override
    public float getViewYRot(float partialTicks) {
        return getYRot();
    }

}
