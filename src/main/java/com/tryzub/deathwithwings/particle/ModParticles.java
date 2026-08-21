package com.tryzub.deathwithwings.particle;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DeathWithWingsMod.MODID);

    public static final RegistryObject<SimpleParticleType> SMALL_GUST =
            PARTICLES.register("small_gust", () -> new SimpleParticleType(false));

    private ModParticles() {
    }
}
