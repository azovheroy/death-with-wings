package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tryzub.deathwithwings.economy.EconomyRules;
import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.function.BooleanSupplier;

public final class EconomyScreen extends Screen {
    private static final ResourceLocation WINDOW_LOCATION =
            ResourceLocation.withDefaultNamespace("textures/gui/advancements/window.png");
    private static final ResourceLocation STONE_BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/gui/advancements/backgrounds/stone.png");
    private static final ResourceLocation TASK_FRAME =
            ResourceLocation.withDefaultNamespace("advancements/task_frame_unobtained");
    private static final ResourceLocation TASK_FRAME_HOVERED =
            ResourceLocation.withDefaultNamespace("advancements/task_frame_obtained");
    private static final ResourceLocation RECONNAISSANCE_ICON =
            ResourceLocation.fromNamespaceAndPath(
                    "deathwithwings",
                    "textures/gui/reconnaissance_strikes.png");
    private static final int WINDOW_WIDTH = 252;
    private static final int WINDOW_HEIGHT = 140;
    private static final int INSIDE_X = 9;
    private static final int INSIDE_Y = 18;
    private static final int INSIDE_WIDTH = 234;
    private static final int INSIDE_HEIGHT = 113;
    private static final int ARMY_ROW_HEIGHT = 29;
    private static final int ARMY_VISIBLE_ROWS = 3;
    private static final int ARMY_OFFER_COUNT = 11;
    private static final int TITLE_COLOR = 0xFF404040;
    private static final int INSUFFICIENT_COLOR = 0xFFFF5555;
    private static final int ARMY_ICON_COLOR = 0xFF4B5320;
    private static final int NOMO_ICON_COLOR = 0xFF080808;
    private static final float ICON_LABEL_SCALE = 0.65F;
    private static final int OFFER_NAME_MAX_WIDTH = 62;
    private static final int OFFER_NAME_SCROLL_PAUSE = 28;
    private static final int OFFER_NAME_SCROLL_STEP_MS = 70;

    private Page page = Page.ROOT;
    private EditBox fundraiserInput;
    private Button fundraiserButton;
    private Button cancelFundraiserButton;
    private int panelX;
    private int panelY;
    private int armyScrollIndex;
    private boolean renderedReconnaissanceUnlocked;

    public EconomyScreen() {
        super(Component.translatable("screen.deathwithwings.economy"));
    }

    @Override
    protected void init() {
        panelX = (width - WINDOW_WIDTH) / 2;
        panelY = (height - WINDOW_HEIGHT) / 2;
        switch (page) {
            case ROOT -> initRoot();
            case ARMY -> initArmy();
            case NOMOBANK -> initNomobank();
        }
    }

    private void initRoot() {
        int y = panelY + INSIDE_Y + INSIDE_HEIGHT / 2 - 13;
        TextIconButton army = new TextIconButton(
                panelX + INSIDE_X + INSIDE_WIDTH / 4 - 13,
                y,
                font,
                Component.literal("Army"),
                ARMY_ICON_COLOR,
                Component.literal("Army"),
                () -> openPage(Page.ARMY));
        army.setTooltip(Tooltip.create(Component.literal("Army")));
        addRenderableWidget(army);

        TextIconButton bank = new TextIconButton(
                panelX + INSIDE_X + INSIDE_WIDTH * 3 / 4 - 13,
                y,
                font,
                Component.literal("NOMO"),
                NOMO_ICON_COLOR,
                Component.literal("Nomobank"),
                () -> openPage(Page.NOMOBANK));
        bank.setTooltip(Tooltip.create(Component.literal("Nomobank")));
        addRenderableWidget(bank);
    }

