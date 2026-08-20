package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.config.HeldItemModelConfig;
import com.tryzub.deathwithwings.item.IntegratedRemoteControlHelmetItem;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** Renders the same three-dimensional helmet and visor geometry used on the player. */
public final class RemoteControlHeadgearItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation VISOR_TEXTURE = DeathWithWingsMod.id(
            "textures/models/armor/remote_control_helmet_gradient_texture.png");
    private final RemoteControlGogglesModel goggles;
    private final HumanoidModel<?> armorModel;

    public RemoteControlHeadgearItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        var models = Minecraft.getInstance().getEntityModels();
        goggles = new RemoteControlGogglesModel(models.bakeLayer(RemoteControlGogglesModel.LAYER));
        armorModel = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        boolean integrated = stack.getItem() instanceof IntegratedRemoteControlHelmetItem;
        pose.pushPose();
        // Isometric rotation belongs only to the inventory icon. Dropped and
        // hand-held helmets stay aligned like vanilla armor items.
        if (context == ItemDisplayContext.GUI) {
            pose.translate(0.50F, 0.28F, 0.50F);
            pose.mulPose(Axis.XP.rotationDegrees(22.5F));
            pose.mulPose(Axis.YP.rotationDegrees(-42.0F));
        } else {
            pose.translate(0.50F, context == ItemDisplayContext.GROUND ? 0.18F : 0.40F, 0.50F);
        }
        float heldScale = HeldItemModelConfig.isHeld(context)
                ? HeldItemModelConfig.apply(pose, HeldItemModelConfig.HEADGEAR) : 1.0F;
        pose.scale(0.92F * heldScale, -0.92F * heldScale, -0.92F * heldScale);

        if (integrated) {
            ResourceLocation armorTexture = armorTexture(stack);
            VertexConsumer armor = buffers.getBuffer(RenderType.entityCutoutNoCull(armorTexture));
            if (stack.is(ModItems.LEATHER_REMOTE_CONTROL_HELMET.get())) {
                int rgb = DyedItemColor.getOrDefault(stack, DyedItemColor.LEATHER_COLOR);
                armorModel.head.render(pose, armor, light, OverlayTexture.NO_OVERLAY, 0xFF000000 | rgb);
                VertexConsumer overlayConsumer = buffers.getBuffer(RenderType.entityCutoutNoCull(
                        ResourceLocation.withDefaultNamespace(
                                "textures/models/armor/leather_layer_1_overlay.png")));
                armorModel.head.render(pose, overlayConsumer, light, OverlayTexture.NO_OVERLAY);
            } else {
                armorModel.head.render(pose, armor, light, OverlayTexture.NO_OVERLAY);
            }
        }

        VertexConsumer visor = buffers.getBuffer(RenderType.entityCutoutNoCull(VISOR_TEXTURE));
        goggles.render(pose, visor, light, OverlayTexture.NO_OVERLAY, integrated);
        pose.popPose();
    }

    private static ResourceLocation armorTexture(ItemStack stack) {
        String material;
        if (stack.is(ModItems.LEATHER_REMOTE_CONTROL_HELMET.get())) material = "leather";
        else if (stack.is(ModItems.CHAINMAIL_REMOTE_CONTROL_HELMET.get())) material = "chainmail";
        else if (stack.is(ModItems.IRON_REMOTE_CONTROL_HELMET.get())) material = "iron";
        else if (stack.is(ModItems.GOLDEN_REMOTE_CONTROL_HELMET.get())) material = "gold";
        else if (stack.is(ModItems.DIAMOND_REMOTE_CONTROL_HELMET.get())) material = "diamond";
        else if (stack.is(ModItems.NETHERITE_REMOTE_CONTROL_HELMET.get())) material = "netherite";
        else material = "turtle";
        return ResourceLocation.withDefaultNamespace("textures/models/armor/" + material + "_layer_1.png");
    }
}
