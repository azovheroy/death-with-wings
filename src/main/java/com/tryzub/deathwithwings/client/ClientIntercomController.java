package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.item.IntercomItem;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;


public final class ClientIntercomController {
    private ClientIntercomController() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(ClientIntercomController.class);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (ClientDroneController.isControlling()
                || event.getAction() != GLFW.GLFW_PRESS
                || event.getKey() != GLFW.GLFW_KEY_TAB) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingIntercom()) {
            return;
        }

        IntercomItem.cycleMode(minecraft.player.getMainHandItem());
        ModNetworking.toggleIntercomMode();
    }

    public static void renderHud(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingIntercom()
                || ClientDroneController.isControlling()
                || cn.tryzub.mig29.client.FlightViewController.isActive()) {
            return;
        }

        ItemStack stack = minecraft.player.getMainHandItem();
        Component mode = Component.translatable(IntercomItem.getHudKey(stack));
        boolean helmetHud = RemoteHelmetHudOverlay.isActive();
        int x = helmetHud ? RemoteHelmetHudOverlay.auxiliaryStatusX() : 8;
        int y = helmetHud ? RemoteHelmetHudOverlay.auxiliaryStatusY(graphics) : graphics.guiHeight() - 82;
        int textWidth = minecraft.font.width(mode);
        graphics.fill(x - 4, y - 3, x + textWidth + 4, y + 10, 0x66000000);
        graphics.drawString(minecraft.font, mode, x, y, 0xFFEFEFEF, false);
    }

    private static boolean isHoldingIntercom() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.getMainHandItem().is(ModItems.INTERCOM.get());
    }

}
