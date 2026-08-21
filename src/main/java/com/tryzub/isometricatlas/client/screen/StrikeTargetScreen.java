package com.tryzub.isometricatlas.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tryzub.deathwithwings.client.ArtilleryClientState;
import com.tryzub.deathwithwings.client.EconomyClientState;
import com.tryzub.deathwithwings.client.MissileClientState;
import com.tryzub.deathwithwings.client.RocketClientState;
import com.tryzub.deathwithwings.client.StrikeMenuIconRenderer;
import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.isometricatlas.client.MapManager;
import net.minecraft.advancements.FrameType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementWidgetType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A small transient strike chooser. Its target exists only for this screen's
 * lifetime and is never written to the atlas archive.
 */
public final class StrikeTargetScreen extends Screen {
    private static final ResourceLocation WINDOW_LOCATION =
            new ResourceLocation("minecraft", "textures/gui/advancements/window.png");
    private static final ResourceLocation STONE_BACKGROUND =
            new ResourceLocation("minecraft", "textures/gui/advancements/backgrounds/stone.png");
    private static final ResourceLocation ADVANCEMENT_WIDGETS =
            new ResourceLocation("minecraft", "textures/gui/advancements/widgets.png");
    private static final Component TITLE =
            Component.translatable("screen.isometricatlas.strike.title");
    private static final Component ARTILLERY_TOOLTIP =
            Component.translatable("screen.isometricatlas.strike.artillery", 5);
    private static final Component MISSILE_TOOLTIP =
            Component.translatable("screen.isometricatlas.strike.missile", 5);
    private static final Component ROCKET_TOOLTIP =
            Component.translatable("screen.isometricatlas.strike.mlrs", 6);
    private static final Component MIG29_TOOLTIP =
            Component.translatable("screen.isometricatlas.strike.mig29", 20);
    private static final Component UNAVAILABLE_TOOLTIP =
            Component.translatable("screen.isometricatlas.strike.unavailable");
    private static final int WINDOW_WIDTH = 146;
    private static final int WINDOW_HEIGHT = 109;
    private static final int BUTTON_SIZE = 26;

    private final AtlasScreen parent;
    private final MapManager manager;
    private final BlockPos target;
    private StrikeButton artilleryButton;
    private StrikeButton missileButton;
    private StrikeButton rocketButton;
    private StrikeButton mig29Button;
    private int panelX;
    private int panelY;

    public StrikeTargetScreen(AtlasScreen parent, MapManager manager, BlockPos target) {
        super(TITLE);
        this.parent = parent;
        this.manager = manager;
        this.target = target.immutable();
    }

