package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

public final class TolokaGurgleSoundInstance extends AbstractTickableSoundInstance {
    private static final float BASE_VOLUME = 0.70F;
    private static final float MAX_VOLUME = 0.86F;
    private static final float MIN_PITCH = 0.88F;
    private static final float MAX_PITCH = 1.02F;

    private final TolokaEntity drone;

    public TolokaGurgleSoundInstance(TolokaEntity drone) {
        super(SoundEvents.AMBIENT_UNDERWATER_LOOP, SoundSource.NEUTRAL,
                SoundInstance.createUnseededRandom());
        this.drone = drone;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.pitch = MIN_PITCH;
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
        float speed = drone.getTotalSpeed();
        float targetVolume = drone.isOperationalInWater()
                ? Mth.clamp(BASE_VOLUME + speed * 0.50F, BASE_VOLUME, MAX_VOLUME)
                : 0.0F;
        float targetPitch = Mth.clamp(MIN_PITCH + speed * 0.42F, MIN_PITCH, MAX_PITCH);
        this.volume = Mth.lerp(0.10F, this.volume, targetVolume);
        this.pitch = Mth.lerp(0.05F, this.pitch, targetPitch);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    public void stopSound() {
        stop();
    }

    private void updatePosition() {
        this.x = drone.getX();
        this.y = drone.getY() + TolokaEntity.BODY_CENTER_FROM_BASE;
        this.z = drone.getZ();
    }
}
