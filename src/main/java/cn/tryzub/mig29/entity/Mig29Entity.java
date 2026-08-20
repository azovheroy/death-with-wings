package cn.tryzub.mig29.entity;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.client.ClientParticleEffects;
import cn.tryzub.mig29.config.Mig29Config;
import cn.tryzub.mig29.registry.ModEntities;
import cn.tryzub.mig29.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Mig29Entity extends Entity {
    public static final int FORWARD = 1, BACK = 2, LEFT = 4, RIGHT = 8;
    public static final int PITCH_UP = 16, PITCH_DOWN = 32, ROLL_LEFT = 64, ROLL_RIGHT = 128;
    public static final int GEAR = 256, FIRE = 512, ENGINE = 1024;
    /** Authored centreline shared by whole-model attitude and chase camera. */
    public static final float ATTITUDE_PIVOT_Y = 34.0F / 16.0F;
    /** Converts the aerodynamic state speed into actual blocks per tick. */
    public static final float TRAVEL_SPEED_MULTIPLIER = 2.0F;
    private static final float UNPILOTED_GROUND_BRAKE = 0.080F;
    // A gear-up landing must stop decisively, but 0.120 removed nearly all
    // speed in only a few ticks and looked like an instantaneous freeze.
    private static final float DISABLED_GROUND_BRAKE = 0.025F;
    /** Avoid the yaw singularity when the nose projection approaches zero. */
    private static final float MAX_VERTICAL_NOSE = (float)Math.sin(Math.toRadians(85.0D));
    private static final float PITCH_TAPER_START = (float)Math.sin(Math.toRadians(76.0D));
    private static final float SAFE_LANDING_ANGLE_DEGREES = 10.0F;
    public static final double MAX_MISSILE_LOCK_DISTANCE = 128.0D;
    public static final double BASE_MISSILE_LOCK_DISTANCE = 10.0D;
    public static final float MISSILE_LOCK_CONE_DOT = 0.82F;
    private static final double CRASH_SPEED_BLOCKS_PER_TICK = 20.0D / 20.0D;
    private static final float CRASH_EXPLOSION_POWER = 10.0F;

    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> THROTTLE = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> RUDDER = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STABILATOR = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AILERON = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GEAR_PROGRESS = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MISSILES = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOCK_TARGET = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOCK_PROGRESS = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> QX = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> QY = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> QZ = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> QW = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> FLIGHT_DISABLED = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STALLED = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ENGINE_RUNNING = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WATER_DISABLED = SynchedEntityData.defineId(Mig29Entity.class, EntityDataSerializers.BOOLEAN);

    // The visible aircraft is 17.3 blocks long and 11.35 blocks wide.  A
    // single Minecraft entity cannot own a truly rotated rectangular hitbox,
    // so use the yaw-aligned AABB envelope of a long, narrow fuselage box.
    // Wings remain outside this collision volume.
    private int controls, previousControls, inputTimeout, fireCooldown;
    private boolean gearRetracted;
    /** Cached independently of entityData so makeBoundingBox is safe during super construction. */
    private boolean gearCollisionRetracted;
    private boolean airborne;
    private boolean pilotReportsGrounded = true;
    private boolean previousPilotReportsGrounded = true;
    private boolean pilotReportsHighSpeedBlockImpact;
    private boolean clientHighSpeedBlockImpact;
    private boolean pilotReportsUnsafeLandingAttitude;
    private boolean clientUnsafeLandingAttitude;
    private int requestedTarget = -1;
    private float previousGear, previousRudder, previousStabilator, previousAileron;
    private boolean localFlightStateReady;
    private Quaternionf localOrientation = new Quaternionf();
    private final Quaternionf previousOrientation = new Quaternionf(0, 1, 0, 0);
    private float localSpeed, localThrottle, localRudder, localStabilator, localAileron;
    private boolean localStalled;
    private float takeoffBlend;
    private int disabledSettleCooldown;
    private boolean forcePassengerRemoval;

    public Mig29Entity(EntityType<? extends Mig29Entity> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    @Override
    protected AABB makeBoundingBox() {
        // Safe during Entity's superclass construction, before synched
        // quaternion data exists. Runtime flight ticks replace this with the
        // full pitch/roll-aware envelope below.
        return makeFuselageBoundingBox(levelOrientation(getYRot()));
    }

    private AABB makeFuselageBoundingBox(Quaternionf orientation) {
        Vector3f right = transform(new Quaternionf(orientation), new Vector3f(1, 0, 0)).normalize();
        Vector3f aircraftUp = transform(new Quaternionf(orientation), new Vector3f(0, 1, 0)).normalize();
        Vector3f tail = transform(new Quaternionf(orientation), new Vector3f(0, 0, 1)).normalize();
        double halfLength = Mig29Config.COLLISION_HALF_LENGTH.getDefault();
        double halfWidth = Mig29Config.COLLISION_HALF_WIDTH.getDefault();
        double height = gearCollisionRetracted
                ? Mig29Config.GEAR_UP_HEIGHT.getDefault() : Mig29Config.GEAR_DOWN_HEIGHT.getDefault();
        double bottomOffset = gearCollisionRetracted
                ? Mig29Config.GEAR_UP_BOTTOM_OFFSET.getDefault() : Mig29Config.GEAR_DOWN_BOTTOM_OFFSET.getDefault();
        double halfHeight = height * 0.5;
        // Pitch/roll change the box extents, but must not orbit its centre
        // around the entity's feet.  Keeping the fuselage centreline fixed is
        // the collision counterpart of the renderer's authored roll pivot.
        Vector3f centreOffset = transform(new Quaternionf(orientation), new Vector3f(
                0, 0, Mig29Config.COLLISION_TAIL_OFFSET.getDefault().floatValue()));
        // Keep the collision centre at a stable world height. Rotating this
        // vertical offset with pitch/roll would make the large AABB orbit the
        // entity origin and reintroduce the diagonal roll/ground jitter that
        // the authored attitude pivot was designed to eliminate.
        centreOffset.y += (float)(bottomOffset + halfHeight);
        double centreX = getX() + centreOffset.x;
        double centreY = getY() + centreOffset.y;
        double centreZ = getZ() + centreOffset.z;
        double halfX = Math.abs(right.x) * halfWidth
                + Math.abs(aircraftUp.x) * halfHeight + Math.abs(tail.x) * halfLength;
        double halfY = Math.abs(right.y) * halfWidth
                + Math.abs(aircraftUp.y) * halfHeight + Math.abs(tail.y) * halfLength;
        double halfZ = Math.abs(right.z) * halfWidth
                + Math.abs(aircraftUp.z) * halfHeight + Math.abs(tail.z) * halfLength;
        return new AABB(
                centreX - halfX, centreY - halfY, centreZ - halfZ,
                centreX + halfX, centreY + halfY, centreZ + halfZ
        );
    }

    private void refreshFuselageBoundingBox() {
        setBoundingBox(makeFuselageBoundingBox(getOrientation()));
    }

    private void refreshFuselageBoundingBox(Quaternionf orientation) {
        setBoundingBox(makeFuselageBoundingBox(orientation));
    }

    private void updateGearCollisionState() {
        boolean retracted = getGearProgress() >= Mig29Config.GEAR_HIDE_PROGRESS.getDefault();
        if (retracted != gearCollisionRetracted) {
            gearCollisionRetracted = retracted;
            refreshFuselageBoundingBox();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SPEED, 0F); builder.define(THROTTLE, 0F);
        builder.define(RUDDER, 0F); builder.define(STABILATOR, 0F); builder.define(AILERON, 0F);
        builder.define(GEAR_PROGRESS, 0F); builder.define(MISSILES, 15);
        builder.define(LOCK_TARGET, -1); builder.define(LOCK_PROGRESS, 0);
        builder.define(QX, 0F); builder.define(QY, 1F); builder.define(QZ, 0F); builder.define(QW, 0F);
        builder.define(FLIGHT_DISABLED, false);
        builder.define(STALLED, false);
        builder.define(ENGINE_RUNNING, false);
        builder.define(WATER_DISABLED, false);
    }

    public void setInitialHeading(float yawDegrees) {
        setOrientation(new Quaternionf().rotationY((float)Math.PI - (float)Math.toRadians(yawDegrees)));
        previousOrientation.set(getOrientation());
        setYRot(yawDegrees);
        refreshFuselageBoundingBox();
    }

    public void acceptPilotInput(int controls, int targetId, boolean grounded,
                                 boolean highSpeedBlockImpact,
                                 boolean unsafeLandingAttitude) {
        int permitted = isEngineRunning() ? controls : controls & ENGINE;
        // A damaged airframe rejects every flight/weapon input, but the pilot
        // must still be able to shut the engine down and dismount safely.
        this.controls = isFlightDisabled() ? controls & ENGINE : permitted;
        this.requestedTarget = isFlightDisabled() ? -1 : targetId;
        this.pilotReportsGrounded = grounded;
        this.pilotReportsHighSpeedBlockImpact |= highSpeedBlockImpact;
        this.pilotReportsUnsafeLandingAttitude |= unsafeLandingAttitude;
        this.inputTimeout = 5;
    }

    /**
     * Mirrors only flight state that vanilla's vehicle packet cannot carry.
     * ServerboundMoveVehiclePacket is the one and only authority for x/y/z.
     * Applying the same coordinates again from this custom packet created two
     * independently scheduled position streams; whichever arrived last won,
     * and ownership changes on dismount could expose the other stream as a
     * non-interactive ghost mesh before the next tracker correction.
     */
    public void acceptPilotSnapshot(double x, double y, double z,
                                    float qx, float qy, float qz, float qw,
                                    float speed, float throttle,
                                    float rudder, float stabilator, float aileron,
                                    boolean airborne, boolean stalled) {
        if (level().isClientSide) return;
        if (!Float.isFinite(qx) || !Float.isFinite(qy)
                || !Float.isFinite(qz) || !Float.isFinite(qw)
                || !Float.isFinite(speed) || !Float.isFinite(throttle)) return;
        Quaternionf q = new Quaternionf(qx, qy, qz, qw);
        float lengthSquared = q.lengthSquared();
        if (!Float.isFinite(lengthSquared) || lengthSquared < 0.25F || lengthSquared > 4.0F) return;
        q.normalize();
        setOrientation(q);
        if (isEngineRunning()) {
            entityData.set(SPEED, clamp(speed, -0.16F, 2.35F));
            entityData.set(THROTTLE, clamp(throttle, -0.32F, 1.0F));
            entityData.set(RUDDER, clamp(rudder, -1.0F, 1.0F));
            entityData.set(STABILATOR, clamp(stabilator, -1.0F, 1.0F));
            entityData.set(AILERON, clamp(aileron, -1.0F, 1.0F));
            entityData.set(STALLED, stalled);
            this.airborne = airborne;
        } else {
            stopEngineImmediately();
            this.airborne = false;
        }
        setYRot(headingDegrees(q));
        refreshFuselageBoundingBox(q);
        hasImpulse = true;
    }

    @Override
    public void tick() {
        super.tick();
        previousOrientation.set(getOrientation());
        previousGear = getGearProgress(); previousRudder = getRudder();
        previousStabilator = getStabilator(); previousAileron = getAileron();
        updateGearCollisionState();
        if (!level().isClientSide && !isWaterDisabled() && isInWaterOrBubble()) {
            disableFromWater();
        }
        if (isWaterDisabled()) {
            if (!level().isClientSide) tickWaterDisabled();
            return;
        }
        if (level().isClientSide) {
            spawnEngineEffects();
            // Vanilla vehicles (notably Boat) run their movement on the local
            // controlling client. LocalPlayer then sends the resulting root
            // vehicle transform through ServerboundMoveVehiclePacket.
            if (isControlledByLocalInstance() && getControllingPassenger() != null) {
                ensureLocalFlightState();
                updateFlightControls(true, true);
            } else {
                // Once the rider leaves, the server owns autonomous braking
                // or gliding. Clear every client-owned render/history value at
                // the ownership boundary so an old locally predicted location
                // cannot survive as a temporary non-colliding ghost model.
                if (localFlightStateReady) resetClientOwnershipHistory();
                localFlightStateReady = false;
            }
            return;
        }
        if (inputTimeout-- <= 0 || getControllingPassenger() == null) controls = 0;
        if (getControllingPassenger() == null) requestedTarget = -1;
        if (checkCrashConditions()) return;
        // While occupied, the server advances the authoritative flight state
        // and animations but accepts the position produced by the vanilla
        // vehicle packet. Unoccupied aircraft remain server simulated.
        checkGearUpGroundDamage();
        if (getControllingPassenger() == null) {
            updateFlightControls(true, false);
        } else {
            // The controlling client has already advanced this frame and sent
            // its complete snapshot. Advancing again here created two flight
            // timelines that diverged until the player dismounted.
            setDeltaMovement(Vec3.ZERO);
        }
        checkGearUpGroundDamage();
        updateTargetLock();
        updateWeaponsAndGear();
        updateGearCollisionState();
        checkGearUpGroundDamage();
        previousControls = controls;
        knockBackIntersectingEntities();
    }

    private void resetClientOwnershipHistory() {
        xo = getX(); yo = getY(); zo = getZ();
        xOld = getX(); yOld = getY(); zOld = getZ();
        yRotO = getYRot(); xRotO = getXRot();
        previousOrientation.set(getSyncedOrientation());
        localOrientation.set(getSyncedOrientation());
        localSpeed = entityData.get(SPEED);
        localThrottle = entityData.get(THROTTLE);
        setDeltaMovement(Vec3.ZERO);
        // ClientPacketListener intentionally ignores every relative entity
        // movement packet for a locally controlled vehicle. Consequently its
        // VecDeltaCodec base remains at the pre-flight location while the
        // aircraft can travel hundreds of blocks. The first relative packet
        // after dismount would otherwise decode against that stale origin and
        // place the client mesh far behind the server collision entity.
        syncPacketPositionCodec(getX(), getY(), getZ());
    }

    private void updateFlightControls(boolean moveEntity, boolean localState) {
        if (isFlightDisabled()) {
            updateDisabledGroundBraking(moveEntity, localState);
            return;
        }
        if (!isEngineRunning()) {
            setThrottleState(0F, localState);
            setControlState(0F, 0F, 0F, localState);
            setStalledState(false, localState);
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        boolean piloted = getControllingPassenger() != null;
        float throttle = localState ? localThrottle : entityData.get(THROTTLE);
        if (piloted) {
            if (pressed(FORWARD) != pressed(BACK)) {
                if (pressed(FORWARD)) throttle = Math.min(1F, throttle + 0.018F);
                else throttle = Math.max(-0.32F, throttle - 0.026F);
            }
            if (!pressed(FORWARD) && !pressed(BACK)) throttle *= 0.995F;
        } else {
            throttle = 0F;
        }
        setThrottleState(throttle, localState);

        Quaternionf orientation = localState ? new Quaternionf(localOrientation) : getSyncedOrientation();
        float speed = localState ? localSpeed : entityData.get(SPEED);
        boolean stalled = localState ? localStalled : entityData.get(STALLED);
        if (!airborne || isFlightDisabled()) {
            stalled = false;
        } else if (stalled) {
            // Hysteresis prevents the warning and recovery input from rapidly
            // flickering around one exact airspeed.
            stalled = speed < 0.52F;
        } else {
            stalled = speed < 0.32F;
        }
        setStalledState(stalled, localState);

        float rudderInput = piloted ? axis(RIGHT, LEFT) : 0F;
        // A stall owns the elevator until sufficient airflow has returned.
        // Feeding this through the normal stabilator smoothing makes the nose
        // lower progressively instead of snapping to a dive attitude.
        float pitchInput = stalled ? -0.78F : piloted ? axis(PITCH_UP, PITCH_DOWN) : 0F;
        float rollInput = piloted ? axis(ROLL_RIGHT, ROLL_LEFT) : 0F;
        float rudder = approach(localState ? localRudder : entityData.get(RUDDER), rudderInput, 0.12F);
        float stabilator = approach(localState ? localStabilator : entityData.get(STABILATOR), pitchInput, 0.11F);
        float aileron = approach(localState ? localAileron : entityData.get(AILERON), rollInput, 0.13F);
        setControlState(rudder, stabilator, aileron, localState);

        Vector3f currentNose = forward(orientation);
        Vector3f currentUp = up(orientation);
        boolean groundContact = moveEntity ? onGround() : piloted ? pilotReportsGrounded : onGround();
        if (level().isClientSide && groundContact
                && (airborne || Math.abs(speed) > 0.05F)
                && isOutsideSafeLandingAttitude(orientation)) {
            // Capture the attitude before the ground branch auto-levels it.
            clientUnsafeLandingAttitude = true;
        }
        boolean unsafeGroundContact = currentUp.y < 0.55F || currentNose.y < 0.08F || getDeltaMovement().y <= 0.02;
        if (airborne && groundContact && unsafeGroundContact) {
            airborne = false;
            takeoffBlend = 0F;
            speed = Math.min(speed, 0.48F);
        }
        boolean grounded = !airborne;
        if (grounded) {
            takeoffBlend = 0F;
            // Wheels or any part of the long fuselage touching the ground
            // clears pitch and bank immediately. This prevents nose-standing,
            // inverted ground thrust and the tail sinking below terrain.
            orientation = levelOrientation(headingDegrees(orientation));
            if (piloted && Math.abs(rudder) > 0.001F && Math.abs(speed) > 0.015F)
                orientation.rotateY((float)Math.toRadians(-rudder * 0.72F * Math.signum(speed)));
            if (piloted) {
                boolean waitingForForwardThrust = pressed(FORWARD) && throttle <= 0F;
                boolean waitingForReverseThrust = pressed(BACK) && throttle >= 0F;
                if (waitingForForwardThrust || waitingForReverseThrust) {
                    // While the throttle travels through zero, remove thrust
                    // but retain the normal progressive wheel braking. Never
                    // snap the aircraft's existing momentum to zero.
                    speed = approach(speed, 0F, 0.018F);
                } else {
                    speed += throttle * 0.032F;
                }
                speed *= 0.985F;
                if (!pressed(FORWARD) && !pressed(BACK)) {
                    speed = approach(speed, 0F, 0.018F);
                    if (Math.abs(throttle) < 0.001F && Math.abs(speed) < 0.025F) speed = 0F;
                }
            } else {
                // Preserve the direction at dismount, then apply maximum
                // wheel braking until the aircraft comes to a full stop.
                speed = approach(speed, 0F, UNPILOTED_GROUND_BRAKE);
                if (Math.abs(speed) < 0.001F) speed = 0F;
            }
            speed = Math.max(-0.16F, Math.min(0.72F, speed));
            if (!(groundContact && stabilator > 0.15F && speed >= 0.50F)) {
                Vector3f horizontal = forward(orientation); horizontal.y = 0; horizontal.normalize();
                setYRot(headingDegrees(orientation));
                refreshFuselageBoundingBox(orientation);
                if (moveEntity) {
                    Vec3 motion = moveOnGround(new Vec3(
                            horizontal.x * speed * TRAVEL_SPEED_MULTIPLIER,
                            0,
                            horizontal.z * speed * TRAVEL_SPEED_MULTIPLIER), orientation);
                    recordClientBlockImpact(new Vec3(
                            horizontal.x * speed * TRAVEL_SPEED_MULTIPLIER,
                            0,
                            horizontal.z * speed * TRAVEL_SPEED_MULTIPLIER), motion);
                    if (motion.horizontalDistanceSqr() < 1.0E-8 && Math.abs(speed) > 0.001F) speed = 0F;
                    setDeltaMovement(motion);
                } else {
                    setDeltaMovement(Vec3.ZERO);
                }
                setSpeedState(speed, localState); setOrientationState(orientation, localState);
                return;
            }
            airborne = true;
        }

        // Ease from wheel-supported taxiing into fully aerodynamic control.
        // The old threshold applied the whole pitch change and collision-box
        // lift in a single tick, which was perceived as a takeoff hitch.
        takeoffBlend = approach(takeoffBlend, 1F, 0.08F);
        float takeoffAuthority = 0.18F + 0.82F * takeoffBlend;
        float controlAuthority = Math.min(1F, Math.max(0.35F, Math.abs(speed) / 0.52F));
        // JOML rotateX/Y/Z post-multiply the current attitude, so these are
        // genuine aircraft body axes: X=pitch, Y=yaw, Z=roll. The previous
        // rotateLocal* calls pre-multiplied world axes and produced the
        // diagonal-axis behaviour once the aircraft was banked.
        if (piloted) {
            orientation.rotateY((float)Math.toRadians(-rudder * 0.72F * controlAuthority));
            float pitchRadians = (float)Math.toRadians(
                    stabilator * 1.35F * controlAuthority * takeoffAuthority);
            orientation = applyPitchWithoutVerticalFlip(orientation, pitchRadians);
            orientation.rotateZ((float)Math.toRadians(-aileron * 2.80F * controlAuthority));
        } else {
            // An abandoned airborne aircraft gently levels its bank and pitch
            // while keeping its current heading, then loses speed and descends.
            Quaternionf glideAttitude = levelOrientation(headingDegrees(orientation));
            orientation.slerp(glideAttitude, 0.035F);
        }
        orientation.normalize();
        Vector3f nose = forward(orientation);
        Vector3f aircraftUp = up(orientation);
        float effectiveThrottle = pressed(FORWARD) && throttle < 0F
                || pressed(BACK) && throttle > 0F ? 0F : throttle;
        speed += effectiveThrottle * 0.016F - speed * 0.0042F;
        speed -= Math.max(0, nose.y) * 0.008F;
        speed += Math.max(0, -nose.y) * 0.006F;
        // Pulling up trades speed for altitude and lowers the sustainable top
        // speed. Diving removes that limiter and permits a higher terminal
        // speed. Deceleration towards a lower limit is gradual, never a clamp.
        float speedLimit = pressed(PITCH_DOWN) || stalled ? 2.35F
                : pressed(PITCH_UP) ? 1.10F : 1.65F;
        if (speed > speedLimit) {
            speed = approach(speed, speedLimit, pressed(PITCH_UP) ? 0.018F : 0.008F);
        }
        speed = Math.max(0.08F, Math.min(2.35F, speed));
        float lift = clamp((speed - 0.25F) / 0.30F, 0F, 1F);
        double gravity = (1F - lift) * 0.050F + (1F - Math.max(0F, aircraftUp.y)) * 0.010F;
        // During the first few airborne ticks the wings progressively take
        // over the weight from the wheels.  This small decaying lift bridge
        // prevents a one-tick fall back onto the runway at rotation speed.
        double rotationLift = (1F - takeoffBlend) * clamp((speed - 0.44F) / 0.16F, 0F, 1F) * 0.035F;
        Vec3 motion = new Vec3(
                nose.x * speed * TRAVEL_SPEED_MULTIPLIER,
                nose.y * speed * TRAVEL_SPEED_MULTIPLIER - gravity + rotationLift,
                nose.z * speed * TRAVEL_SPEED_MULTIPLIER);
        setYRot(headingDegrees(orientation));
        AABB attitudeBox = makeFuselageBoundingBox(orientation);
        if (moveEntity && !level().noBlockCollision(this, attitudeBox)) {
            // Rotation begins with deliberately reduced pitch authority.  Do
            // not require that first smoothed frame to have already reached
            // the old 1.15-degree nose angle: doing so rejected the attitude
            // box and zeroed taxi motion every tick while KP5 was held.
            boolean cleanTakeoff = stabilator > 0.15F && speed >= 0.50F && aircraftUp.y > 0.70F;
            if (cleanTakeoff && raiseUntilFuselageClear(orientation, 0.125)) {
                attitudeBox = makeFuselageBoundingBox(orientation);
            } else {
                airborne = false;
                takeoffBlend = 0F;
                orientation = levelOrientation(headingDegrees(orientation));
                speed = Math.min(speed, 0.48F);
                setDeltaMovement(Vec3.ZERO);
                setYRot(headingDegrees(orientation));
                refreshFuselageBoundingBox(orientation);
                setSpeedState(speed, localState); setOrientationState(orientation, localState);
                return;
            }
        }
        setBoundingBox(attitudeBox);
        if (moveEntity) {
            setDeltaMovement(motion);
            Vec3 actualMotion = moveWithFuselageAnchor(motion, orientation);
            recordClientBlockImpact(motion, actualMotion);
            setDeltaMovement(actualMotion);
            if (onGround() && (motion.y <= 0.02 || aircraftUp.y < 0.55F)) {
                if (!level().isClientSide && isOutsideSafeLandingAttitude(orientation)) {
                    crashAircraft();
                    return;
                }
                airborne = false;
                takeoffBlend = 0F;
                orientation = levelOrientation(headingDegrees(orientation));
                speed = Math.min(speed, 0.48F);
                setDeltaMovement(Vec3.ZERO);
                setYRot(headingDegrees(orientation));
                refreshFuselageBoundingBox(orientation);
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        setSpeedState(speed, localState); setOrientationState(orientation, localState);
    }

    /**
     * Detects block impacts where collision resolution removed a meaningful
     * portion of motion. A normal shallow runway touchdown is excluded unless
     * its vertical component itself is a severe impact.
     */
    private void recordClientBlockImpact(Vec3 requested, Vec3 actual) {
        if (!level().isClientSide || requested.length() <= CRASH_SPEED_BLOCKS_PER_TICK) return;
        double requestedHorizontal = requested.horizontalDistance();
        double removedHorizontal = requested.subtract(actual).horizontalDistance();
        boolean horizontalImpact = requestedHorizontal > 0.05D
                && removedHorizontal > requestedHorizontal * 0.30D;
        boolean verticalImpact = Math.abs(requested.y) > 0.35D
                && Math.abs(actual.y) < Math.abs(requested.y) * 0.70D;
        if (horizontalImpact || verticalImpact) clientHighSpeedBlockImpact = true;
    }

    public boolean consumeClientHighSpeedBlockImpact() {
        boolean impact = clientHighSpeedBlockImpact;
        clientHighSpeedBlockImpact = false;
        return impact;
    }

    public boolean consumeClientUnsafeLandingAttitude() {
        boolean unsafe = clientUnsafeLandingAttitude;
        clientUnsafeLandingAttitude = false;
        return unsafe;
    }

    private static boolean isOutsideSafeLandingAttitude(Quaternionf orientation) {
        Vector3f nose = forward(orientation);
        Vector3f aircraftRight = transform(new Quaternionf(orientation),
                new Vector3f(1, 0, 0)).normalize();
        Vector3f aircraftUp = up(orientation);
        double pitchDegrees = Math.toDegrees(Math.asin(clamp(nose.y, -1.0F, 1.0F)));
        double rollDegrees = Math.toDegrees(Math.atan2(aircraftRight.y, aircraftUp.y));
        return Math.abs(pitchDegrees) > SAFE_LANDING_ANGLE_DEGREES
                || Math.abs(rollDegrees) > SAFE_LANDING_ANGLE_DEGREES;
    }

    private boolean checkCrashConditions() {
        if (level().isClientSide || isRemoved()) return false;
        boolean touchedDown = !previousPilotReportsGrounded && pilotReportsGrounded;
        previousPilotReportsGrounded = pilotReportsGrounded;
        boolean serverSurfaceContact = pilotReportsGrounded || onGround() || isFuselageTouchingSurface();
        boolean badLandingAttitude = pilotReportsUnsafeLandingAttitude
                || (touchedDown && isOutsideSafeLandingAttitude(getSyncedOrientation()))
                || (serverSurfaceContact && (airborne || Math.abs(getSpeed()) > 0.05F)
                && isOutsideSafeLandingAttitude(getSyncedOrientation()));
        // The event is created only when requested motion exceeded 20 m/s.
        // Do not re-check the following server frame's SPEED: touchdown and
        // collision resolution may already have reduced that synchronized
        // value even though the high-speed impact has just happened.
        boolean highSpeedImpact = pilotReportsHighSpeedBlockImpact;
        pilotReportsHighSpeedBlockImpact = false;
        pilotReportsUnsafeLandingAttitude = false;
        if (!badLandingAttitude && !highSpeedImpact) return false;
        crashAircraft();
        return true;
    }

    private void crashAircraft() {
        if (level().isClientSide || isRemoved()) return;
        forcePassengerRemoval = true;
        try {
            ejectPassengers();
        } finally {
            forcePassengerRemoval = false;
        }
        level().explode(this, getX(), getY() + 1.0D, getZ(),
                CRASH_EXPLOSION_POWER, Level.ExplosionInteraction.MOB);
        discard();
    }

    /**
     * Euler heading is undefined for a perfectly vertical nose. Previously a
     * body-axis pitch step could cross that pole and the horizontal nose
     * projection changed sign, presenting as an instantaneous 180-degree yaw.
     * Taper pitch authority near the pole and reject only the residual step
     * that would cross it. Inputs that move away from vertical remain free.
     */
    private static Quaternionf applyPitchWithoutVerticalFlip(Quaternionf orientation, float requestedRadians) {
        if (Math.abs(requestedRadians) < 1.0E-7F) return orientation;
        Vector3f beforeNose = forward(orientation);
        Quaternionf fullCandidate = new Quaternionf(orientation).rotateX(requestedRadians).normalize();
        Vector3f fullNose = forward(fullCandidate);
        float beforeVertical = Math.abs(beforeNose.y);
        float afterVertical = Math.abs(fullNose.y);
        if (afterVertical <= beforeVertical) return fullCandidate;

        float authority = clamp((MAX_VERTICAL_NOSE - beforeVertical)
                / Math.max(1.0E-5F, MAX_VERTICAL_NOSE - PITCH_TAPER_START), 0F, 1F);
        Quaternionf tapered = new Quaternionf(orientation)
                .rotateX(requestedRadians * authority).normalize();
        return Math.abs(forward(tapered).y) <= MAX_VERTICAL_NOSE
                ? tapered : orientation;
    }

    /**
     * Boat-style collision eligibility plus Ender-Dragon-style active impact.
     * Minecraft entity AABBs do not physically block other entities like
     * blocks do, so the active push is what prevents mobs from remaining
     * inside or being ghosted through by the moving fuselage.
     */
    private void knockBackIntersectingEntities() {
        if (level().isClientSide) return;
        // Detect a shell ahead of actual overlap. Waiting until two AABBs are
        // already embedded let vanilla reciprocal pushing pin a head-on target
        // against the nose, while glancing impacts happened to escape sideways.
        AABB impactBox = getBoundingBox().inflate(0.85D, 0.35D, 0.85D);
        float travelSpeed = Math.abs(getSpeed()) * TRAVEL_SPEED_MULTIPLIER;
        if (travelSpeed < 0.05F) return;
        double strength = clamp(0.65F + travelSpeed * 0.85F, 0.65F, 3.25F);
        Vector3f nose = forward(getSyncedOrientation());
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, impactBox,
                entity -> entity.isAlive() && !entity.isSpectator()
                        && !isPassengerOfSameVehicle(entity))) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double horizontalLength = Math.sqrt(dx * dx + dz * dz);
            if (horizontalLength < 0.10D) {
                dx = nose.x;
                dz = nose.z;
                horizontalLength = Math.max(0.10D, Math.sqrt(dx * dx + dz * dz));
            }
            double radialX = dx / horizontalLength;
            double radialZ = dz / horizontalLength;
            double forwardWeight = travelSpeed > 0.08F ? 0.38D : 0.0D;
            target.push(
                    (radialX + nose.x * forwardWeight) * strength,
                    0.28D + strength * 0.22D,
                    (radialZ + nose.z * forwardWeight) * strength);
            // Ten health points equals five hearts. LivingEntity's standard
            // hurt cooldown prevents a single continuous contact from dealing
            // this full amount again on every server tick.
            target.hurt(damageSources().generic(), 10.0F);
        }
    }

    private boolean raiseUntilFuselageClear(Quaternionf orientation, double maximumRise) {
        for (double rise = 1.0 / 16.0; rise <= maximumRise + 1.0E-6; rise += 1.0 / 16.0) {
            AABB raised = makeFuselageBoundingBox(orientation).move(0, rise, 0);
            if (level().noBlockCollision(this, raised)) {
                setPos(getX(), getY() + rise, getZ());
                setBoundingBox(makeFuselageBoundingBox(orientation));
                return true;
            }
        }
        return false;
    }

    private Vec3 moveOnGround(Vec3 horizontal, Quaternionf orientation) {
        Vec3 before = position();
        double rise = 0.0;
        if (!level().noBlockCollision(this, getBoundingBox().move(horizontal))) {
            double pixel = 1.0 / 16.0;
            if (!level().noBlockCollision(this, getBoundingBox().move(horizontal.x, pixel, horizontal.z))) return Vec3.ZERO;
            rise = pixel;
        }
        setPos(getX() + horizontal.x, getY() + rise, getZ() + horizontal.z);
        refreshFuselageBoundingBox(orientation);
        // Resolve only the vertical component through vanilla collision.  This
        // keeps the wheels on the surface without allowing a combined downward
        // vector to cancel the requested horizontal taxi movement.
        moveWithFuselageAnchor(new Vec3(0, -0.25, 0), orientation);
        return position().subtract(before);
    }

    /**
     * Vanilla Entity.move already updates the logical position by the exact
     * collision-resolved motion. Its internal setPos call temporarily rebuilds
     * this entity's box from yaw only, though, so reapply the full attitude box
     * after movement. Never infer motion from AABB minima: a pitched box and a
     * level box have different minima even when the entity has not moved.
     */
    private Vec3 moveWithFuselageAnchor(Vec3 requestedMotion, Quaternionf orientation) {
        Vec3 anchorBefore = position();
        move(MoverType.SELF, requestedMotion);
        Vec3 actualMotion = position().subtract(anchorBefore);
        setBoundingBox(makeFuselageBoundingBox(orientation));
        return actualMotion;
    }

    private void updateWeaponsAndGear() {
        if (pressed(ENGINE) && !wasPressed(ENGINE) && getControllingPassenger() != null) {
            if (!isEngineRunning()) {
                entityData.set(ENGINE_RUNNING, true);
            } else if (isFlightDisabled() || Math.abs(getSpeed()) < 0.001F) {
                stopEngineImmediately();
            }
        }
        if (!isEngineRunning()) {
            entityData.set(LOCK_TARGET, -1);
            entityData.set(LOCK_PROGRESS, 0);
            return;
        }
        if (pressed(GEAR) && !wasPressed(GEAR)) {
            // Lowering is always permitted, including an emergency extension.
            // Retraction is inhibited until the aircraft has actually left
            // the ground so taxiing cannot hide the landing gear.
            if (gearRetracted) gearRetracted = false;
            else if (airborne) gearRetracted = true;
        }
        entityData.set(GEAR_PROGRESS, approach(getGearProgress(), gearRetracted ? 1F : 0F, 0.035F));
        if (fireCooldown > 0) fireCooldown--;
        if (pressed(FIRE) && fireCooldown == 0) {
            fireMissile(); fireCooldown = 8;
        }
    }

    private void stopEngineImmediately() {
        entityData.set(ENGINE_RUNNING, false);
        entityData.set(SPEED, 0F);
        entityData.set(THROTTLE, 0F);
        entityData.set(RUDDER, 0F);
        entityData.set(STABILATOR, 0F);
        entityData.set(AILERON, 0F);
        entityData.set(STALLED, false);
        controls &= ENGINE;
        requestedTarget = -1;
        setDeltaMovement(Vec3.ZERO);
    }

    private void checkGearUpGroundDamage() {
        if (isFlightDisabled() || !gearCollisionRetracted) return;
        // The locally controlled vehicle is the side that actually resolves
        // movement collision, just like a vanilla Boat. Trust its explicit
        // ground-contact bit while occupied; for autonomous aircraft use the
        // server's own collision state/probe.
        boolean surfaceContact = getControllingPassenger() != null
                ? pilotReportsGrounded
                : onGround() || isFuselageTouchingSurface();
        if (surfaceContact) disableAfterGearUpLanding();
    }

    /**
     * Checks a thin layer immediately below the active fuselage volume. This
     * works for positions received through the vanilla vehicle packet as well
     * as for server-simulated gliding, without relying on a client-only wheel
     * collision flag.
     */
    private boolean isFuselageTouchingSurface() {
        AABB probe = makeFuselageBoundingBox(getSyncedOrientation()).move(0, -0.25D, 0);
        return !level().noBlockCollision(this, probe);
    }

    private void disableAfterGearUpLanding() {
        if (isFlightDisabled()) return;
        entityData.set(FLIGHT_DISABLED, true);
        controls = 0;
        requestedTarget = -1;
        airborne = false;
        takeoffBlend = 0F;
        entityData.set(THROTTLE, 0F);
        entityData.set(RUDDER, 0F);
        entityData.set(STABILATOR, 0F);
        entityData.set(AILERON, 0F);
        Quaternionf level = levelOrientation(headingDegrees(getSyncedOrientation()));
        setOrientation(level);
        setYRot(headingDegrees(level));
        // Preserve impact momentum. The locally controlling client continues
        // the ground roll and applies DISABLED_GROUND_BRAKE on following ticks.
        refreshFuselageBoundingBox(level);
        // The collision that detected the landing belonged to the aircraft's
        // pitched/rolled AABB envelope. Once the damaged aircraft is forced
        // level, that envelope becomes shorter and may no longer touch the
        // runway. Explicitly lower the level, gear-up fuselage until its new
        // collision volume rests on the first solid surface below it.
        disabledSettleCooldown = settleLevelFuselageToGround(level) ? 0 : 20;
    }

    private void updateDisabledGroundBraking(boolean moveEntity, boolean localState) {
        controls = 0;
        requestedTarget = -1;
        airborne = false;
        takeoffBlend = 0F;

        Quaternionf levelOrientation = levelOrientation(headingDegrees(
                localState ? localOrientation : getSyncedOrientation()));
        float speed = localState ? localSpeed : entityData.get(SPEED);
        speed = approach(speed, 0F, DISABLED_GROUND_BRAKE);
        if (Math.abs(speed) < 0.001F) speed = 0F;

        setThrottleState(0F, localState);
        setControlState(0F, 0F, 0F, localState);
        setOrientationState(levelOrientation, localState);
        setYRot(headingDegrees(levelOrientation));
        refreshFuselageBoundingBox(levelOrientation);

        if (!level().isClientSide) {
            if (isLevelFuselageGrounded(levelOrientation)) {
                disabledSettleCooldown = 0;
            } else if (disabledSettleCooldown-- <= 0) {
                disabledSettleCooldown = settleLevelFuselageToGround(levelOrientation) ? 0 : 20;
            }
        }

        if (moveEntity) {
            Vector3f horizontal = forward(levelOrientation);
            horizontal.y = 0F;
            horizontal.normalize();
            Vec3 requested = new Vec3(
                    horizontal.x * speed * TRAVEL_SPEED_MULTIPLIER,
                    0,
                    horizontal.z * speed * TRAVEL_SPEED_MULTIPLIER);
            Vec3 actual = moveOnGround(requested, levelOrientation);
            if (requested.horizontalDistanceSqr() > 1.0E-8
                    && actual.horizontalDistanceSqr() < requested.horizontalDistanceSqr() * 0.05D) {
                speed = approach(speed, 0F, DISABLED_GROUND_BRAKE * 2.0F);
            }
            setDeltaMovement(actual);
        }
        setSpeedState(speed, localState);
    }

    private void spawnEngineEffects() {
        float power = Math.max(0F, getThrottle());
        boolean engineRunning = isEngineRunning();
        if (!engineRunning) return;
        boolean moving = Math.abs(getSpeed()) >= 0.04F
                || getDeltaMovement().horizontalDistanceSqr() >= 0.0025D;
        boolean reversing = getSpeed() < -0.01F;
        // Particles are independent world objects. While reversing, inherit the
        // aircraft velocity so their motion relative to the nozzle remains the
        // same rearward exhaust motion used during forward travel.
        Vec3 reverseInheritance = reversing ? getDeltaMovement() : Vec3.ZERO;
        Quaternionf attitude = getOrientation();
        Vector3f trail = transform(new Quaternionf(attitude), new Vector3f(0, 0, 1)).normalize();
        Vector3f right = transform(new Quaternionf(attitude), new Vector3f(1, 0, 0)).normalize();
        Vector3f aircraftUp = transform(new Quaternionf(attitude), new Vector3f(0, 1, 0)).normalize();
        // Exhaust centres in aircraft-local block coordinates. Visual model
        // offsets are included so particles remain attached when users tune
        // collision/model alignment in mig29-common.toml.
        boolean gearUp = getGearProgress() >= Mig29Config.GEAR_HIDE_PROGRESS.getDefault();
        float offsetX = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_X : Mig29Config.MODEL_OFFSET_X).getDefault().floatValue();
        float offsetY = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_Y : Mig29Config.MODEL_OFFSET_Y).getDefault().floatValue();
        float offsetZ = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_Z : Mig29Config.MODEL_OFFSET_Z).getDefault().floatValue();
        float effectX = Mig29Config.ENGINE_EFFECT_OFFSET_X.getDefault().floatValue();
        float effectY = Mig29Config.ENGINE_EFFECT_OFFSET_Y.getDefault().floatValue();
        float effectZ = Mig29Config.ENGINE_EFFECT_OFFSET_Z.getDefault().floatValue();
        float halfSpacing = Mig29Config.ENGINE_EFFECT_HALF_SPACING.getDefault().floatValue();
        for (float engineX : new float[]{-halfSpacing, halfSpacing}) {
            Vector3f nozzle = transform(new Quaternionf(attitude),
                    new Vector3f(engineX + offsetX + effectX,
                            1.58F + offsetY + effectY - ATTITUDE_PIVOT_Y,
                            8.10F + offsetZ + effectZ));
            nozzle.y += ATTITUDE_PIVOT_Y;
            double x = getX() + nozzle.x;
            double y = getY() + nozzle.y;
            double z = getZ() + nozzle.z;
            if (moving) {
                double velocity = 0.08D + power * 0.12D;
                // Twice the former spread, but a deliberately short three-tick
                // lifetime prevents the flames from drawing a long exhaust tail.
                for (int flame = 0; flame < 3; flame++) {
                    double sideScatter = random.nextGaussian() * 0.090D;
                    double upScatter = random.nextGaussian() * 0.090D;
                    double spawnSide = random.nextGaussian() * 0.150D;
                    double spawnUp = random.nextGaussian() * 0.150D;
                    ClientParticleEffects.spawnShortFlame(
                            x + right.x * spawnSide + aircraftUp.x * spawnUp,
                            y + right.y * spawnSide + aircraftUp.y * spawnUp,
                            z + right.z * spawnSide + aircraftUp.z * spawnUp,
                            reverseInheritance.x + trail.x * velocity + right.x * sideScatter + aircraftUp.x * upScatter,
                            reverseInheritance.y + trail.y * velocity + right.y * sideScatter + aircraftUp.y * upScatter,
                            reverseInheritance.z + trail.z * velocity + right.z * sideScatter + aircraftUp.z * upScatter);
                }
            }
            // At rest there is no flame at all: only dark exhaust smoke.
            // Reverse uses flame only, with no small or large smoke particles.
            if (moving && !reversing) {
                level().addParticle(ParticleTypes.SMOKE, x, y, z,
                        trail.x * 0.075D, trail.y * 0.075D + 0.008D, trail.z * 0.075D);
            }
            if (!reversing && tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.LARGE_SMOKE, x, y, z,
                        trail.x * (moving ? 0.055D : 0.018D),
                        trail.y * (moving ? 0.055D : 0.018D) + 0.012D,
                        trail.z * (moving ? 0.055D : 0.018D));
            }
        }
    }

    private boolean isLevelFuselageGrounded(Quaternionf levelOrientation) {
        return !level().noBlockCollision(this,
                makeFuselageBoundingBox(levelOrientation).move(0, -1.0D / 64.0D, 0));
    }

    /**
     * Finds the maximum clear vertical descent without using Entity.move.
     * Vanilla movement recentres an entity from the AABB minimum Y, which is
     * incorrect for this configurable box whose bottom may be offset above
     * the entity origin. The explicit position update preserves that offset.
     */
    private boolean settleLevelFuselageToGround(Quaternionf levelOrientation) {
        AABB start = makeFuselageBoundingBox(levelOrientation);

        // Recover gracefully if levelling placed the broad AABB slightly into
        // uneven terrain: first find a nearby clear position above it.
        if (!level().noBlockCollision(this, start)) {
            boolean cleared = false;
            for (double rise = 1.0D / 16.0D; rise <= 4.0D; rise += 1.0D / 16.0D) {
                if (level().noBlockCollision(this, start.move(0, rise, 0))) {
                    setPos(getX(), getY() + rise, getZ());
                    start = makeFuselageBoundingBox(levelOrientation);
                    cleared = true;
                    break;
                }
            }
            if (!cleared) return false;
        }

        double clearDrop = 0.0D;
        double blockedDrop = Double.NaN;
        for (double drop = 0.25D; drop <= 16.0D; drop += 0.25D) {
            if (!level().noBlockCollision(this, start.move(0, -drop, 0))) {
                blockedDrop = drop;
                break;
            }
            clearDrop = drop;
        }
        if (Double.isNaN(blockedDrop)) return false;

        // Refine the final quarter block so F3+B shows the collision volume
        // actually touching the surface instead of hovering visibly above it.
        double low = clearDrop;
        double high = blockedDrop;
        for (int iteration = 0; iteration < 12; iteration++) {
            double middle = (low + high) * 0.5D;
            if (level().noBlockCollision(this, start.move(0, -middle, 0))) low = middle;
            else high = middle;
        }
        if (low > 1.0E-5D) setPos(getX(), getY() - low, getZ());
        setBoundingBox(makeFuselageBoundingBox(levelOrientation));
        return true;
    }

    private void updateTargetLock() {
        Entity target = requestedTarget < 0 ? null : level().getEntity(requestedTarget);
        if (!validTarget(target)) {
            entityData.set(LOCK_TARGET, -1); entityData.set(LOCK_PROGRESS, 0); return;
        }
        if (getLockTargetId() == target.getId()) entityData.set(LOCK_PROGRESS, Math.min(20, getLockProgress() + 1));
        else { entityData.set(LOCK_TARGET, target.getId()); entityData.set(LOCK_PROGRESS, 1); }
    }

    private boolean validTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || !(living instanceof Enemy) || !living.isAlive()) return false;
        return isWithinMissileLockEnvelope(target);
    }

    /**
     * A dynamic no-lock envelope derived from the missile's 100 m/s speed and
     * finite steering rate. Targets near the nose may be acquired at ten
     * blocks, while targets near the edge of the forward cone require more
     * room for the missile to turn onto the intercept course.
     */
    public boolean isWithinMissileLockEnvelope(Entity target) {
        double distance = distanceTo(target);
        if (distance > MAX_MISSILE_LOCK_DISTANCE) return false;
        Vector3f nose = forward(getOrientation());
        Vec3 to = target.getEyePosition().subtract(position()).normalize();
        double alignment = nose.x * to.x + nose.y * to.y + nose.z * to.z;
        if (alignment < MISSILE_LOCK_CONE_DOT) return false;
        double angleDegrees = Math.toDegrees(Math.acos(clamp((float)alignment, -1.0F, 1.0F)));
        double requiredDistance = BASE_MISSILE_LOCK_DISTANCE + angleDegrees * 0.8D;
        return distance >= requiredDistance;
    }

    private void fireMissile() {
        int mask = getMissileMask();
        if (!(level() instanceof ServerLevel server)) return;
        boolean infiniteMissiles = server.getGameRules().getBoolean(Mig29Mod.RULE_INFINITE_MISSILES);
        if (mask == 0 && !infiniteMissiles) return;
        int station = mask == 0 ? 0 : Integer.numberOfTrailingZeros(mask);
        // Centres measured from the four actual missile batches in the final
        // runtime mesh. The older driveable-config values pre-date the user's
        // final pylon/missile repositioning and spawned projectiles ahead of
        // the visible missile, sometimes on the far side of a wing obstacle.
        float[][] points = {
                {-44.92F, 28.49306F, 102.85382F},
                {-66.16F, 28.49306F, 114.17852F},
                { 44.92F, 28.49306F, 102.85382F},
                { 66.16F, 28.49306F, 114.17852F}
        };
        Vector3f offset = modelPointToAircraftWorld(points[station]);
        MissileEntity missile = ModEntities.MISSILE.get().create(server);
        if (missile == null) return;
        missile.setPos(getX() + offset.x, getY() + offset.y, getZ() + offset.z);
        Entity target = getLockProgress() >= 20 ? level().getEntity(getLockTargetId()) : null;
        missile.launch(this, forward(getOrientation()), target);
        server.addFreshEntity(missile);
        if (!infiniteMissiles) entityData.set(MISSILES, mask & ~(1 << station));
    }

    private Vector3f modelPointToAircraftWorld(float[] point) {
        boolean gearUp = getGearProgress() >= Mig29Config.GEAR_HIDE_PROGRESS.getDefault().floatValue();
        float offsetX = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_X : Mig29Config.MODEL_OFFSET_X).getDefault().floatValue();
        float offsetY = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_Y : Mig29Config.MODEL_OFFSET_Y).getDefault().floatValue();
        float offsetZ = (gearUp ? Mig29Config.MODEL_OFFSET_GEAR_UP_Z : Mig29Config.MODEL_OFFSET_Z).getDefault().floatValue();
        Vector3f local = new Vector3f(
                point[0] / 16.0F + offsetX,
                point[1] / 16.0F + offsetY - ATTITUDE_PIVOT_Y,
                point[2] / 16.0F + offsetZ);
        transform(getOrientation(), local);
        local.y += ATTITUDE_PIVOT_Y;
        return local;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isWaterDisabled()) {
            return InteractionResult.FAIL;
        }
        if (player.getItemInHand(hand).is(ModItems.MISSILE.get())) {
            if (!level().isClientSide) reloadOneMissile(player, hand);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!level().isClientSide && !player.isSecondaryUseActive()) {
            player.setYRot(getYRot());
            player.setYHeadRot(getYRot());
            player.setXRot(-8F);
            player.startRiding(this, true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void reloadOneMissile(Player player, InteractionHand hand) {
        int mask = getMissileMask() & 15;
        if (mask == 15) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.missiles_full"), true);
            return;
        }
        for (int station = 0; station < 4; station++) {
            int bit = 1 << station;
            if ((mask & bit) != 0) continue;
            int reloaded = mask | bit;
            entityData.set(MISSILES, reloaded);
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            player.displayClientMessage(Component.translatable(
                "message.deathwithwings.missile_reloaded", Integer.bitCount(reloaded), 4), true);
            return;
        }
    }

    @Override public InteractionResult interactAt(Player player, Vec3 location, InteractionHand hand) {
        return interact(player, hand);
    }

    @Override public boolean isPickable() { return !isWaterDisabled(); }
    @Override public boolean canBeCollidedWith() { return !isWaterDisabled(); }
    // Living entities must not transfer their tiny reciprocal push into a
    // multi-ton aircraft. The server-side impact pass above is deliberately
    // one-way and remains responsible for ejecting them from the fuselage.
    @Override public boolean isPushable() { return false; }
    @Override public boolean canCollideWith(Entity other) {
        return false;
    }

    @Override
    public void push(Entity other) {
        // Intentionally ignore reciprocal vanilla entity pushes. Block
        // collision and our active living-entity impact are handled elsewhere.
    }

    @Override protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty(); }
    @Override
    protected void removePassenger(Entity passenger) {
        boolean emergencyRemoval = forcePassengerRemoval || passenger.isRemoved()
                || passenger instanceof LivingEntity living && !living.isAlive();
        // Only the authoritative server may veto a voluntary dismount while
        // the engine is running.  ClientboundSetPassengersPacket removes the
        // local rider by calling this same method; rejecting that call on the
        // client (where ENGINE_RUNNING can still be one metadata packet old)
        // leaves LocalPlayer attached to a server-ejected aircraft.  The old
        // plane then remains the locally controlled root vehicle, so its
        // sinking packets are ignored and the client keeps sending vehicle
        // movement instead of ordinary player movement until the entity is
        // unloaded and loaded again.
        if (!level().isClientSide && !emergencyRemoval && passenger == getControllingPassenger()
                && isEngineRunning()) return;
        super.removePassenger(passenger);
        if (getPassengers().isEmpty()) {
            stopEngineImmediately();
            // Do the codec handoff in the exact local dismount call rather
            // than waiting for the next entity tick. A server movement packet
            // can be handled between those two moments.
            if (level().isClientSide && localFlightStateReady) {
                resetClientOwnershipHistory();
                localFlightStateReady = false;
            }
        }
    }
    @Override public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity living ? living : null;
    }
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // Report the cockpit through vanilla's passenger attachment API. The
        // base Entity.positionRider implementation then subtracts the rider's
        // VEHICLE attachment point, keeping the yellow debug marker and the
        // player's actual AABB on the same seat just like a Boat.
        float seatY = 32.0F / 16F;
        Vector3f seat = transform(getOrientation(),
                new Vector3f(0, seatY - ATTITUDE_PIVOT_Y, 0));
        return new Vec3(seat.x, ATTITUDE_PIVOT_Y + seat.y, seat.z);
    }
    @Override public float maxUpStep() { return 1F / 16F; }
    @Override protected boolean canRide(Entity entity) { return true; }

    private boolean pressed(int bit) { return (controls & bit) != 0; }
    private boolean wasPressed(int bit) { return (previousControls & bit) != 0; }
    private float axis(int positive, int negative) { return (pressed(positive) ? 1F : 0F) - (pressed(negative) ? 1F : 0F); }
    private static float approach(float value, float target, float amount) {
        return value < target ? Math.min(target, value + amount) : Math.max(target, value - amount);
    }
    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
    private static float headingDegrees(Quaternionf orientation) {
        Vector3f nose = forward(orientation);
        return (float)Math.toDegrees(Math.atan2(-nose.x, nose.z));
    }
    private static Quaternionf levelOrientation(float headingDegrees) {
        return new Quaternionf().rotationY((float)Math.PI - (float)Math.toRadians(headingDegrees));
    }
    private static Vector3f forward(Quaternionf q) { return transform(q, new Vector3f(0, 0, -1)).normalize(); }
    private static Vector3f up(Quaternionf q) { return transform(q, new Vector3f(0, 1, 0)).normalize(); }
    private static Vector3f transform(Quaternionf q, Vector3f vector) { return q.transform(vector); }

    private void ensureLocalFlightState() {
        if (localFlightStateReady) return;
        localOrientation = getSyncedOrientation();
        localSpeed = entityData.get(SPEED);
        localThrottle = entityData.get(THROTTLE);
        localRudder = entityData.get(RUDDER);
        localStabilator = entityData.get(STABILATOR);
        localAileron = entityData.get(AILERON);
        localStalled = entityData.get(STALLED);
        previousOrientation.set(localOrientation);
        localFlightStateReady = true;
    }

    private boolean usesLocalFlightState() {
        return level().isClientSide && localFlightStateReady
                && isControlledByLocalInstance() && getControllingPassenger() != null;
    }

    private Quaternionf getSyncedOrientation() {
        return new Quaternionf(entityData.get(QX), entityData.get(QY), entityData.get(QZ), entityData.get(QW));
    }

    private void setThrottleState(float value, boolean localState) {
        if (localState) localThrottle = value;
        else entityData.set(THROTTLE, value);
    }

    private void setSpeedState(float value, boolean localState) {
        if (localState) localSpeed = value;
        else entityData.set(SPEED, value);
    }

    private void setControlState(float rudder, float stabilator, float aileron, boolean localState) {
        if (localState) {
            localRudder = rudder;
            localStabilator = stabilator;
            localAileron = aileron;
        } else {
            entityData.set(RUDDER, rudder);
            entityData.set(STABILATOR, stabilator);
            entityData.set(AILERON, aileron);
        }
    }

    private void setOrientationState(Quaternionf orientation, boolean localState) {
        if (localState) localOrientation = new Quaternionf(orientation).normalize();
        else setOrientation(orientation);
    }

    private void setStalledState(boolean value, boolean localState) {
        if (localState) localStalled = value;
        else entityData.set(STALLED, value);
    }

    public Quaternionf getOrientation() {
        return usesLocalFlightState() ? new Quaternionf(localOrientation) : getSyncedOrientation();
    }
    public Quaternionf getRenderOrientation(float partialTick) {
        Quaternionf current = getOrientation();
        return new Quaternionf(previousOrientation)
                .slerp(current, clamp(partialTick, 0F, 1F))
                .normalize();
    }
    private void setOrientation(Quaternionf q) { entityData.set(QX,q.x); entityData.set(QY,q.y); entityData.set(QZ,q.z); entityData.set(QW,q.w); }
    public float getSpeed() { return usesLocalFlightState() ? localSpeed : entityData.get(SPEED); }
    public float getThrottle() { return usesLocalFlightState() ? localThrottle : entityData.get(THROTTLE); }
    public boolean isAirborne() { return airborne; }
    public float getRudder() { return usesLocalFlightState() ? localRudder : entityData.get(RUDDER); }
    public float getStabilator() { return usesLocalFlightState() ? localStabilator : entityData.get(STABILATOR); }
    public float getAileron() { return usesLocalFlightState() ? localAileron : entityData.get(AILERON); }
    public float getGearProgress() { return entityData.get(GEAR_PROGRESS); }
    public int getMissileMask() { return entityData.get(MISSILES); }
    public int getLockTargetId() { return entityData.get(LOCK_TARGET); }
    public int getLockProgress() { return entityData.get(LOCK_PROGRESS); }
    public boolean isFlightDisabled() { return entityData.get(FLIGHT_DISABLED); }
    public boolean isWaterDisabled() { return entityData.get(WATER_DISABLED); }
    public boolean isEngineRunning() { return entityData.get(ENGINE_RUNNING); }
    public boolean isStalled() { return usesLocalFlightState() ? localStalled : entityData.get(STALLED); }
    public float gear(float partial) { return previousGear + (getGearProgress()-previousGear)*partial; }
    public float rudder(float partial) { return previousRudder + (getRudder()-previousRudder)*partial; }
    public float stabilator(float partial) { return previousStabilator + (getStabilator()-previousStabilator)*partial; }
    public float aileron(float partial) { return previousAileron + (getAileron()-previousAileron)*partial; }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(SPEED, tag.getFloat("Speed")); entityData.set(THROTTLE, tag.getFloat("Throttle"));
        entityData.set(MISSILES, tag.contains("Missiles") ? tag.getInt("Missiles") : 15);
        gearRetracted = tag.getBoolean("GearRetracted"); entityData.set(GEAR_PROGRESS, gearRetracted ? 1F : 0F);
        airborne = tag.getBoolean("Airborne");
        entityData.set(FLIGHT_DISABLED, tag.getBoolean("FlightDisabled"));
        entityData.set(WATER_DISABLED, tag.getBoolean("WaterDisabled"));
        gearCollisionRetracted = getGearProgress() >= Mig29Config.GEAR_HIDE_PROGRESS.getDefault();
        if (tag.contains("Qw")) setOrientation(new Quaternionf(tag.getFloat("Qx"),tag.getFloat("Qy"),tag.getFloat("Qz"),tag.getFloat("Qw")).normalize());
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Speed",getSpeed()); tag.putFloat("Throttle",getThrottle()); tag.putInt("Missiles",getMissileMask());
        tag.putBoolean("GearRetracted",gearRetracted); Quaternionf q=getOrientation();
        tag.putBoolean("Airborne",airborne);
        tag.putBoolean("FlightDisabled",isFlightDisabled());
        tag.putBoolean("WaterDisabled",isWaterDisabled());
        tag.putFloat("Qx",q.x); tag.putFloat("Qy",q.y); tag.putFloat("Qz",q.z); tag.putFloat("Qw",q.w);
    }

    private void disableFromWater() {
        entityData.set(WATER_DISABLED, true);
        entityData.set(FLIGHT_DISABLED, true);
        stopEngineImmediately();
        controls = 0;
        previousControls = 0;
        requestedTarget = -1;
        airborne = false;
        takeoffBlend = 0F;
        Quaternionf level = levelOrientation(headingDegrees(getSyncedOrientation()));
        setOrientation(level);
        setYRot(headingDegrees(level));
        forcePassengerRemoval = true;
        ejectPassengers();
        forcePassengerRemoval = false;
        refreshFuselageBoundingBox(level);
        setNoGravity(false);
        setDeltaMovement(0.0D, -0.08D, 0.0D);
    }

    private void tickWaterDisabled() {
        controls = 0;
        requestedTarget = -1;
        airborne = false;
        fallDistance = 0.0F;
        setNoGravity(false);
        Quaternionf level = levelOrientation(headingDegrees(getSyncedOrientation()));
        setOrientation(level);
        setYRot(headingDegrees(level));
        refreshFuselageBoundingBox(level);
        // A stale onGround flag may survive the exact tick in which the aircraft
        // enters water. Only actual solid geometry below is allowed to stop the wreck.
        if (!level().noCollision(this, getBoundingBox().move(0.0D, -0.08D, 0.0D))) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 current = getDeltaMovement();
        double nextY = Math.max(-0.24D, Math.min(current.y, -0.08D) - 0.018D);
        Vec3 next = new Vec3(current.x * 0.25D, nextY, current.z * 0.25D);
        setDeltaMovement(next);
        moveWithFuselageAnchor(next, level);
    }
}
