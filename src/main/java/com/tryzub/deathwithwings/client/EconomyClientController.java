package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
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
        NeoForge.EVENT_BUS.register(EconomyClientController.class);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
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
