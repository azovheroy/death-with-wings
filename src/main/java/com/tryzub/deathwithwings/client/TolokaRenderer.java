package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class TolokaRenderer extends EntityRenderer<TolokaEntity> {
    private static final ResourceLocation MODEL = DeathWithWingsMod.id("models/entity/toloka.bbmodel");
    private static final ResourceLocation TEXTURE = DeathWithWingsMod.id("textures/entity/toloka.png");
    private static final ResourceLocation LAVA_TEXTURE = DeathWithWingsMod.id("textures/entity/lava_toloka.png");

    private BlockbenchDroneModel model;

    public TolokaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.85F;
    }

    @Override
    public void render(TolokaEntity drone, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        Vec3 cameraLockedOffset = ClientDroneController.getControlledTolokaRenderOffset(drone, partialTick);
        poseStack.translate(cameraLockedOffset.x, cameraLockedOffset.y, cameraLockedOffset.z);
        poseStack.translate(0.0F, TolokaEntity.BODY_CENTER_FROM_BASE, 0.0F);
        float yaw = Mth.rotLerp(partialTick, drone.yRotO, drone.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(drone.getBodyRoll()));
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(
                drone.isLavaVariant() ? LAVA_TEXTURE : TEXTURE));
        getModel().renderFromModelOrigin(poseStack, consumer, packedLight,
                drone.tickCount + partialTick, TolokaEntity.MODEL_SCALE);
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
    public ResourceLocation getTextureLocation(TolokaEntity entity) {
        return entity.isLavaVariant() ? LAVA_TEXTURE : TEXTURE;
    }
}
