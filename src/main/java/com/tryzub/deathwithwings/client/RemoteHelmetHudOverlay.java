package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import cn.tryzub.mig29.client.FlightViewController;
import com.tryzub.isometricatlas.client.LiveImageSettings;
import com.tryzub.isometricatlas.client.MapManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/** Normal-player HUD supplied by every remote-control headgear item. */
public final class RemoteHelmetHudOverlay {
    private static final int ARMOR = 0xFFB8B9C4;
    private static final int AIR = 0xFF56B8FF;
    private static final int HEALTH = 0xFFFF1313;
    private static final int FOOD = 0xFF9D6D43;
    private static final int XP = 0xFF83B35D;
    private static final int GREEN = 0xFF46FF78;
    private static final int DIM_GREEN = 0xAA46FF78;

    private RemoteHelmetHudOverlay() {
    }

    public static boolean isActive() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.screen == null
                && !minecraft.options.hideGui
                && !ClientDroneController.isControlling()
                && !FlightViewController.isActive()
                && RemoteControlHeadgear.isWearing(minecraft.player);
    }

    public static boolean hideAllForSpectator() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.isSpectator()
                && RemoteControlHeadgear.isWearing(minecraft.player);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player.isSpectator()) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (!player.getAbilities().instabuild) {
            renderVitals(graphics, minecraft.font, player, width, height);
        }
        renderCompass(graphics, minecraft.font, minecraft.getCameraEntity(), width);
        renderCoordinates(graphics, minecraft.font, player);
        renderCrosshair(graphics, width, height);
        EntityScannerHud.render(graphics, deltaTracker, width, height);
    }

    private static void renderVitals(GuiGraphics graphics, Font font, Player player, int width, int height) {
        int center = width / 2;
        int halfWidth = 86;
        // Match the vanilla HUD baselines while replacing the icon rows with
        // percentage bars.  The hotbar remains untouched below these rows.
        int bottom = height - 39;

        float health = player.getMaxHealth() <= 0.0F ? 0.0F : player.getHealth() / player.getMaxHealth();
        float hunger = player.getFoodData().getFoodLevel() / 20.0F;
        renderBar(graphics, center - 91, bottom, halfWidth, health, HEALTH);
        renderBar(graphics, center + 5, bottom, halfWidth, hunger, FOOD);

        int secondaryY = height - 49;
        if (player.getArmorValue() > 0) {
            renderBar(graphics, center - 91, secondaryY, halfWidth,
                    player.getArmorValue() / 20.0F, ARMOR);
        }
        if (player.getAirSupply() < player.getMaxAirSupply() || player.isUnderWater()) {
            renderBar(graphics, center + 5, secondaryY, halfWidth,
                    player.getAirSupply() / (float) player.getMaxAirSupply(), AIR);
        }

        int xpY = height - 29;
        renderBar(graphics, center - 91, xpY, 182, player.experienceProgress, XP);
        String level = Integer.toString(player.experienceLevel);
        graphics.drawCenteredString(font, level, center, xpY - 11, XP);
    }

    private static void renderBar(GuiGraphics graphics, int x, int y, int width,
                                  float ratio, int color) {
        ratio = Mth.clamp(ratio, 0.0F, 1.0F);
        graphics.fill(x, y, x + width, y + 8, 0x9908080B);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((width - 2) * ratio), y + 7, color);
        graphics.renderOutline(x, y, width, 8, color & 0xAAFFFFFF);
    }

    private static void renderCoordinates(GuiGraphics graphics, Font font, Player player) {
        int x = 14;
        int y = coordinateTop(graphics);
        graphics.drawString(font, I18n.get("hud.deathwithwings.remote_helmet.coordinates"), x, y, GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "X  %.1f", player.getX()), x, y + 13, DIM_GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Y  %.1f", player.getY()), x, y + 24, DIM_GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "Z  %.1f", player.getZ()), x, y + 35, DIM_GREEN, false);
        ResourceLocation biomeId = player.level().getBiome(player.blockPosition()).unwrapKey()
                .map(key -> key.location())
                .orElse(ResourceLocation.fromNamespaceAndPath("minecraft", "unknown"));
        String biomeKey = "biome." + biomeId.getNamespace() + "." + biomeId.getPath();
        String biomeName = I18n.exists(biomeKey) ? I18n.get(biomeKey) : biomeId.getPath();
        graphics.drawString(font, I18n.get("hud.deathwithwings.remote_helmet.biome"),
                x, y + 52, GREEN, false);
        graphics.drawString(font, biomeName, x, y + 65, DIM_GREEN, false);
    }

    private static int coordinateTop(GuiGraphics graphics) {
        MapManager manager = MapManager.INSTANCE;
        if (!LiveImageSettings.accessEnabled() || !manager.isRenderReady()) {
            return 18;
        }
        int length = Math.max(116, Math.min(184, graphics.guiWidth() / 3));
        int mapWidth = Math.max(38, length / 3);
        int mapSize = Math.max(48, length - mapWidth);
        return mapSize + 22;
    }

    /** Left edge shared by small status readouts that accompany the helmet HUD. */
    public static int auxiliaryStatusX() {
        return 14;
    }

    /** First free line directly below the biome value. */
    public static int auxiliaryStatusY(GuiGraphics graphics) {
        return coordinateTop(graphics) + 80;
    }

    /** Strike timers sit below the top compass/position readout. */
    public static int strikeStatusY(GuiGraphics graphics) {
        return 53;
    }

    public static int strikeStatusX(GuiGraphics graphics, int textWidth) {
        return (graphics.guiWidth() - textWidth) / 2;
    }

    private static void renderCompass(GuiGraphics graphics, Font font, Entity camera, int width) {
        if (camera == null) {
            return;
        }
        int center = width / 2;
        int top = 13;
        graphics.hLine(center - 150, center + 150, top + 14, DIM_GREEN);
        graphics.vLine(center, top + 8, top + 20, GREEN);
        float yaw = Mth.wrapDegrees(camera.getYRot());
        for (int mark = 0; mark < 360; mark += 5) {
            float delta = Mth.wrapDegrees(mark - yaw);
            int x = center + Math.round(delta * 3.0F);
            if (x < center - 150 || x > center + 150) {
                continue;
            }
            boolean cardinal = mark % 90 == 0;
            int tick = cardinal ? 12 : mark % 15 == 0 ? 8 : 5;
            graphics.vLine(x, top + 14 - tick, top + 14 + tick / 2, cardinal ? GREEN : DIM_GREEN);
            if (cardinal || mark % 15 == 0) {
                graphics.drawCenteredString(font, directionLabel(mark), x, top + 24,
                        cardinal ? GREEN : DIM_GREEN);
            }
        }
    }

    private static String directionLabel(int angle) {
        return switch (Math.floorMod(angle, 360)) {
            case 0 -> "S";
            case 90 -> "W";
            case 180 -> "N";
            case 270 -> "E";
            default -> Integer.toString(angle);
        };
    }

    private static void renderCrosshair(GuiGraphics graphics, int width, int height) {
        int x = width / 2;
        int y = height / 2;
        graphics.hLine(x - 12, x - 4, y, GREEN);
        graphics.hLine(x + 4, x + 12, y, GREEN);
        graphics.vLine(x, y - 12, y - 4, GREEN);
        graphics.vLine(x, y + 4, y + 12, GREEN);
        graphics.renderOutline(x - 2, y - 2, 5, 5, DIM_GREEN);
    }
}
