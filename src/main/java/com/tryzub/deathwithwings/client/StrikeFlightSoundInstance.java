package com.tryzub.deathwithwings.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

final class StrikeFlightSoundInstance
        extends AbstractTickableSoundInstance {
    private final Entity entity;
    private final float baseVolume;
    private final double audibleRadius;

    StrikeFlightSoundInstance(
            Entity entity,
            SoundEvent sound,
            float volume,
            float pitch,
            double audibleRadius) {
        super(
                sound,
                SoundSource.NEUTRAL,
                SoundInstance.createUnseededRandom());
        this.entity = entity;
        this.baseVolume = volume;
        this.audibleRadius = audibleRadius;
        this.looping = true;
        this.delay = 0;
        this.pitch = pitch;
        this.attenuation = SoundInstance.Attenuation.NONE;
        updatePositionAndVolume();
    }

    @Override
    public void tick() {
        if (entity.isRemoved()) {
            stop();
            return;
        }
        updatePositionAndVolume();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    void stopSound() {
        stop();
    }

    private void updatePositionAndVolume() {
        x = entity.getX();
        y = entity.getY();
        z = entity.getZ();
        Entity listener = Minecraft.getInstance().getCameraEntity();
        if (listener == null) {
            volume = 0.0F;
            return;
        }
        double distance = listener.distanceTo(entity);
        if (distance >= audibleRadius) {
            volume = 0.0F;
            return;
        }
        double normalized = 1.0D - distance / audibleRadius;
        volume = (float) (baseVolume * normalized);
    }
}
