package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

/** Exact head-local recreation of the approved Blockbench visor, including authored per-face UVs. */
public final class RemoteControlGogglesModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("deathwithwings", "remote_control_goggles"), "main");

    private static final Part[] PARTS = {
            p(-3.85F,26.10F,-5.15F,-0.22F,29.40F,-3.82F,0,0),
            p(0.22F,26.10F,-5.15F,3.85F,29.40F,-3.82F,0,0),
            p(-0.52F,26.92F,-5.18F,0.52F,28.55F,-4.05F,8,0),
            p(-3.98F,29.18F,-5.10F,3.98F,29.72F,-3.92F,8,0),
            p(-3.82F,25.92F,-5.08F,3.82F,26.34F,-3.95F,8,0),
            p(-3.28F,26.65F,-5.34F,-0.63F,28.84F,-5.12F,24,0),
            p(0.63F,26.65F,-5.34F,3.28F,28.84F,-5.12F,24,0),
            p(-3.40F,28.82F,-5.31F,-0.52F,29.08F,-5.08F,16,0),
            p(0.52F,28.82F,-5.31F,3.40F,29.08F,-5.08F,16,0),
            p(-3.40F,26.42F,-5.31F,-0.52F,26.68F,-5.08F,16,0),
            p(0.52F,26.42F,-5.31F,3.40F,26.68F,-5.08F,16,0),
            p(-0.28F,27.42F,-5.45F,0.28F,28.03F,-5.18F,8,0),
            p(-0.62F,29.73F,-4.86F,-0.18F,30.00F,-4.58F,32,0),
            p(-0.12F,29.73F,-4.86F,0.32F,30.00F,-4.58F,40,0),
            p(0.38F,29.73F,-4.86F,0.82F,30.00F,-4.58F,48,0),
            p(-4.48F,26.35F,-4.42F,-3.78F,29.30F,-1.32F,0,0),
            p(3.78F,26.35F,-4.42F,4.48F,29.30F,-1.32F,0,0),
            p(-4.28F,27.05F,-1.42F,-3.98F,28.42F,3.82F,56,0),
            p(3.98F,27.05F,-1.42F,4.28F,28.42F,3.82F,56,0),
            p(-4.03F,27.05F,3.72F,4.03F,28.42F,4.18F,56,0),
            p(-1.65F,26.72F,3.58F,1.65F,28.72F,4.30F,16,0),
            p(-0.66F,29.45F,-4.18F,0.66F,32.18F,-3.72F,56,0),
            p(-0.66F,31.95F,-3.80F,0.66F,32.30F,3.52F,56,0),
            p(-0.66F,28.30F,3.45F,0.66F,32.18F,4.18F,56,0),
            p(4.03F,28.55F,-0.95F,4.82F,31.20F,1.38F,0,0),
            p(4.78F,29.18F,-0.58F,4.94F,30.55F,0.98F,24,0),
            p(4.76F,28.72F,0.05F,4.96F,29.08F,0.54F,48,0),
            p(4.22F,31.16F,0.46F,4.56F,32.68F,0.82F,8,0)
    };

    public RemoteControlGogglesModel(ModelPart ignored) {
    }

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(new MeshDefinition(), 64, 64);
    }

    public void render(PoseStack poseStack, VertexConsumer consumer, int light, int overlay, boolean integratedHelmet) {
        PoseStack.Pose pose = poseStack.last();
        for (int index = 0; index < PARTS.length; index++) {
            emitBox(pose, consumer, PARTS[index], light, overlay, integratedHelmet && index >= 24);
        }
    }

    private static void emitBox(PoseStack.Pose pose, VertexConsumer out, Part part, int light, int overlay,
                                boolean moveRadioOutward) {
        // Source X is mirrored here because Minecraft's player-model X axis is opposite
        // Blockbench's front-view X axis. This puts the radio back on the authored side.
        float outward = moveRadioOutward ? 0.5F : 0.0F;
        float x0 = -(part.maxX + outward);
        float x1 = -(part.minX + outward);
        float y0 = 24.0F - part.maxY;
        float y1 = 24.0F - part.minY;
        float z0 = part.minZ;
        float z1 = part.maxZ;
        face(pose,out,light,overlay,part.u,part.v, x1,y0,z0, x0,y0,z0, x0,y1,z0, x1,y1,z0, 0,0,-1);
        face(pose,out,light,overlay,part.u,part.v, x0,y0,z1, x1,y0,z1, x1,y1,z1, x0,y1,z1, 0,0,1);
        face(pose,out,light,overlay,part.u,part.v, x0,y0,z0, x0,y0,z1, x0,y1,z1, x0,y1,z0, -1,0,0);
        face(pose,out,light,overlay,part.u,part.v, x1,y0,z1, x1,y0,z0, x1,y1,z0, x1,y1,z1, 1,0,0);
        face(pose,out,light,overlay,part.u,part.v, x0,y0,z1, x0,y0,z0, x1,y0,z0, x1,y0,z1, 0,-1,0);
        face(pose,out,light,overlay,part.u,part.v, x0,y1,z0, x0,y1,z1, x1,y1,z1, x1,y1,z0, 0,1,0);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer out, int light, int overlay,
                             float u, float v,
                             float ax,float ay,float az,float bx,float by,float bz,
                             float cx,float cy,float cz,float dx,float dy,float dz,
                             float nx,float ny,float nz) {
        vertex(pose,out,light,overlay,ax,ay,az,u,v,nx,ny,nz);
        vertex(pose,out,light,overlay,bx,by,bz,u+8,v,nx,ny,nz);
        vertex(pose,out,light,overlay,cx,cy,cz,u+8,v+8,nx,ny,nz);
        vertex(pose,out,light,overlay,dx,dy,dz,u,v+8,nx,ny,nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int light, int overlay,
                               float x,float y,float z,float u,float v,float nx,float ny,float nz) {
        Vector3f normal = pose.transformNormal(new Vector3f(nx,ny,nz), new Vector3f());
        out.addVertex(pose.pose(),x/16.0F,y/16.0F,z/16.0F).setColor(255,255,255,255)
                .setUv(u/64.0F,v/64.0F).setOverlay(overlay).setLight(light)
                .setNormal(normal.x,normal.y,normal.z);
    }

    private static Part p(float minX,float minY,float minZ,float maxX,float maxY,float maxZ,float u,float v) {
        return new Part(minX,minY,minZ,maxX,maxY,maxZ,u,v);
    }

    private record Part(float minX,float minY,float minZ,float maxX,float maxY,float maxZ,float u,float v) {}
}
