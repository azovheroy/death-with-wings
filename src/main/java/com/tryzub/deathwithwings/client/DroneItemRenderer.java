package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.item.DroneItemState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class DroneItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/vampire_drone.bbmodel");
    private static final ResourceLocation TEXTURE =
            DeathWithWingsMod.id("textures/entity/vampire_drone.png");

    private BlockbenchDroneModel model;

    public DroneItemRenderer() {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private DroneItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay) {
        poseStack.pushPose();
        applyDisplayTransform(displayContext, poseStack);
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        getModel().render(poseStack, vertexConsumer, packedLight, 0.0F, DroneItemState.getAmmo(stack));
        poseStack.popPose();
    }

    private static void applyDisplayTransform(ItemDisplayContext displayContext, PoseStack poseStack) {
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.mulPose(Axis.XP.rotationDegrees(32.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(225.0F));
            poseStack.translate(0.0F, -0.18F, 0.0F);
            poseStack.scale(0.40F, 0.40F, 0.40F);
            return;
        }

        if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
            poseStack.translate(0.0F, -0.24F, 0.0F);
            poseStack.scale(0.28F, 0.28F, 0.28F);
            return;
        }

        if (displayContext == ItemDisplayContext.FIXED) {
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(225.0F));
            poseStack.translate(0.0F, -0.18F, 0.0F);
            poseStack.scale(0.34F, 0.34F, 0.34F);
            return;
        }

        if (displayContext.firstPerson()) {
            poseStack.mulPose(Axis.XP.rotationDegrees(20.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(210.0F));
            poseStack.translate(0.0F, -0.20F, 0.0F);
            poseStack.scale(0.30F, 0.30F, 0.30F);
            return;
        }

        poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(215.0F));
        poseStack.translate(0.0F, -0.20F, 0.0F);
        poseStack.scale(0.27F, 0.27F, 0.27F);
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }
}
