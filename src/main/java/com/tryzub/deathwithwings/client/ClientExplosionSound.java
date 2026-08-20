package com.tryzub.deathwithwings.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

public final class ClientExplosionSound {
    private ClientExplosionSound() {
    }

    public static void play(double x, double y, double z, float power) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        float volume = Mth.clamp(1.2F + power * 0.45F, 2.5F, 4.0F);
        float pitch = (1.0F + (minecraft.level.random.nextFloat() - minecraft.level.random.nextFloat()) * 0.2F) * 0.7F;
        minecraft.level.playLocalSound(x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, volume, pitch, false);
        minecraft.level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 0.0D, 0.0D, 0.0D);
    }
}
