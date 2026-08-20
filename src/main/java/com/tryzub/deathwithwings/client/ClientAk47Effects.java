package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class ClientAk47Effects {
    private ClientAk47Effects() {
    }

    public static void playMuzzleEffect(double x, double y, double z, double dx, double dy, double dz, float pitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        Vec3 direction = new Vec3(dx, dy, dz);
        if (direction.lengthSqr() < 1.0E-5D) {
            direction = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            direction = direction.normalize();
        }

        minecraft.level.playLocalSound(x, y, z, ModSounds.AK47_SHOOT.get(),
                SoundSource.PLAYERS, 1.15F, pitch, false);
        minecraft.level.addParticle(ParticleTypes.SMOKE,
                x, y, z, direction.x * 0.08D, direction.y * 0.08D, direction.z * 0.08D);
        minecraft.level.addParticle(ParticleTypes.SMALL_FLAME,
                x + direction.x * 0.05D, y + direction.y * 0.05D, z + direction.z * 0.05D,
                direction.x * 0.03D, direction.y * 0.03D, direction.z * 0.03D);
    }
}
