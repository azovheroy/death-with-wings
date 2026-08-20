package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, DeathWithWingsMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<VampireDroneEntity>> VAMPIRE = ENTITY_TYPES.register("vampire", () ->
            EntityType.Builder.of(VampireDroneEntity::new, MobCategory.MISC)
                    .sized((float) VampireDroneEntity.COLLISION_WIDTH, (float) VampireDroneEntity.COLLISION_HEIGHT)
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("vampire").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<FpvDroneEntity>> FPV = ENTITY_TYPES.register("fpv", () ->
            EntityType.Builder.of(FpvDroneEntity::new, MobCategory.MISC)
                    .sized(FpvDroneEntity.COLLISION_WIDTH, FpvDroneEntity.COLLISION_HEIGHT)
                    .eyeHeight(0.24F)
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("fpv").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<TolokaEntity>> TOLOKA = ENTITY_TYPES.register("toloka", () ->
            EntityType.Builder.of(TolokaEntity::new, MobCategory.MISC)
                    .sized(TolokaEntity.COLLISION_WIDTH, TolokaEntity.COLLISION_HEIGHT)
                    .eyeHeight(TolokaEntity.CAMERA_HEIGHT_FROM_BASE)
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("toloka").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<LavaTolokaEntity>> LAVA_TOLOKA = ENTITY_TYPES.register("lava_toloka", () ->
            EntityType.Builder.of(LavaTolokaEntity::new, MobCategory.MISC)
                    .sized(TolokaEntity.COLLISION_WIDTH, TolokaEntity.COLLISION_HEIGHT)
                    .eyeHeight(TolokaEntity.CAMERA_HEIGHT_FROM_BASE)
                    .fireImmune()
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("lava_toloka").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<DroneBombEntity>> DRONE_BOMB = ENTITY_TYPES.register("drone_bomb", () ->
            EntityType.Builder.<DroneBombEntity>of(DroneBombEntity::new, MobCategory.MISC)
                    .sized(DroneBombEntity.COLLISION_WIDTH, DroneBombEntity.COLLISION_HEIGHT)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("drone_bomb").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<TryzubEntity>> TRYZUB = ENTITY_TYPES.register("tryzub", () ->
            EntityType.Builder.<TryzubEntity>of(TryzubEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("tryzub").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<AkBulletEntity>> AK_BULLET = ENTITY_TYPES.register("ak_bullet", () ->
            EntityType.Builder.<AkBulletEntity>of(AkBulletEntity::new, MobCategory.MISC)
                    .sized(0.08F, 0.08F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build(DeathWithWingsMod.id("ak_bullet").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<InvaderEntity>> INVADER = ENTITY_TYPES.register("invader", () ->
            EntityType.Builder.of(InvaderEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F)
                    .eyeHeight(1.74F)
                    .clientTrackingRange(8)
                    .build(DeathWithWingsMod.id("invader").toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<DeserterEntity>> DESERTER = ENTITY_TYPES.register("deserter", () ->
            EntityType.Builder.of(DeserterEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.99F)
                    .eyeHeight(1.74F)
                    .clientTrackingRange(8)
                    .build(DeathWithWingsMod.id("deserter").toString()));

    private ModEntities() {
    }
}
