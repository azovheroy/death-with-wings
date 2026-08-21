package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.ModGameRules;
import com.tryzub.deathwithwings.item.DroneItemState;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class VampireDroneEntity extends Entity {
    public static final double COLLISION_WIDTH = 2.45D;
    public static final double COLLISION_HEIGHT = 1.09D;
    public static final double COLLISION_BASE_OFFSET = 0.25D;
    public static final int MAX_BOMBS = 4;
    public static final int MAX_PROPAGANDA = 10;
    public static final float MAX_HEALTH = 30.0F;
    private static final double TARGET_RANGE = 20.0D;
    private static final double VANILLA_EXPLOSION_RANGE = 64.0D;
    private static final float DROPPED_BOMB_POWER = 6.0F;

    private static final EntityDataAccessor<Integer> AMMO =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BLANK_AMMO =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEALTH =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> CONTROLLED =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> CAMERA_PITCH =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BODY_PITCH =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BODY_ROLL =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HORIZONTAL_SPEED =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VERTICAL_SPEED =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOTAL_SPEED =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> INFINITE_BOMBS =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WATER_DISABLED =
            SynchedEntityData.defineId(VampireDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID controllerId;
    private int forwardInput;
    private int strafeInput;
    private int verticalInput;
    private float requestedYaw;
    private boolean hasHoverAnchor;
    private double hoverAnchorX;
    private double hoverAnchorY;
    private double hoverAnchorZ;
    private boolean crashing;
    private boolean detonating;
    private String lastTargetName = "";

    public VampireDroneEntity(EntityType<? extends VampireDroneEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.requestedYaw = this.getYRot();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(AMMO, MAX_BOMBS);
        entityData.define(BLANK_AMMO, 0);
        entityData.define(HEALTH, MAX_HEALTH);
        entityData.define(CONTROLLED, false);
        entityData.define(CAMERA_PITCH, 20.0F);
        entityData.define(BODY_PITCH, 0.0F);
        entityData.define(BODY_ROLL, 0.0F);
        entityData.define(HORIZONTAL_SPEED, 0.0F);
        entityData.define(VERTICAL_SPEED, 0.0F);
        entityData.define(TOTAL_SPEED, 0.0F);
        entityData.define(INFINITE_BOMBS, false);
        entityData.define(WATER_DISABLED, false);
    }

    @Override
    public void tick() {
        super.tick();
        setBoundingBox(makeBoundingBox());

        if (!level().isClientSide && !isWaterDisabled() && isInWaterOrBubble()) {
            disableFromWater();
        }

        if (isWaterDisabled()) {
            tickWaterDisabled();
            return;
        }

        if (!level().isClientSide) {
            boolean infiniteBombs = isInfiniteBombsRuleEnabled();
            setInfiniteBombs(infiniteBombs);
            if (infiniteBombs && (getAmmo() != MAX_BOMBS || getBlankAmmo() != MAX_PROPAGANDA)) {
                setAmmo(MAX_BOMBS);
                setBlankAmmo(MAX_PROPAGANDA);
            }
        }

        if (!level().isClientSide && isControlled()) {
            checkControllerAlive();
            if (isControlled()) {
                updateTargetMarker();
            }
        }

        if (isControlled()) {
            tickControlledFlight();
        } else {
            tickIdlePhysics();
        }

        if (!level().isClientSide && crashing) {
            if (isParkedOnGround()) {
                explodeAndDiscard();
            }
        }

    }

    private void tickControlledFlight() {
        setNoGravity(true);
        this.fallDistance = 0.0F;

        boolean parked = isParkedOnGround();
        yRotO = getYRot();
        if (!parked) {
            setYRot(requestedYaw);
        }

        int effectiveForward = parked ? 0 : forwardInput;
        int effectiveStrafe = parked ? 0 : strafeInput;
        int effectiveVertical = parked ? Math.max(verticalInput, 0) : verticalInput;

        double yawRad = Math.toRadians(getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0D, Math.cos(yawRad));
        Vec3 right = new Vec3(-Math.cos(yawRad), 0.0D, -Math.sin(yawRad));

        Vec3 horizontalWanted = forward.scale(effectiveForward).add(right.scale(effectiveStrafe));
        if (horizontalWanted.lengthSqr() > 1.0D) {
            horizontalWanted = horizontalWanted.normalize();
        }

        Vec3 wanted = horizontalWanted.scale(0.54D)
                .add(0.0D, effectiveVertical * 0.28D, 0.0D);
        wanted = applyHoverDrift(wanted, parked, effectiveForward, effectiveStrafe, effectiveVertical);

        Vec3 current = getDeltaMovement();
        if (parked) {
            current = new Vec3(0.0D, current.y, 0.0D);
        }

        double horizontalResponse = parked ? 0.18D : 0.10D;
        double verticalResponse = parked ? 0.18D : 0.10D;
        Vec3 next = new Vec3(
                current.x + (wanted.x - current.x) * horizontalResponse,
                current.y + (wanted.y - current.y) * verticalResponse,
                current.z + (wanted.z - current.z) * horizontalResponse)
                .multiply(0.992D, 0.988D, 0.992D);
        if (parked) {
            next = new Vec3(0.0D, next.y, 0.0D);
        }

        setDeltaMovement(next);
        move(MoverType.SELF, next);
        setTelemetrySpeeds(next);

        float wantedPitch = Mth.clamp(-effectiveForward * 14.0F - effectiveVertical * 4.0F, -20.0F, 20.0F);
        float wantedRoll = Mth.clamp(effectiveStrafe * 16.0F, -22.0F, 22.0F);
        setBodyPitch(Mth.lerp(0.18F, getBodyPitch(), wantedPitch));
        setBodyRoll(Mth.lerp(0.18F, getBodyRoll(), wantedRoll));
    }

    private Vec3 applyHoverDrift(Vec3 wanted, boolean parked, int forward, int strafe, int vertical) {
        if (parked || forward != 0 || strafe != 0 || vertical != 0) {
            hasHoverAnchor = false;
            return wanted;
        }

        if (!hasHoverAnchor) {
            hoverAnchorX = getX();
            hoverAnchorY = getY();
            hoverAnchorZ = getZ();
            hasHoverAnchor = true;
        }

        double time = (tickCount + getId() * 31) * 0.045D;
        double windX = Math.sin(time) * 0.32D;
        double windY = Math.sin(time * 0.73D + 1.7D) * 0.12D;
        double windZ = Math.cos(time * 0.91D) * 0.32D;
        Vec3 hoverTarget = new Vec3(hoverAnchorX + windX, hoverAnchorY + windY, hoverAnchorZ + windZ);
        Vec3 correction = hoverTarget.subtract(position()).scale(0.07D);
        double maxCorrection = 0.055D;
        if (correction.lengthSqr() > maxCorrection * maxCorrection) {
            correction = correction.normalize().scale(maxCorrection);
        }
        return correction;
    }

    private void tickIdlePhysics() {
        setNoGravity(false);
        Vec3 current = getDeltaMovement();
        if (!onGround()) {
            current = current.add(0.0D, -0.04D, 0.0D);
        }

        Vec3 friction = onGround() ? new Vec3(0.55D, 0.0D, 0.55D) : new Vec3(0.94D, 0.98D, 0.94D);
        Vec3 next = current.multiply(friction.x, friction.y, friction.z);
        setDeltaMovement(next);
        move(MoverType.SELF, next);
        setTelemetrySpeeds(next);

        setBodyPitch(Mth.lerp(0.15F, getBodyPitch(), 0.0F));
        setBodyRoll(Mth.lerp(0.15F, getBodyRoll(), 0.0F));
    }

    public void applyControlInput(ServerPlayer player, int forward, int strafe, int vertical, float yaw, float cameraPitch) {
        if (isWaterDisabled() || !isControlledBy(player)) {
            return;
        }

        applyControlState(forward, strafe, vertical, yaw, cameraPitch);
    }

    public void applyClientControlInput(int forward, int strafe, int vertical, float yaw, float cameraPitch) {
        if (!level().isClientSide || isWaterDisabled()) {
            return;
        }

        applyControlState(forward, strafe, vertical, yaw, cameraPitch);
    }

    private void applyControlState(int forward, int strafe, int vertical, float yaw, float cameraPitch) {
        this.forwardInput = Mth.clamp(forward, -1, 1);
        this.strafeInput = Mth.clamp(strafe, -1, 1);
        this.verticalInput = Mth.clamp(vertical, -1, 1);
        if (!isParkedOnGround()) {
            this.requestedYaw = yaw;
        }
        setCameraPitch(Mth.clamp(cameraPitch, 0.0F, 90.0F));
    }

    public void beginControl(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        if (isWaterDisabled()) {
            serverPlayer.displayClientMessage(Component.translatable("message.deathwithwings.pair_failed"), true);
            return;
        }

        if (isControlled() && !isControlledBy(serverPlayer)) {
            serverPlayer.displayClientMessage(Component.translatable("message.deathwithwings.pair_failed"), true);
            return;
        }

        controllerId = serverPlayer.getUUID();
        stabilizeControllerPlayer(serverPlayer);
        setControlled(true);
        requestedYaw = getYRot();
        hasHoverAnchor = false;
        forwardInput = 0;
        strafeInput = 0;
        verticalInput = 0;
        serverPlayer.displayClientMessage(Component.translatable("message.deathwithwings.pair_success"), true);
        ModNetworking.sendStartControl(serverPlayer, this);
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

    public boolean requestStopControl(ServerPlayer player) {
        if (!isControlledBy(player) || !isParkedOnGround()) {
            return false;
        }

        ModNetworking.sendStopControl(player, this.getId());
        stopControl();
        return true;
    }

    public void stopControl() {
        ServerPlayer controller = getControllerPlayer();
        controllerId = null;
        setControlled(false);
        forwardInput = 0;
        strafeInput = 0;
        verticalInput = 0;
        hasHoverAnchor = false;
        crashing = false;
        lastTargetName = "";
        setNoGravity(false);
    }

    public boolean isControlledBy(ServerPlayer player) {
        return controllerId != null && controllerId.equals(player.getUUID());
    }

    public boolean isControlledBy(UUID playerId) {
        return controllerId != null && controllerId.equals(playerId);
    }

    private void checkControllerAlive() {
        if (controllerId == null || level().getServer() == null) {
            return;
        }

        ServerPlayer controller = level().getServer().getPlayerList().getPlayer(controllerId);
        if (controller == null) {
            stopControl();
        } else if (!controller.isAlive()) {
            beginPilotDeathCrash();
        }
    }

    private void beginPilotDeathCrash() {
        ServerPlayer controller = getControllerPlayer();
        sendStopToController(false);
        controllerId = null;
        setControlled(false);
        forwardInput = 0;
        strafeInput = 0;
        verticalInput = 0;
        crashing = true;
        setNoGravity(false);
        setDeltaMovement(getDeltaMovement().x * 0.4D, -0.35D, getDeltaMovement().z * 0.4D);
    }

    public boolean isParkedOnGround() {
        if (onGround()) {
            return true;
        }

        if (Math.abs(getDeltaMovement().y) > 0.08D) {
            return false;
        }

        return !level().noCollision(this, getBoundingBox().move(0.0D, -0.12D, 0.0D));
    }

    public boolean dropBomb(ServerPlayer player, boolean blank) {
        if (!isControlledBy(player) || isParkedOnGround()) {
            return false;
        }

        boolean infiniteBombs = isInfiniteBombsRuleEnabled();
        int available = blank ? getBlankAmmo() : getAmmo();
        if (!infiniteBombs && available <= 0) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.reload_ammo"), true);
            return false;
        }

        DroneBombEntity bomb = new DroneBombEntity(ModEntities.DRONE_BOMB.get(), level());
        bomb.setOwner(player);
        bomb.setBlank(blank);
        bomb.moveTo(getX(), getY() - 0.85D, getZ(), getYRot(), 0.0F);
        bomb.yRotO = getYRot();
        bomb.setFuse(DroneBombEntity.GROUND_IMPACT_FUSE);
        bomb.setExplosionPower(DROPPED_BOMB_POWER);
        bomb.setDeltaMovement(getDeltaMovement().x * 0.25D, -0.08D, getDeltaMovement().z * 0.25D);
        level().addFreshEntity(bomb);
        if (infiniteBombs) {
            setAmmo(MAX_BOMBS);
            setBlankAmmo(MAX_PROPAGANDA);
        } else if (blank) {
            setBlankAmmo(getBlankAmmo() - 1);
        } else {
            setAmmo(getAmmo() - 1);
        }
        return true;
    }

    public boolean dropBomb(ServerPlayer player) {
        return dropBomb(player, false);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isWaterDisabled()) {
            return InteractionResult.FAIL;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);

        if (stack.is(ModItems.BOMB.get()) || stack.is(ModItems.BLANK_BOMB.get())) {
            if (!level().isClientSide) {
                if (isControlled() || !isParkedOnGround()) {
                    return InteractionResult.FAIL;
                }
                boolean loadingPropaganda = stack.is(ModItems.BLANK_BOMB.get());
                boolean full = loadingPropaganda ? getBlankAmmo() >= MAX_PROPAGANDA : getAmmo() >= MAX_BOMBS;
                if (full) {
                    player.displayClientMessage(Component.translatable(stack.is(ModItems.BLANK_BOMB.get())
                            ? "message.deathwithwings.propaganda_full"
                            : "message.deathwithwings.ammo_full"), true);
                } else {
                    if (stack.is(ModItems.BLANK_BOMB.get())) {
                        setBlankAmmo(getBlankAmmo() + 1);
                    } else {
                        setAmmo(getAmmo() + 1);
                    }
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        if (stack.is(ModItems.DRONE_REPAIR_KIT.get())) {
            if (!isParkedOnGround() || isControlled()) {
                return InteractionResult.FAIL;
            }
            if (!level().isClientSide) {
                float missing = MAX_HEALTH - getDroneHealth();
                int available = stack.getMaxDamage() - stack.getDamageValue();
                int repair = Math.min(Mth.ceil(missing), available);
                if (repair > 0) {
                    setDroneHealth(getDroneHealth() + repair);
                    if (!player.getAbilities().instabuild) {
                        stack.hurtAndBreak(repair, player, living -> living.broadcastBreakEvent(hand));
                    }
                    player.displayClientMessage(Component.translatable("message.deathwithwings.drone_repaired"), true);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        if (RemoteControlHeadgear.isWearing(player)) {
            if (!level().isClientSide) {
                beginControl(player);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }


        if (stack.isEmpty() && isParkedOnGround() && !isControlled()) {
            if (!level().isClientSide) {
                ItemStack recovered = DroneItemState.createStack(this);
                if (!player.addItem(recovered)) {
                    spawnAtLocation(recovered);
                }
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        return super.interact(player, hand);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected AABB makeBoundingBox() {
        double halfWidth = COLLISION_WIDTH * 0.5D;
        double minY = getY() - COLLISION_BASE_OFFSET;
        return new AABB(getX() - halfWidth, minY, getZ() - halfWidth,
                getX() + halfWidth, minY + COLLISION_HEIGHT, getZ() + halfWidth);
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
    public boolean hurt(DamageSource source, float amount) {
        if (detonating || isInvulnerableTo(source) || amount <= 0.0F) {
            return false;
        }

        if (level().isClientSide) {
            return true;
        }

        amount = adjustDamage(source, amount);
        markHurt();
        spawnHitParticles();
        float damageSoundPitch = 0.92F + random.nextFloat() * 0.16F;
        ServerPlayer controller = getControllerPlayer();
        level().playSound(controller, getX(), getY(), getZ(), ModSounds.DRONE_DAMAGE.get(),
                SoundSource.NEUTRAL, 0.75F, damageSoundPitch);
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

    private float adjustDamage(DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        Entity causing = source.getEntity();
        if (direct instanceof DroneBombEntity || causing instanceof DroneBombEntity) {
            return amount * 0.5F;
        }
        return amount;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setAmmo(Mth.clamp(tag.getInt("Ammo"), 0, MAX_BOMBS));
        setBlankAmmo(Mth.clamp(tag.getInt("BlankAmmo"), 0, MAX_PROPAGANDA));
        setDroneHealth(tag.contains("Health") ? tag.getFloat("Health") : MAX_HEALTH);
        setControlled(false);
        controllerId = null;
        crashing = tag.getBoolean("Crashing");
        setWaterDisabled(tag.getBoolean("WaterDisabled"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Ammo", getAmmo());
        tag.putInt("BlankAmmo", getBlankAmmo());
        tag.putFloat("Health", getDroneHealth());
        tag.putBoolean("Crashing", crashing);
        tag.putBoolean("WaterDisabled", isWaterDisabled());
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
    }

    public int getAmmo() {
        return entityData.get(AMMO);
    }

    public void setAmmo(int ammo) {
        int clamped = Mth.clamp(ammo, 0, MAX_BOMBS);
        entityData.set(AMMO, clamped);
    }

    public int getBlankAmmo() {
        return entityData.get(BLANK_AMMO);
    }

    public void setBlankAmmo(int ammo) {
        int clamped = Mth.clamp(ammo, 0, MAX_PROPAGANDA);
        entityData.set(BLANK_AMMO, clamped);
    }

    public int getTotalAmmo() {
        return getAmmo() + getBlankAmmo();
    }

    public boolean hasInfiniteBombs() {
        return entityData.get(INFINITE_BOMBS);
    }

    private void setInfiniteBombs(boolean infiniteBombs) {
        entityData.set(INFINITE_BOMBS, infiniteBombs);
    }

    private boolean isInfiniteBombsRuleEnabled() {
        return level().getGameRules().getBoolean(ModGameRules.INFINITE_BOMBS);
    }

    public float getDroneHealth() {
        return entityData.get(HEALTH);
    }

    public void setDroneHealth(float health) {
        entityData.set(HEALTH, Mth.clamp(health, 0.0F, MAX_HEALTH));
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

    public void setCameraPitch(float pitch) {
        entityData.set(CAMERA_PITCH, Mth.clamp(pitch, 0.0F, 90.0F));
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
        float horizontal = (float) Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        float vertical = (float) velocity.y;
        float total = (float) velocity.length();
        entityData.set(HORIZONTAL_SPEED, smoothTelemetry(getHorizontalSpeed(), horizontal));
        entityData.set(VERTICAL_SPEED, smoothTelemetry(getVerticalSpeed(), vertical));
        entityData.set(TOTAL_SPEED, smoothTelemetry(getTotalSpeed(), total));
    }

    private float smoothTelemetry(float previous, float current) {
        float smoothed = Mth.lerp(0.42F, previous, current);
        return Math.abs(smoothed) < 0.005F && Math.abs(current) < 0.005F ? 0.0F : smoothed;
    }

    private ServerPlayer getControllerPlayer() {
        if (controllerId == null || level().isClientSide || level().getServer() == null) {
            return null;
        }

        return level().getServer().getPlayerList().getPlayer(controllerId);
    }

    private void sendStopToController(boolean destroyed) {
        ServerPlayer controller = getControllerPlayer();
        if (controller == null) {
            return;
        }

        ModNetworking.sendTargetMarker(controller, getId(), "");
        ModNetworking.sendStopControl(controller, getId(), destroyed);
    }

    private void updateTargetMarker() {
        ServerPlayer controller = getControllerPlayer();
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

        HitResult blockHit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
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

    private void spawnHitParticles() {
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.35D, getZ(), 18, 0.55D, 0.25D, 0.55D, 0.08D);
        }
    }

    private void explodeAndDiscard() {
        if (level().isClientSide || detonating || isRemoved()) {
            return;
        }

        detonating = true;
        ServerPlayer controller = getControllerPlayer();
        int remainingAmmo = getAmmo();
        setAmmo(0);
        setControlled(false);
        crashing = false;

        if (remainingAmmo > 0) {
            float power = Mth.clamp(1.5F + remainingAmmo * 0.75F, 2.0F, 6.0F);
            level().explode(this, getX(), getY(), getZ(), power, Level.ExplosionInteraction.TNT);
            if (controller != null && controller.distanceToSqr(this) > VANILLA_EXPLOSION_RANGE * VANILLA_EXPLOSION_RANGE) {
                ModNetworking.sendExplosionSound(controller, getX(), getY(), getZ(), power);
            }
        } else if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.25D, getZ(), 28, 0.45D, 0.28D, 0.45D, 0.03D);
            serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.15D, getZ(), 18, 0.35D, 0.18D, 0.35D, 0.02D);
        }

        sendStopToController(true);
        controllerId = null;

        discard();
    }

    public boolean isWaterDisabled() {
        return entityData.get(WATER_DISABLED);
    }

    private void setWaterDisabled(boolean disabled) {
        entityData.set(WATER_DISABLED, disabled);
    }

    private void disableFromWater() {
        sendStopToController(false);
        controllerId = null;
        setControlled(false);
        forwardInput = 0;
        strafeInput = 0;
        verticalInput = 0;
        crashing = false;
        hasHoverAnchor = false;
        requestedYaw = getYRot();
        setBodyPitch(0.0F);
        setBodyRoll(0.0F);
        setCameraPitch(20.0F);
        setTelemetrySpeeds(Vec3.ZERO);
        setWaterDisabled(true);
        setNoGravity(false);
        setDeltaMovement(0.0D, -0.06D, 0.0D);
    }

    private void tickWaterDisabled() {
        setNoGravity(false);
        fallDistance = 0.0F;
        setBodyPitch(0.0F);
        setBodyRoll(0.0F);
        setXRot(0.0F);
        xRotO = 0.0F;
        Vec3 current = getDeltaMovement();
        // Do not use Entity#onGround here: water contact can preserve the final
        // airborne ground flag for one or more ticks and formerly froze the wreck
        // exactly at the surface. Only a real solid collision beneath may stop it.
        boolean solidImmediatelyBelow = !level().noCollision(this, getBoundingBox().move(0.0D, -0.08D, 0.0D));
        if (solidImmediatelyBelow) {
            setDeltaMovement(Vec3.ZERO);
            setTelemetrySpeeds(Vec3.ZERO);
            return;
        }

        // A disabled airframe has no active lift. It sinks steadily through
        // water instead of remaining suspended at the surface.
        double nextY = Math.max(-0.22D, Math.min(current.y, -0.06D)
                - (isInWaterOrBubble() ? 0.018D : 0.04D));
        Vec3 next = new Vec3(current.x * 0.35D, nextY, current.z * 0.35D);
        setDeltaMovement(next);
        move(MoverType.SELF, next);
        setTelemetrySpeeds(next);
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
