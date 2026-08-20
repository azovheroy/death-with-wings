package cn.tryzub.mig29.client;

import cn.tryzub.mig29.entity.Mig29Entity;
import cn.tryzub.mig29.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Cockpit/chase-view engine bed, adapted from the user's drone flight sound. */
final class Mig29EngineSoundInstance extends AbstractTickableSoundInstance {
    private final Mig29Entity plane;

    Mig29EngineSoundInstance(Mig29Entity plane) {
        super(ModSounds.ENGINE_LOOP.get(), SoundSource.NEUTRAL,
                SoundInstance.createUnseededRandom());
        this.plane = plane;
        looping = true;
        delay = 0;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = 0.58F;
        pitch = 0.86F;
        x = plane.getX();
        y = plane.getY();
        z = plane.getZ();
    }

    @Override
    public void tick() {
        if (plane.isRemoved() || plane.isWaterDisabled()
                || !FlightViewController.isActive() || !plane.isEngineRunning()) {
            stop();
            return;
        }
        x = plane.getX();
        y = plane.getY();
        z = plane.getZ();
        float power = Math.max(0F, plane.getThrottle());
        volume = 0.44F + power * 0.28F;
        pitch = 0.82F + power * 0.22F;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    void stopSound() {
        stop();
    }
}
