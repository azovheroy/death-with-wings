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

public class FpvItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/fpv_drone.bbmodel");
    private static final ResourceLocation TEXTURE =
            DeathWithWingsMod.id("textures/entity/fpv_drone.png");

    private BlockbenchDroneModel model;

    public FpvItemRenderer() {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private FpvItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        if (HeldItemModelConfig.isHeld(displayContext)) {
            HeldItemModelConfig.applyPosition(poseStack, HeldItemModelConfig.FPV);
        }
        float scale = applyDisplayTransform(displayContext, poseStack);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        getModel().renderCentered(poseStack, consumer, packedLight, 0.0F, scale);
        poseStack.popPose();
    }

    private static float applyDisplayTransform(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GUI) {
            poseStack.mulPose(Axis.XP.rotationDegrees(26.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(220.0F));
            return 0.012F;
        }
        if (context == ItemDisplayContext.GROUND) {
            poseStack.mulPose(Axis.YP.rotationDegrees(35.0F));
            return 0.007F;
        }
        if (context == ItemDisplayContext.FIXED) {
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(220.0F));
            return 0.010F;
        }
        if (context.firstPerson()) {
            poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    ? 145.0F : 215.0F));
            poseStack.translate(0.0F, -0.08F, 0.0F);
            return 0.009F;
        }
        poseStack.mulPose(Axis.XP.rotationDegrees(55.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                ? 145.0F : 215.0F));
        return 0.008F;
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }
}