    private void initArmy() {
        addBackButton();
        renderedReconnaissanceUnlocked = EconomyClientState.reconnaissanceUnlocked();
        addReconnaissancePurchaseButton(0);
        addArmyPurchaseButtons(1, EconomyService.OFFER_VAMPIRE, 100, 500_000L);
        addArmyPurchaseButtons(2, EconomyService.OFFER_TOLOKA, 50, 250_000L);
        addArmyPurchaseButtons(3, EconomyService.OFFER_MIG29_MISSILE, 20, 100_000L);
        addArmyPurchaseButtons(4, EconomyService.OFFER_FPV, 10, 50_000L);
        addArmyPurchaseButtons(5, EconomyService.OFFER_REMOTE_CONTROL_VISOR, 8, 40_000L);
        addArmyPurchaseButtons(6, EconomyService.OFFER_INTERCOM, 5, 25_000L);
        addArmyPurchaseButtons(7, EconomyService.OFFER_BOMBS, 2, 10_000L);
        addArmyPurchaseButtons(8, EconomyService.OFFER_REPAIR_KIT, 2, 10_000L);
        addArmyPurchaseButtons(9, EconomyService.OFFER_BLANK_BOMB, 1, 5_000L);
        addArmyPurchaseButtons(10, EconomyService.OFFER_BULLETS, 1, 5_000L);
    }

    private void addReconnaissancePurchaseButton(int index) {
        int y = armyRowY(index) + 4;
        boolean visible = isArmyOfferVisible(index);
        boolean unlocked = EconomyClientState.reconnaissanceUnlocked();
        CostButton pointsButton = new CostButton(
                panelX + 100,
                y,
                138,
                20,
                unlocked
                        ? Component.translatable("screen.deathwithwings.activated")
                        : Component.literal(formatPoints(EconomyService.RECONNAISSANCE_POINT_TENTHS_COST) + " P"),
                button -> purchase(EconomyService.OFFER_RECONNAISSANCE, true),
                () -> !EconomyClientState.reconnaissanceUnlocked()
                        && EconomyClientState.pointTenths()
                        >= EconomyService.RECONNAISSANCE_POINT_TENTHS_COST);
        pointsButton.visible = visible;
        pointsButton.active = visible && !unlocked;
        addRenderableWidget(pointsButton);
    }

    private void addArmyPurchaseButtons(int index, int offerId, int pointTenths, long money) {
        int y = armyRowY(index) + 4;
        boolean visible = isArmyOfferVisible(index);
        CostButton pointsButton = new CostButton(
                panelX + 100,
                y,
                46,
                20,
                Component.literal(formatPoints(pointTenths) + " P"),
                button -> purchase(offerId, true),
                () -> EconomyClientState.pointTenths() >= pointTenths);
        pointsButton.visible = visible;
        pointsButton.active = visible;
        addRenderableWidget(pointsButton);

        CostButton moneyButton = new CostButton(
                panelX + 150,
                y,
                88,
                20,
                Component.literal(formatMoney(money)),
                button -> purchase(offerId, false),
                () -> EconomyClientState.money() >= money);
        moneyButton.visible = visible;
        moneyButton.active = visible;
        addRenderableWidget(moneyButton);
    }

    private void purchase(int offerId, boolean usePoints) {
        ModNetworking.purchaseEconomy(offerId, usePoints);
        ModNetworking.requestEconomy();
    }

    private void initNomobank() {
        addBackButton();
        fundraiserInput = new EditBox(
                font,
                panelX + 14,
                panelY + 52,
                105,
                20,
                Component.translatable("screen.deathwithwings.fundraiser_amount"));
        fundraiserInput.setMaxLength(7);
        fundraiserInput.setFilter(value -> value.isEmpty() || value.chars().allMatch(Character::isDigit));
        fundraiserInput.setHint(Component.literal("100000 - 1000000"));
        fundraiserInput.setResponder(value -> updateFundraiserButton());
        addRenderableWidget(fundraiserInput);

        fundraiserButton = addRenderableWidget(Button.builder(
                        Component.translatable("screen.deathwithwings.start_fundraiser"),
                        button -> submitFundraiser())
                .bounds(panelX + 125, panelY + 52, 113, 20)
                .build());
        cancelFundraiserButton = addRenderableWidget(Button.builder(
                        Component.translatable("screen.deathwithwings.cancel_fundraiser"),
                        button -> {
                            ModNetworking.cancelFundraiser();
                            ModNetworking.requestEconomy();
                        })
                .bounds(panelX + 14, panelY + 102, 224, 17)
                .build());
        updateFundraiserButton();
    }

