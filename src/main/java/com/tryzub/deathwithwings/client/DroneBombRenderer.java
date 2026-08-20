package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class DroneBombRenderer extends EntityRenderer<DroneBombEntity> {
    private static final ResourceLocation MODEL =
            DeathWithWingsMod.id("models/entity/vampire_drone.bbmodel");
    private static final ResourceLocation TEXTURE =
            DeathWithWingsMod.id("textures/entity/vampire_drone.png");
    private static final ResourceLocation MISSILE_MODEL =
            DeathWithWingsMod.id("models/entity/cruise_missile.bbmodel");
    private static final ResourceLocation MISSILE_TEXTURE =
            DeathWithWingsMod.id("textures/entity/cruise_missile.png");
    private static final ResourceLocation ROCKET_MODEL =
            DeathWithWingsMod.id("models/entity/mlrs_rocket.bbmodel");
    private static final ResourceLocation ROCKET_TEXTURE =
            DeathWithWingsMod.id("textures/entity/mlrs_rocket.png");
    private static final String BOMB_PART = "bomb_1";
    private static final float BOMB_SCALE = 0.062F;
    private static final float MISSILE_SCALE = 0.080F;
    private static final float ROCKET_SCALE = 0.070F;

    private final ItemRenderer itemRenderer;
    private BlockbenchDroneModel model;
    private BlockbenchDroneModel missileModel;
    private BlockbenchDroneModel rocketModel;

    public DroneBombRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.22F;
    }

    @Override
    public void render(DroneBombEntity bomb, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.lerp(partialTick, bomb.yRotO, bomb.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (bomb.isMissile() || bomb.isRocket()) {
            float pitch = Mth.lerp(
                    partialTick,
                    bomb.xRotO,
                    bomb.getXRot());
            poseStack.translate(0.0F, 0.2F, 0.0F);
            // The missile model's nose points along local -Z. A positive
            // entity pitch means the trajectory is descending, while a
            // positive X model rotation would point local -Z upward.
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            ResourceLocation texture = bomb.isRocket()
                    ? ROCKET_TEXTURE
                    : MISSILE_TEXTURE;
            VertexConsumer missileConsumer = buffer.getBuffer(
                    RenderType.entityCutoutNoCull(texture));
            BlockbenchDroneModel flightModel = bomb.isRocket()
                    ? getRocketModel()
                    : getMissileModel();
            flightModel.renderCentered(
                    poseStack,
                    missileConsumer,
                    packedLight,
                    bomb.tickCount + partialTick,
                    bomb.isRocket() ? ROCKET_SCALE : MISSILE_SCALE);
            poseStack.popPose();
            super.render(
                    bomb,
                    entityYaw,
                    partialTick,
                    poseStack,
                    buffer,
                    packedLight);
            return;
        }
        if (bomb.isBlank()) {
            renderPaper(bomb, poseStack, buffer, packedLight, bomb.tickCount + partialTick);
            poseStack.popPose();
            super.render(bomb, entityYaw, partialTick, poseStack, buffer, packedLight);
            return;
        }

        if (bomb.isArtillery()) {
            float pitch = Mth.lerp(partialTick, bomb.xRotO, bomb.getXRot());
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F + pitch));
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        }

        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        getModel().renderPartCentered(poseStack, vertexConsumer, packedLight, BOMB_PART, BOMB_SCALE);

        poseStack.popPose();
        super.render(bomb, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderPaper(DroneBombEntity bomb, PoseStack poseStack, MultiBufferSource buffer, int packedLight, float age) {
        poseStack.translate(0.0F, 0.18F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(72.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 7.0F));
        poseStack.scale(0.72F, 0.72F, 0.72F);
        itemRenderer.renderStatic(new ItemStack(ModItems.BLANK_BOMB.get()), ItemDisplayContext.GROUND, packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, buffer, bomb.level(), bomb.getId());
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }

    private BlockbenchDroneModel getMissileModel() {
        if (missileModel == null) {
            missileModel = BlockbenchDroneModel.load(MISSILE_MODEL);
        }
        return missileModel;
    }

    private BlockbenchDroneModel getRocketModel() {
        if (rocketModel == null) {
            rocketModel = BlockbenchDroneModel.load(ROCKET_MODEL);
        }
        return rocketModel;
    }

    @Override
    public ResourceLocation getTextureLocation(DroneBombEntity entity) {
        return TEXTURE;
    }
}
