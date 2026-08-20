package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.tryzub.deathwithwings.item.IntegratedRemoteControlHelmetItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class RemoteControlGogglesLayer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE = DeathWithWingsMod.id(
            "textures/models/armor/remote_control_helmet_gradient_texture.png");
    private final RemoteControlGogglesModel model;

    public RemoteControlGogglesLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
            EntityModelSet models) {
        super(parent);
        this.model = new RemoteControlGogglesModel(models.bakeLayer(RemoteControlGogglesModel.LAYER));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!RemoteControlHeadgear.isWearing(player) || player.isInvisible()) {
            return;
        }
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        // The visor was authored as a bright emissive-like display assembly.
        // A tiny outward expansion prevents the side radio housing from being
        // swallowed by vanilla helmet geometry without changing its silhouette.
        poseStack.scale(1.08F, 1.03F, 1.03F);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        boolean integrated = player.getItemBySlot(EquipmentSlot.HEAD).getItem()
                instanceof IntegratedRemoteControlHelmetItem;
        model.render(poseStack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, integrated);
        poseStack.popPose();
    }
}
