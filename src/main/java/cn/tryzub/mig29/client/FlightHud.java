package cn.tryzub.mig29.client;

import cn.tryzub.mig29.entity.Mig29Entity;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

public final class FlightHud {
    // Match death-with-wings' drone HUD palette and line weights.
    private static final int GREEN = 0xFF46FF78;
    private static final int DIM_GREEN = 0xAA46FF78;
    private static final int LINE = 0xCCB8FFD0;
    private static final int YELLOW = 0xFFF5D64C;
    private static final int RED = 0xFFF15C5C;
    private static final int PANEL_HEIGHT = 132;
    private static final int SIDE_PANEL_MARGIN = 14;
    private static final int ATTITUDE_WIDTH = 96;

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!FlightViewController.isActive() || minecraft.screen != null
                || minecraft.player == null
                || !(minecraft.player.getVehicle() instanceof Mig29Entity plane)) {
            return;
        }

        renderEngineStatus(graphics, minecraft.font, plane, graphics.guiHeight());
        if (!plane.isEngineRunning()) return;

        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        Quaternionf attitude = plane.getRenderOrientation(partial);
        if (ClientEvents.isTargetingViewActive(plane)) {
            renderReticle(graphics, minecraft, plane, partial);
        }
        renderCompass(graphics, minecraft.font, attitude, graphics.guiWidth());
        renderAttitude(graphics, minecraft.font, attitude, graphics.guiWidth(), graphics.guiHeight());
        renderTelemetry(graphics, minecraft.font, plane, graphics.guiHeight());
        if (plane.isStalled() && ((plane.tickCount / 5) & 1) == 0) {
            int centerX = graphics.guiWidth() / 2;
            int warningY = graphics.guiHeight() / 2 - 58;
            graphics.drawCenteredString(minecraft.font, "STALL  -  INCREASE THROTTLE / LOWER NOSE",
                    centerX, warningY, RED);
        }
    }

    private static void renderReticle(GuiGraphics graphics, Minecraft minecraft,
                                      Mig29Entity plane, float partial) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double x = width / 2.0;
        double y = height / 2.0;
        Entity target = plane.getLockTargetId() < 0 || minecraft.level == null
                ? null : minecraft.level.getEntity(plane.getLockTargetId());
        if (target != null) {
            Vec3 point = target.getEyePosition(partial);
            var camera = minecraft.gameRenderer.getMainCamera();
            Vec3 relative = point.subtract(camera.getPosition());
            var look = camera.getLookVector();
            var up = camera.getUpVector();
            var left = camera.getLeftVector();
            double depth = relative.x * look.x + relative.y * look.y + relative.z * look.z;
            if (depth > 0.05D) {
                double focal = height / (2.0D * Math.tan(
                        Math.toRadians(minecraft.options.fov().get() / 2.0D)));
                x = width / 2.0D
                        - (relative.x * left.x + relative.y * left.y + relative.z * left.z) * focal / depth;
                y = height / 2.0D
                        - (relative.x * up.x + relative.y * up.y + relative.z * up.z) * focal / depth;
            }
        }

        float lock = plane.getLockProgress() / 20.0F;
        int red = lock < 0.5F ? Math.round(lock * 2.0F * 255.0F) : 255;
        int green = lock < 0.5F ? 255
                : Math.round((1.0F - (lock - 0.5F) * 2.0F) * 255.0F);
        int color = 0xFF000000 | red << 16 | green << 8;
        int centerX = (int)Math.max(10, Math.min(width - 10, x));
        int centerY = (int)Math.max(10, Math.min(height - 10, y));
        int size = target == null ? 7 : 8;
        cornerBox(graphics, centerX, centerY, size, color);
        graphics.fill(centerX - 2, centerY, centerX + 3, centerY + 1, color);
        graphics.fill(centerX, centerY - 2, centerX + 1, centerY + 3, color);
        if (target != null) {
            boolean showLockText = lock < 1.0F || ((plane.tickCount / 4) & 1) == 0;
            if (showLockText) {
                graphics.pose().pushPose();
                graphics.pose().translate(centerX, centerY + size + 4, 0.0F);
                graphics.pose().scale(0.5F, 0.5F, 1.0F);
                graphics.drawCenteredString(minecraft.font,
                        lock >= 1.0F ? "LOCK" : "LOCKING", 0, 0, color);
                graphics.pose().popPose();
            }
        }
    }

    /** Same 300-pixel strip, tick spacing and cardinal mapping as the drone HUD. */
    private static void renderCompass(GuiGraphics graphics, Font font,
                                      Quaternionf attitude, int width) {
        int center = width / 2;
        int top = 13;
        Vector3f nose = attitude.transform(new Vector3f(0, 0, -1)).normalize();
        float yaw = (float)Mth.wrapDegrees(Math.toDegrees(Math.atan2(-nose.x, nose.z)));

        graphics.hLine(center - 150, center + 150, top + 14, DIM_GREEN);
        graphics.vLine(center, top + 8, top + 20, GREEN);
        for (int mark = 0; mark < 360; mark += 5) {
            float delta = Mth.wrapDegrees(mark - yaw);
            int x = center + Math.round(delta * 3.0F);
            if (x < center - 150 || x > center + 150) {
                continue;
            }
            boolean cardinal = mark % 90 == 0;
            int tickHeight = cardinal ? 12 : mark % 15 == 0 ? 8 : 5;
            graphics.vLine(x, top + 14 - tickHeight / 2, top + 14 + tickHeight / 2,
                    cardinal ? GREEN : DIM_GREEN);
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

    /** Same open, background-free pitch ladder and fixed symbol as the drone HUD. */
    private static void renderAttitude(GuiGraphics graphics, Font font,
                                       Quaternionf attitude, int width, int height) {
        int x = width - SIDE_PANEL_MARGIN - ATTITUDE_WIDTH;
        int y = height / 2 - PANEL_HEIGHT / 2;
        int centerX = x + ATTITUDE_WIDTH / 2;
        int centerY = y + PANEL_HEIGHT / 2;

        Vector3f nose = attitude.transform(new Vector3f(0, 0, -1)).normalize();
        Vector3f up = attitude.transform(new Vector3f(0, 1, 0)).normalize();
        Vector3f right = attitude.transform(new Vector3f(1, 0, 0)).normalize();
        float pitch = (float)Math.toDegrees(Math.asin(Mth.clamp(nose.y, -1.0F, 1.0F)));
        float roll = (float)Math.toDegrees(Math.atan2(-right.y, up.y));
        int horizonY = centerY + Mth.clamp(Math.round(pitch * 1.3F), -42, 42);

        graphics.hLine(x + 16, x + ATTITUDE_WIDTH - 16, centerY, 0x6630FF60);
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, horizonY, 0.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(-roll));
        for (int offset = -36; offset <= 36; offset += 18) {
            if (offset != 0) {
                int tickWidth = Math.abs(offset) == 36 ? 18 : 24;
                graphics.fill(-tickWidth, offset - 1, tickWidth + 1, offset + 1, DIM_GREEN);
            }
        }
        int horizonHalf = Math.max(30, ATTITUDE_WIDTH / 2 - 18);
        graphics.fill(-horizonHalf, -1, horizonHalf + 1, 2, GREEN);
        graphics.fill(-horizonHalf, -10, -horizonHalf + 5, 2, GREEN);
        graphics.fill(horizonHalf - 4, -10, horizonHalf + 1, 2, GREEN);
        graphics.pose().popPose();

        graphics.vLine(centerX, centerY - 5, centerY + 5, LINE);
        graphics.hLine(centerX - 14, centerX + 14, centerY, LINE);
        graphics.drawCenteredString(font, "PITCH " + format0(pitch), centerX, y + 8, GREEN);
        graphics.drawCenteredString(font, "ROLL " + format0(roll),
                centerX, y + PANEL_HEIGHT - 14, GREEN);
    }

    private static void renderTelemetry(GuiGraphics graphics, Font font,
                                        Mig29Entity plane, int height) {
        int x = SIDE_PANEL_MARGIN;
        int y = height / 2 - PANEL_HEIGHT / 2 + 8;
        double metresPerSecond = Math.abs(plane.getSpeed())
                * Mig29Entity.TRAVEL_SPEED_MULTIPLIER * 20.0D;

        graphics.drawString(font, "ALTITUDE", x, y, DIM_GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "  %7.1f m", plane.getY()),
                x, y + 13, GREEN, false);
        graphics.drawString(font, "AIRSPEED", x, y + 31, DIM_GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "  %6.1f m/s", metresPerSecond),
                x, y + 44, GREEN, false);
        graphics.drawString(font, String.format(Locale.ROOT, "THROTTLE  %3.0f%%",
                plane.getThrottle() * 100.0F), x, y + 65, GREEN, false);

        float gear = plane.getGearProgress();
        String gearText;
        int gearColor;
        if (gear <= 0.08F) {
            gearText = "GEAR      DOWN";
            gearColor = GREEN;
        } else if (gear >= 0.92F) {
            gearText = "GEAR      UP";
            gearColor = YELLOW;
        } else {
            gearText = "GEAR      TRANSIT";
            gearColor = DIM_GREEN;
        }
        graphics.drawString(font, gearText, x, y + 83, gearColor, false);
        if (plane.isFlightDisabled()) {
            graphics.drawString(font, "AIRFRAME  DISABLED", x, y + 101, RED, false);
        }
    }

    private static void renderEngineStatus(GuiGraphics graphics, Font font,
                                           Mig29Entity plane, int height) {
        int x = SIDE_PANEL_MARGIN;
        int y = height / 2 - PANEL_HEIGHT / 2 + 127;
        graphics.drawString(font,
                plane.isEngineRunning() ? "ENGINE    RUNNING"
                        : "ENGINE    OFF  [" + Mig29KeyMappings.TOGGLE_ENGINE
                                .getTranslatedKeyMessage().getString() + "]",
                x, y, plane.isEngineRunning() ? GREEN : RED, false);
    }

    private static String format0(float value) {
        return String.format(Locale.ROOT, "%.0f", value);
    }

    private static void cornerBox(GuiGraphics graphics, int centerX, int centerY,
                                  int size, int color) {
        int arm = Math.max(3, size / 2);
        int thickness = 1;
        graphics.fill(centerX - size, centerY - size,
                centerX - size + arm, centerY - size + thickness, color);
        graphics.fill(centerX + size - arm, centerY - size,
                centerX + size, centerY - size + thickness, color);
        graphics.fill(centerX - size, centerY + size - thickness,
                centerX - size + arm, centerY + size, color);
        graphics.fill(centerX + size - arm, centerY + size - thickness,
                centerX + size, centerY + size, color);
        graphics.fill(centerX - size, centerY - size,
                centerX - size + thickness, centerY - size + arm, color);
        graphics.fill(centerX - size, centerY + size - arm,
                centerX - size + thickness, centerY + size, color);
        graphics.fill(centerX + size - thickness, centerY - size,
                centerX + size, centerY - size + arm, color);
        graphics.fill(centerX + size - thickness, centerY + size - arm,
                centerX + size, centerY + size, color);
    }

    private FlightHud() {
    }
}
