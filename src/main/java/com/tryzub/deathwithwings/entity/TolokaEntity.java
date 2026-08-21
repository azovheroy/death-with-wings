package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.ModGameRules;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.item.TolokaItemState;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class TolokaEntity extends Entity {
    public static final float MAX_HEALTH = 30.0F;
    public static final float EXPLOSION_POWER = 15.0F;
    public static final int DETONATION_TICKS = 20;
    public static final float MODEL_SCALE = 0.07F;
    public static final float COLLISION_WIDTH = 1.148F;
    public static final float COLLISION_HEIGHT = 0.64F;
    public static final float COLLISION_LENGTH = 2.80F;
    public static final float BODY_CENTER_FROM_BASE = 0.43F;
    public static final float CAMERA_HEIGHT_FROM_BASE = 1.15F;
    public static final float SURFACE_SUBMERGENCE = 0.02F;

    private static final double FORWARD_SPEED = 0.30D;
    private static final double REVERSE_SPEED = 0.20D;
    private static final double VERTICAL_SPEED = 0.12D;
    private static final double HORIZONTAL_RESPONSE = 0.16D;
    private static final double VERTICAL_RESPONSE = 0.20D;
    private static final double ASCENT_RESPONSE = 0.55D;
    private static final double OUT_OF_FLUID_GRAVITY = 0.04D;
    private static final double OUT_OF_FLUID_HORIZONTAL_DRAG = 0.91D;
    private static final double MAX_FALL_SPEED = 0.70D;
    private static final float TURN_RATE = 2.4F;
    private static final double TARGET_RANGE = 96.0D;
    private static final double PROPELLER_HALF_SPACING = 0.43D;
    private static final double PROPELLER_REAR_OFFSET = 0.49D;
    private static final double PROPELLER_HEIGHT_FROM_BASE = 0.45D;

    private static final EntityDataAccessor<Float> HEALTH =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
        return CAMERA_HEIGHT_FROM_BASE;
    }
    private static final EntityDataAccessor<Boolean> CONTROLLED =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> CAMERA_PITCH =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BODY_ROLL =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HORIZONTAL_SPEED =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VERTICAL_SPEED_DATA =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TOTAL_SPEED =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DETONATION_PROGRESS =
            SynchedEntityData.defineId(TolokaEntity.class, EntityDataSerializers.INT);

    private UUID controllerId;
    private int forwardInput;
    private int turnInput;
    private int verticalInput;
    private boolean detonationHeld;
    private boolean detonating;
    private float viewYaw;
    private String lastTargetName = "";

    public TolokaEntity(EntityType<? extends TolokaEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEALTH, MAX_HEALTH);
        entityData.define(CONTROLLED, false);
        entityData.define(CAMERA_PITCH, 0.0F);
        entityData.define(BODY_ROLL, 0.0F);
        entityData.define(HORIZONTAL_SPEED, 0.0F);
        entityData.define(VERTICAL_SPEED_DATA, 0.0F);
        entityData.define(TOTAL_SPEED, 0.0F);
        entityData.define(DETONATION_PROGRESS, 0);
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        fallDistance = 0.0F;

        if (!level().isClientSide && isControlled() && !hasValidController()) {
            endControl(false);
        }

        if (!level().isClientSide && isControlled()) {
            updateTargetMarker();
        }

        if (isControlled()) {
            tickControlledMovement();
        } else {
            tickIdleMovement();
        }

        if (level().isClientSide) {
            tickPropellerBubbles();
        }

        if (!level().isClientSide) {
            tickDetonation();
        }
    }

    private void tickPropellerBubbles() {
        float speed = getTotalSpeed();
        if (!isControlled() || speed < 0.008F || !isSubmergedInWater()) {
            return;
        }

        int interval = speed >= 0.08F ? 1 : 2;
        if (tickCount % interval != 0) {
            return;
        }

        double yawRadians = Math.toRadians(getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        Vec3 right = new Vec3(Math.cos(yawRadians), 0.0D, Math.sin(yawRadians));
        Vec3 exhaustCenter = position()
                .add(0.0D, PROPELLER_HEIGHT_FROM_BASE, 0.0D)
                .subtract(forward.scale(PROPELLER_REAR_OFFSET));
        double jetSpeed = 0.025D + Math.min(0.055D, speed * 0.20D);
        int bubblesPerPropeller = speed >= 0.18F ? 2 : 1;

        for (double side : new double[]{-1.0D, 1.0D}) {
            Vec3 outlet = exhaustCenter.add(right.scale(PROPELLER_HALF_SPACING * side));
            for (int i = 0; i < bubblesPerPropeller; i++) {
                double spreadX = (random.nextDouble() - 0.5D) * 0.045D;
                double spreadY = (random.nextDouble() - 0.5D) * 0.035D;
                double spreadZ = (random.nextDouble() - 0.5D) * 0.045D;
                level().addParticle(
                        ParticleTypes.BUBBLE,
                        outlet.x + spreadX,
                        outlet.y + spreadY,
                        outlet.z + spreadZ,
                        -forward.x * jetSpeed + spreadX * 0.15D,
                        0.006D + random.nextDouble() * 0.008D,
                        -forward.z * jetSpeed + spreadZ * 0.15D);
            }
        }
    }

    private void tickControlledMovement() {
        if (!isOperationalInFluid()) {
            tickOutOfFluidMovement();
            setBodyRoll(Mth.lerp(0.20F, getBodyRoll(), 0.0F));
            return;
        }

        yRotO = getYRot();
        if (forwardInput != 0 && turnInput != 0) {
            float reverseSteering = forwardInput > 0 ? 1.0F : -1.0F;
            setYRot(Mth.wrapDegrees(getYRot() + turnInput * TURN_RATE * reverseSteering));
            setBoundingBox(makeBoundingBox());
        }

        double yawRadians = Math.toRadians(getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        double targetForwardSpeed = forwardInput > 0
                ? FORWARD_SPEED
                : forwardInput < 0 ? -REVERSE_SPEED : 0.0D;
        Vec3 target = forward.scale(targetForwardSpeed).add(0.0D, verticalInput * VERTICAL_SPEED, 0.0D);
        Vec3 current = getDeltaMovement();
        double verticalResponse = verticalInput > 0 ? ASCENT_RESPONSE : VERTICAL_RESPONSE;
        Vec3 next = new Vec3(
                Mth.lerp(HORIZONTAL_RESPONSE, current.x, target.x),
                Mth.lerp(verticalResponse, current.y, target.y),
                Mth.lerp(HORIZONTAL_RESPONSE, current.z, target.z));

        // A waterfall touching only a side of the hull permits propulsion, but
        // must not act as an invisible platform. Neutral buoyancy is retained
        // only while the hull core is actually immersed.
        if (!hasSupportedFluidAtHullCore(position()) && verticalInput <= 0) {
            next = next.add(0.0D, -OUT_OF_FLUID_GRAVITY, 0.0D);
        }

        setDeltaMovement(next);
        move(MoverType.SELF, next);
        clampToWaterSurface();
        if (horizontalCollision) {
            setDeltaMovement(0.0D, getDeltaMovement().y, 0.0D);
        }
        if (verticalCollision) {
            setDeltaMovement(getDeltaMovement().x, 0.0D, getDeltaMovement().z);
        }

        setTelemetry(getDeltaMovement());
        float wantedRoll = forwardInput == 0 ? 0.0F : Mth.clamp(-turnInput * 7.0F, -7.0F, 7.0F);
        setBodyRoll(Mth.lerp(0.20F, getBodyRoll(), wantedRoll));
    }

    private void tickIdleMovement() {
        if (!isOperationalInFluid()) {
            tickOutOfFluidMovement();
            setBodyRoll(Mth.lerp(0.20F, getBodyRoll(), 0.0F));
            return;
        }

        Vec3 movement = getDeltaMovement().multiply(0.72D, 0.72D, 0.72D);
        if (!hasSupportedFluidAtHullCore(position())) {
            movement = movement.add(0.0D, -OUT_OF_FLUID_GRAVITY, 0.0D);
        }
        if (movement.lengthSqr() < 0.00001D) {
            movement = Vec3.ZERO;
        }
        setDeltaMovement(movement);
        if (movement != Vec3.ZERO) {
            move(MoverType.SELF, movement);
            clampToWaterSurface();
        }
        setTelemetry(movement);
        setBodyRoll(Mth.lerp(0.20F, getBodyRoll(), 0.0F));
    }

    private void tickOutOfFluidMovement() {
        Vec3 current = getDeltaMovement();
        Vec3 falling = new Vec3(
                current.x * OUT_OF_FLUID_HORIZONTAL_DRAG,
                Math.max(current.y - OUT_OF_FLUID_GRAVITY, -MAX_FALL_SPEED),
                current.z * OUT_OF_FLUID_HORIZONTAL_DRAG);

        setDeltaMovement(falling);
        move(MoverType.SELF, falling);
        if (horizontalCollision) {
            setDeltaMovement(0.0D, getDeltaMovement().y, 0.0D);
        }
        if (verticalCollision || onGround()) {
            setDeltaMovement(getDeltaMovement().x * 0.50D, 0.0D,
                    getDeltaMovement().z * 0.50D);
        }
        setTelemetry(getDeltaMovement());
    }

    private boolean hasSupportedFluidAroundBody(Vec3 basePosition) {
        AABB body = makeBoundingBoxAt(basePosition).deflate(1.0E-4D);
        int minX = Mth.floor(body.minX);
        int maxX = Mth.floor(body.maxX);
        int minY = Mth.floor(body.minY);
        int maxY = Mth.floor(body.maxY);
        int minZ = Mth.floor(body.minZ);
        int maxZ = Mth.floor(body.maxZ);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    var fluid = level().getFluidState(cursor);
                    if (!isSupportedFluid(cursor)) {
                        continue;
                    }
                    // Respect the actual height of flowing fluid. This permits
                    // waterfalls and side contact while preventing a nearby but
                    // non-intersecting fluid block from keeping propulsion alive.
                    double fluidTop = y + fluid.getHeight(level(), cursor);
                    if (body.maxY > y && body.minY < fluidTop) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean hasSupportedFluidAtHullCore(Vec3 basePosition) {
        BlockPos core = BlockPos.containing(
                basePosition.x,
                basePosition.y + BODY_CENTER_FROM_BASE - 0.16D,
                basePosition.z);
        if (!isSupportedFluid(core)) {
            return false;
        }
        var fluid = level().getFluidState(core);
        double fluidTop = core.getY() + fluid.getHeight(level(), core);
        if (basePosition.y >= fluidTop) {
            return false;
        }
        // Falling water/lava columns use a full non-source fluid amount. They
        // allow steering but provide no static buoyancy, matching boat-like
        // behaviour at a waterfall edge.
        return fluid.isSource() || fluid.getAmount() < 8;
    }

    public boolean isOperationalInWater() {
        return isOperationalInFluid();
    }

    public boolean isOperationalInFluid() {
        return hasSupportedFluidAroundBody(position());
    }

    /**
     * True only when the upper part of the hull is below water. At the normal
     * surface-rest position this sample is in air, so surface propulsion keeps
     * the dry propeller sound and does not emit underwater bubbles.
     */
    public boolean isSubmergedInWater() {
        BlockPos sample = BlockPos.containing(
                getX(), getY() + BODY_CENTER_FROM_BASE + 0.25D, getZ());
        return level().getFluidState(sample).is(FluidTags.WATER);
    }

    public boolean isOperatingInLava() {
        BlockPos sample = BlockPos.containing(
                getX(), getY() + BODY_CENTER_FROM_BASE - 0.16D, getZ());
        return level().getFluidState(sample).is(FluidTags.LAVA);
    }

    protected boolean isSupportedFluid(BlockPos pos) {
        return level().getFluidState(pos).is(FluidTags.WATER)
                || (isLavaVariant() && level().getFluidState(pos).is(FluidTags.LAVA));
    }

    public boolean isLavaVariant() {
        return false;
    }

    private void clampToWaterSurface() {
        BlockPos sample = BlockPos.containing(getX(), getY() + BODY_CENTER_FROM_BASE - 0.50D, getZ());
        if (!isSupportedFluid(sample)) {
            return;
        }

        BlockPos.MutableBlockPos cursor = sample.mutable();
        for (int i = 0; i < 32 && isSupportedFluid(cursor.above()); i++) {
            cursor.move(Direction.UP);
        }
        double maximumBaseY = cursor.getY() + 1.0D - BODY_CENTER_FROM_BASE - SURFACE_SUBMERGENCE;
        if (getY() > maximumBaseY) {
            setPos(getX(), maximumBaseY, getZ());
            setDeltaMovement(getDeltaMovement().x, Math.min(0.0D, getDeltaMovement().y), getDeltaMovement().z);
        }
    }

    public void beginControl(ServerPlayer player) {
        if (isControlled()) {
            return;
        }
        controllerId = player.getUUID();
        setControlled(true);
        forwardInput = 0;
        turnInput = 0;
        verticalInput = 0;
        detonationHeld = false;
        setDetonationProgress(0);
        stabilizeController(player);
        ModNetworking.sendStartControl(player, this);
    }

    public void applyControlInput(ServerPlayer player, int forward, int turn, int vertical,
                                  float cameraYaw, float cameraPitch) {
        if (!isControlledBy(player)) {
            return;
        }
        boolean operational = isOperationalInWater();
        forwardInput = operational ? Mth.clamp(forward, -1, 1) : 0;
        turnInput = operational ? Mth.clamp(turn, -1, 1) : 0;
        verticalInput = operational ? Mth.clamp(vertical, -1, 1) : 0;
        viewYaw = Mth.wrapDegrees(cameraYaw);
        setCameraPitch(cameraPitch);
    }

    public void applyClientControlInput(int forward, int turn, int vertical, float cameraPitch) {
        if (!level().isClientSide) {
            return;
        }
        forwardInput = Mth.clamp(forward, -1, 1);
        turnInput = Mth.clamp(turn, -1, 1);
        verticalInput = Mth.clamp(vertical, -1, 1);
        setCameraPitch(cameraPitch);
    }

    public void setDetonationHeld(ServerPlayer player, boolean held) {
        if (!isControlledBy(player) || detonating) {
            return;
        }
        detonationHeld = held;
        if (!held) {
            setDetonationProgress(0);
        }
    }

    public void requestStopControl(ServerPlayer player) {
        if (isControlledBy(player)) {
            endControl(false);
        }
    }

    private void tickDetonation() {
        if (!isControlled() || !detonationHeld || detonating) {
            if (!detonationHeld && getDetonationProgress() != 0) {
                setDetonationProgress(0);
            }
            return;
        }
        int progress = getDetonationProgress() + 1;
        setDetonationProgress(progress);
        if (progress >= DETONATION_TICKS) {
            explodeUnderwater();
        }
    }

    private void explodeUnderwater() {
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
                getY() + BODY_CENTER_FROM_BASE,
                getZ(),
                EXPLOSION_POWER,
                false,
                Level.ExplosionInteraction.TNT);
        if (level() instanceof ServerLevel serverLevel) {
            breakSubmergedBlocks(serverLevel);
        }
        if (controller != null) {
            ModNetworking.sendStopControl(controller, getId(), true);
        }
        controllerId = null;
        discard();
    }

    private void breakSubmergedBlocks(ServerLevel level) {
        BlockPos center = BlockPos.containing(getX(), getY() + BODY_CENTER_FROM_BASE, getZ());
        int radius = 9;
        double radiusSquared = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    double distanceSquared = x * x + y * y + z * z;
                    if (distanceSquared > radiusSquared) {
                        continue;
                    }
                    cursor.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir() || state.getDestroySpeed(level, cursor) < 0.0F || !touchesSupportedFluid(level, cursor)) {
                        continue;
                    }
                    double normalizedDistance = Math.sqrt(distanceSquared) / radius;
                    if (level.random.nextDouble() <= 1.0D - normalizedDistance * 0.60D) {
                        level.destroyBlock(cursor, true, this);
                    }
                }
            }
        }
    }

    private boolean touchesSupportedFluid(ServerLevel level, BlockPos pos) {
        if (isSupportedFluid(pos)) {
            return true;
        }
        for (Direction direction : Direction.values()) {
            if (isSupportedFluid(pos.relative(direction))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasValidController() {
        ServerPlayer player = getController();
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

    private void endControl(boolean destroyed) {
        if (level().isClientSide) {
            return;
        }
        ServerPlayer controller = getController();
        setControlled(false);
        forwardInput = 0;
        turnInput = 0;
        verticalInput = 0;
        detonationHeld = false;
        setDetonationProgress(0);
        if (controller != null) {
            ModNetworking.sendTargetMarker(controller, getId(), "");
            ModNetworking.sendStopControl(controller, getId(), destroyed);
        }
        controllerId = null;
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
        Vec3 start = position().add(0.0D, CAMERA_HEIGHT_FROM_BASE, 0.0D);
        Vec3 view = Vec3.directionFromRotation(getCameraPitch(), viewYaw);
        Vec3 end = start.add(view.scale(TARGET_RANGE));
        HitResult blockHit = level().clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }
        AABB box = getBoundingBox().expandTowards(view.scale(TARGET_RANGE)).inflate(1.75D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                this, start, end, box,
                entity -> entity instanceof LivingEntity living && living.isAlive() && entity.isPickable(),
                TARGET_RANGE * TARGET_RANGE);
        return hit != null && hit.getEntity() instanceof LivingEntity living
                ? living.getDisplayName().getString()
                : "";
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.DRONE_REPAIR_KIT.get()) && !isControlled()) {
            if (!level().isClientSide) {
                float missing = MAX_HEALTH - getDroneHealth();
                int available = held.getMaxDamage() - held.getDamageValue();
                int repair = Math.min(Mth.ceil(missing), available);
                if (repair > 0) {
                    setDroneHealth(getDroneHealth() + repair);
                    if (!player.getAbilities().instabuild) {
                        held.hurtAndBreak(repair, player, living -> living.broadcastBreakEvent(hand));
                    }
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.deathwithwings.drone_repaired"),
                            true);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (RemoteControlHeadgear.isWearing(player)) {
            if (!level().isClientSide && player instanceof ServerPlayer serverPlayer) {
                beginControl(serverPlayer);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (held.isEmpty() && !isControlled()) {
            if (!level().isClientSide) {
                ItemStack recovered = TolokaItemState.createStack(this);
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
    protected AABB makeBoundingBox() {
        return makeBoundingBoxAt(position());
    }

    private AABB makeBoundingBoxAt(Vec3 basePosition) {
        double halfWidth = COLLISION_WIDTH * 0.5D;
        double halfLength = COLLISION_LENGTH * 0.5D;
        double yaw = Math.toRadians(getYRot());
        double sin = Math.abs(Math.sin(yaw));
        double cos = Math.abs(Math.cos(yaw));
        double halfX = cos * halfWidth + sin * halfLength;
        double halfZ = sin * halfWidth + cos * halfLength;
        return new AABB(
                basePosition.x - halfX,
                basePosition.y,
                basePosition.z - halfZ,
                basePosition.x + halfX,
                basePosition.y + COLLISION_HEIGHT,
                basePosition.z + halfZ);
    }

    private static void stabilizeController(ServerPlayer player) {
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

    private void setTelemetry(Vec3 movement) {
        float horizontal = (float) Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        entityData.set(HORIZONTAL_SPEED, smoothTelemetry(entityData.get(HORIZONTAL_SPEED), horizontal));
        entityData.set(VERTICAL_SPEED_DATA, smoothTelemetry(entityData.get(VERTICAL_SPEED_DATA), (float) movement.y));
        entityData.set(TOTAL_SPEED, smoothTelemetry(entityData.get(TOTAL_SPEED), (float) movement.length()));
    }

    private static float smoothTelemetry(float current, float target) {
        float value = Mth.lerp(0.35F, current, target);
        return Math.abs(value) < 0.0005F ? 0.0F : value;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (detonating || isInvulnerableTo(source) || amount <= 0.0F) {
            return false;
        }
        if (level().isClientSide) {
            return true;
        }
        if (level().getGameRules().getBoolean(ModGameRules.INVINCIBLE_DRONE)) {
            return true;
        }
        setDroneHealth(getDroneHealth() - amount);
        if (getDroneHealth() <= 0.0F) {
            explodeUnderwater();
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
        setControlled(false);
        controllerId = null;
        detonationHeld = false;
        setDetonationProgress(0);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Health", getDroneHealth());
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

    private void setCameraPitch(float pitch) {
        entityData.set(CAMERA_PITCH, Mth.clamp(pitch, -85.0F, 85.0F));
    }

    public float getBodyPitch() {
        return 0.0F;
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
        return entityData.get(VERTICAL_SPEED_DATA);
    }

    public float getTotalSpeed() {
        return entityData.get(TOTAL_SPEED);
    }

    public int getDetonationProgress() {
        return entityData.get(DETONATION_PROGRESS);
    }

    private void setDetonationProgress(int ticks) {
        entityData.set(DETONATION_PROGRESS, Mth.clamp(ticks, 0, DETONATION_TICKS));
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
