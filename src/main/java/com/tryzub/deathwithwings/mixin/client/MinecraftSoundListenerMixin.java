package com.tryzub.deathwithwings.mixin.client;

import com.tryzub.deathwithwings.client.DronePauseAudioIsolation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
public abstract class MinecraftSoundListenerMixin {
    @Redirect(
            method = "runTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/sounds/SoundManager;updateSource(Lnet/minecraft/client/Camera;)V"),
            remap = false)
    private void deathwithwings$suppressPausedDroneListenerUpdates(SoundManager manager, Camera camera) {
        if (!DronePauseAudioIsolation.shouldSuppressListenerUpdate()) {
            manager.updateSource(camera);
        }
    }
}
