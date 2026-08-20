package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Draws the existing cruise-missile Blockbench model as a small GUI icon. */
public final class StrikeMenuIconRenderer {
    private static final ResourceLocation MISSILE_MODEL =
            DeathWithWingsMod.id("models/entity/cruise_missile.bbmodel");
    private static final ResourceLocation MISSILE_TEXTURE =
            DeathWithWingsMod.id("textures/entity/cruise_missile.png");
    private static final ResourceLocation ROCKET_MODEL =
            DeathWithWingsMod.id("models/entity/mlrs_rocket.bbmodel");
    private static final ResourceLocation ROCKET_TEXTURE =
            DeathWithWingsMod.id("textures/entity/mlrs_rocket.png");
    private static BlockbenchDroneModel missileModel;
    private static BlockbenchDroneModel rocketModel;

    private StrikeMenuIconRenderer() {
    }

    public static void renderMissile(GuiGraphics graphics, int centerX, int centerY) {
        renderModel(
                graphics,
                centerX,
                centerY,
                getMissileModel(),
                MISSILE_TEXTURE,
                0.28F);
    }

    public static void renderRocket(GuiGraphics graphics, int centerX, int centerY) {
        renderModel(
                graphics,
                centerX,
                centerY,
                getRocketModel(),
                ROCKET_TEXTURE,
                0.60F);
    }

    private static void renderModel(
            GuiGraphics graphics,
            int centerX,
            int centerY,
            BlockbenchDroneModel model,
            ResourceLocation texture,
            float scale) {
        Minecraft minecraft = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        PoseStack pose = graphics.pose();

        graphics.flush();
        RenderSystem.enableDepthTest();
        pose.pushPose();
        pose.translate(centerX, centerY, 180.0F);
        pose.scale(1.0F, -1.0F, 1.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(-18.0F));
        pose.mulPose(Axis.XP.rotationDegrees(18.0F));
        pose.mulPose(Axis.YP.rotationDegrees(58.0F));

        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        model.renderCentered(
                pose, consumer, LightTexture.FULL_BRIGHT, 0.0F, scale);
        buffers.endBatch();
        pose.popPose();
        RenderSystem.disableDepthTest();
    }

    private static BlockbenchDroneModel getMissileModel() {
        if (missileModel == null) {
            missileModel = BlockbenchDroneModel.load(MISSILE_MODEL);
        }
        return missileModel;
    }

    private static BlockbenchDroneModel getRocketModel() {
        if (rocketModel == null) {
            rocketModel = BlockbenchDroneModel.load(ROCKET_MODEL);
        }
        return rocketModel;
    }
}
