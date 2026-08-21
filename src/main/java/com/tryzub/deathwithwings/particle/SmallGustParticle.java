package com.tryzub.deathwithwings.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Backport of the expanding, quickly fading 1.21 small-gust visual. */
public final class SmallGustParticle extends TextureSheetParticle {
    private static final float BASE_QUAD_SIZE = 0.35F;
    private static final float QUAD_GROWTH = 0.325F;
    private final SpriteSet sprites;

    private SmallGustParticle(ClientLevel level, double x, double y, double z,
                              double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd);
        this.sprites = sprites;
        this.lifetime = 10;
        this.gravity = 0.0F;
        this.friction = 0.86F;
        this.quadSize = BASE_QUAD_SIZE;
        this.alpha = 0.85F;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            float progress = age / (float) lifetime;
            quadSize = BASE_QUAD_SIZE + progress * QUAD_GROWTH;
            alpha = Math.max(0.0F, 0.85F * (1.0F - progress));
            setSpriteFromAge(sprites);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xd, double yd, double zd) {
            return new SmallGustParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
