package cn.tryzub.mig29.client;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.entity.MissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class MissileRenderer extends EntityRenderer<MissileEntity> {
    private MissileMesh mesh;

    public MissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.18F;
    }

    @Override
    public boolean shouldRender(MissileEntity missile, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        double range = Minecraft.getInstance().options.renderDistance().get() * 16.0 + 32.0;
        double dx = missile.getX() - cameraX;
        double dy = missile.getY() - cameraY;
        double dz = missile.getZ() - cameraZ;
        return dx * dx + dy * dy + dz * dz <= range * range
                && frustum.isVisible(missile.getBoundingBox().inflate(2.0));
    }

    @Override
    public void render(MissileEntity missile, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        if (mesh == null) mesh = MissileMesh.load();
        float interpolatedYaw = Mth.rotLerp(partialTick, missile.yRotO, missile.getYRot());
        float interpolatedPitch = Mth.lerp(partialTick, missile.xRotO, missile.getXRot());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(interpolatedYaw));
        pose.mulPose(Axis.XP.rotationDegrees(interpolatedPitch));
        mesh.render(pose, buffers, light);
        pose.popPose();
        super.render(missile, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(MissileEntity missile) {
        return ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID, "textures/entity/mig29_details_1k.png");
    }
}
