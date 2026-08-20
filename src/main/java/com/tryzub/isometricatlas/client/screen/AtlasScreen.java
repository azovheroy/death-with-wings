package com.tryzub.isometricatlas.client.screen;

import com.tryzub.isometricatlas.client.MapManager;
import com.tryzub.isometricatlas.client.LiveImageSettings;
import com.tryzub.isometricatlas.client.render.WorldSceneRenderer;
import com.tryzub.isometricatlas.client.render.VanillaAtlasStyle;
import com.tryzub.deathwithwings.client.ArtilleryClientState;
import com.tryzub.deathwithwings.client.MissileClientState;
import com.tryzub.deathwithwings.client.RocketClientState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class AtlasScreen extends Screen {
    private static final double MIN_HALF_SPAN = 12.0;
    // The fullscreen atlas never shows more than 800 blocks across.
    private static final double MAX_HALF_SPAN = 400.0;
    private static final double MAX_DRAG_EVENT_DELTA = 64.0;
    private static final double ROTATION_DEGREES_PER_PIXEL = 0.35;
    private static final float DEFAULT_MAP_YAW = 45.0F;
    private final MapManager manager;
    private double centerWorldX;
    private double centerWorldZ;
    private double halfSpan = 192.0;
    private boolean initializedView;
    private boolean dragging;
    private boolean rotating;
    private boolean refreshAfterDrag;
    private double lastDragMouseX = Double.NaN;
    private double lastDragMouseY = Double.NaN;
    private double lastRotateMouseX = Double.NaN;
    private Button resetViewButton;

    public AtlasScreen(MapManager manager) {
        super(Component.translatable("screen.isometricatlas.title"));
        this.manager = manager;
    }

    @Override
    protected void init() {
        if (!initializedView && minecraft != null && minecraft.player != null) {
            centerWorldX = minecraft.player.getX();
            centerWorldZ = minecraft.player.getZ();
            halfSpan = Math.min(
                    MAX_HALF_SPAN,
                    WorldSceneRenderer.INSTANCE.fitLiveHalfSpan(manager, mapArea()));
            initializedView = true;
        }
        resetViewButton = addRenderableWidget(Button.builder(
                        Component.translatable("screen.isometricatlas.reset_view"),
                        button -> resetView())
                .bounds(Math.max(4, width - 76), 5, 68, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderAtlas(graphics, mouseX, mouseY, partialTick, true);
    }

    void renderBehindStrikeMenu(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick) {
        renderAtlas(graphics, mouseX, mouseY, partialTick, false);
    }

    private void renderAtlas(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick,
            boolean allowBlockSelection) {
        constrainViewCenter();
        VanillaAtlasStyle.drawScreenBackground(graphics, 0, 0, width, height);
        WorldSceneRenderer.Area area = mapArea();
        drawFogBackdrop(graphics, area);

        net.minecraft.core.BlockPos hoveredBlock = allowBlockSelection
                && !dragging
                && !rotating
                && area.contains(mouseX, mouseY)
                ? WorldSceneRenderer.INSTANCE.pickDisplayedBlock(
                        mouseX,
                        mouseY,
                        area)
                : null;
        if (hoveredBlock != null
                && !manager.isLiveAt(
                        hoveredBlock.getX() + 0.5,
                        hoveredBlock.getZ() + 0.5)) {
            hoveredBlock = null;
        }
        WorldSceneRenderer.INSTANCE.renderAndBlit(
                graphics,
                area,
                manager,
                centerWorldX,
                centerWorldZ,
                halfSpan,
                refreshAfterDrag
                        ? 0L
                        : dragging || rotating
                        ? LiveImageSettings.atlasDragFrameIntervalNanos()
                        : LiveImageSettings.atlasIdleFrameIntervalNanos(),
                true,
                hoveredBlock);
        refreshAfterDrag = false;

        drawBorder(graphics, area);
        Component heading = Component.translatable("screen.isometricatlas.live_feed.title");
        graphics.drawString(
                font,
                heading,
                (width - font.width(heading)) / 2,
                9,
                0xff404040,
                false);
        ArtilleryClientState.renderOnAtlas(
                graphics,
                area.y() + 8);
        MissileClientState.renderOnAtlas(
                graphics,
                area.y() + 8);
        RocketClientState.renderOnAtlas(
                graphics,
                area.y() + 8);
        if (allowBlockSelection && resetViewButton != null) {
            resetViewButton.render(graphics, mouseX, mouseY, partialTick);
        }
        // Do not call Screen.render here. Its default implementation invokes the
        // in-world menu blur after our map and overlays are drawn.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        WorldSceneRenderer.Area area = mapArea();
        if (!area.contains(mouseX, mouseY)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            net.minecraft.core.BlockPos block =
                    WorldSceneRenderer.INSTANCE.pickDisplayedBlock(
                    mouseX,
                    mouseY,
                    area);
            if (block != null
                    && manager.isLiveAt(
                            block.getX() + 0.5,
                            block.getZ() + 0.5)) {
                resetDragAnchor();
                if (minecraft != null) {
                    minecraft.setScreen(new StrikeTargetScreen(
                            this,
                            manager,
                            block));
                }
            }
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = true;
            lastDragMouseX = mouseX;
            lastDragMouseY = mouseY;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            rotating = true;
            lastRotateMouseX = mouseX;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            refreshAfterDrag = dragging;
            dragging = false;
            resetDragAnchor();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            refreshAfterDrag = rotating;
            rotating = false;
            lastRotateMouseX = Double.NaN;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX,
            double mouseY,
            int button,
            double dragX,
            double dragY) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragging) {
            if (Double.isNaN(lastDragMouseX) || Double.isNaN(lastDragMouseY)) {
                lastDragMouseX = mouseX;
                lastDragMouseY = mouseY;
                return true;
            }
            double eventDeltaX = mouseX - lastDragMouseX;
            double eventDeltaY = mouseY - lastDragMouseY;
            lastDragMouseX = mouseX;
            lastDragMouseY = mouseY;
            if (Math.abs(eventDeltaX) > MAX_DRAG_EVENT_DELTA
                    || Math.abs(eventDeltaY) > MAX_DRAG_EVENT_DELTA) {
                // Cursor warping, focus changes and some high-polling mice can report
                // a single discontinuous event. Rebase the anchor without panning.
                return true;
            }
            WorldSceneRenderer.PanDelta delta = WorldSceneRenderer.INSTANCE.panDelta(
                    eventDeltaX,
                    eventDeltaY,
                    mapArea(),
                    halfSpan);
            centerWorldX += delta.x();
            centerWorldZ += delta.z();
            constrainViewCenter();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && rotating) {
            if (Double.isNaN(lastRotateMouseX)) {
                lastRotateMouseX = mouseX;
                return true;
            }
            double eventDeltaX = mouseX - lastRotateMouseX;
            lastRotateMouseX = mouseX;
            if (Math.abs(eventDeltaX) > MAX_DRAG_EVENT_DELTA) {
                return true;
            }
            rotateAroundPlayer(eventDeltaX * ROTATION_DEGREES_PER_PIXEL);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY) {
        WorldSceneRenderer.Area area = mapArea();
        if (!area.contains(mouseX, mouseY)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        float focusY = WorldSceneRenderer.INSTANCE.focusHeight(
                manager,
                centerWorldX,
                centerWorldZ);
        WorldSceneRenderer.WorldPoint before = WorldSceneRenderer.INSTANCE.unproject(
                mouseX,
                mouseY,
                manager,
                area,
                centerWorldX,
                centerWorldZ,
                focusY,
                halfSpan);
        halfSpan = clamp(
                halfSpan * Math.pow(0.82, scrollY),
                MIN_HALF_SPAN,
                MAX_HALF_SPAN);
        WorldSceneRenderer.WorldPoint after = WorldSceneRenderer.INSTANCE.unproject(
                mouseX,
                mouseY,
                manager,
                area,
                centerWorldX,
                centerWorldZ,
                focusY,
                halfSpan);
        centerWorldX += before.x() - after.x();
        centerWorldZ += before.z() - after.z();
        constrainViewCenter();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_I) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private WorldSceneRenderer.Area mapArea() {
        return new WorldSceneRenderer.Area(
                12,
                30,
                Math.max(1, width - 24),
                Math.max(1, height - 48));
    }

    private static void drawBorder(
            GuiGraphics graphics,
            WorldSceneRenderer.Area area) {
        VanillaAtlasStyle.drawFrame(
                graphics,
                area.x() - 5,
                area.y() - 5,
                area.width() + 10,
                area.height() + 10);
    }

    private static void drawFogBackdrop(
            GuiGraphics graphics,
            WorldSceneRenderer.Area area) {
        graphics.fillRenderType(
                RenderType.endPortal(),
                area.x(),
                area.y(),
                area.right(),
                area.bottom(),
                0);
    }

    private void resetDragAnchor() {
        lastDragMouseX = Double.NaN;
        lastDragMouseY = Double.NaN;
    }

    private void rotateAroundPlayer(double deltaDegrees) {
        if (minecraft == null || minecraft.player == null || deltaDegrees == 0.0) {
            return;
        }
        double pivotX = minecraft.player.getX();
        double pivotZ = minecraft.player.getZ();
        double relativeX = centerWorldX - pivotX;
        double relativeZ = centerWorldZ - pivotZ;
        double radians = Math.toRadians(deltaDegrees);
        double cosine = Math.cos(radians);
        double sine = Math.sin(radians);
        centerWorldX = pivotX + relativeX * cosine - relativeZ * sine;
        centerWorldZ = pivotZ + relativeX * sine + relativeZ * cosine;
        manager.rotateMapYaw(deltaDegrees);
        constrainViewCenter();
    }

    private void resetView() {
        rotating = false;
        lastRotateMouseX = Double.NaN;
        double deltaDegrees = DEFAULT_MAP_YAW - manager.mapYawDegrees();
        if (Math.abs(deltaDegrees) > 0.0001) {
            rotateAroundPlayer(deltaDegrees);
            refreshAfterDrag = true;
        }
    }

    private void constrainViewCenter() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        double liveHalfWidth = (manager.liveRadius() + 1.0) * 16.0;
        centerWorldX = clamp(
                centerWorldX,
                minecraft.player.getX() - liveHalfWidth,
                minecraft.player.getX() + liveHalfWidth);
        centerWorldZ = clamp(
                centerWorldZ,
                minecraft.player.getZ() - liveHalfWidth,
                minecraft.player.getZ() + liveHalfWidth);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
