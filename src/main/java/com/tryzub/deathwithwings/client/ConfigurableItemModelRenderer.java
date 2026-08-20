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

/** Renders vanilla-format element JSON while allowing live GUI transforms. */
public final class ConfigurableItemModelRenderer extends BlockEntityWithoutLevelRenderer {
    public enum Style { INTERCOM, BULLET }

    private final Style style;
    private BlockbenchDroneModel model;

    public ConfigurableItemModelRenderer(Style style) {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels(), style);
    }

    private ConfigurableItemModelRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models, Style style) {
        super(dispatcher, models);
        this.style = style;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        float scale = applyTransform(context, pose);
        ResourceLocation texture = DeathWithWingsMod.id(style == Style.INTERCOM
                ? "textures/item/intercom_3d.png" : "textures/item/bullet_model.png");
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        getModel().renderCentered(pose, vertices, light, 0.0F, scale);
        pose.popPose();
    }

    private float applyTransform(ItemDisplayContext context, PoseStack pose) {
        pose.translate(0.5F, 0.5F, 0.5F);
        if (context == ItemDisplayContext.GUI) {
            if (style == Style.INTERCOM) {
                pose.translate(0.03F, 0.03F, 0.0F);
                pose.mulPose(Axis.XP.rotationDegrees(28.0F));
                pose.mulPose(Axis.YP.rotationDegrees(-220.0F));
                return 0.03375F;
            }
            pose.mulPose(Axis.XP.rotationDegrees(-135.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(145.0F));
            return 0.040F;
        }

        Transform t = transformFor(context);
        pose.translate(t.x / 16.0F, t.y / 16.0F, t.z / 16.0F);
        pose.mulPose(Axis.XP.rotationDegrees(t.rx));
        pose.mulPose(Axis.YP.rotationDegrees(t.ry));
        pose.mulPose(Axis.ZP.rotationDegrees(t.rz));
        float heldScale = style == Style.BULLET && HeldItemModelConfig.isHeld(context)
                ? HeldItemModelConfig.apply(pose, HeldItemModelConfig.BULLET) : 1.0F;
        return t.scale / 16.0F * heldScale;
    }

    private Transform transformFor(ItemDisplayContext context) {
        if (style == Style.INTERCOM) {
            if (context == ItemDisplayContext.GROUND) return new Transform(0, 2, 0, 0, 0, 0, .28F);
            if (context == ItemDisplayContext.FIXED) return new Transform(0, -1, 0, 0, 180, 0, .48F);
            if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return new Transform(0, 3, 1, 0, -90, 0, .33F);
            if (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return new Transform(0, 3, 1, 0, 90, 0, .33F);
            if (context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) return new Transform(1.13F, 3.2F, 1.13F, 0, -90, 0, .4125F);
            return new Transform(1.13F, 3.2F, 1.13F, 0, 90, 0, .4125F);
        }
        // Bullet icon rotation is presentation-only. World, frame and hand
        // models remain aligned to their authored axes.
        if (context == ItemDisplayContext.GROUND) return new Transform(0, -2, 0, 0, 0, 0, .36F);
        if (context == ItemDisplayContext.FIXED) return new Transform(0, -4, 0, 0, 0, 0, .58F);
        if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return new Transform(0, -1, 1, 0, 0, 0, .30F);
        return new Transform(0, -1, 0, 0, 0, 0, .32F);
    }

    private BlockbenchDroneModel getModel() {
        if (model == null) {
            model = BlockbenchDroneModel.load(DeathWithWingsMod.id("models/item/"
                    + (style == Style.INTERCOM ? "intercom_geometry.json" : "bullet_geometry.json")));
        }
        return model;
    }

    private record Transform(float x, float y, float z, float rx, float ry, float rz, float scale) {}
}
