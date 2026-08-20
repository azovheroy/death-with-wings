package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class TolokaItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MODEL = DeathWithWingsMod.id("models/entity/toloka.bbmodel");
    private static final ResourceLocation TEXTURE = DeathWithWingsMod.id("textures/entity/toloka.png");
    private static final ResourceLocation LAVA_TEXTURE = DeathWithWingsMod.id("textures/entity/lava_toloka.png");
    private final boolean lavaVariant;
    private BlockbenchDroneModel model;

    public TolokaItemRenderer() {
        this(false);
    }

    public TolokaItemRenderer(boolean lavaVariant) {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels(), lavaVariant);
    }

    private TolokaItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet, boolean lavaVariant) {
        super(dispatcher, modelSet);
        this.lavaVariant = lavaVariant;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        float scale = applyDisplayTransform(context, poseStack);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(lavaVariant ? LAVA_TEXTURE : TEXTURE));
        getModel().renderCentered(poseStack, consumer, packedLight, 0.0F, scale);
        poseStack.popPose();
    }

    private static float applyDisplayTransform(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GUI) {
            poseStack.mulPose(Axis.XP.rotationDegrees(58.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(220.0F));
            return 0.026F;
        }
        if (context == ItemDisplayContext.GROUND) {
            poseStack.mulPose(Axis.YP.rotationDegrees(35.0F));
            return 0.015F;
        }
        if (context == ItemDisplayContext.FIXED) {
            poseStack.mulPose(Axis.XP.rotationDegrees(25.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(220.0F));
            return 0.022F;
        }
        if (context.firstPerson()) {
            poseStack.mulPose(Axis.XP.rotationDegrees(28.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                    ? 140.0F : 220.0F));
            return 0.018F;
        }
        poseStack.mulPose(Axis.XP.rotationDegrees(55.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                ? 140.0F : 220.0F));
        return 0.016F;
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(MODEL);
        }
        return model;
    }
}
