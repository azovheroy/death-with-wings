package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.LavaTolokaEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = DeathWithWingsMod.MODID, value = Dist.CLIENT)
public final class LavaTolokaVision {
    private LavaTolokaVision() {
    }

    private static boolean isActiveInLava(ViewportEvent event) {
        return ClientDroneController.getActiveEntity() instanceof LavaTolokaEntity
                && event.getCamera().getFluidInCamera() == FogType.LAVA;
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!isActiveInLava(event)) {
            return;
        }
        event.setNearPlaneDistance(-8.0F);
        event.setFarPlaneDistance(96.0F);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!isActiveInLava(event)) {
            return;
        }
        // Keep the long-range spectator-like visibility supplied by onRenderFog,
        // but retain a restrained lava tint instead of making magma transparent
        // and blue like water.
        event.setRed(0.34F);
        event.setGreen(0.16F);
        event.setBlue(0.055F);
    }
}
