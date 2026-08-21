package cn.tryzub.mig29.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Runtime view of one of the final Blockbench model's authored missiles.
 *
 * <p>The aircraft mesh already contains the user's corrected missile geometry,
 * UVs and colours.  Reusing that batch keeps the projectile and inventory item
 * pixel-identical to a missile while it is still attached to the aircraft.</p>
 */
final class MissileMesh {
    private final Mig29Mesh.Texture texture;
    private final float[] vertices;
    private final float centreX;
    private final float centreY;
    private final float centreZ;

    static MissileMesh load() {
        Mig29Mesh aircraft = Mig29Mesh.load();
        for (Mig29Mesh.Batch batch : aircraft.batches) {
            if (!"missile_l1".equals(batch.channel())) continue;
            float[] data = batch.vertices();
            float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
            for (int index = 0; index < data.length; index += 8) {
                minX = Math.min(minX, data[index]);     maxX = Math.max(maxX, data[index]);
                minY = Math.min(minY, data[index + 1]); maxY = Math.max(maxY, data[index + 1]);
                minZ = Math.min(minZ, data[index + 2]); maxZ = Math.max(maxZ, data[index + 2]);
            }
            return new MissileMesh(aircraft.textures.get(batch.texture()), data,
                    (minX + maxX) * 0.5F, (minY + maxY) * 0.5F, (minZ + maxZ) * 0.5F);
        }
        throw new IllegalStateException("Final MiG-29 mesh does not contain missile_l1");
    }

    private MissileMesh(Mig29Mesh.Texture texture, float[] vertices, float centreX, float centreY, float centreZ) {
        this.texture = texture;
        this.vertices = vertices;
        this.centreX = centreX;
        this.centreY = centreY;
        this.centreZ = centreZ;
    }

    void render(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        pose.translate(-centreX, -centreY, -centreZ);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture.location()));
        PoseStack.Pose current = pose.last();
        for (int index = 0; index < vertices.length; index += 8) {
            consumer.vertex(current.pose(), vertices[index], vertices[index + 1], vertices[index + 2])
                    .color(255, 255, 255, 255)
                    .uv(vertices[index + 3] / texture.width(), vertices[index + 4] / texture.height())
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(current.normal(), vertices[index + 5], vertices[index + 6], vertices[index + 7])
                    .endVertex();
        }
        pose.popPose();
    }
}
