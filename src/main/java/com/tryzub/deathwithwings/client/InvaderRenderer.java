package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.entity.DeserterEntity;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class InvaderRenderer extends HumanoidMobRenderer<InvaderEntity, PlayerModel<InvaderEntity>> {
    private static final ResourceLocation INVADER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "textures/entity/invader.png");
    private static final ResourceLocation DESERTER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "textures/entity/deserter.png");
    private static final ResourceLocation FREEDOM_RANK_1 =
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "textures/entity/freedom_rank_1.png");
    private static final ResourceLocation FREEDOM_RANK_2 =
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "textures/entity/freedom_rank_2.png");
    private static final ResourceLocation FREEDOM_RANK_3 =
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "textures/entity/freedom_rank_3.png");
    private static final double RANK_ICON_TRANSLATION_X = 0.52D;
    private static final double RANK_ICON_TRANSLATION_Y = -0.34D;
    private static final double RANK_ICON_TRANSLATION_Z = -0.08D;
    private static final float RANK_ICON_SCALE_X = 0.30F;
    private static final float RANK_ICON_SCALE_Y = 0.18F;

    public InvaderRenderer(EntityRendererProvider.Context context) {
        super(context, new InvaderModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        layers.removeIf(layer -> layer instanceof ItemInHandLayer<?, ?>);
        addLayer(new AkItemInHandLayer(this, context.getItemInHandRenderer()));
        addLayer(new DeserterRankLayer(this));
    }

    @Override
    public void render(InvaderEntity invader, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        if (invader.getMainHandItem().is(ModItems.AK47.get()) && invader.isAggressive()) {
            if (invader.getMainArm() == HumanoidArm.RIGHT) {
                model.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
            } else {
                model.leftArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        } else if (!invader.getMainHandItem().isEmpty()) {
            if (invader.getMainArm() == HumanoidArm.RIGHT) {
                model.rightArmPose = HumanoidModel.ArmPose.ITEM;
            } else {
                model.leftArmPose = HumanoidModel.ArmPose.ITEM;
            }
        }
        poseStack.pushPose();
        if (invader.isPassenger()) {
            poseStack.translate(0.0D, -0.66D, 0.0D);
        }
        super.render(invader, entityYaw, partialTick, poseStack, buffer, packedLight);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(InvaderEntity invader) {
        return invader.isDeserter() ? DESERTER_TEXTURE : INVADER_TEXTURE;
    }

    private static final class AkItemInHandLayer
            extends ItemInHandLayer<InvaderEntity, PlayerModel<InvaderEntity>> {
        private final ItemInHandRenderer itemRenderer;

        private AkItemInHandLayer(
                RenderLayerParent<InvaderEntity, PlayerModel<InvaderEntity>> parent,
                ItemInHandRenderer itemRenderer) {
            super(parent, itemRenderer);
            this.itemRenderer = itemRenderer;
        }

        @Override
        protected void renderArmWithItem(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext,
                                         HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer,
                                         int packedLight) {
            if (stack.isEmpty()) {
                return;
            }

            poseStack.pushPose();
            getParentModel().translateToHand(arm, poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            boolean leftHanded = arm == HumanoidArm.LEFT;
            poseStack.translate((leftHanded ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);

            if (stack.is(ModItems.AK47.get())) {
                poseStack.translate(0.0F, 0.5F / 16.0F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(leftHanded ? 18.0F : -18.0F));
            }

            itemRenderer.renderItem(entity, stack, displayContext, leftHanded, poseStack, buffer, packedLight);
            poseStack.popPose();
        }
    }

    private static final class DeserterRankLayer
            extends RenderLayer<InvaderEntity, PlayerModel<InvaderEntity>> {
        private DeserterRankLayer(RenderLayerParent<InvaderEntity, PlayerModel<InvaderEntity>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, InvaderEntity invader,
                           float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                           float netHeadYaw, float headPitch) {
            if (!(invader instanceof DeserterEntity deserter)) {
                return;
            }

            int rank = deserter.getCombatLevel();
            if (rank <= 0) {
                return;
            }

            poseStack.pushPose();
            getParentModel().head.translateAndRotate(poseStack);
            poseStack.translate(RANK_ICON_TRANSLATION_X, RANK_ICON_TRANSLATION_Y, RANK_ICON_TRANSLATION_Z);
            poseStack.scale(RANK_ICON_SCALE_X, RANK_ICON_SCALE_Y, RANK_ICON_SCALE_X);

            VertexConsumer vertices = buffer.getBuffer(RenderType.entityTranslucent(rankTexture(rank)));
            PoseStack.Pose pose = poseStack.last();
            addVertex(vertices, pose, -0.5F, -0.5F, 0.0F, 0.0F, 0.0F, packedLight, 1.0F);
            addVertex(vertices, pose, 0.5F, -0.5F, 0.0F, 1.0F, 0.0F, packedLight, 1.0F);
            addVertex(vertices, pose, 0.5F, 0.5F, 0.0F, 1.0F, 1.0F, packedLight, 1.0F);
            addVertex(vertices, pose, -0.5F, 0.5F, 0.0F, 0.0F, 1.0F, packedLight, 1.0F);
            addVertex(vertices, pose, -0.5F, 0.5F, -0.001F, 0.0F, 1.0F, packedLight, -1.0F);
            addVertex(vertices, pose, 0.5F, 0.5F, -0.001F, 1.0F, 1.0F, packedLight, -1.0F);
            addVertex(vertices, pose, 0.5F, -0.5F, -0.001F, 1.0F, 0.0F, packedLight, -1.0F);
            addVertex(vertices, pose, -0.5F, -0.5F, -0.001F, 0.0F, 0.0F, packedLight, -1.0F);
            poseStack.popPose();
        }

        private static ResourceLocation rankTexture(int rank) {
            return switch (rank) {
                case 1 -> FREEDOM_RANK_1;
                case 2 -> FREEDOM_RANK_2;
                default -> FREEDOM_RANK_3;
            };
        }

        private static void addVertex(VertexConsumer vertices, PoseStack.Pose pose,
                                      float x, float y, float z, float u, float v, int packedLight, float normalZ) {
            vertices.addVertex(pose, x, y, z)
                    .setColor(255, 255, 255, 255)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(packedLight)
                    .setNormal(pose, 0.0F, 0.0F, normalZ);
        }
    }

    private static final class InvaderModel extends PlayerModel<InvaderEntity> {
        private static final float MIN_ARM_PITCH = -2.08F;
        private static final float MAX_ARM_PITCH = -0.90F;
        private static final float MAX_AIM_YAW = 0.78F;
        private static final float MAX_AIM_PITCH = 0.84F;

        private InvaderModel(net.minecraft.client.model.geom.ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(InvaderEntity invader, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(invader, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            if (!invader.getMainHandItem().is(ModItems.AK47.get())) {
                return;
            }

            boolean rightHanded = invader.getMainArm() == HumanoidArm.RIGHT;
            if (!invader.isAggressive()) {
                if (rightHanded) {
                    rightArm.xRot = -0.78F;
                    rightArm.yRot = -0.34F;
                    leftArm.xRot = -0.72F;
                    leftArm.yRot = 0.46F;
                } else {
                    leftArm.xRot = -0.78F;
                    leftArm.yRot = 0.34F;
                    rightArm.xRot = -0.72F;
                    rightArm.yRot = -0.46F;
                }
                leftArm.zRot = 0.0F;
                rightArm.zRot = 0.0F;
                leftSleeve.copyFrom(leftArm);
                rightSleeve.copyFrom(rightArm);
                return;
            }

            float aimYaw = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD, -MAX_AIM_YAW, MAX_AIM_YAW);
            float aimPitch = Mth.clamp(invader.getGunAimPitch() * Mth.DEG_TO_RAD, -MAX_AIM_PITCH, MAX_AIM_PITCH);

            if (rightHanded) {
                rightArm.xRot = Mth.clamp(-1.45F + aimPitch * 0.95F, MIN_ARM_PITCH, MAX_ARM_PITCH);
                rightArm.yRot = Mth.clamp(-0.24F + aimYaw * 0.38F, -0.58F, 0.18F);
                leftArm.xRot = Mth.clamp(-1.30F + aimPitch * 0.85F, MIN_ARM_PITCH, MAX_ARM_PITCH);
                leftArm.yRot = Mth.clamp(0.50F + aimYaw * 0.32F, 0.18F, 0.78F);
            } else {
                leftArm.xRot = Mth.clamp(-1.45F + aimPitch * 0.95F, MIN_ARM_PITCH, MAX_ARM_PITCH);
                leftArm.yRot = Mth.clamp(0.24F + aimYaw * 0.38F, -0.18F, 0.58F);
                rightArm.xRot = Mth.clamp(-1.30F + aimPitch * 0.85F, MIN_ARM_PITCH, MAX_ARM_PITCH);
                rightArm.yRot = Mth.clamp(-0.50F + aimYaw * 0.32F, -0.78F, -0.18F);
            }

            leftArm.zRot = 0.0F;
            rightArm.zRot = 0.0F;
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
