package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class VampireDroneRenderer extends EntityRenderer<VampireDroneEntity> {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/vampire_drone.bbmodel");
    private static final ResourceLocation TEXTURE =
            DeathWithWingsMod.id("textures/entity/vampire_drone.png");

    private BlockbenchDroneModel model;

    public VampireDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.9F;
    }

    @Override
    public void render(VampireDroneEntity drone, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (ClientDroneController.shouldHideControlledModel(drone)) {
            return;
        }
        poseStack.pushPose();

        float yaw = Mth.lerp(partialTick, drone.yRotO, drone.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        float bodyRoll = drone.isWaterDisabled() ? 0.0F : drone.getBodyRoll();
        float bodyPitch = drone.isWaterDisabled() ? 0.0F : drone.getBodyPitch();
        poseStack.mulPose(Axis.ZP.rotationDegrees(bodyRoll));
        poseStack.mulPose(Axis.XP.rotationDegrees(bodyPitch));

        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int visibleBombs = drone.hasInfiniteBombs() ? VampireDroneEntity.MAX_BOMBS : drone.getAmmo();
        float animationTime = drone.isWaterDisabled() ? 0.0F : drone.tickCount + partialTick;
        getModel().render(poseStack, vertexConsumer, packedLight, animationTime, visibleBombs);

        poseStack.popPose();
        super.render(drone, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }

    @Override
    public ResourceLocation getTextureLocation(VampireDroneEntity entity) {
        return TEXTURE;
    }
}
