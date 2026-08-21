package com.tryzub.deathwithwings.client;

import cn.tryzub.mig29.client.FlightHud;
import cn.tryzub.mig29.client.FlightViewController;
import com.tryzub.isometricatlas.client.MinimapHud;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;
import java.util.Set;

/** Stable Forge 1.20.1 replacement for the 1.21 LayeredDraw field wrappers. */
@Mod.EventBusSubscriber(modid = "deathwithwings", value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientHudOverlay {
    private static final Set<ResourceLocation> REMOTE_HELMET_REPLACED = Set.of(
            VanillaGuiOverlay.CROSSHAIR.id(),
            VanillaGuiOverlay.PLAYER_HEALTH.id(),
            VanillaGuiOverlay.ARMOR_LEVEL.id(),
            VanillaGuiOverlay.FOOD_LEVEL.id(),
            VanillaGuiOverlay.AIR_LEVEL.id(),
            VanillaGuiOverlay.MOUNT_HEALTH.id(),
            VanillaGuiOverlay.JUMP_BAR.id(),
            VanillaGuiOverlay.EXPERIENCE_BAR.id());

    private ClientHudOverlay() {
    }

    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("combined_hud", (gui, graphics, partialTick, width, height) -> {
            if (FlightViewController.isActive()) {
                FlightHud.render(graphics, partialTick);
            } else if (ClientDroneController.isControlling()) {
                DroneHudOverlay.render(graphics, partialTick);
            } else {
                RemoteHelmetHudOverlay.render(graphics, partialTick);
                ClientAk47Controller.renderHud(graphics, partialTick);
                ClientIntercomController.renderHud(graphics, partialTick);
            }
            MinimapHud.render(graphics, partialTick);
        });
    }

    @SubscribeEvent
    public static void hideReplacedVanillaLayers(RenderGuiOverlayEvent.Pre event) {
        ResourceLocation id = event.getOverlay().id();
        boolean vanilla = Arrays.stream(VanillaGuiOverlay.values())
                .anyMatch(overlay -> overlay.id().equals(id));
        if (!vanilla) {
            return;
        }
        if (FlightViewController.isActive()
                || ClientDroneController.isControlling()
                || RemoteHelmetHudOverlay.hideAllForSpectator()) {
            event.setCanceled(true);
            return;
        }
        if (RemoteHelmetHudOverlay.isActive() && REMOTE_HELMET_REPLACED.contains(id)) {
            event.setCanceled(true);
        }
    }
}
