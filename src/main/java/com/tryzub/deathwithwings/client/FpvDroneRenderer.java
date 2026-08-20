package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class FpvDroneRenderer extends EntityRenderer<FpvDroneEntity> {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/fpv_drone.bbmodel");
    private static final ResourceLocation TEXTURE =
            DeathWithWingsMod.id("textures/entity/fpv_drone.png");
    private static final float MODEL_SCALE = 0.018F;

    private BlockbenchDroneModel model;

    public FpvDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.55F;
    }

    @Override
    public void render(FpvDroneEntity fpv, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (ClientDroneController.shouldHideControlledModel(fpv)) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, FpvDroneEntity.COLLISION_HEIGHT * 0.5F, 0.0F);
        float yaw = fpv.getClientViewYaw(partialTick);
        float pitch = fpv.getClientViewPitch(partialTick);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(fpv.getBodyRoll()));

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        getModel().renderCentered(poseStack, consumer, packedLight, fpv.tickCount + partialTick, MODEL_SCALE);
        poseStack.popPose();
        super.render(fpv, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }

    @Override
    public ResourceLocation getTextureLocation(FpvDroneEntity entity) {
        return TEXTURE;
    }
}
