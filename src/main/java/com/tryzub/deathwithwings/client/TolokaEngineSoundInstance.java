package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.entity.TolokaEntity;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

public final class TolokaEngineSoundInstance extends AbstractTickableSoundInstance {
    private static final float PLAYING_VOLUME = 0.92F;
    private final TolokaEntity drone;
    private final Profile profile;

    public TolokaEngineSoundInstance(TolokaEntity drone, Profile profile) {
        super(profile.sound(),
                SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.drone = drone;
        this.profile = profile;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.pitch = 1.0F;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        updatePosition();
    }

    @Override
    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (drone.isRemoved() || minecraft.screen != null || minecraft.isPaused()) {
            stop();
            return;
        }
        updatePosition();
        float target = drone.isControlled() && drone.isOperationalInFluid() ? PLAYING_VOLUME : 0.0F;
        volume = Mth.lerp(0.16F, volume, target);
        pitch = 1.0F;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    public void stopSound() {
        stop();
    }

    public boolean matchesEnvironment() {
        return profile == Profile.forDrone(drone);
    }

    private void updatePosition() {
        x = drone.getX();
        y = drone.getY() + TolokaEntity.BODY_CENTER_FROM_BASE;
        z = drone.getZ();
    }

    public enum Profile {
        SURFACE,
        UNDERWATER,
        LAVA;

        private net.minecraft.sounds.SoundEvent sound() {
            return switch (this) {
                case SURFACE -> ModSounds.TOLOKA_SURFACE_ENGINE.get();
                case UNDERWATER -> ModSounds.TOLOKA_ENGINE.get();
                case LAVA -> ModSounds.LAVA_TOLOKA_ENGINE.get();
            };
        }

        public static Profile forDrone(TolokaEntity drone) {
            if (drone.isOperatingInLava()) {
                return LAVA;
            }
            if (drone.isSubmergedInWater()) {
                return UNDERWATER;
            }
            return SURFACE;
        }
    }
}
