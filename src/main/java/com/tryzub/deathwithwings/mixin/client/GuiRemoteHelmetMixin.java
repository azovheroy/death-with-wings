package com.tryzub.deathwithwings.mixin.client;

import com.tryzub.deathwithwings.client.RemoteHelmetHudOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiRemoteHelmetMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void deathwithwings$hideSpectatorHelmetHud(GuiGraphics graphics, DeltaTracker deltaTracker,
                                                        CallbackInfo callback) {
        if (RemoteHelmetHudOverlay.hideAllForSpectator()) {
            callback.cancel();
        }
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void deathwithwings$replaceCrosshair(GuiGraphics graphics, DeltaTracker deltaTracker,
                                                  CallbackInfo callback) {
        if (RemoteHelmetHudOverlay.isActive()) {
            callback.cancel();
        }
    }

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true)
    private void deathwithwings$replaceSurvivalBars(GuiGraphics graphics, CallbackInfo callback) {
        if (RemoteHelmetHudOverlay.isActive()) {
            callback.cancel();
        }
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void deathwithwings$replaceExperienceBar(GuiGraphics graphics, int x, CallbackInfo callback) {
        if (RemoteHelmetHudOverlay.isActive()) {
            callback.cancel();
        }
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void deathwithwings$replaceExperienceLevel(GuiGraphics graphics, DeltaTracker deltaTracker,
                                                        CallbackInfo callback) {
        if (RemoteHelmetHudOverlay.isActive()) {
            callback.cancel();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void deathwithwings$renderRemoteHelmetHud(GuiGraphics graphics, DeltaTracker deltaTracker,
                                                       CallbackInfo callback) {
        RemoteHelmetHudOverlay.render(graphics, deltaTracker);
    }
}
