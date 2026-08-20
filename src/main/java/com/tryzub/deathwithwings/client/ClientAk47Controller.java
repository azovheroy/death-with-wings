package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;

@Mod.EventBusSubscriber(modid = DeathWithWingsMod.MODID, value = Dist.CLIENT)
public final class ClientAk47Controller {
    private static final float RECOIL_PITCH_DEGREES = 1.8F;
    private static final float AIM_ZOOM_MULTIPLIER = 1.5F;
    private static final float AIM_ZOOM_SMOOTHING = 0.35F;
    private static final float AIM_TRANSLATION_X = 0.07F;
    private static final float AIM_TRANSLATION_Y = -0.35F;
    private static final float AIM_TRANSLATION_Z = -0.10F;
    private static final float AIM_ROTATION_X = 5.5F;
    private static final float AIM_ROTATION_Y = 10.0F;
    private static final float AIM_ROTATION_Z = 0.0F;
    private static final float AIM_SCALE = 1.28F;
    private static final float AIM_LEFT_HAND_TRANSLATION_X = -0.35F;
    private static final float AIM_LEFT_HAND_TRANSLATION_Y = -0.60F;
    private static final float AIM_LEFT_HAND_TRANSLATION_Z = -0.60F;
    private static final float AIM_LEFT_HAND_ROTATION_X = -24.0F;
    private static final float AIM_LEFT_HAND_ROTATION_Y = -42.0F;
    private static final float AIM_LEFT_HAND_ROTATION_Z = -18.0F;
    private static final float AIM_LEFT_HAND_SCALE = 1.0F;
    private static final int SEMI_AUTO_COOLDOWN_TICKS = 20;
    private static final int FULL_AUTO_COOLDOWN_TICKS = 10;
    private static final int GUN_SHAKE_TICKS = 5;
    private static int shotCooldownTicks;
    private static int gunShakeTicks;
    private static float zoomProgress;
    private static float previousZoomProgress;
    private static Field guiLayersField;
    private static LayeredDraw savedLayers;
    private static boolean hudInstalled;

    private ClientAk47Controller() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(ClientAk47Controller.class);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        installHudLayer(Minecraft.getInstance());
        if (shotCooldownTicks > 0) {
            shotCooldownTicks--;
        }
        if (gunShakeTicks > 0) {
            gunShakeTicks--;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientDroneController.isControlling()
                && minecraft.screen == null && isHoldingAutomaticAk47()
                && GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) {
            shootIfReady(minecraft);
        }

        previousZoomProgress = zoomProgress;
        float target = isFirstPersonAimingAk47() ? 1.0F : 0.0F;
        zoomProgress += (target - zoomProgress) * AIM_ZOOM_SMOOTHING;
        if (Math.abs(target - zoomProgress) < 0.002F) {
            zoomProgress = target;
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (ClientDroneController.isControlling()) {
            return;
        }

        if (!event.isAttack() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingAk47()) {
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);
        shootIfReady(minecraft);
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (ClientDroneController.isControlling()) {
            return;
        }

        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingAk47()) {
            return;
        }

