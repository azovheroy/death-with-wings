package com.tryzub.deathwithwings.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;

public final class ArtilleryClientState {
    private static long endMillis;
    private static long firstImpactMillis;

    private ArtilleryClientState() {
    }

    public static void update(
            int remainingTicks,
            int firstImpactTicks) {
        long now = System.currentTimeMillis();
        endMillis = remainingTicks <= 0
                ? 0L
                : now + remainingTicks * 50L;
        firstImpactMillis = firstImpactTicks <= 0
                ? 0L
                : now + firstImpactTicks * 50L;
    }

    public static boolean active() {
        return endMillis > System.currentTimeMillis();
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
        long remainingMillis = Math.max(
                0L,
                endMillis - System.currentTimeMillis());
        boolean waitingForFirstImpact =
                System.currentTimeMillis() < firstImpactMillis;
        double seconds = waitingForFirstImpact
                ? Math.max(
                        0L,
                        firstImpactMillis - System.currentTimeMillis())
                        / 1000.0D
                : remainingMillis / 1000.0D;
        String translationKey = waitingForFirstImpact
                ? "hud.deathwithwings.strike.artillery.first_impact"
                : "hud.deathwithwings.strike.artillery.active";
        String text = I18n.get(translationKey, seconds);
        int stableWidth = Math.max(
                minecraft.font.width(I18n.get(
                        "hud.deathwithwings.strike.artillery.first_impact",
                        888.88D)),
                minecraft.font.width(I18n.get(
                        "hud.deathwithwings.strike.artillery.active",
                        888.88D)));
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
