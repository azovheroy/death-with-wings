package com.tryzub.isometricatlas.client.render;

import net.minecraft.client.gui.GuiGraphics;

public final class VanillaAtlasStyle {
    private static final int PANEL = 0xffc6c6c6;
    private static final int HIGHLIGHT = 0xffffffff;
    private static final int LIGHT_EDGE = 0xffe0e0e0;
    private static final int DARK_EDGE = 0xff555555;
    private static final int SHADOW = 0xff707070;

    private VanillaAtlasStyle() {
    }

    public static void drawScreenBackground(
            GuiGraphics graphics,
            int x,
            int y,
            int width,
            int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        graphics.fill(x, y, x + width, y + height, PANEL);
    }

    public static void drawPanel(
            GuiGraphics graphics,
            int x,
            int y,
            int width,
            int height) {
        drawScreenBackground(graphics, x, y, width, height);
        drawFrame(graphics, x, y, width, height);
    }

    public static void drawFrame(
            GuiGraphics graphics,
            int x,
            int y,
            int width,
            int height) {
        if (width < 12 || height < 12) {
            return;
        }

        // A thick, rounded advancement-window ring. The one-pixel corner cuts,
        // inset highlight and two-pixel drop shadow retain the vanilla GUI
        // character without stretching a node sprite over a large rectangle.
        graphics.fill(x + 2, y, x + width - 2, y + 5, PANEL);
        graphics.fill(x + 2, y + height - 5, x + width - 2, y + height, PANEL);
        graphics.fill(x, y + 2, x + 5, y + height - 2, PANEL);
        graphics.fill(x + width - 5, y + 2, x + width, y + height - 2, PANEL);

        graphics.fill(x + 2, y, x + width - 2, y + 1, HIGHLIGHT);
        graphics.fill(x, y + 2, x + 1, y + height - 2, HIGHLIGHT);
        graphics.fill(x + 1, y + 1, x + width - 2, y + 2, LIGHT_EDGE);
        graphics.fill(x + 1, y + 1, x + 2, y + height - 2, LIGHT_EDGE);

        graphics.fill(x + 4, y + 4, x + width - 4, y + 5, DARK_EDGE);
        graphics.fill(x + 4, y + 4, x + 5, y + height - 4, DARK_EDGE);
        graphics.fill(x + 4, y + height - 5, x + width - 4, y + height - 4, SHADOW);
        graphics.fill(x + width - 5, y + 4, x + width - 4, y + height - 4, SHADOW);
        graphics.fill(x + 2, y + height - 1, x + width - 2, y + height, DARK_EDGE);
        graphics.fill(x + width - 1, y + 2, x + width, y + height - 2, DARK_EDGE);
    }
}