        event.setCanceled(true);
        shootIfReady(minecraft);
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (ClientDroneController.isControlling()) {
            return;
        }

        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingAk47()) {
            return;
        }

        if (event.getKey() == GLFW.GLFW_KEY_R) {
            ModNetworking.reloadAk47();
        } else if (event.getKey() == GLFW.GLFW_KEY_TAB) {
            boolean automatic = Ak47Item.toggleAutomatic(minecraft.player.getMainHandItem());
            ModNetworking.toggleAk47FireMode();
            minecraft.player.displayClientMessage(Component.translatable(automatic
                    ? "message.deathwithwings.ak47_auto_mode"
                    : "message.deathwithwings.ak47_single_mode"), true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(ModItems.AK47.get()) || !isFirstPersonHoldingAk47()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }

        event.setCanceled(true);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        renderAimedAk47(event, minecraft, poseStack, event.getPartialTick());
        poseStack.popPose();
    }

    private static void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !isHoldingAk47()
                || ClientDroneController.isControlling()
                || cn.tryzub.mig29.client.FlightViewController.isActive()) {
            return;
        }

        ItemStack stack = minecraft.player.getMainHandItem();
        Component mode = Component.translatable(Ak47Item.isAutomatic(stack)
                ? "screen.deathwithwings.ak47_hud.auto"
                : "screen.deathwithwings.ak47_hud.single");
        boolean helmetHud = RemoteHelmetHudOverlay.isActive();
        int textWidth = minecraft.font.width(mode);
        int x = helmetHud ? RemoteHelmetHudOverlay.auxiliaryStatusX() : 8;
        int y = helmetHud ? RemoteHelmetHudOverlay.auxiliaryStatusY(graphics) : graphics.guiHeight() - 62;
        graphics.fill(x - 4, y - 3, x + textWidth + 4, y + 10, 0x66000000);
        graphics.drawString(minecraft.font, mode, x, y, Ak47Item.isAutomatic(stack) ? 0xFFFFAA44 : 0xFFEFEFEF, false);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        float partialTick = Mth.clamp((float) event.getPartialTick(), 0.0F, 1.0F);
        float progress = Mth.clamp(Mth.lerp(partialTick, previousZoomProgress, zoomProgress), 0.0F, 1.0F);
        if (progress <= 0.0F) {
            return;
        }

        event.setFOV(event.getFOV() / Mth.lerp(progress, 1.0F, AIM_ZOOM_MULTIPLIER));
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        LivingEntity player = event.getEntity();
        if (!player.getMainHandItem().is(ModItems.AK47.get())) {
            return;
        }

        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.rightArm.xRot = -Mth.HALF_PI + model.head.xRot + 0.1F;
        model.rightArm.yRot = -0.3F + model.head.yRot;
        model.rightArm.zRot = 0.02F;
        model.leftArm.xRot = -1.5F + model.head.xRot;
        model.leftArm.yRot = 0.6F + model.head.yRot;
        model.leftArm.zRot = -0.02F;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    private static void renderAimedAk47(RenderHandEvent event, Minecraft minecraft, PoseStack poseStack, float partialTick) {
        poseStack.translate(AIM_TRANSLATION_X, AIM_TRANSLATION_Y, AIM_TRANSLATION_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(AIM_ROTATION_X));
        poseStack.mulPose(Axis.YP.rotationDegrees(AIM_ROTATION_Y));
        poseStack.mulPose(Axis.ZP.rotationDegrees(AIM_ROTATION_Z));
        applyGunShake(poseStack, partialTick);
        poseStack.scale(AIM_SCALE, AIM_SCALE, AIM_SCALE);
        minecraft.getItemRenderer().renderStatic(
                minecraft.player,
                event.getItemStack(),
                ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                false,
                poseStack,
                event.getMultiBufferSource(),
                minecraft.level,
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                minecraft.player.getId());

        renderAimHands(
                poseStack,
                event.getMultiBufferSource(),
                event.getPackedLight(),
                minecraft.player);
    }

    private static void renderAimHands(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            LocalPlayer player) {
        if (player.isInvisible()) {
            return;
        }

        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(
                AIM_LEFT_HAND_TRANSLATION_X,
                AIM_LEFT_HAND_TRANSLATION_Y,
                AIM_LEFT_HAND_TRANSLATION_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(AIM_LEFT_HAND_ROTATION_X));
        poseStack.mulPose(Axis.YP.rotationDegrees(AIM_LEFT_HAND_ROTATION_Y));
        poseStack.mulPose(Axis.ZP.rotationDegrees(AIM_LEFT_HAND_ROTATION_Z));
        poseStack.scale(AIM_LEFT_HAND_SCALE, AIM_LEFT_HAND_SCALE, AIM_LEFT_HAND_SCALE);
        playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, player);
        poseStack.popPose();
    }

    private static void applyGunShake(PoseStack poseStack, float partialTick) {
        if (gunShakeTicks <= 0) {
            return;
        }

        float progress = Mth.clamp((gunShakeTicks - partialTick) / GUN_SHAKE_TICKS, 0.0F, 1.0F);
        float pulse = Mth.sin(progress * Mth.PI);
        poseStack.translate(0.004F * pulse, -0.003F * pulse, -0.018F * progress);
        poseStack.mulPose(Axis.XP.rotationDegrees(-1.1F * pulse));
        poseStack.mulPose(Axis.ZP.rotationDegrees(0.45F * pulse));
    }

    private static boolean isUsingAk47() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.isUsingItem()
                && minecraft.player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && minecraft.player.getUseItem().is(ModItems.AK47.get());
    }

    private static boolean isHoldingAk47() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.getMainHandItem().is(ModItems.AK47.get());
    }

    private static boolean isHoldingAutomaticAk47() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.getMainHandItem().is(ModItems.AK47.get())
                && Ak47Item.isAutomatic(minecraft.player.getMainHandItem());
    }

    private static boolean isFirstPersonAimingAk47() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.options.getCameraType().isFirstPerson() && isUsingAk47();
    }

    private static boolean isFirstPersonHoldingAk47() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.options.getCameraType().isFirstPerson() && isHoldingAk47();
    }

    private static void shootIfReady(Minecraft minecraft) {
        ItemStack stack = minecraft.player.getMainHandItem();
        if (shotCooldownTicks <= 0 && Ak47Item.getAmmo(stack) > 0) {
            boolean automatic = Ak47Item.isAutomatic(stack);
            shotCooldownTicks = automatic ? FULL_AUTO_COOLDOWN_TICKS : SEMI_AUTO_COOLDOWN_TICKS;
            gunShakeTicks = GUN_SHAKE_TICKS;
            ModNetworking.shootAk47(automatic);
            minecraft.player.setXRot(Mth.clamp(minecraft.player.getXRot() - RECOIL_PITCH_DEGREES, -90.0F, 90.0F));
        }
    }

    private static void installHudLayer(Minecraft minecraft) {
        if (hudInstalled || minecraft.gui == null) {
            return;
        }

        try {
            Field field = findGuiLayersField();
            savedLayers = (LayeredDraw) field.get(minecraft.gui);
            field.set(minecraft.gui, new LayeredDraw()
                    .add(savedLayers, () -> true)
                    .add(ClientAk47Controller::renderHud));
            hudInstalled = true;
        } catch (ReflectiveOperationException ex) {
            DeathWithWingsMod.LOGGER.warn("Unable to install AK47 HUD layer", ex);
        }
    }

    private static Field findGuiLayersField() throws NoSuchFieldException {
        if (guiLayersField != null) {
            return guiLayersField;
        }

        for (Field field : Gui.class.getDeclaredFields()) {
            if (field.getType() == LayeredDraw.class) {
                field.setAccessible(true);
                guiLayersField = field;
                return field;
            }
        }

        throw new NoSuchFieldException("LayeredDraw field on Gui");
    }
}