    @Override
    protected void init() {
        panelX = (width - WINDOW_WIDTH) / 2;
        panelY = (height - WINDOW_HEIGHT) / 2;
        int buttonY = panelY + 34;

        artilleryButton = addRenderableWidget(new StrikeButton(
                panelX + 23, buttonY, ARTILLERY_TOOLTIP, this::callArtillery, 0));
        missileButton = addRenderableWidget(new StrikeButton(
                panelX + 60, buttonY, MISSILE_TOOLTIP, this::callMissile, 1));
        rocketButton = addRenderableWidget(new StrikeButton(
                panelX + 97, buttonY, ROCKET_TOOLTIP, this::callRocket, 2));
        // The aircraft action occupies its own second row instead of being
        // grouped alongside the three strike options.
        mig29Button = addRenderableWidget(new StrikeButton(
                panelX + 60, buttonY + 33, MIG29_TOOLTIP, this::callMig29, 3));

        boolean locationAvailable = !manager.isUnderground()
                && !manager.isNether()
                && !ArtilleryClientState.active()
                && !MissileClientState.active()
                && !RocketClientState.active();
        artilleryButton.active = locationAvailable
                && EconomyClientState.pointTenths() >= EconomyService.STRIKE_POINT_COST * 10;
        missileButton.active = locationAvailable
                && EconomyClientState.pointTenths() >= EconomyService.STRIKE_POINT_COST * 10;
        rocketButton.active = locationAvailable
                && EconomyClientState.pointTenths() >= EconomyService.ROCKET_STRIKE_POINT_COST * 10;
        mig29Button.active = locationAvailable
                && EconomyClientState.pointTenths() >= 200;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        parent.renderBehindStrikeMenu(graphics, mouseX, mouseY, partialTick);
        renderAdvancementPanel(graphics, panelX, panelY);
        graphics.drawString(
                font,
                TITLE,
                panelX + (WINDOW_WIDTH - font.width(TITLE)) / 2,
                panelY + 6,
                0xFF404040,
                false);
        for (Renderable renderable : renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }

        if (artilleryButton.isHovered()) {
            graphics.renderTooltip(
                    font,
                    artilleryButton.active ? ARTILLERY_TOOLTIP : UNAVAILABLE_TOOLTIP,
                    mouseX,
                    mouseY);
        } else if (missileButton.isHovered()) {
            graphics.renderTooltip(
                    font,
                    missileButton.active ? MISSILE_TOOLTIP : UNAVAILABLE_TOOLTIP,
                    mouseX,
                    mouseY);
        } else if (rocketButton.isHovered()) {
            graphics.renderTooltip(
                    font,
                    rocketButton.active ? ROCKET_TOOLTIP : UNAVAILABLE_TOOLTIP,
                    mouseX,
                    mouseY);
        } else if (mig29Button.isHovered()) {
            graphics.renderTooltip(
                    font,
                    mig29Button.active ? MIG29_TOOLTIP : UNAVAILABLE_TOOLTIP,
                    mouseX,
                    mouseY);
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void callArtillery() {
        ModNetworking.requestArtilleryStrike(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        closeToGame();
    }

    private void callMissile() {
        ModNetworking.requestMissileStrike(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        closeToGame();
    }

    private void callRocket() {
        ModNetworking.requestRocketStrike(
                target.getX() + 0.5,
                target.getY(),
                target.getZ() + 0.5);
        closeToGame();
    }

    private void callMig29() {
        ModNetworking.requestMig29Deployment(
                target.getX() + 0.5,
                target.getY(),
                target.getZ() + 0.5);
        closeToGame();
    }

    private void closeToGame() {
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    private static void renderAdvancementPanel(GuiGraphics graphics, int x, int y) {
        RenderSystem.enableBlend();
        int insideLeft = x + 9;
        int insideTop = y + 18;
        int insideRight = x + WINDOW_WIDTH - 9;
        int insideBottom = y + WINDOW_HEIGHT - 9;
        graphics.enableScissor(insideLeft, insideTop, insideRight, insideBottom);
        for (int tileX = insideLeft; tileX < insideRight; tileX += 16) {
            for (int tileY = insideTop; tileY < insideBottom; tileY += 16) {
                graphics.blit(STONE_BACKGROUND, tileX, tileY, 0.0F, 0.0F, 16, 16, 16, 16);
            }
        }
        graphics.disableScissor();
        // The vanilla advancement window is a fixed 252 x 140 texture. Draw
        // its eight border slices explicitly so a compact window retains the
        // real right-hand corners instead of cropping them away.
        int centerWidth = WINDOW_WIDTH - 18;
        int centerHeight = WINDOW_HEIGHT - 27;
        graphics.blit(WINDOW_LOCATION, x, y, 0, 0, 9, 18);
        graphics.blit(WINDOW_LOCATION, x + 9, y, 9, 0, centerWidth, 18);
        graphics.blit(WINDOW_LOCATION, x + WINDOW_WIDTH - 9, y, 243, 0, 9, 18);
        graphics.blit(WINDOW_LOCATION, x, y + 18, 0, 18, 9, centerHeight);
        graphics.blit(WINDOW_LOCATION, x + WINDOW_WIDTH - 9, y + 18,
                243, 18, 9, centerHeight);
        graphics.blit(WINDOW_LOCATION, x, y + WINDOW_HEIGHT - 9, 0, 131, 9, 9);
        graphics.blit(WINDOW_LOCATION, x + 9, y + WINDOW_HEIGHT - 9,
                9, 131, centerWidth, 9);
        graphics.blit(WINDOW_LOCATION, x + WINDOW_WIDTH - 9, y + WINDOW_HEIGHT - 9,
                243, 131, 9, 9);
    }

    private static final class StrikeButton extends AbstractButton {
        private final Runnable action;
        private final int iconType;

        private StrikeButton(int x, int y, Component narration, Runnable action, int iconType) {
            super(x, y, BUTTON_SIZE, BUTTON_SIZE, narration);
            this.action = action;
            this.iconType = iconType;
        }

        @Override
        public void onPress() {
            if (active) {
                action.run();
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            AdvancementWidgetType type =
                    active && isHoveredOrFocused()
                            ? AdvancementWidgetType.OBTAINED
                            : AdvancementWidgetType.UNOBTAINED;
            graphics.blit(ADVANCEMENT_WIDGETS, getX(), getY(), FrameType.TASK.getTexture(),
                    128 + type.getIndex() * 26, width, height);
            if (iconType == 3) {
                graphics.renderItem(
                        new ItemStack(cn.tryzub.mig29.registry.ModItems.MIG29_DEPLOYER.get()),
                        getX() + 5,
                        getY() + 5);
            } else if (iconType == 1) {
                StrikeMenuIconRenderer.renderMissile(graphics, getX() + 13, getY() + 13);
            } else if (iconType == 2) {
                StrikeMenuIconRenderer.renderRocket(graphics, getX() + 13, getY() + 13);
            } else {
                graphics.renderItem(new ItemStack(ModItems.BOMB.get()), getX() + 5, getY() + 5);
            }
            if (!active) {
                graphics.fill(getX() + 3, getY() + 3, getX() + 23, getY() + 23, 0x99000000);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
