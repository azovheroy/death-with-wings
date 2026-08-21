package cn.tryzub.mig29.client;

import cn.tryzub.mig29.config.Mig29Config;
import com.tryzub.deathwithwings.config.HeldItemModelConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the complete authored aircraft as the MiG-29 deployer icon. */
public final class Mig29ItemRenderer extends BlockEntityWithoutLevelRenderer {
    private Mig29Mesh mesh;

    public Mig29ItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        if (mesh == null) mesh = Mig29Mesh.load();
        pose.pushPose();
        boolean inventoryIcon = context == ItemDisplayContext.GUI;
        if (inventoryIcon) {
            pose.translate(
                    Mig29Config.ITEM_ICON_OFFSET_X.get().floatValue(),
                    Mig29Config.ITEM_ICON_OFFSET_Y.get().floatValue(),
                    Mig29Config.ITEM_ICON_OFFSET_Z.get().floatValue());
        } else {
            pose.translate(0.5F, context == ItemDisplayContext.GROUND ? 0.20F : 0.5F, 0.5F);
        }
        // Three-quarter overhead presentation. The authored model is roughly
        // 277 x 182 Blockbench units, so this scale keeps the whole silhouette
        // inside a single inventory slot instead of clipping the nose or wings.
        if (inventoryIcon) {
            pose.mulPose(Axis.XP.rotationDegrees(Mig29Config.ITEM_ICON_ROTATION_X.get().floatValue()));
            pose.mulPose(Axis.YP.rotationDegrees(Mig29Config.ITEM_ICON_ROTATION_Y.get().floatValue()));
        // Present the long fuselage horizontally in GUI slots: a further
        // 90-degree counter-clockwise turn from the previous orientation.
            pose.mulPose(Axis.ZP.rotationDegrees(Mig29Config.ITEM_ICON_ROTATION_Z.get().floatValue()));
        }
        // Mesh coordinates are Blockbench pixels, not world blocks. Apply the
        // same 1/16 conversion as the entity renderer, then leave comfortable
        // padding around the inventory-slot silhouette.
        float heldScale = HeldItemModelConfig.isHeld(context)
                ? HeldItemModelConfig.apply(pose, HeldItemModelConfig.MIG29) : 1.0F;
        float scale = Mig29Config.ITEM_ICON_SCALE.get().floatValue() * heldScale;
        pose.scale(scale, scale, scale);
        pose.translate(
                Mig29Config.ITEM_ICON_MODEL_OFFSET_X.get().floatValue(),
                Mig29Config.ITEM_ICON_MODEL_OFFSET_Y.get().floatValue(),
                Mig29Config.ITEM_ICON_MODEL_OFFSET_Z.get().floatValue());

        for (Mig29Mesh.Batch batch : mesh.batches) {
            Mig29Mesh.Texture texture = mesh.textures.get(batch.texture());
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture.location()));
            float[] data = batch.vertices();
            PoseStack.Pose current = pose.last();
            for (int vertex = 0; vertex < data.length; vertex += 8) {
                consumer.vertex(current.pose(), data[vertex], data[vertex + 1], data[vertex + 2])
                        .color(255, 255, 255, 255)
                        .uv(data[vertex + 3] / texture.width(), data[vertex + 4] / texture.height())
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(current.normal(), data[vertex + 5], data[vertex + 6], data[vertex + 7])
                        .endVertex();
            }
        }
        pose.popPose();
    }
}
