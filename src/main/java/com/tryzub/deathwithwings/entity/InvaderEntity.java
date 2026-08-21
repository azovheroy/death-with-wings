package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.ModGameRules;
import com.tryzub.deathwithwings.advancement.ModAdvancements;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.sound.ModSounds;
import com.tryzub.deathwithwings.world.InvaderSpawnUnlockData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

public class InvaderEntity extends PathfinderMob implements Enemy {
    private static final int STARTING_AMMO = 30;
    private static final double SEARCH_RANGE = 20.0D;
    private static final double SHOOT_RANGE_SQUARED = SEARCH_RANGE * SEARCH_RANGE;
    private static final double MIN_GUN_DISTANCE = 2.0D;
    private static final double MIN_GUN_DISTANCE_SQUARED = MIN_GUN_DISTANCE * MIN_GUN_DISTANCE;
    private static final double AIM_RANGE = 16.0D;
    private static final double AIM_RANGE_SQUARED = AIM_RANGE * AIM_RANGE;
    private static final double AIM_EXIT_RANGE = 18.0D;
    private static final double AIM_EXIT_RANGE_SQUARED = AIM_EXIT_RANGE * AIM_EXIT_RANGE;
    private static final float MAX_GUN_LINE_PITCH = 48.0F;
    private static final float MAX_GUN_LINE_YAW_ERROR = 10.0F;
    private static final float GUN_DAMAGE = 2.5F;
    private static final EntityDataAccessor<Integer> AK_AMMO =
            SynchedEntityData.defineId(InvaderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DESERTER =
            SynchedEntityData.defineId(InvaderEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> GUN_AIM_PITCH =
            SynchedEntityData.defineId(InvaderEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DESERTER_COMMAND =
            SynchedEntityData.defineId(InvaderEntity.class, EntityDataSerializers.INT);
    private static final EntityDimensions STANDING_DIMENSIONS =
            EntityDimensions.scalable(0.6F, 1.8F);
    private static final EntityDimensions SITTING_DIMENSIONS =
            EntityDimensions.scalable(0.6F, 1.21F);

    protected UUID deserterOwnerId;
    protected UUID revengeTargetId;
    private boolean droppedWeapon;
    private BlockPos deserterMarchTarget;
    private BlockPos deserterGuardTarget;
    private UUID ignoredCommandTargetId;

    public InvaderEntity(EntityType<? extends InvaderEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        setCanPickUpLoot(false);
        setPathfindingMalus(BlockPathTypes.DOOR_OPEN, 0.0F);
        setPathfindingMalus(BlockPathTypes.DOOR_WOOD_CLOSED, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ARMOR, 5.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, SEARCH_RANGE);
    }

    public static boolean checkInvaderSpawnRules(EntityType<InvaderEntity> type, ServerLevelAccessor level,
                                                 MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && isSpawnAllowedByProgress(level, spawnType);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType spawnType) {
        return level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && (!(level instanceof ServerLevelAccessor serverLevel)
                || isSpawnAllowedByProgress(serverLevel, spawnType));
    }

    private static boolean isSpawnAllowedByProgress(ServerLevelAccessor level, MobSpawnType spawnType) {
        if (spawnType != MobSpawnType.NATURAL && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return true;
        }
        return InvaderSpawnUnlockData.get(level.getLevel().getServer()).isUnlocked();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(AK_AMMO, STARTING_AMMO);
        entityData.define(DESERTER, false);
        entityData.define(GUN_AIM_PITCH, 0.0F);
        entityData.define(DESERTER_COMMAND, DeserterCommand.FOLLOW.id);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new OpenDoorGoal(this, true));
        goalSelector.addGoal(1, new SeekWaterWhenBurningGoal(this));
        goalSelector.addGoal(2, new SkeletonStyleGunCombatGoal(this));
        goalSelector.addGoal(3, new MarchToDeserterCommandGoal(this));
        goalSelector.addGoal(4, new ReturnToDeserterGuardPostGoal(this));
        goalSelector.addGoal(5, new FollowDeserterOwnerGoal(this));
        goalSelector.addGoal(7, new CommandAwareRandomStrollGoal(this, 0.9D));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                InvaderEntity.class,
                10,
                true,
                false,
                entity -> entity instanceof InvaderEntity invader && invader.isDeserter() != isDeserter()));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                10,
                true,
                false,
                entity -> !isDeserter()
                        && entity instanceof Player player
                        && !player.isCreative()
                        && !player.isSpectator()));
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(
                this,
                IronGolem.class,
                10,
                true,
                false,
                entity -> !isDeserter()));
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(
                this,
                Villager.class,
                10,
                true,
                false,
                entity -> !isDeserter()));
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(
                this,
                WanderingTrader.class,
                10,
                true,
                false,
                entity -> !isDeserter()));
        targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(
                this,
                Turtle.class,
                10,
                true,
                false,
                entity -> !isDeserter() && entity instanceof Turtle turtle && turtle.isBaby()));
        targetSelector.addGoal(8, new NearestAttackableTargetGoal<>(
                this,
                Mob.class,
                10,
                true,
                false,
                entity -> isDeserter() && isListedHostile(entity)));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation navigation = new GroundPathNavigation(this, level);
        navigation.setCanOpenDoors(true);
        navigation.setCanPassDoors(true);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isDeserter() ? ModSounds.DESERTER_HURT.get() : ModSounds.INVADER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isDeserter() ? ModSounds.DESERTER_DEATH.get() : ModSounds.INVADER_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState blockState) {
        playSound(isDeserter() ? ModSounds.DESERTER_STEP.get() : ModSounds.INVADER_STEP.get(),
                0.35F, 1.0F);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        ensureAkEquipped();
        setAkAmmo(STARTING_AMMO);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, SpawnGroupData spawnGroupData,
                                        CompoundTag spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData, spawnData);
        ensureAkEquipped();
        setAkAmmo(STARTING_AMMO);
        return data;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        setCanPickUpLoot(false);
        syncPassengerPose();
        if (isDeserter() && getMainHandItem().isEmpty()) {
            ensureAkEquipped();
        }
        if (getMainHandItem().is(ModItems.AK47.get())) {
            Ak47Item.setAutomatic(getMainHandItem(), isDeserter());
        }
        if (isDeserter()
                && getDeserterCommand() == DeserterCommand.MARCH
                && isIgnoredCommandTarget(getTarget())) {
            setTarget(null);
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (pose == Pose.SITTING) {
            return SITTING_DIMENSIONS;
        }
        return STANDING_DIMENSIONS;
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return pose == Pose.SITTING ? 1.01F : 1.62F;
    }

    private void syncPassengerPose() {
        if (!isAlive()) {
            return;
        }
        Pose nextPose = isPassenger() ? Pose.SITTING : Pose.STANDING;
        if (getPose() != nextPose) {
            setPose(nextPose);
            refreshDimensions();
        } else if (nextPose == Pose.SITTING && tickCount % 20 == 0) {
            refreshDimensions();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (!isDeserter() && isValidRevengeTarget(attacker)) {
            revengeTargetId = attacker.getUUID();
        } else if (attacker instanceof Player player
                && (player.isCreative() || player.isSpectator())
                && player.getUUID().equals(revengeTargetId)) {
            revengeTargetId = null;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean canHoldItem(ItemStack stack) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return isDeserter();
    }

    @Override
    protected void dropAllDeathLoot(DamageSource source) {
        if (isDeserter()) {
            super.dropAllDeathLoot(source);
        }
    }

    @Override
    public boolean shouldDropExperience() {
        return isDeserter();
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setAkAmmo(tag.contains("AkAmmo") ? tag.getInt("AkAmmo") : STARTING_AMMO);
        setDeserter(tag.contains("Deserter") ? tag.getBoolean("Deserter") : tag.getBoolean("Turncoat"));
        droppedWeapon = tag.getBoolean("DroppedWeapon");
        if (tag.contains("DeserterCommand")) {
            setDeserterCommand(DeserterCommand.byId(tag.getInt("DeserterCommand")));
        } else {
            setDeserterCommand(DeserterCommand.FOLLOW);
        }
        deserterMarchTarget = tag.contains("DeserterMarchTargetX")
                ? new BlockPos(
                tag.getInt("DeserterMarchTargetX"),
                tag.getInt("DeserterMarchTargetY"),
                tag.getInt("DeserterMarchTargetZ"))
                : null;
        deserterGuardTarget = tag.contains("DeserterGuardTargetX")
                ? new BlockPos(
                tag.getInt("DeserterGuardTargetX"),
                tag.getInt("DeserterGuardTargetY"),
                tag.getInt("DeserterGuardTargetZ"))
                : null;
        revengeTargetId = tag.hasUUID("RevengeTarget") ? tag.getUUID("RevengeTarget") : null;
        deserterOwnerId = tag.hasUUID("DeserterOwner")
                ? tag.getUUID("DeserterOwner")
                : tag.hasUUID("TurncoatOwner") ? tag.getUUID("TurncoatOwner") : null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AkAmmo", getAkAmmo());
        tag.putBoolean("Deserter", isDeserter());
        tag.putBoolean("DroppedWeapon", droppedWeapon);
        tag.putInt("DeserterCommand", getDeserterCommand().id);
        if (deserterMarchTarget != null) {
            tag.putInt("DeserterMarchTargetX", deserterMarchTarget.getX());
            tag.putInt("DeserterMarchTargetY", deserterMarchTarget.getY());
            tag.putInt("DeserterMarchTargetZ", deserterMarchTarget.getZ());
        }
        if (deserterGuardTarget != null) {
            tag.putInt("DeserterGuardTargetX", deserterGuardTarget.getX());
            tag.putInt("DeserterGuardTargetY", deserterGuardTarget.getY());
            tag.putInt("DeserterGuardTargetZ", deserterGuardTarget.getZ());
        }
        if (revengeTargetId != null) {
            tag.putUUID("RevengeTarget", revengeTargetId);
        }
        if (deserterOwnerId != null) {
            tag.putUUID("DeserterOwner", deserterOwnerId);
        }
    }

    public boolean isDeserter() {
        return entityData.get(DESERTER);
    }

    protected void setDeserter(boolean deserter) {
        entityData.set(DESERTER, deserter);
    }

    public int getAkAmmo() {
        ItemStack stack = getMainHandItem();
        if (stack.is(ModItems.AK47.get())) {
            int ammo = Ak47Item.getAmmo(stack);
            entityData.set(AK_AMMO, ammo);
            return ammo;
        }
        return entityData.get(AK_AMMO);
    }

    public float getGunAimPitch() {
        return entityData.get(GUN_AIM_PITCH);
    }

    public DeserterCommand getDeserterCommand() {
        return DeserterCommand.byId(entityData.get(DESERTER_COMMAND));
    }

    public void setDeserterCommand(DeserterCommand command) {
        entityData.set(DESERTER_COMMAND, command.id);
        interruptForDeserterCommand(false);
        if (command != DeserterCommand.MARCH) {
            deserterMarchTarget = null;
            clearIgnoredCommandTarget();
        }
        if (command != DeserterCommand.GUARD) {
            deserterGuardTarget = null;
        }
        if (command == DeserterCommand.GUARD) {
            deserterGuardTarget = blockPosition();
            getNavigation().stop();
        }
    }

    /** Makes the player who issued a direct order the active command owner. */
    public void setDeserterCommandOwner(Player player) {
        if (isDeserter() && player != null) {
            deserterOwnerId = player.getUUID();
        }
    }

    private boolean mustCatchUpWithOwner() {
        if (!isDeserter() || getDeserterCommand() != DeserterCommand.FOLLOW) {
            return false;
        }
        ServerPlayer owner = getDeserterOwner();
        return owner != null && owner.isAlive() && distanceToSqr(owner) > 36.0D;
    }

    public void setDeserterMarchTarget(BlockPos target) {
        deserterMarchTarget = target == null ? null : target.immutable();
        entityData.set(DESERTER_COMMAND, DeserterCommand.MARCH.id);
        interruptForDeserterCommand(true);
    }

    private void interruptForDeserterCommand(boolean ignoreCurrentTarget) {
        if (!isDeserter()) {
            return;
        }
        if (ignoreCurrentTarget) {
            rememberIgnoredCommandTarget();
        } else {
            clearIgnoredCommandTarget();
        }
        setTarget(null);
        revengeTargetId = null;
        setAggressive(false);
        setGunAimPitch(0.0F);
        getNavigation().stop();
    }

    private void rememberIgnoredCommandTarget() {
        LivingEntity currentTarget = getTarget();
        ignoredCommandTargetId = isLiveTarget(currentTarget) ? currentTarget.getUUID() : null;
    }

    private boolean isIgnoredCommandTarget(Entity entity) {
        return ignoredCommandTargetId != null && entity != null && ignoredCommandTargetId.equals(entity.getUUID());
    }

    private void clearIgnoredCommandTarget() {
        ignoredCommandTargetId = null;
    }

    public boolean canReceiveDeserterCommand(Player player) {
        return isDeserter() && player != null && isOwnedBy(player.getUUID());
    }

    private BlockPos getDeserterMarchTarget() {
        return deserterMarchTarget;
    }

    private BlockPos getDeserterGuardTarget() {
        return deserterGuardTarget;
    }

    private boolean isGuardingDeserter() {
        return isDeserter() && getDeserterCommand() == DeserterCommand.GUARD;
    }

    private void setGunAimPitch(float pitch) {
        entityData.set(GUN_AIM_PITCH, Mth.clamp(pitch, -75.0F, 75.0F));
    }

    protected void setAkAmmo(int ammo) {
        entityData.set(AK_AMMO, Math.max(0, ammo));
        ItemStack stack = getMainHandItem();
        if (stack.is(ModItems.AK47.get())) {
            Ak47Item.setAmmo(stack, ammo);
        }
    }

    public void tryIntimidate(ServerPlayer player) {
        if (level().isClientSide || isDeserter()) {
            return;
        }

        AABB moraleBox = getBoundingBox().inflate(20.0D);
        int nearbyInvaders = level().getEntitiesOfClass(InvaderEntity.class, moraleBox,
                invader -> invader != this && invader.isAlive() && !invader.isDeserter()).size();
        double chance = Math.max(0.0D, 0.10D - nearbyInvaders * 0.05D);
        if (random.nextDouble() < chance) {
            becomeDeserter(player);
        }
    }

    private void becomeDeserter(ServerPlayer player) {
        if (level() instanceof ServerLevel serverLevel) {
            DeserterEntity deserter = ModEntities.DESERTER.get().create(level());
            if (deserter != null) {
                deserter.moveTo(getX(), getY(), getZ(), getYRot(), getXRot());
                deserter.setYBodyRot(getYRot());
                deserter.setYHeadRot(getYHeadRot());
                deserter.setDeltaMovement(getDeltaMovement());
                deserter.setHealth(Math.max(1.0F, getHealth()));
                deserter.initializeDeserter(player);
                serverLevel.addFreshEntity(deserter);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        getX(), getY() + 1.0D, getZ(), 18, 0.35D, 0.45D, 0.35D, 0.02D);
                discard();
                ModAdvancements.awardTurnToFreedom(player);
                return;
            }
        }
        initializeDeserter(player);
        ModAdvancements.awardTurnToFreedom(player);
    }

    protected void initializeDeserter(ServerPlayer player) {
        setDeserter(true);
        deserterOwnerId = player != null ? player.getUUID() : null;
        revengeTargetId = null;
        droppedWeapon = false;
        setAkAmmo(STARTING_AMMO);
        ensureAkEquipped();
        setDeserterCommand(DeserterCommand.FOLLOW);
        setAggressive(false);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    getX(), getY() + 1.0D, getZ(), 18, 0.35D, 0.45D, 0.35D, 0.02D);
        }
    }

    protected void ensureAkEquipped() {
        if (!getMainHandItem().is(ModItems.AK47.get())) {
            setItemSlot(EquipmentSlot.MAINHAND, Ak47Item.createLoaded(isDeserter()));
        } else {
            Ak47Item.setAutomatic(getMainHandItem(), isDeserter());
        }
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    private void dropWeaponAndFlee() {
        if (droppedWeapon || isDeserter()) {
            return;
        }
        droppedWeapon = true;
        ItemStack ak = getMainHandItem().copy();
        if (ak.isEmpty()) {
            ak = Ak47Item.createLoaded(false);
            Ak47Item.setAmmo(ak, 0);
        }
        Ak47Item.setAutomatic(ak, false);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        ItemEntity item = spawnAtLocation(ak);
        if (item != null) {
            item.setDeltaMovement(getDeltaMovement().add(0.0D, 0.08D, 0.0D));
        }
        setAggressive(false);
    }

    private boolean fireGun(Entity target) {
        if (!isTargetOnGunLine(target)) {
            return false;
        }
        ItemStack weapon = getMainHandItem();
        if (weapon.is(ModItems.AK47.get())) {
            Ak47Item.setAutomatic(weapon, isDeserter());
        }
        if (!isDeserter()) {
            if (!weapon.is(ModItems.AK47.get()) || Ak47Item.getAmmo(weapon) <= 0) {
                setAkAmmo(0);
                dropWeaponAndFlee();
                return false;
            }
            Ak47Item.consumeAmmo(weapon);
            entityData.set(AK_AMMO, Ak47Item.getAmmo(weapon));
        }

        Vec3 direction = getGunDirection();
        Vec3 muzzle = getMuzzlePositionFromDirection(direction);
        Ak47Item.fire(level(), this, muzzle, direction);
        return true;
    }

    private Vec3 getMuzzlePosition(Vec3 targetPoint) {
        Vec3 eye = getEyePosition().add(0.0D, -0.22D, 0.0D);
        Vec3 direction = targetPoint.subtract(eye);
        if (direction.lengthSqr() < 1.0E-5D) {
            direction = getLookAngle();
        } else {
            direction = direction.normalize();
        }
        Vec3 right = new Vec3(-direction.z, 0.0D, direction.x);
        if (right.lengthSqr() > 1.0E-5D) {
            right = right.normalize();
        }
        double side = getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -0.22D : 0.22D;
        return eye.add(direction.scale(1.05D)).add(right.scale(side)).add(0.0D, -0.05D, 0.0D);
    }

    private Vec3 getGunTargetPoint(Entity target) {
        AABB bounds = target.getBoundingBox();
        if (target instanceof LivingEntity living) {
            return new Vec3(target.getX(), living.getEyeY() - 0.12D, target.getZ());
        }
        return bounds.getCenter();
    }

    private Vec3 getGunDirection() {
        Vec3 direction = Vec3.directionFromRotation(getGunAimPitch(), getYHeadRot());
        return direction.lengthSqr() < 1.0E-5D ? getLookAngle() : direction.normalize();
    }

    private Vec3 getMuzzlePositionFromDirection(Vec3 direction) {
        Vec3 eye = getEyePosition().add(0.0D, -0.22D, 0.0D);
        Vec3 horizontalDirection = new Vec3(direction.x, 0.0D, direction.z);
        if (horizontalDirection.lengthSqr() < 1.0E-5D) {
            horizontalDirection = Vec3.directionFromRotation(0.0F, getYHeadRot());
        }
        horizontalDirection = horizontalDirection.normalize();
        Vec3 right = new Vec3(-horizontalDirection.z, 0.0D, horizontalDirection.x).normalize();
        double side = getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -0.22D : 0.22D;
        return eye.add(direction.scale(1.05D)).add(right.scale(side)).add(0.0D, -0.05D, 0.0D);
    }

    private void updateGunAimPitch(Entity target) {
        if (target == null) {
            setGunAimPitch(0.0F);
            return;
        }
        setGunAimPitch(getAimPitchTo(target));
    }

    private float getAimPitchTo(Entity target) {
        Vec3 targetPoint = getGunTargetPoint(target);
        Vec3 muzzle = getMuzzlePosition(targetPoint);
        Vec3 delta = targetPoint.subtract(muzzle);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal < 1.0E-4D) {
            return delta.y > 0.0D ? -75.0F : 75.0F;
        }
        return (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
    }

    private boolean isTargetOnGunLine(Entity target) {
        if (target == null) {
            return false;
        }
        return !isTargetTooCloseForGun(target)
                && isTargetWithinGunPitch(target)
                && isTargetYawAligned(target)
                && hasClearGunShot(target);
    }

    private boolean isTargetTooCloseForGun(Entity target) {
        return target != null && distanceToSqr(target) < MIN_GUN_DISTANCE_SQUARED;
    }

    private boolean hasClearGunShot(Entity target) {
        if (target == null) {
            return false;
        }

        Vec3 targetPoint = getGunTargetPoint(target);
        Vec3 muzzle = getMuzzlePosition(targetPoint);
        HitResult hit = level().clip(new ClipContext(
                muzzle,
                targetPoint,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this));
        if (hit.getType() == HitResult.Type.MISS) {
            return true;
        }

        double targetDistance = targetPoint.distanceToSqr(muzzle);
        double hitDistance = hit.getLocation().distanceToSqr(muzzle);
        return hitDistance + 0.20D >= targetDistance;
    }

    private boolean isTargetWithinGunPitch(Entity target) {
        return Math.abs(getAimPitchTo(target)) <= MAX_GUN_LINE_PITCH;
    }

    private boolean isTargetYawAligned(Entity target) {
        float targetYaw = getGunYawTo(target);
        float yawError = Math.abs(Mth.degreesDifference(getYHeadRot(), targetYaw));
        return yawError <= MAX_GUN_LINE_YAW_ERROR;
    }

    private float getGunYawTo(Entity target) {
        Vec3 targetPoint = getGunTargetPoint(target);
        Vec3 muzzle = getMuzzlePosition(targetPoint);
        Vec3 delta = targetPoint.subtract(muzzle);
        return (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private void turnBodyTowardGunLine(Entity target) {
        float targetYaw = getGunYawTo(target);
        float yaw = Mth.approachDegrees(getYRot(), targetYaw, 12.0F);
        setYRot(yaw);
        yBodyRot = Mth.approachDegrees(yBodyRot, yaw, 16.0F);
        setYHeadRot(Mth.approachDegrees(getYHeadRot(), targetYaw, 28.0F));
    }

    private void moveToFiringPosition(Entity target) {
        if (isTargetTooCloseForGun(target)) {
            moveAwayFromCloseTarget(target);
            return;
        }

        float pitch = getAimPitchTo(target);
        if (Math.abs(pitch) <= MAX_GUN_LINE_PITCH - 2.0F && hasClearGunShot(target)) {
            getNavigation().stop();
            return;
        }

        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 fromTarget = position().subtract(target.position());
        Vec3 horizontal = new Vec3(fromTarget.x, 0.0D, fromTarget.z);
        if (horizontal.lengthSqr() < 1.0E-4D) {
            horizontal = Vec3.directionFromRotation(0.0F, getYRot()).scale(-1.0D);
        }
        horizontal = horizontal.normalize();

        double vertical = Math.abs(targetCenter.y - getEyeY());
        double desiredDistance = Mth.clamp(vertical / Math.tan(Math.toRadians(MAX_GUN_LINE_PITCH - 8.0F)), 5.0D, 17.0D);
        double[] angles = {0.0D, 25.0D, -25.0D, 50.0D, -50.0D, 80.0D, -80.0D};
        double speed = isDeserter() ? 1.08D : 1.03D;
        for (double angle : angles) {
            Vec3 candidateDirection = horizontal.yRot((float) Math.toRadians(angle));
            Vec3 candidate = target.position().add(candidateDirection.scale(desiredDistance));
            if (moveNavigationTo(new Vec3(candidate.x, getY(), candidate.z), speed)) {
                return;
            }
        }
        Vec3 fallback = DefaultRandomPos.getPosAway(this, 10, 4, target.position());
        if (fallback != null) {
            moveNavigationTo(fallback, speed);
        }
    }

    private void moveAwayFromCloseTarget(Entity target) {
        Vec3 fallback = DefaultRandomPos.getPosAway(this, 7, 4, target.position());
        double speed = isDeserter() ? 1.1D : 1.05D;
        if (fallback != null) {
            moveNavigationTo(fallback, speed);
            return;
        }

        Vec3 away = position().subtract(target.position());
        if (away.lengthSqr() < 1.0E-4D) {
            away = Vec3.directionFromRotation(0.0F, getYRot()).scale(-1.0D);
        }
        away = away.normalize();
        Vec3 destination = position().add(away.scale(3.0D));
        moveNavigationTo(destination, speed);
    }

    private boolean moveNavigationTo(Entity target, double speed) {
        return getNavigation().moveTo(target, speed)
                || moveNavigationTo(target.position(), speed);
    }

    private boolean moveNavigationTo(BlockPos target, double speed) {
        Vec3 center = new Vec3(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
        return moveNavigationTo(center, speed);
    }

    private boolean moveNavigationTo(Vec3 target, double speed) {
        return getNavigation().moveTo(target.x, target.y, target.z, speed)
                || moveNavigationToNearbyStandable(target, speed);
    }

    private boolean moveNavigationToNearbyStandable(Vec3 target, double speed) {
        BlockPos origin = BlockPos.containing(target);
        for (int radius = 1; radius <= 3; radius++) {
            for (BlockPos pos : BlockPos.betweenClosed(
                    origin.offset(-radius, -1, -radius),
                    origin.offset(radius, 1, radius))) {
                if (!isStandableNavigationTarget(pos)) {
                    continue;
                }
                if (getNavigation().moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, speed)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isStandableNavigationTarget(BlockPos pos) {
        BlockState below = level().getBlockState(pos.below());
        BlockState feet = level().getBlockState(pos);
        BlockState head = level().getBlockState(pos.above());
        return !below.isAir()
                && !below.is(Blocks.BARRIER)
                && below.getFluidState().isEmpty()
                && feet.getCollisionShape(level(), pos).isEmpty()
                && head.getCollisionShape(level(), pos.above()).isEmpty()
                && feet.getFluidState().isEmpty()
                && head.getFluidState().isEmpty();
    }

    private Entity getEntityByUuid(UUID uuid) {
        if (uuid == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getEntity(uuid);
    }

    private static boolean isLiveTarget(Entity entity) {
        return entity != null && entity.isAlive() && !entity.isSpectator();
    }

    private static boolean isDrone(Entity entity) {
        return entity instanceof VampireDroneEntity || entity instanceof FpvDroneEntity;
    }

    private boolean isHostileTarget(Entity entity) {
        if (!isLiveTarget(entity)) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        if (entity instanceof InvaderEntity invader) {
            return invader.isDeserter();
        }
        return isDrone(entity)
                || entity instanceof Villager
                || entity instanceof WanderingTrader
                || entity instanceof IronGolem
                || entity instanceof Turtle turtle && turtle.isBaby();
    }

    private boolean isDeserterTarget(Entity entity) {
        if (!isLiveTarget(entity) || entity == this) {
            return false;
        }
        if (isIgnoredCommandTarget(entity)) {
            return false;
        }
        if (entity instanceof InvaderEntity invader) {
            return !invader.isDeserter();
        }
        return isListedHostile(entity);
    }

    private boolean isOwnerAttackerTarget(Entity entity) {
        if (!isLiveTarget(entity) || entity == this) {
            return false;
        }
        if (isIgnoredCommandTarget(entity)) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return !(entity instanceof InvaderEntity invader && invader.isDeserter());
    }

    private static boolean isListedHostile(Entity entity) {
        EntityType<?> type = entity.getType();
        return type == EntityType.ZOMBIE
                || type == EntityType.HUSK
                || type == EntityType.DROWNED
                || type == EntityType.SKELETON
                || type == EntityType.STRAY
                || type == EntityType.WITHER_SKELETON
                || type == EntityType.CREEPER
                || type == EntityType.BLAZE
                || type == EntityType.GHAST
                || type == EntityType.MAGMA_CUBE
                || type == EntityType.HOGLIN
                || type == EntityType.PIGLIN_BRUTE
                || type == EntityType.GUARDIAN
                || type == EntityType.ELDER_GUARDIAN
                || type == EntityType.SHULKER
                || type == EntityType.SILVERFISH
                || type == EntityType.ENDERMITE
                || type == EntityType.PHANTOM
                || type == EntityType.PILLAGER
                || type == EntityType.VINDICATOR
                || type == EntityType.EVOKER
                || type == EntityType.VEX
                || type == EntityType.RAVAGER
                || type == EntityType.WITCH
                || type == EntityType.SLIME
                || type == EntityType.WARDEN
                || type == EntityType.ENDER_DRAGON
                || type == EntityType.WITHER
                || type == EntityType.SPIDER
                || type == EntityType.CAVE_SPIDER
                || type == EntityType.ENDERMAN
                || type == EntityType.ZOMBIFIED_PIGLIN
                || type == EntityType.PIGLIN
                || type == ModEntities.INVADER.get();
    }

    private List<Entity> entitiesInRange() {
        AABB box = getBoundingBox().inflate(SEARCH_RANGE, SEARCH_RANGE * 0.5D, SEARCH_RANGE);
        return level().getEntities(this, box, InvaderEntity::isLiveTarget);
    }

    private Entity nearestMatching(java.util.function.Predicate<Entity> predicate) {
        return entitiesInRange().stream()
                .filter(predicate)
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    private Entity findTarget() {
        if (isDeserter()) {
            ServerPlayer owner = getDeserterOwner();
            if (owner != null) {
                LivingEntity ownerAttacker = owner.getLastHurtByMob();
                if (isOwnerAttackerTarget(ownerAttacker)
                        && distanceToSqr(ownerAttacker) <= SHOOT_RANGE_SQUARED) {
                    return ownerAttacker;
                }
            }
            return nearestMatching(this::isDeserterTarget);
        }

        Entity drones = nearestMatching(InvaderEntity::isDrone);
        if (drones != null) {
            return drones;
        }

        Entity deserter = nearestMatching(entity ->
                entity instanceof InvaderEntity invader && invader.isDeserter());
        if (deserter != null) {
            return deserter;
        }

        Entity revenge = getEntityByUuid(revengeTargetId);
        if (isValidRevengeTarget(revenge)
                && distanceToSqr(revenge) <= SHOOT_RANGE_SQUARED) {
            return revenge;
        }

        Entity player = nearestMatching(entity -> entity instanceof Player playerTarget
                && !playerTarget.isCreative()
                && !playerTarget.isSpectator());
        if (player != null) {
            return player;
        }

        Entity protectedMob = nearestMatching(entity ->
                entity instanceof Villager
                        || entity instanceof WanderingTrader
                        || entity instanceof IronGolem);
        if (protectedMob != null) {
            return protectedMob;
        }

        return nearestMatching(entity -> entity instanceof Turtle turtle && turtle.isBaby());
    }

    private boolean isCurrentCombatTarget(Entity entity) {
        if (!isLiveTarget(entity)) {
            return false;
        }
        if (isIgnoredCommandTarget(entity)) {
            return false;
        }
        if (isDeserter()) {
            ServerPlayer owner = getDeserterOwner();
            LivingEntity ownerAttacker = owner == null ? null : owner.getLastHurtByMob();
            return entity == ownerAttacker && isOwnerAttackerTarget(entity)
                    || isDeserterTarget(entity);
        }
        return isHostileTarget(entity) || isValidRevengeTarget(entity);
    }

    private BlockPos findNearestWater(int horizontalRange, int verticalRange) {
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-horizontalRange, -verticalRange, -horizontalRange),
                origin.offset(horizontalRange, verticalRange, horizontalRange))) {
            if (!level().getFluidState(pos).is(FluidTags.WATER)) {
                continue;
            }

            double dx = pos.getX() + 0.5D - getX();
            double dy = pos.getY() + 0.5D - getY();
            double dz = pos.getZ() + 0.5D - getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    private void moveAwayFromDrones() {
        Entity drone = nearestMatching(InvaderEntity::isDrone);
        Vec3 awayFrom = drone != null
                ? drone.position()
                : position().add(random.nextDouble() * 8.0D - 4.0D, 0.0D, random.nextDouble() * 8.0D - 4.0D);
        Vec3 fleeTarget = DefaultRandomPos.getPosAway(this, 16, 7, awayFrom);
        if (fleeTarget != null) {
            moveNavigationTo(fleeTarget, 1.25D);
        }
    }

    private boolean isValidRevengeTarget(Entity entity) {
        if (!isLiveTarget(entity) || entity == this) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return !(entity instanceof InvaderEntity invader) || invader.isDeserter();
    }

    private ServerPlayer getDeserterOwner() {
        if (deserterOwnerId == null || level().getServer() == null) {
            return null;
        }
        return level().getServer().getPlayerList().getPlayer(deserterOwnerId);
    }

    public boolean isOwnedBy(UUID playerId) {
        return deserterOwnerId != null && deserterOwnerId.equals(playerId);
    }

    @Override
    public boolean requiresCustomPersistence() {
        return isDeserter() || super.requiresCustomPersistence();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !isDeserter() && super.removeWhenFarAway(distanceToClosestPlayer);
    }

    public enum DeserterCommand {
        FOLLOW(0),
        GUARD(1),
        MARCH(2);

        private final int id;

        DeserterCommand(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public static DeserterCommand byId(int id) {
            for (DeserterCommand command : values()) {
                if (command.id == id) {
                    return command;
                }
            }
            return FOLLOW;
        }
    }

    private static final class SkeletonStyleGunCombatGoal extends Goal {
        private final InvaderEntity invader;
        private Entity target;
        private int attackCooldown;
        private int visibleTicks;
        private int fleeCooldown;
        private int pathRecalcTicks;
        private int firingPositionRecalcTicks;

        private SkeletonStyleGunCombatGoal(InvaderEntity invader) {
            this.invader = invader;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!invader.isDeserter() && invader.getAkAmmo() <= 0) {
                return true;
            }
            if (invader.mustCatchUpWithOwner()) {
                return false;
            }
            target = currentTarget();
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (invader.mustCatchUpWithOwner()) {
                return false;
            }
            return (!invader.isDeserter() && invader.getAkAmmo() <= 0)
                    || currentTarget() != null
                    && target != null
                    && invader.distanceToSqr(target) <= SHOOT_RANGE_SQUARED;
        }

        @Override
        public void start() {
            attackCooldown = 20;
            visibleTicks = 0;
            pathRecalcTicks = 0;
            firingPositionRecalcTicks = 0;
        }

        @Override
        public void stop() {
            target = null;
            visibleTicks = 0;
            pathRecalcTicks = 0;
            firingPositionRecalcTicks = 0;
            invader.getNavigation().stop();
            invader.setAggressive(false);
            invader.setGunAimPitch(0.0F);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (!invader.isDeserter() && invader.getAkAmmo() <= 0) {
                invader.dropWeaponAndFlee();
                if (--fleeCooldown <= 0) {
                    fleeCooldown = 20;
                    invader.moveAwayFromDrones();
                }
                return;
            }

            target = currentTarget();
            if (target == null) {
                invader.setAggressive(false);
                invader.setGunAimPitch(0.0F);
                return;
            }

            boolean visible = invader.getSensing().hasLineOfSight(target);
            if (visible) {
                visibleTicks++;
            } else {
                visibleTicks--;
            }
            visibleTicks = Mth.clamp(visibleTicks, -20, 20);

            double distance = invader.distanceToSqr(target);
            boolean inAttackRange = distance <= AIM_RANGE_SQUARED;
            boolean tooClose = invader.isTargetTooCloseForGun(target);
            boolean pitchInRange = visible && !tooClose && invader.isTargetWithinGunPitch(target);
            boolean clearGunShot = pitchInRange && invader.hasClearGunShot(target);
            invader.getLookControl().setLookAt(target, 30.0F, 30.0F);

            if (invader.isGuardingDeserter()) {
                invader.getNavigation().stop();
            } else if (tooClose) {
                if (--firingPositionRecalcTicks <= 0 || invader.getNavigation().isDone()) {
                    firingPositionRecalcTicks = 8;
                    invader.moveToFiringPosition(target);
                }
            } else if (inAttackRange && visibleTicks >= 5 && clearGunShot) {
                invader.getNavigation().stop();
            } else if (inAttackRange && visibleTicks >= 5 && (!pitchInRange || !clearGunShot)) {
                if (--firingPositionRecalcTicks <= 0 || invader.getNavigation().isDone()) {
                    firingPositionRecalcTicks = 14;
                    invader.moveToFiringPosition(target);
                }
            } else if (--pathRecalcTicks <= 0 || invader.getNavigation().isDone()) {
                pathRecalcTicks = 10;
                invader.moveNavigationTo(target, invader.isDeserter() ? 1.05D : 1.0D);
            }

            boolean shouldAim = inAttackRange && visible && !tooClose && pitchInRange && clearGunShot;
            invader.setAggressive(shouldAim);
            invader.updateGunAimPitch(shouldAim ? target : null);
            if (shouldAim) {
                invader.turnBodyTowardGunLine(target);
            }

            if (attackCooldown > 0) {
                attackCooldown--;
            }
            if (attackCooldown <= 0 && inAttackRange && visibleTicks >= 5) {
                if (invader.fireGun(target)) {
                    double distanceFactor = Mth.clamp(Math.sqrt(distance) / AIM_RANGE, 0.1D, 1.0D);
                    attackCooldown = Mth.floor((11.0D + distanceFactor * 7.0D) * 2.0D);
                } else {
                    attackCooldown = 5;
                }
            } else if (attackCooldown < 0) {
                attackCooldown = 0;
            }
        }

        private Entity currentTarget() {
            LivingEntity livingTarget = invader.getTarget();
            if (livingTarget != null && invader.isCurrentCombatTarget(livingTarget)) {
                return livingTarget;
            }

            if (!invader.isDeserter()) {
                Entity drone = invader.nearestMatching(InvaderEntity::isDrone);
                if (drone != null && invader.distanceToSqr(drone) <= SHOOT_RANGE_SQUARED) {
                    return drone;
                }
            }

            if (invader.isDeserter()) {
                ServerPlayer owner = invader.getDeserterOwner();
                LivingEntity ownerAttacker = owner == null ? null : owner.getLastHurtByMob();
                if (invader.isOwnerAttackerTarget(ownerAttacker)
                        && invader.distanceToSqr(ownerAttacker) <= SHOOT_RANGE_SQUARED) {
                    return ownerAttacker;
                }
            } else {
                Entity revenge = invader.getEntityByUuid(invader.revengeTargetId);
                if (invader.isValidRevengeTarget(revenge)
                        && invader.distanceToSqr(revenge) <= SHOOT_RANGE_SQUARED) {
                    return revenge;
                }
            }

            return null;
        }
    }

    private static final class SeekWaterWhenBurningGoal extends Goal {
        private final InvaderEntity invader;
        private BlockPos waterPos;
        private int recalcPathTicks;

        private SeekWaterWhenBurningGoal(InvaderEntity invader) {
            this.invader = invader;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!invader.isOnFire() || invader.isInWater()) {
                return false;
            }
            waterPos = invader.findNearestWater(14, 6);
            return waterPos != null;
        }

        @Override
        public boolean canContinueToUse() {
            return invader.isOnFire() && !invader.isInWater() && waterPos != null;
        }

        @Override
        public void start() {
            recalcPathTicks = 0;
            invader.setAggressive(false);
            moveToWater();
        }

        @Override
        public void stop() {
            waterPos = null;
            recalcPathTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (--recalcPathTicks <= 0 || invader.getNavigation().isDone()) {
                recalcPathTicks = 10;
                BlockPos nearest = invader.findNearestWater(14, 6);
                if (nearest != null) {
                    waterPos = nearest;
                    moveToWater();
                }
            }
        }

        private void moveToWater() {
            if (waterPos != null) {
                invader.moveNavigationTo(waterPos, 1.25D);
            }
        }
    }

    private static final class MarchToDeserterCommandGoal extends Goal {
        private final InvaderEntity invader;
        private BlockPos target;
        private int recalcTicks;

        private MarchToDeserterCommandGoal(InvaderEntity invader) {
            this.invader = invader;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            target = invader.getDeserterMarchTarget();
            return invader.isDeserter()
                    && invader.getDeserterCommand() == DeserterCommand.MARCH
                    && target != null
                    && invader.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) > 2.25D;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public void stop() {
            if (target != null
                    && invader.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) <= 2.25D) {
                invader.clearIgnoredCommandTarget();
            }
            recalcTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (target == null) {
                return;
            }
            if (--recalcTicks <= 0 || invader.getNavigation().isDone()) {
                recalcTicks = 10;
                invader.moveNavigationTo(target, 1.05D);
            }
        }
    }

    private static final class ReturnToDeserterGuardPostGoal extends Goal {
        private final InvaderEntity invader;
        private BlockPos target;
        private int recalcTicks;

        private ReturnToDeserterGuardPostGoal(InvaderEntity invader) {
            this.invader = invader;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            target = invader.getDeserterGuardTarget();
            return invader.isGuardingDeserter()
                    && invader.getTarget() == null
                    && target != null
                    && invader.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) > 2.25D;
        }

        @Override
        public boolean canContinueToUse() {
            return invader.isGuardingDeserter()
                    && invader.getTarget() == null
                    && target != null
                    && invader.distanceToSqr(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) > 1.0D;
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public void stop() {
            recalcTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (target == null) {
                return;
            }
            if (--recalcTicks <= 0 || invader.getNavigation().isDone()) {
                recalcTicks = 10;
                invader.moveNavigationTo(target, 1.05D);
            }
        }
    }

    private static final class FollowDeserterOwnerGoal extends Goal {
        private final InvaderEntity invader;
        private ServerPlayer owner;
        private int recalcTicks;

        private FollowDeserterOwnerGoal(InvaderEntity invader) {
            this.invader = invader;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            owner = invader.getDeserterOwner();
            return invader.isDeserter()
                    && invader.getDeserterCommand() == DeserterCommand.FOLLOW
                    && owner != null
                    && invader.distanceToSqr(owner) > 9.0D;
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return invader.isDeserter()
                    && invader.getDeserterCommand() == DeserterCommand.FOLLOW
                    && owner != null
                    && owner.isAlive()
                    && invader.distanceToSqr(owner) > 6.0D;
        }

        @Override
        public void tick() {
            if (--recalcTicks <= 0 || invader.getNavigation().isDone()) {
                recalcTicks = 5;
                invader.moveNavigationTo(owner, 1.12D);
            }
        }
    }

    private static final class CommandAwareRandomStrollGoal extends RandomStrollGoal {
        private final InvaderEntity invader;

        private CommandAwareRandomStrollGoal(InvaderEntity invader, double speedModifier) {
            super(invader, speedModifier);
            this.invader = invader;
        }

        @Override
        public boolean canUse() {
            return canWander() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return canWander() && super.canContinueToUse();
        }

        private boolean canWander() {
            return !invader.isDeserter()
                    || invader.getDeserterCommand() == DeserterCommand.FOLLOW;
        }
    }
}
