package cn.tryzub.mig29.client;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.config.Mig29Config;
import cn.tryzub.mig29.entity.Mig29Entity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Mig29Renderer extends EntityRenderer<Mig29Entity> {
    private Mig29Mesh mesh;

    public Mig29Renderer(EntityRendererProvider.Context context) {
        super(context);
        // Vanilla entity shadows are sized from this renderer value, not from
        // our custom fuselage AABB. 1.2 blocks produced only a tiny spot under
        // an aircraft whose fuselage is more than fifteen blocks long.
        shadowRadius = 7.5F;
        shadowStrength = 0.72F;
    }

    @Override public boolean shouldRender(Mig29Entity plane, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return frustum.isVisible(plane.getBoundingBox().inflate(12.0, 6.0, 12.0));
    }

    @Override
    public void render(Mig29Entity plane, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (mesh == null) mesh = Mig29Mesh.load();
        pose.pushPose();
        boolean gearUpGeometry = plane.gear(partialTick)
                >= Mig29Config.GEAR_HIDE_PROGRESS.getDefault().floatValue();
        // Interpolate the complete quaternion, not three Euler axes.  This is
        // especially important for continuous numpad 4/6 rolls, where the
        // former tick-stepped attitude was visibly jerky at high frame rates.
        // The Blockbench origin sits below the actual fuselage centreline.
        // Rotate around the authored wing/fuselage axis so a roll does not
        // make the entire aircraft orbit an invisible line above/below it.
        pose.translate(0F, Mig29Entity.ATTITUDE_PIVOT_Y, 0F);
        pose.mulPose(plane.getRenderOrientation(partialTick));
        pose.translate(0F, -Mig29Entity.ATTITUDE_PIVOT_Y, 0F);
        // This is an aircraft-local alignment offset, so it belongs inside
        // the attitude transform and follows heading/pitch/roll with the jet.
        pose.translate(
                (gearUpGeometry ? Mig29Config.MODEL_OFFSET_GEAR_UP_X : Mig29Config.MODEL_OFFSET_X).getDefault().floatValue(),
                (gearUpGeometry ? Mig29Config.MODEL_OFFSET_GEAR_UP_Y : Mig29Config.MODEL_OFFSET_Y).getDefault().floatValue(),
                (gearUpGeometry ? Mig29Config.MODEL_OFFSET_GEAR_UP_Z : Mig29Config.MODEL_OFFSET_Z).getDefault().floatValue());
        pose.scale(1F/16F, 1F/16F, 1F/16F);
        for (Mig29Mesh.Batch batch : mesh.batches) {
            if (!visible(plane, batch.channel(), partialTick)) continue;
            pose.pushPose();
            animate(pose, plane, batch.channel(), partialTick);
            Mig29Mesh.Texture texture = mesh.textures.get(batch.texture());
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture.location()));
            float[] data = batch.vertices();
            var current = pose.last();
            // The converter already writes a QUADS-compatible stream. Authored
            // quads remain intact and triangles arrive as ABCC, so forwarding
            // every encoded vertex preserves face boundaries exactly.
            for (int vertex = 0; vertex < data.length; vertex += 8) {
                emit(consumer,current,data,vertex,texture,light);
            }
            pose.popPose();
        }
        pose.popPose();
        super.render(plane, yaw, partialTick, pose, buffers, light);
    }

    private static void emit(VertexConsumer consumer, PoseStack.Pose pose, float[] data, int i,
                             Mig29Mesh.Texture texture, int light) {
        consumer.addVertex(pose.pose(), data[i],data[i+1],data[i+2])
                .setColor(255,255,255,255)
                .setUv(data[i+3]/texture.width(), data[i+4]/texture.height())
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, data[i+5],data[i+6],data[i+7]);
    }

    private boolean visible(Mig29Entity plane, String channel, float partial) {
        if (channel.startsWith("missile_")) {
            int bit = switch (channel) { case "missile_l1" -> 0; case "missile_l2" -> 1; case "missile_r1" -> 2; default -> 3; };
            return (plane.getMissileMask() & (1 << bit)) != 0;
        }
        return !channel.startsWith("gear_")
                || plane.gear(partial) < Mig29Config.GEAR_HIDE_PROGRESS.getDefault().floatValue();
    }

    private void animate(PoseStack pose, Mig29Entity plane, String channel, float partial) {
        Vector3f pivot = mesh.pivots.get(channel);
        if (pivot == null) return;
        float degrees = switch (channel) {
            case "aileron_left" -> plane.aileron(partial) * 20F;
            case "aileron_right" -> plane.aileron(partial) * -20F;
            case "stabilator_left", "stabilator_right" -> plane.stabilator(partial) * -16F;
            case "rudder_left", "rudder_right" -> plane.rudder(partial) * 12F;
            // Only show half of the former retraction arc before hiding the
            // assembly. This prevents the wheel and struts from crossing the
            // fuselage skin during the transition.
            case "gear_nose" -> plane.gear(partial)
                    * Mig29Config.GEAR_NOSE_RETRACTION_DEGREES.getDefault().floatValue();
            case "gear_left", "gear_right" -> plane.gear(partial)
                    * Mig29Config.GEAR_MAIN_RETRACTION_DEGREES.getDefault().floatValue();
            default -> 0F;
        };
        if (degrees == 0) return;
        pose.translate(pivot.x,pivot.y,pivot.z);
        Quaternionf rotation = new Quaternionf();
        if (channel.startsWith("rudder_")) rotation.rotationY((float)Math.toRadians(degrees));
        else rotation.rotationX((float)Math.toRadians(degrees));
        pose.mulPose(rotation);
        pose.translate(-pivot.x,-pivot.y,-pivot.z);
    }

    @Override public ResourceLocation getTextureLocation(Mig29Entity entity) {
        return ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID, "textures/entity/mig29_digital_camo_2k.png");
    }
}
