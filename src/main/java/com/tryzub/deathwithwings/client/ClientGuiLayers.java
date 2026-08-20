package com.tryzub.deathwithwings.client;

import cn.tryzub.mig29.client.FlightHud;
import cn.tryzub.mig29.client.FlightViewController;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.isometricatlas.client.MinimapHud;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

/**
 * Owns every custom HUD layer in the integrated mod.
 *
 * <p>NeoForge's {@code Gui} uses {@code GuiLayerManager}, so replacing a private
 * {@code LayeredDraw} field by reflection (the old Forge implementation) can no
 * longer work.  Keeping registration in one place also prevents a controller
 * from restoring an old layer list and accidentally removing another HUD.</p>
 */
@EventBusSubscriber(modid = DeathWithWingsMod.MODID,
        bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClientGuiLayers {
    private static final Set<ResourceLocation> REMOTE_HELMET_REPLACED_LAYERS = Set.of(
            VanillaGuiLayers.CROSSHAIR,
            VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.PLAYER_HEALTH,
            VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH,
            VanillaGuiLayers.AIR_LEVEL,
            VanillaGuiLayers.EXPERIENCE_LEVEL
    );

    private ClientGuiLayers() {
    }

    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(DeathWithWingsMod.id("minimap_hud"), MinimapHud::render);
        event.registerAboveAll(DeathWithWingsMod.id("ak47_status_hud"), ClientAk47Controller::renderHud);
        event.registerAboveAll(DeathWithWingsMod.id("intercom_status_hud"), ClientIntercomController::renderHud);
        event.registerAboveAll(DeathWithWingsMod.id("drone_control_hud"), DroneHudOverlay::render);
        event.registerAboveAll(DeathWithWingsMod.id("mig29_flight_hud"), FlightHud::render);
        event.registerAboveAll(DeathWithWingsMod.id("remote_helmet_hud"), RemoteHelmetHudOverlay::render);
    }

    @SubscribeEvent
    public static void suppressReplacedVanillaLayers(RenderGuiLayerEvent.Pre event) {
        ResourceLocation layer = event.getName();
        if (!ResourceLocation.DEFAULT_NAMESPACE.equals(layer.getNamespace())) {
            return;
        }

        // Both control modes provide a complete, independent HUD.  Only
        // vanilla layers are cancelled; the named deathwithwings layers above
        // remain active and therefore cannot disappear with them.
        if (ClientDroneController.isControlling() || FlightViewController.isActive()) {
            event.setCanceled(true);
            return;
        }

        if (RemoteHelmetHudOverlay.isActive() && REMOTE_HELMET_REPLACED_LAYERS.contains(layer)) {
            event.setCanceled(true);
        }
    }
}
