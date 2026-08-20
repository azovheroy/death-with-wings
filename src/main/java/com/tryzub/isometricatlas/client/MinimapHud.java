package com.tryzub.isometricatlas.client;

import com.tryzub.isometricatlas.client.render.WorldSceneRenderer;
import com.tryzub.deathwithwings.client.ArtilleryClientState;
import com.tryzub.deathwithwings.client.MissileClientState;
import com.tryzub.deathwithwings.client.RocketClientState;
import com.tryzub.isometricatlas.client.render.VanillaAtlasStyle;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.mojang.logging.LogUtils;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import org.slf4j.Logger;

import java.lang.reflect.Field;

public final class MinimapHud {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Field guiLayersField;
    private static boolean hudInstalled;

    private MinimapHud() {
    }

    public static void installHudLayer(Minecraft minecraft) {
        if (hudInstalled || minecraft.gui == null) {
            return;
        }
        try {
            Field field = findGuiLayersField();
            LayeredDraw existing = (LayeredDraw) field.get(minecraft.gui);
            field.set(minecraft.gui, new LayeredDraw()
                    .add(existing, () -> true)
                    .add(MinimapHud::render));
            hudInstalled = true;
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Unable to install UAV Reconnaissance minimap HUD layer", exception);
        }
    }

    private static Field findGuiLayersField() throws NoSuchFieldException {
        if (guiLayersField != null) {
            return guiLayersField;
        }
        for (Field field : Gui.class.getDeclaredFields()) {
            if (field.getType() == LayeredDraw.class) {
                field.setAccessible(true);
                guiLayersField = field;
                return field;
            }
        }
        throw new NoSuchFieldException("LayeredDraw field on Gui");
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.player.isSpectator()
                && RemoteControlHeadgear.isWearing(minecraft.player)) {
            return;
        }
        ArtilleryClientState.render(graphics);
        MissileClientState.render(graphics);
        RocketClientState.render(graphics);
        MapManager manager = MapManager.INSTANCE;
        if (minecraft.level == null
                || minecraft.player == null
                || minecraft.player.isSpectator()
                || minecraft.screen != null
                || minecraft.options.hideGui
                || !LiveImageSettings.accessEnabled()
                || !manager.isRenderReady()) {
            return;
        }

        int currentLength = Math.max(116, Math.min(184, graphics.guiWidth() / 3));
        int currentWidth = Math.max(38, currentLength / 3);
        int size = Math.max(48, currentLength - currentWidth);
        int left = 8;
        int top = 8;
        WorldSceneRenderer.Area mapArea =
                new WorldSceneRenderer.Area(left + 5, top + 5, size - 10, size - 10);

        double halfSpan = minimapHalfSpan(manager, mapArea);
        WorldSceneRenderer.INSTANCE.renderAndBlit(
                graphics,
                mapArea,
                manager,
                minecraft.player.getX(),
                minecraft.player.getZ(),
                halfSpan,
                LiveImageSettings.minimapFrameIntervalNanos(),
                false,
                null);

        drawFrame(graphics, left, top, size, size);
    }

    private static double minimapHalfSpan(
            MapManager manager,
            WorldSceneRenderer.Area area) {
        return switch (manager.minimapZoomLevel()) {
            case 0 -> 12.0;
            case 1 -> 48.0;
            default -> 84.0;
        };
    }

    private static void drawFrame(
            GuiGraphics graphics,
            int left,
            int top,
            int width,
            int height) {
        VanillaAtlasStyle.drawFrame(graphics, left, top, width, height);
    }
}
