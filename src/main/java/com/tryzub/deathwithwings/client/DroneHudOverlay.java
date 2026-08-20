package com.tryzub.deathwithwings.client;

import com.mojang.math.Axis;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

public final class DroneHudOverlay {
    private static final int GREEN = 0xFF46FF78;
    private static final int DIM_GREEN = 0xAA46FF78;
    private static final int BLUE = 0xFF45A7FF;
    private static final int LINE = 0xCCB8FFD0;
    private static final int PANEL_HEIGHT = 132;
    private static final int SIDE_PANEL_MARGIN = 14;
    private static final int ATTITUDE_WIDTH = 96;

    private DroneHudOverlay() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        VampireDroneEntity drone = ClientDroneController.getActiveDrone();
        FpvDroneEntity fpv = ClientDroneController.getActiveFpv();
        TolokaEntity toloka = ClientDroneController.getActiveToloka();
        Minecraft minecraft = Minecraft.getInstance();
        if ((drone == null && fpv == null && toloka == null)
                || minecraft.player == null || minecraft.screen != null) {
            return;
        }

        Entity active = toloka != null ? toloka : fpv != null ? fpv : drone;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Font font = minecraft.font;
        String[] telemetryLines = toloka != null
                ? createTolokaTelemetryLines(toloka, minecraft.player)
                : fpv != null
                ? createFpvTelemetryLines(fpv, minecraft.player)
                : createTelemetryLines(drone, minecraft.player);
        renderDamageFlash(graphics, width, height);
        renderTelemetry(graphics, font, telemetryLines, height);
        renderCompass(graphics, font, active, minecraft.player, width);
        if (toloka == null) {
            renderAttitude(graphics, width, height);
        }
        if (toloka != null) {
            renderTolokaStatus(graphics, font, toloka, width, height);
        } else if (fpv != null) {
            renderFpvStatus(graphics, font, fpv, width, height);
        } else {
            renderDroneHealth(graphics, font, drone, width, height);
        }
        renderCrosshair(graphics, width, height);
        renderTargetMarker(graphics, font, width, height);
        if (toloka != null) {
            renderTolokaDetonation(graphics, font, toloka, width, height);
        }
    }

    private static String[] createTelemetryLines(VampireDroneEntity drone, Player player) {
        double horizontal = drone.getHorizontalSpeed();
        double vertical = drone.getVerticalSpeed();
        double total = drone.getTotalSpeed();
        double distance = player.distanceTo(drone);

        return new String[] {
                String.format(Locale.ROOT, "X   %.2f", drone.getX()),
                String.format(Locale.ROOT, "Y   %.2f", drone.getY()),
                String.format(Locale.ROOT, "Z   %.2f", drone.getZ()),
                I18n.get("screen.deathwithwings.drone_hud.horizontal_speed", format2(horizontal)),
                I18n.get("screen.deathwithwings.drone_hud.vertical_speed", format2(vertical)),
                I18n.get("screen.deathwithwings.drone_hud.total_speed", format2(total)),
                I18n.get("screen.deathwithwings.drone_hud.distance", format2(distance)),
                ammoLine(drone),
                blankAmmoLine(drone)
        };
    }

    private static String ammoLine(VampireDroneEntity drone) {
        String prefix = ClientDroneController.isBlankBombSelected() ? "  " : "> ";
        return drone.hasInfiniteBombs()
                ? prefix + I18n.get("screen.deathwithwings.drone_hud.bombs_infinite")
                : prefix + I18n.get("screen.deathwithwings.drone_hud.bombs", drone.getAmmo());
    }

    private static String blankAmmoLine(VampireDroneEntity drone) {
        String prefix = ClientDroneController.isBlankBombSelected() ? "> " : "  ";
        return drone.hasInfiniteBombs()
                ? prefix + I18n.get("screen.deathwithwings.drone_hud.blank_bombs_infinite")
                : prefix + I18n.get("screen.deathwithwings.drone_hud.blank_bombs", drone.getBlankAmmo());
    }

    private static String[] createFpvTelemetryLines(FpvDroneEntity fpv, Player player) {
        return new String[] {
                String.format(Locale.ROOT, "X   %.2f", fpv.getX()),
                String.format(Locale.ROOT, "Y   %.2f", fpv.getY()),
                String.format(Locale.ROOT, "Z   %.2f", fpv.getZ()),
                I18n.get("screen.deathwithwings.drone_hud.horizontal_speed", format2(fpv.getHorizontalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.vertical_speed", format2(fpv.getVerticalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.total_speed", format2(fpv.getTotalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.distance", format2(player.distanceTo(fpv)))
        };
    }

    private static String[] createTolokaTelemetryLines(TolokaEntity toloka, Player player) {
        return new String[] {
                String.format(Locale.ROOT, "X   %.2f", toloka.getX()),
                String.format(Locale.ROOT, "Y   %.2f", toloka.getY() + TolokaEntity.BODY_CENTER_FROM_BASE),
                String.format(Locale.ROOT, "Z   %.2f", toloka.getZ()),
                I18n.get("screen.deathwithwings.drone_hud.horizontal_speed", format2(toloka.getHorizontalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.vertical_speed", format2(toloka.getVerticalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.total_speed", format2(toloka.getTotalSpeed())),
                I18n.get("screen.deathwithwings.drone_hud.distance", format2(player.distanceTo(toloka)))
        };
    }

    private static String format2(double value) {
        return String.format(Locale.ROOT, "%.2f", Math.abs(value) < 0.005D ? 0.0D : value);
    }

    private static String format0(float value) {
        return String.format(Locale.ROOT, "%.0f", Math.abs(value) < 0.5F ? 0.0F : value);
    }

    private static int telemetryPanelWidth(Font font, String[] lines) {
        int max = 0;
        for (String line : lines) {
            max = Math.max(max, font.width(line));
        }
        return Math.max(96, Math.min(136, max + 20));
    }

    private static void renderTelemetry(GuiGraphics graphics, Font font, String[] lines, int height) {
        int x = SIDE_PANEL_MARGIN;
        int y = height / 2 - PANEL_HEIGHT / 2;
        int textY = y + 8;
        for (String line : lines) {
            graphics.drawString(font, line, x, textY, GREEN, false);
            textY += 14;
        }
    }

    private static void renderCompass(GuiGraphics graphics, Font font, Entity drone, Player player, int width) {
        int center = width / 2;
        int top = 13;
        graphics.hLine(center - 150, center + 150, top + 14, DIM_GREEN);
        graphics.vLine(center, top + 8, top + 20, GREEN);

        float yaw = Mth.wrapDegrees(ClientDroneController.getHudYaw());
        for (int mark = 0; mark < 360; mark += 5) {
            float delta = Mth.wrapDegrees(mark - yaw);
            int x = center + Math.round(delta * 3.0F);
            if (x < center - 150 || x > center + 150) {
                continue;
            }

            boolean cardinal = mark % 90 == 0;
            int h = cardinal ? 12 : (mark % 15 == 0 ? 8 : 5);
            graphics.vLine(x, top + 14 - h, top + 14 + h / 2, cardinal ? GREEN : DIM_GREEN);
            if (cardinal || mark % 15 == 0) {
                String label = directionLabel(mark);
                graphics.drawCenteredString(font, label, x, top + 24, cardinal ? GREEN : DIM_GREEN);
            }
        }

        float playerBearing = bearingFromDroneToPlayer(drone, player);
        float deltaToPlayer = Mth.wrapDegrees(playerBearing - yaw);
        int dotX = center + Math.round(deltaToPlayer * 3.0F);
        if (dotX >= center - 150 && dotX <= center + 150) {
            graphics.fill(dotX - 4, top + 3, dotX + 5, top + 12, BLUE);
            graphics.renderOutline(dotX - 4, top + 3, 9, 9, 0xDDCFEAFF);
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

    private static float bearingFromDroneToPlayer(Entity drone, Player player) {
        double dx = player.getX() - drone.getX();
        double dz = player.getZ() - drone.getZ();
        return (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)));
    }

    private static void renderAttitude(GuiGraphics graphics, int width, int height) {
        int x = width - SIDE_PANEL_MARGIN - ATTITUDE_WIDTH;
        int y = height / 2 - PANEL_HEIGHT / 2;
        int w = ATTITUDE_WIDTH;
        int h = PANEL_HEIGHT;

        int centerX = x + w / 2;
        int centerY = y + h / 2;
        float roll = ClientDroneController.getHudBodyRoll();
        float pitch = ClientDroneController.getHudBodyPitch();
        int horizonY = centerY + Mth.clamp(Math.round(pitch * 1.3F), -42, 42);
        graphics.hLine(x + 16, x + w - 16, centerY, 0x6630FF60);

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, horizonY, 0.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(-roll));
        for (int offset = -36; offset <= 36; offset += 18) {
            if (offset != 0) {
                int tickWidth = Math.abs(offset) == 36 ? 18 : 24;
                graphics.fill(-tickWidth, offset - 1, tickWidth + 1, offset + 1, DIM_GREEN);
            }
        }
        int horizonHalf = Math.max(30, w / 2 - 18);
        graphics.fill(-horizonHalf, -1, horizonHalf + 1, 2, GREEN);
        graphics.fill(-horizonHalf, -10, -horizonHalf + 5, 2, GREEN);
        graphics.fill(horizonHalf - 4, -10, horizonHalf + 1, 2, GREEN);
        graphics.pose().popPose();

        graphics.vLine(centerX, centerY - 5, centerY + 5, LINE);
        graphics.hLine(centerX - 14, centerX + 14, centerY, LINE);
        graphics.drawCenteredString(Minecraft.getInstance().font,
                "PITCH " + format0(pitch), centerX, y + 8, GREEN);
        graphics.drawCenteredString(Minecraft.getInstance().font,
                "ROLL " + format0(roll), centerX, y + h - 14, GREEN);
    }

    private static void renderDroneHealth(GuiGraphics graphics, Font font, VampireDroneEntity drone, int width, int height) {
        float health = Mth.clamp(drone.getDroneHealth(), 0.0F, VampireDroneEntity.MAX_HEALTH);
        float healthRatio = health / VampireDroneEntity.MAX_HEALTH;
        float damageRatio = 1.0F - healthRatio;
        int barWidth = 180;
        int barHeight = 9;
        int x = width / 2 - barWidth / 2;
        int y = height - 34;
        String label = I18n.get("screen.deathwithwings.drone_hud.damage", format0(damageRatio * 100.0F));

        graphics.drawCenteredString(font, label, width / 2, y - 13, GREEN);
        graphics.fill(x, y, x + barWidth, y + barHeight, 0xAA3A0505);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round((barWidth - 2) * healthRatio), y + barHeight - 1, healthColor(healthRatio));
        graphics.renderOutline(x, y, barWidth, barHeight, DIM_GREEN);
    }

    private static void renderFpvStatus(GuiGraphics graphics, Font font, FpvDroneEntity fpv, int width, int height) {
        float healthRatio = Mth.clamp(fpv.getDroneHealth() / FpvDroneEntity.MAX_HEALTH, 0.0F, 1.0F);
        float damageRatio = 1.0F - healthRatio;
        boolean infinitePower = fpv.hasInfinitePower();
        float batteryRatio = infinitePower
                ? 1.0F
                : Mth.clamp(fpv.getBatteryPercent() / 100.0F, 0.0F, 1.0F);
        int barWidth = 90;
        int barHeight = 9;
        int gap = 18;
        int healthX = width / 2 - gap / 2 - barWidth;
        int batteryX = width / 2 + gap / 2;
        int y = height - 34;

        graphics.drawCenteredString(font,
                I18n.get("screen.deathwithwings.drone_hud.damage", format0(damageRatio * 100.0F)),
                healthX + barWidth / 2, y - 13, GREEN);
        graphics.fill(healthX, y, healthX + barWidth, y + barHeight, 0xAA3A0505);
        graphics.fill(healthX + 1, y + 1,
                healthX + 1 + Math.round((barWidth - 2) * healthRatio), y + barHeight - 1,
                healthColor(healthRatio));
        graphics.renderOutline(healthX, y, barWidth, barHeight, DIM_GREEN);

        String batteryLabel = infinitePower
                ? I18n.get("screen.deathwithwings.drone_hud.battery_infinite")
                : I18n.get("screen.deathwithwings.drone_hud.battery", format0(batteryRatio * 100.0F));
        graphics.drawCenteredString(font, batteryLabel, batteryX + barWidth / 2, y - 13, GREEN);
        graphics.fill(batteryX, y, batteryX + barWidth, y + barHeight, 0xAA2C2404);
        graphics.fill(batteryX + 1, y + 1,
                batteryX + 1 + Math.round((barWidth - 2) * batteryRatio), y + barHeight - 1,
                batteryColor(batteryRatio));
        graphics.renderOutline(batteryX, y, barWidth, barHeight, DIM_GREEN);
    }

    private static void renderTolokaStatus(GuiGraphics graphics, Font font, TolokaEntity toloka,
                                           int width, int height) {
        float healthRatio = Mth.clamp(toloka.getDroneHealth() / TolokaEntity.MAX_HEALTH, 0.0F, 1.0F);
        float damageRatio = 1.0F - healthRatio;
        int barWidth = 180;
        int barHeight = 9;
        int x = width / 2 - barWidth / 2;
        int y = height - 34;
        graphics.drawCenteredString(font,
                I18n.get("screen.deathwithwings.drone_hud.damage", format0(damageRatio * 100.0F)),
                width / 2, y - 13, GREEN);
        graphics.fill(x, y, x + barWidth, y + barHeight, 0xAA3A0505);
        graphics.fill(x + 1, y + 1,
                x + 1 + Math.round((barWidth - 2) * healthRatio), y + barHeight - 1,
                healthColor(healthRatio));
        graphics.renderOutline(x, y, barWidth, barHeight, DIM_GREEN);
    }

    private static void renderTolokaDetonation(GuiGraphics graphics, Font font, TolokaEntity toloka,
                                                int width, int height) {
        int progress = toloka.getDetonationProgress();
        if (progress <= 0) {
            return;
        }
        float seconds = Math.max(0.0F, (TolokaEntity.DETONATION_TICKS - progress) / 20.0F);
        String text = I18n.get("screen.deathwithwings.toloka_hud.detonation",
                String.format(Locale.ROOT, "%.1f", seconds));
        int color = (progress / 5) % 2 == 0 ? 0xFFFF3636 : 0xFFFFFFFF;
        graphics.drawCenteredString(font, text, width / 2, height / 2 + 34, color);
    }

    private static int batteryColor(float ratio) {
        if (ratio > 0.5F) {
            return 0xDD45A7FF;
        }
        if (ratio > 0.2F) {
            return 0xDDF5D64C;
        }
        return 0xDDF15C5C;
    }

    private static int healthColor(float ratio) {
        if (ratio > 0.55F) {
            return 0xDD46FF78;
        }
        if (ratio > 0.25F) {
            return 0xDDF5D64C;
        }
        return 0xDDF15C5C;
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

    private static void renderDamageFlash(GuiGraphics graphics, int width, int height) {
        float alpha = ClientDroneController.getDamageFlashAlpha();
        if (alpha <= 0.0F) {
            return;
        }

        int opacity = Mth.clamp(Math.round(alpha * 96.0F), 0, 96);
        graphics.fill(0, 0, width, height, opacity << 24 | 0xFF2020);
    }

    private static void renderTargetMarker(GuiGraphics graphics, Font font, int width, int height) {
        String name = ClientDroneController.getTargetName();
        if (name.isBlank()) {
            return;
        }

        int centerX = width / 2;
        int centerY = height / 2;
        int startX = centerX + 4;
        int startY = centerY - 4;
        int elbowX = startX + 16;
        int elbowY = startY - 16;
        int lineWidth = font.width(name) + 14;

        for (int i = 0; i <= 16; i++) {
            graphics.fill(startX + i, startY - i, startX + i + 2, startY - i + 2, GREEN);
        }
        graphics.hLine(elbowX, elbowX + lineWidth, elbowY, GREEN);
        graphics.drawString(font, name, elbowX + 6, elbowY - 10, GREEN, false);
    }
}

