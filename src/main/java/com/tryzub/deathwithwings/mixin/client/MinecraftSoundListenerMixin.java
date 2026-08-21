package com.tryzub.deathwithwings.mixin.client;

import com.tryzub.deathwithwings.client.DronePauseAudioIsolation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
public abstract class MinecraftSoundListenerMixin {
    @Group(name = "pausedAudioRedirect", min = 1, max = 1)
    @Redirect(
            method = "runTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/sounds/SoundManager;updateSource(Lnet/minecraft/client/Camera;)V"),
            remap = false,
            require = 0)
    private void deathwithwings$suppressPausedDroneListenerUpdatesOfficial(
            SoundManager manager, Camera camera) {
        updateListenerUnlessPaused(manager, camera);
    }

    @Group(name = "pausedAudioRedirect", min = 1, max = 1)
    @Redirect(
            method = "m_91383_",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/sounds/SoundManager;m_120361_(Lnet/minecraft/client/Camera;)V"),
            remap = false,
            require = 0)
    private void deathwithwings$suppressPausedDroneListenerUpdatesSrg(
            SoundManager manager, Camera camera) {
        updateListenerUnlessPaused(manager, camera);
    }

    private static void updateListenerUnlessPaused(SoundManager manager, Camera camera) {
        if (!DronePauseAudioIsolation.shouldSuppressListenerUpdate()) {
            manager.updateSource(camera);
        }
    }
}
