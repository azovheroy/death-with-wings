package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

public final class EconomyClientController {
    private static final KeyMapping OPEN_ECONOMY = new KeyMapping(
            "key.deathwithwings.open_economy",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            "key.categories.deathwithwings");

    private EconomyClientController() {
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_ECONOMY);
        MinecraftForge.EVENT_BUS.register(EconomyClientController.class);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        while (OPEN_ECONOMY.consumeClick()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || ClientDroneController.isControlling()) {
                continue;
            }
            if (minecraft.screen instanceof EconomyScreen) {
                minecraft.setScreen(null);
            } else {
                ModNetworking.requestEconomy();
                minecraft.setScreen(new EconomyScreen());
            }
        }
    }
}
