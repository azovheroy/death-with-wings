package cn.tryzub.mig29.client;

import com.tryzub.deathwithwings.config.HeldItemModelConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the actual authored missile mesh in inventory, hand and item frames. */
public final class MissileItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float ICON_OFFSET_X = 0.5F;
    private static final float ICON_OFFSET_Y = 0.5F;
    private static final float ICON_OFFSET_Z = 0.5F;
    private static final float ICON_ROTATION_X = 45.0F;
    private static final float ICON_ROTATION_Y = -30.0F;
    private static final float ICON_ROTATION_Z = 0.0F;
    private static final float ICON_SCALE = 0.4384F;
    private static final float MODEL_OFFSET_X = 0.0F;
    private static final float MODEL_OFFSET_Y = 0.0F;
    private static final float MODEL_OFFSET_Z = 0.0F;

    private MissileMesh mesh;

    public MissileItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        if (mesh == null) mesh = MissileMesh.load();
        pose.pushPose();
        pose.translate(ICON_OFFSET_X, context == ItemDisplayContext.GROUND ? 0.20F : ICON_OFFSET_Y, ICON_OFFSET_Z);
        if (context == ItemDisplayContext.GUI) {
            pose.mulPose(Axis.XP.rotationDegrees(ICON_ROTATION_X));
            pose.mulPose(Axis.YP.rotationDegrees(ICON_ROTATION_Y));
            pose.mulPose(Axis.ZP.rotationDegrees(ICON_ROTATION_Z));
        }
        float heldScale = HeldItemModelConfig.isHeld(context)
                ? HeldItemModelConfig.apply(pose, HeldItemModelConfig.MISSILE) : 1.0F;
        pose.scale(ICON_SCALE * heldScale, ICON_SCALE * heldScale, ICON_SCALE * heldScale);
        pose.translate(MODEL_OFFSET_X, MODEL_OFFSET_Y, MODEL_OFFSET_Z);
        mesh.render(pose, buffers, light);
        pose.popPose();
    }
}
