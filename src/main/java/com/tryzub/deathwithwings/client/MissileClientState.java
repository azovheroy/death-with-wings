package com.tryzub.deathwithwings.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;

public final class MissileClientState {
    private static long impactMillis;

    private MissileClientState() {
    }

    public static void update(int remainingTicks) {
        impactMillis = remainingTicks <= 0
                ? 0L
                : System.currentTimeMillis() + remainingTicks * 50L;
    }

    public static boolean active() {
        return impactMillis > System.currentTimeMillis();
    }

    public static void render(GuiGraphics graphics) {
        renderAt(graphics, 24, false);
    }

    public static void renderOnAtlas(GuiGraphics graphics, int y) {
        renderAt(graphics, y, true);
    }

    private static void renderAt(
            GuiGraphics graphics,
            int y,
            boolean allowScreen) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!active()
                || minecraft.player == null
                || (!allowScreen && minecraft.screen != null)
                || minecraft.options.hideGui) {
            return;
        }
        double seconds = Math.max(
                0L,
                impactMillis - System.currentTimeMillis()) / 1000.0D;
        String text = I18n.get(
                "hud.deathwithwings.strike.missile.impact",
                seconds);
        int stableWidth = minecraft.font.width(I18n.get(
                "hud.deathwithwings.strike.missile.impact",
                888.88D));
        boolean helmetHud = RemoteHelmetHudOverlay.isActive() && !allowScreen;
        int drawX = helmetHud
                ? RemoteHelmetHudOverlay.strikeStatusX(graphics, stableWidth)
                : (graphics.guiWidth() - stableWidth) / 2;
        int drawY = helmetHud ? RemoteHelmetHudOverlay.strikeStatusY(graphics) : y;
        graphics.drawString(
                minecraft.font,
                text,
                drawX,
                drawY,
                0xffff5555,
                false);
    }
}