    private void addBackButton() {
        addRenderableWidget(Button.builder(Component.literal("<"), button -> openPage(Page.ROOT))
                .bounds(panelX + WINDOW_WIDTH - 24, panelY + 3, 16, 13)
                .tooltip(Tooltip.create(Component.translatable("screen.deathwithwings.back")))
                .build());
    }

    private void submitFundraiser() {
        long amount = parsedFundraiserAmount();
        if (amount >= EconomyRules.MIN_FUNDRAISER && amount <= EconomyRules.MAX_FUNDRAISER) {
            ModNetworking.startFundraiser(amount);
            ModNetworking.requestEconomy();
        }
    }

    private void openPage(Page nextPage) {
        page = nextPage;
        rebuildWidgets();
        ModNetworking.requestEconomy();
    }

    @Override
    public void tick() {
        super.tick();
        updateFundraiserButton();
        if (page == Page.ARMY
                && renderedReconnaissanceUnlocked != EconomyClientState.reconnaissanceUnlocked()) {
            rebuildWidgets();
        }
    }

    private void updateFundraiserButton() {
        if (fundraiserButton == null) {
            return;
        }
        long amount = parsedFundraiserAmount();
        boolean activeFundraiser = EconomyClientState.fundraiserAmount() > 0L;
        boolean coolingDown = EconomyClientState.fundraiserCooldownTicks() > 0L;
        boolean blocked = activeFundraiser || coolingDown;
        fundraiserButton.active = !activeFundraiser
                && !coolingDown
                && amount >= EconomyRules.MIN_FUNDRAISER
                && amount <= EconomyRules.MAX_FUNDRAISER;
        fundraiserButton.setX(panelX + (blocked ? 14 : 125));
        fundraiserButton.setWidth(blocked ? 224 : 113);
        if (activeFundraiser) {
            fundraiserButton.setMessage(Component.translatable("screen.deathwithwings.fundraiser_already_active"));
        } else if (coolingDown) {
            fundraiserButton.setMessage(Component.translatable(
                    "screen.deathwithwings.fundraiser_cooldown",
                    formatDays(EconomyClientState.fundraiserCooldownTicks())));
        } else {
            fundraiserButton.setMessage(Component.translatable("screen.deathwithwings.start_fundraiser"));
        }
        if (fundraiserInput != null) {
            fundraiserInput.visible = !blocked;
            fundraiserInput.active = !blocked;
            fundraiserInput.setEditable(!blocked);
            if (blocked) {
                fundraiserInput.setFocused(false);
            }
        }
        if (cancelFundraiserButton != null) {
            cancelFundraiserButton.visible = activeFundraiser;
            cancelFundraiserButton.active = activeFundraiser;
        }
    }

