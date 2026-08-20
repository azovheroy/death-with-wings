package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.config.HeldItemModelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class BombItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/vampire_drone.bbmodel");
    private static final ResourceLocation BOMB_TEXTURE =
            DeathWithWingsMod.id("textures/entity/vampire_drone.png");
    private static final String BOMB_PART = "bomb_1";

    private BlockbenchDroneModel model;

    public BombItemRenderer() {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private BombItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        float scale = applyDisplayTransform(displayContext, poseStack);
        if (shouldFlipBomb(displayContext)) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        }
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(BOMB_TEXTURE));
        getModel().renderPartCentered(poseStack, vertexConsumer, packedLight, BOMB_PART, scale);
        poseStack.popPose();
    }

    private static float applyDisplayTransform(ItemDisplayContext displayContext, PoseStack poseStack) {
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.translate(0.05F, -0.04F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-135.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(135.0F));
            return 0.070F;
        }

        if (displayContext == ItemDisplayContext.GROUND) {
            return 0.050F;
        }

        if (displayContext == ItemDisplayContext.FIXED) {
            return 0.066F;
        }

        if (displayContext.firstPerson()) {
            poseStack.translate(0.0F, -0.05F, 0.0F);
            return 0.060F * HeldItemModelConfig.apply(poseStack, HeldItemModelConfig.BOMB);
        }

        return 0.056F * (HeldItemModelConfig.isHeld(displayContext)
                ? HeldItemModelConfig.apply(poseStack, HeldItemModelConfig.BOMB) : 1.0F);
    }

    private static boolean shouldFlipBomb(ItemDisplayContext displayContext) {
        return displayContext == ItemDisplayContext.GUI
                || displayContext.firstPerson()
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }
}
