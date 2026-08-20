package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;

public class DroneFlightSoundInstance extends AbstractTickableSoundInstance {
    private static final float IDLE_VOLUME = 0.30F;
    private static final float HORIZONTAL_VOLUME_GAIN = 0.46F;
    private static final float VERTICAL_VOLUME_GAIN = 0.22F;
    private static final float BASE_PITCH = 1.0F;
    private static final float SPEED_PITCH_GAIN = 0.55F;
    private static final float PITCH_SPEED_DEAD_ZONE = 0.08F;
    private static final float MIN_PITCH = 0.92F;
    private static final float MAX_PITCH = 1.42F;

    private final Entity drone;
    private final float volumeScale;

    public DroneFlightSoundInstance(Entity drone) {
        this(drone, 1.0F);
    }

    public DroneFlightSoundInstance(Entity drone, float volumeScale) {
        super(ModSounds.DRONE_FLIGHT.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.drone = drone;
        this.volumeScale = volumeScale;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.pitch = BASE_PITCH;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        updatePosition();
    }

    @Override
    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (drone.isRemoved()
                || (drone instanceof VampireDroneEntity vampire && vampire.isWaterDisabled())
                || minecraft.screen != null || minecraft.isPaused()) {
            stop();
            return;
        }

        updatePosition();
        Vec3 movement = drone.getDeltaMovement();
        double horizontalSpeed = Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        double totalSpeed = movement.length();

        float targetVolume = (IDLE_VOLUME
                + (float) horizontalSpeed * HORIZONTAL_VOLUME_GAIN
                + Math.abs((float) movement.y) * VERTICAL_VOLUME_GAIN) * volumeScale;
        float pitchSpeed = Math.max(0.0F, (float) totalSpeed - PITCH_SPEED_DEAD_ZONE);
        float targetPitch = Mth.clamp(BASE_PITCH + pitchSpeed * SPEED_PITCH_GAIN,
                MIN_PITCH, MAX_PITCH);
        this.volume = Mth.lerp(0.10F, this.volume, Mth.clamp(targetVolume, 0.0F, 1.0F));
        this.pitch = Mth.lerp(0.04F, this.pitch, targetPitch);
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
        this.y = drone.getY();
        this.z = drone.getZ();
    }
}
