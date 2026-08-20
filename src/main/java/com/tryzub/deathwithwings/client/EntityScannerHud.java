package com.tryzub.deathwithwings.client;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Shared high-detail target panel for the visor HUD and every drone-control HUD. */
public final class EntityScannerHud {
    private static final int GREEN = 0xFF46FF78;
    private static final int DIM = 0xAA46FF78;
    private static final double RANGE = 128.0D;
    private static final Set<String> TRUE_VARIANT_CLASSES = Set.of(
            "Panda", "Fox", "Rabbit", "Parrot", "Axolotl", "Frog", "Cat", "Wolf");

    private EntityScannerHud() {
    }

    public static LivingEntity findTarget() {
        Minecraft minecraft = Minecraft.getInstance();
        Entity camera = minecraft.getCameraEntity();
        if (camera == null || minecraft.level == null) {
            return null;
        }
        Vec3 start = camera.getEyePosition(1.0F);
        Vec3 look = camera.getViewVector(1.0F);
        Vec3 end = start.add(look.scale(RANGE));
        AABB box = camera.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(camera, start, end, box,
                entity -> entity instanceof LivingEntity living
                        && living.isAlive()
                        && entity != minecraft.player
                        && entity != ClientDroneController.getActiveEntity(),
                RANGE * RANGE);
        if (entityHit == null || !(entityHit.getEntity() instanceof LivingEntity living)) {
            return null;
        }
        HitResult blockHit = minecraft.level.clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, camera));
        if (blockHit.getType() != HitResult.Type.MISS
                && start.distanceToSqr(blockHit.getLocation()) < start.distanceToSqr(entityHit.getLocation())) {
            return null;
        }
        return living;
    }

    public static boolean hasTarget() {
        return findTarget() != null;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker, int width, int height) {
        LivingEntity target = findTarget();
        if (target == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        float maxHealth = Math.max(1.0F, target.getMaxHealth());
        String health = String.format(Locale.ROOT, "%s  %.1f / %.1f",
                I18n.get("hud.deathwithwings.scanner.health"), target.getHealth(), maxHealth);
        String armor = I18n.get("hud.deathwithwings.scanner.armor", target.getArmorValue());
        List<EquipmentEntry> equipment = equipmentEntries(target);
        String effects = ScannerEffectClientState.getLine(target.getId());
        String variant = getTrueVariant(target);
        String variantLine = variant.isBlank() ? "" : I18n.get("hud.deathwithwings.scanner.variant",
                localizedVariant(target, variant));

        // Only rows that must remain on one line establish the minimum width.
        // Enchantments and effects are wrapped and therefore participate in
        // the area optimisation below instead of forcing the panel wide.
        int requiredOneLineWidth = Math.max(halfWidth(font, target.getDisplayName().getString()),
                Math.max(halfWidth(font, health), halfWidth(font, armor)));
        requiredOneLineWidth = Math.max(requiredOneLineWidth, halfWidth(font, variantLine));
        for (EquipmentEntry entry : equipment) {
            requiredOneLineWidth = Math.max(requiredOneLineWidth, halfWidth(font, entry.itemLine()));
        }
        if (!effects.isBlank()) {
            requiredOneLineWidth = Math.max(requiredOneLineWidth,
                    halfWidth(font, I18n.get("hud.deathwithwings.scanner.effects")));
        }
        int maxPanelWidth = Math.max(1, Math.min(176, width - 8));
        int minPanelWidth = Mth.clamp(requiredOneLineWidth + 2, 1, maxPanelWidth);
        int maximumTextHeight = Math.max(1, height - 72);
        int panelWidth = minPanelWidth;
        int panelTextHeight = measureTextHeight(font, variantLine, equipment, effects, panelWidth);
        long smallestArea = Long.MAX_VALUE;
        boolean foundFittingLayout = false;
        for (int candidateWidth = minPanelWidth; candidateWidth <= maxPanelWidth; candidateWidth++) {
            int candidateHeight = measureTextHeight(font, variantLine, equipment, effects, candidateWidth);
            if (candidateHeight > maximumTextHeight) {
                continue;
            }
            long candidateArea = (long) candidateWidth * candidateHeight;
            if (!foundFittingLayout || candidateArea < smallestArea) {
                foundFittingLayout = true;
                smallestArea = candidateArea;
                panelWidth = candidateWidth;
                panelTextHeight = candidateHeight;
            }
        }
        if (!foundFittingLayout) {
            panelWidth = maxPanelWidth;
            panelTextHeight = measureTextHeight(font, variantLine, equipment, effects, panelWidth);
        }
        int right = width - 4;
        int x = right - panelWidth;
        int modelCenter = x + panelWidth / 2;
        int y = Mth.clamp(height - 8 - 62 - panelTextHeight, 2, 35);

        float sizeBasis = Math.max(target.getBbWidth(), target.getBbHeight());
        // Uniform scaling keeps large entities from being cropped and gives
        // every target the same visual footprint.
        float scale = 24.0F / Math.max(0.05F, sizeBasis);
        float slowTurn = (minecraft.level.getGameTime() + deltaTracker.getGameTimeDeltaPartialTick(true)) * 0.55F;
        float oldBody = target.yBodyRot;
        float oldYaw = target.getYRot();
        float oldHead = target.yHeadRot;
        float oldHeadO = target.yHeadRotO;
        target.yBodyRot = slowTurn;
        target.setYRot(slowTurn);
        target.yHeadRot = slowTurn;
        target.yHeadRotO = slowTurn;
        Quaternionf orientation = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf cameraOrientation = new Quaternionf().rotateX((float) Math.toRadians(-10.0D));
        orientation.mul(cameraOrientation);
        InventoryScreen.renderEntityInInventory(
                graphics, modelCenter, y + 53.0F, scale,
                new Vector3f(0.0F, 0.0F, 0.0F), orientation, cameraOrientation, target);
        target.yBodyRot = oldBody;
        target.setYRot(oldYaw);
        target.yHeadRot = oldHead;
        target.yHeadRotO = oldHeadO;

        int textY = y + 62;
        drawFittedCentered(graphics, font, target.getDisplayName().getString(),
                modelCenter, textY, panelWidth, GREEN, 0.5F);
        textY += 6;
        if (!variantLine.isBlank()) {
            drawFitted(graphics, font, variantLine, x, textY, panelWidth, DIM, 0.5F);
            textY += 6;
        }

        drawFitted(graphics, font, health, x, textY, panelWidth, 0xFFFFB0B0, 0.5F);
        textY += 6;
        drawFitted(graphics, font,
                armor,
                x, textY, panelWidth, 0xFFB8B9C4, 0.5F);
        textY += 7;

        for (EquipmentEntry entry : equipment) {
            if (textY > height - 14) {
                break;
            }
            drawFitted(graphics, font, entry.itemLine(), x, textY, panelWidth, 0xFFD8FBE2, 0.5F);
            textY += 6;
            if (!entry.enchantmentLine().isBlank()) {
                textY = drawWrappedScaled(graphics, font, entry.enchantmentLine(), x + 4, textY,
                        panelWidth - 4, height - 8, 0xFFB8DCC6, 0.5F);
            }
        }

        if (!effects.isBlank() && textY <= height - 18) {
            drawFitted(graphics, font, I18n.get("hud.deathwithwings.scanner.effects"),
                    x, textY, panelWidth, GREEN, 0.5F);
            textY += 6;
            drawWrappedScaled(graphics, font, effects, x + 4, textY,
                    panelWidth - 4, height - 8, 0xFFD8FBE2, 0.5F);
        }
    }

    private static int halfWidth(Font font, String text) {
        return text == null || text.isBlank() ? 0 : Mth.ceil(font.width(text) * 0.5F);
    }

    private static int measureTextHeight(Font font, String variantLine,
                                         List<EquipmentEntry> equipment, String effects,
                                         int panelWidth) {
        int height = 6; // Name.
        if (!variantLine.isBlank()) {
            height += 6;
        }
        height += 13; // Health and armour.
        for (EquipmentEntry entry : equipment) {
            height += 6;
            if (!entry.enchantmentLine().isBlank()) {
                height += wrappedHeight(font, entry.enchantmentLine(), panelWidth - 4, 0.5F);
            }
        }
        if (!effects.isBlank()) {
            height += 6;
            height += wrappedHeight(font, effects, panelWidth - 4, 0.5F);
        }
        return height;
    }

    private static int wrappedHeight(Font font, String text, int availableWidth, float scale) {
        int unscaledWidth = Math.max(1, Mth.floor(Math.max(1, availableWidth) / scale));
        int lineHeight = Math.max(1, Mth.ceil(9.0F * scale));
        int lines = font.split(net.minecraft.network.chat.Component.literal(text), unscaledWidth).size();
        return Math.max(1, lines) * lineHeight;
    }

    private static List<EquipmentEntry> equipmentEntries(LivingEntity target) {
        List<EquipmentEntry> result = new ArrayList<>();
        ItemStack main = target.getMainHandItem();
        if (!main.isEmpty()) {
            result.add(equipmentEntry(main));
        }
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack stack = target.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                result.add(equipmentEntry(stack));
            }
        }
        return result;
    }

    private static EquipmentEntry equipmentEntry(ItemStack stack) {
        String durability = stack.isDamageableItem()
                ? String.format(Locale.ROOT, " %d/%d",
                stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage())
                : "";
        String itemLine = stack.getHoverName().getString() + durability;
        ItemEnchantments enchantments = stack.getEnchantments();
        String enchantmentLine = "";
        if (!enchantments.isEmpty()) {
            StringBuilder line = new StringBuilder();
            for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
                if (!line.isEmpty()) {
                    line.append(", ");
                }
                line.append(Enchantment.getFullname(entry.getKey(), entry.getIntValue()).getString());
            }
            enchantmentLine = line.toString();
        }
        return new EquipmentEntry(itemLine, enchantmentLine);
    }

    private static void drawFitted(GuiGraphics graphics, Font font, String text,
                                   int x, int y, int availableWidth, int color, float maxScale) {
        int width = Math.max(1, font.width(text));
        float scale = Math.min(maxScale, availableWidth / (float) width);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private static void drawFittedCentered(GuiGraphics graphics, Font font, String text,
                                           int centerX, int y, int availableWidth, int color, float maxScale) {
        int width = Math.max(1, font.width(text));
        float scale = Math.min(maxScale, availableWidth / (float) width);
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, -width / 2, 0, color, false);
        graphics.pose().popPose();
    }

    private static int drawWrappedScaled(GuiGraphics graphics, Font font, String text,
                                         int x, int y, int availableWidth, int bottom, int color,
                                         float scale) {
        int unscaledWidth = Math.max(1, Mth.floor(availableWidth / scale));
        int lineHeight = Math.max(1, Mth.ceil(9.0F * scale));
        for (net.minecraft.util.FormattedCharSequence line : font.split(
                net.minecraft.network.chat.Component.literal(text), unscaledWidth)) {
            if (y > bottom - lineHeight) {
                break;
            }
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, line, 0, 0, color, false);
            graphics.pose().popPose();
            y += lineHeight;
        }
        return y;
    }

    private record EquipmentEntry(String itemLine, String enchantmentLine) {
    }

    private static String getTrueVariant(LivingEntity entity) {
        if (entity instanceof Panda panda) {
            return panda.getVariant().getSerializedName();
        }
        if (entity instanceof Fox fox) {
            return fox.getVariant().getSerializedName();
        }
        if (!TRUE_VARIANT_CLASSES.contains(entity.getClass().getSimpleName())) {
            return "";
        }
        try {
            Method method = entity.getClass().getMethod("getVariant");
            Object value = method.invoke(entity);
            if (value instanceof StringRepresentable named) {
                return named.getSerializedName();
            }
            if (value instanceof Holder<?> holder) {
                return holder.unwrapKey().map(ResourceKey::location).map(location -> location.getPath()).orElse("");
            }
            if (value instanceof Enum<?> enumValue) {
                return enumValue.name().toLowerCase(Locale.ROOT);
            }
        } catch (ReflectiveOperationException ignored) {
            // Variant support is deliberately best-effort for modded entities.
        }
        return "";
    }

    private static String localizedVariant(LivingEntity target, String variant) {
        String key = "variant." + target.getType().builtInRegistryHolder().key().location().getNamespace()
                + "." + target.getType().builtInRegistryHolder().key().location().getPath() + "." + variant;
        return I18n.exists(key) ? I18n.get(key) : humanize(variant);
    }

    private static String humanize(String value) {
        String normalized = value.replace('_', ' ').replace('-', ' ');
        if (normalized.isEmpty()) {
            return normalized;
        }
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }
}
