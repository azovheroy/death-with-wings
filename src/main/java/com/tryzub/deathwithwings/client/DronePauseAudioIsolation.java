package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keeps custom drone-camera audio silent while a pausing screen is open. */
@Mod.EventBusSubscriber(modid = DeathWithWingsMod.MODID, value = Dist.CLIENT)
public final class DronePauseAudioIsolation {
    private static boolean isolated;
    private static Screen isolatedScreen;

    private DronePauseAudioIsolation() {
    }

    /** Called by the client mixin at vanilla's SoundManager.updateSource call site. */
    public static boolean shouldSuppressListenerUpdate() {
        return isolated && ClientDroneController.isControlling();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (!ClientDroneController.isControlling() || next == null || !next.isPauseScreen()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        isolated = true;
        isolatedScreen = next;
        minecraft.getSoundManager().stop();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSoundPlay(PlaySoundEvent event) {
        if (isolated) {
            event.setSound(null);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!isolated) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Screen current = minecraft.screen;
        if (!ClientDroneController.isControlling() || current == null || current != isolatedScreen) {
            isolated = false;
            isolatedScreen = null;
        }
    }
}
