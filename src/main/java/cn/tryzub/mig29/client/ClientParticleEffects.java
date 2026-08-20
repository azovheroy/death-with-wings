package cn.tryzub.mig29.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;

/** Client-only control over particles whose lifetime vanilla Level cannot set. */
public final class ClientParticleEffects {
    private ClientParticleEffects() {
    }

    public static void spawnShortFlame(double x, double y, double z,
                                       double velocityX, double velocityY, double velocityZ) {
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(
                ParticleTypes.FLAME, x, y, z, velocityX, velocityY, velocityZ);
        if (particle != null) {
            particle.setLifetime(3);
        }
    }
}
