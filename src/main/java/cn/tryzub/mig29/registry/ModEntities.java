package cn.tryzub.mig29.registry;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.entity.Mig29Entity;
import cn.tryzub.mig29.entity.MissileEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> REGISTER = DeferredRegister.create(Registries.ENTITY_TYPE, Mig29Mod.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<Mig29Entity>> MIG29 = REGISTER.register("mig29",
            () -> EntityType.Builder.<Mig29Entity>of(Mig29Entity::new, MobCategory.MISC)
                    .sized(3.4F, 3.25F).clientTrackingRange(160).updateInterval(1).build(Mig29Mod.MOD_ID + ":mig29"));
    public static final DeferredHolder<EntityType<?>, EntityType<MissileEntity>> MISSILE = REGISTER.register("missile",
            () -> EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC)
                    // The authored body is about 0.71 blocks in diameter. A
                    // long tracking range lets the renderer keep it visible
                    // through every normal client render-distance setting.
                    .sized(0.70F, 0.70F).clientTrackingRange(192).updateInterval(1).build(Mig29Mod.MOD_ID + ":missile"));
    private ModEntities() {}
}