    private long parsedFundraiserAmount() {
        if (fundraiserInput == null || fundraiserInput.getValue().isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(fundraiserInput.getValue());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        renderAdvancementBackground(graphics);
        RenderSystem.enableBlend();
        graphics.blit(WINDOW_LOCATION, panelX, panelY, 0, 0, WINDOW_WIDTH, WINDOW_HEIGHT);

        switch (page) {
            case ROOT -> graphics.drawString(font,
                    Component.translatable("screen.deathwithwings.applications"),
                    panelX + 8, panelY + 6, TITLE_COLOR, false);
            case ARMY -> renderArmy(graphics);
            case NOMOBANK -> renderNomobank(graphics);
        }

        for (var renderable : renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderAdvancementBackground(GuiGraphics graphics) {
        graphics.enableScissor(
                panelX + INSIDE_X,
                panelY + INSIDE_Y,
                panelX + INSIDE_X + INSIDE_WIDTH,
                panelY + INSIDE_Y + INSIDE_HEIGHT);
        for (int x = panelX + INSIDE_X; x < panelX + INSIDE_X + INSIDE_WIDTH; x += 16) {
            for (int y = panelY + INSIDE_Y; y < panelY + INSIDE_Y + INSIDE_HEIGHT; y += 16) {
                graphics.blit(STONE_BACKGROUND, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
            }
        }
        graphics.disableScissor();
    }

    private void renderArmy(GuiGraphics graphics) {
        graphics.drawString(font, Component.literal("Army"), panelX + 8, panelY + 6, TITLE_COLOR, false);
        renderBalance(graphics);
        for (int i = 0; i < ARMY_OFFER_COUNT; i++) {
            if (isArmyOfferVisible(i)) {
                renderOffer(graphics, armyRowY(i), i, armyOfferStack(i), armyOfferName(i));
            }
        }
        renderArmyScrollbar(graphics);
    }

    private ItemStack armyOfferStack(int index) {
        return switch (index) {
            case 0 -> ItemStack.EMPTY;
            case 1 -> new ItemStack(ModItems.VAMPIRE.get());
            case 2 -> new ItemStack(ModItems.TOLOKA.get());
            case 3 -> new ItemStack(cn.tryzub.mig29.registry.ModItems.MISSILE.get());
            case 4 -> new ItemStack(ModItems.FPV.get());
            case 5 -> new ItemStack(ModItems.REMOTE_CONTROL_VISOR.get());
            case 6 -> new ItemStack(ModItems.INTERCOM.get());
            case 7 -> new ItemStack(ModItems.BOMB.get());
            case 8 -> new ItemStack(ModItems.DRONE_REPAIR_KIT.get());
            case 9 -> new ItemStack(ModItems.BLANK_BOMB.get(), 10);
            case 10 -> new ItemStack(ModItems.BULLET.get(), 5);
            default -> ItemStack.EMPTY;
        };
    }

    private Component armyOfferName(int index) {
        return switch (index) {
            case 0 -> Component.translatable("screen.deathwithwings.reconnaissance_strikes");
            case 1 -> Component.translatable("item.deathwithwings.vampire");
            case 2 -> Component.translatable("item.deathwithwings.toloka");
            case 3 -> Component.translatable("screen.deathwithwings.mig29_missile");
            case 4 -> Component.translatable("item.deathwithwings.fpv");
            case 5 -> Component.translatable("item.deathwithwings.remote_control_visor");
            case 6 -> Component.translatable("item.deathwithwings.intercom");
            case 7 -> Component.translatable("item.deathwithwings.bomb");
            case 8 -> Component.translatable("item.deathwithwings.drone_repair_kit");
            case 9 -> Component.translatable("item.deathwithwings.blank_bomb");
            case 10 -> Component.translatable("item.deathwithwings.bullet");
            default -> Component.empty();
        };
    }

    private int armyRowY(int index) {
        return panelY + 36 + (index - armyScrollIndex) * ARMY_ROW_HEIGHT;
    }

    private boolean isArmyOfferVisible(int index) {
        return index >= armyScrollIndex && index < armyScrollIndex + ARMY_VISIBLE_ROWS;
    }

    private void renderArmyScrollbar(GuiGraphics graphics) {
        if (ARMY_OFFER_COUNT <= ARMY_VISIBLE_ROWS) {
            return;
        }
        int trackX = panelX + 240;
        int trackY = panelY + 36;
        int trackHeight = ARMY_VISIBLE_ROWS * ARMY_ROW_HEIGHT - 2;
        int maxScroll = maxArmyScroll();
        int thumbHeight = Math.max(18, trackHeight * ARMY_VISIBLE_ROWS / ARMY_OFFER_COUNT);
        int thumbY = trackY + Math.round((trackHeight - thumbHeight) * (armyScrollIndex / (float) maxScroll));
        graphics.fill(trackX, trackY, trackX + 3, trackY + trackHeight, 0x88000000);
        graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFCFCFCF);
    }

    private void renderOffer(
            GuiGraphics graphics,
            int y,
            int index,
            ItemStack stack,
            Component name) {
        graphics.fill(panelX + 12, y, panelX + 240, y + 29, 0x54000000);
        if (index == 0) {
            RenderSystem.enableBlend();
            graphics.blit(
                    RECONNAISSANCE_ICON,
                    panelX + 14,
                    y + 6,
                    0.0F,
                    0.0F,
                    16,
                    16,
                    16,
                    16);
        } else {
            graphics.renderItem(stack, panelX + 14, y + 6);
            graphics.renderItemDecorations(font, stack, panelX + 14, y + 6);
        }
        drawOfferName(graphics, name, panelX + 34, y + 10);
    }

    private void drawOfferName(GuiGraphics graphics, Component name, int x, int y) {
        int nameWidth = font.width(name);
        if (nameWidth <= OFFER_NAME_MAX_WIDTH) {
            graphics.drawString(font, name, x, y, 0xFFFFFFFF, true);
            return;
        }

        int overflow = nameWidth - OFFER_NAME_MAX_WIDTH;
        int travel = overflow + OFFER_NAME_SCROLL_PAUSE;
        int phase = (int) ((Util.getMillis() / OFFER_NAME_SCROLL_STEP_MS) % (travel * 2L));
        int offset = phase <= travel ? phase : travel * 2 - phase;
        offset = Mth.clamp(offset - OFFER_NAME_SCROLL_PAUSE / 2, 0, overflow);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 5.0F);
        graphics.enableScissor(x, y - 1, x + OFFER_NAME_MAX_WIDTH, y + font.lineHeight + 1);
        graphics.drawString(font, name, x - offset, y, 0xFFFFFFFF, true);
        graphics.disableScissor();
        graphics.pose().popPose();
    }

    private void renderNomobank(GuiGraphics graphics) {
        graphics.drawString(font, Component.literal("Nomobank"), panelX + 8, panelY + 6, TITLE_COLOR, false);
        renderAccountBalance(graphics);
        graphics.drawString(font, Component.translatable("screen.deathwithwings.fundraiser_amount"),
                panelX + 14, panelY + 40, 0xFFFFFFFF, true);

        long activeAmount = EconomyClientState.fundraiserAmount();
        if (activeAmount > 0L) {
            long remaining = EconomyClientState.fundraiserRemainingTicks();
            graphics.drawString(font,
                    Component.translatable("screen.deathwithwings.fundraiser_active", formatMoney(activeAmount)),
                    panelX + 14, panelY + 78, 0xFFFFFFFF, true);
            graphics.drawString(font,
                    Component.translatable("screen.deathwithwings.remaining_days", formatDays(remaining)),
                    panelX + 14, panelY + 90, 0xFFFFFFFF, true);
        } else {
            long amount = parsedFundraiserAmount();
            if (amount >= EconomyRules.MIN_FUNDRAISER && amount <= EconomyRules.MAX_FUNDRAISER) {
                graphics.drawString(font,
                        Component.translatable("screen.deathwithwings.estimated_days",
                                formatDays(EconomyRules.fundraiserDurationTicks(amount))),
                        panelX + 14, panelY + 80, 0xFFFFFFFF, true);
            }
        }
        graphics.drawString(font,
                Component.translatable("screen.deathwithwings.daily_income", formatMoney(EconomyRules.DAILY_INCOME)),
                panelX + 14, panelY + 119, 0xFFE3E3E3, true);
    }

    private void renderBalance(GuiGraphics graphics) {
        graphics.drawString(font,
                Component.translatable("screen.deathwithwings.points", formatPoints(EconomyClientState.pointTenths())),
                panelX + 14, panelY + 23, 0xFFFFFFFF, true);
        graphics.drawString(font,
                Component.translatable("screen.deathwithwings.money", formatMoney(EconomyClientState.money())),
                panelX + 102, panelY + 23, 0xFFFFFFFF, true);
    }

    private void renderAccountBalance(GuiGraphics graphics) {
        Component balance = Component.translatable(
                "screen.deathwithwings.money", formatMoney(EconomyClientState.money()));
        graphics.drawString(font, balance,
                panelX + (WINDOW_WIDTH - font.width(balance)) / 2, panelY + 23, 0xFFFFFFFF, true);
    }

    private static String formatMoney(long value) {
        return String.format(Locale.ROOT, "%,d\u20B4", Math.max(0L, value));
    }

    private static String formatPoints(int pointTenths) {
        int clamped = Math.max(0, pointTenths);
        if (clamped % 10 == 0) {
            return Integer.toString(clamped / 10);
        }
        return String.format(Locale.ROOT, "%.1f", clamped / 10.0D);
    }

    private static String formatDays(long ticks) {
        return String.format(Locale.ROOT, "%.2f", ticks / (double) EconomyRules.TICKS_PER_DAY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Page.ARMY && isMouseOverArmyList(mouseX, mouseY)) {
            int direction = scrollY < 0.0D ? 1 : -1;
            int next = Math.max(0, Math.min(maxArmyScroll(), armyScrollIndex + direction));
            if (next != armyScrollIndex) {
                armyScrollIndex = next;
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (page == Page.ARMY && maxArmyScroll() > 0
                && mouseX >= panelX + 237
                && mouseX <= panelX + 245
                && mouseY >= panelY + 36
                && mouseY <= panelY + 36 + ARMY_VISIBLE_ROWS * ARMY_ROW_HEIGHT) {
            double ratio = (mouseY - (panelY + 36)) / (ARMY_VISIBLE_ROWS * ARMY_ROW_HEIGHT);
            armyScrollIndex = Math.max(0, Math.min(maxArmyScroll(), (int) Math.round(ratio * maxArmyScroll())));
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isMouseOverArmyList(double mouseX, double mouseY) {
        return mouseX >= panelX + 12
                && mouseX <= panelX + 244
                && mouseY >= panelY + 36
                && mouseY <= panelY + 36 + ARMY_VISIBLE_ROWS * ARMY_ROW_HEIGHT;
    }

    private static int maxArmyScroll() {
        return Math.max(0, ARMY_OFFER_COUNT - ARMY_VISIBLE_ROWS);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum Page {
        ROOT,
        ARMY,
        NOMOBANK
    }

    private static final class CostButton extends Button {
        private final BooleanSupplier affordable;

        private CostButton(int x, int y, int width, int height, Component message,
                           OnPress onPress, BooleanSupplier affordable) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.affordable = affordable;
        }

        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            super.renderString(graphics, font, affordable.getAsBoolean() ? color : INSUFFICIENT_COLOR);
        }
    }

    private static final class TextIconButton extends AbstractButton {
        private final Font font;
        private final Component label;
        private final int backgroundColor;
        private final Runnable action;

        private TextIconButton(int x, int y, Font font, Component label, int backgroundColor,
                               Component narration, Runnable action) {
            super(x, y, 26, 26, narration);
            this.font = font;
            this.label = label;
            this.backgroundColor = backgroundColor;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.blitSprite(isHoveredOrFocused() ? TASK_FRAME_HOVERED : TASK_FRAME,
                    getX(), getY(), width, height);

            int iconX = getX() + 4;
            int iconY = getY() + 4;
            renderRoundedIcon(graphics, iconX, iconY, 18, backgroundColor);

            graphics.pose().pushPose();
            graphics.pose().translate(getX() + width / 2.0F, getY() + height / 2.0F, 1.0F);
            graphics.pose().scale(ICON_LABEL_SCALE, ICON_LABEL_SCALE, 1.0F);
            graphics.drawString(font, label, -font.width(label) / 2, -font.lineHeight / 2,
                    0xFFFFFFFF, true);
            graphics.pose().popPose();
        }

        private static void renderRoundedIcon(GuiGraphics graphics, int x, int y, int size, int color) {
            graphics.fill(x + 2, y, x + size - 2, y + 1, color);
            graphics.fill(x + 1, y + 1, x + size - 1, y + 2, color);
            graphics.fill(x, y + 2, x + size, y + size - 2, color);
            graphics.fill(x + 1, y + size - 2, x + size - 1, y + size - 1, color);
            graphics.fill(x + 2, y + size - 1, x + size - 2, y + size, color);
        }

        @Override
        public void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
