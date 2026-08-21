package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.TridentModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public class TryzubItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation ITEM_TEXTURE = DeathWithWingsMod.id("textures/item/tryzub.png");
    private static final float GENERATED_ITEM_HALF_DEPTH = 1.0F / 32.0F;
    private TridentModel model;
    private PixelMesh itemMesh;

    public TryzubItemRenderer() {
        this(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private TryzubItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (displayContext == ItemDisplayContext.GUI) {
            renderFlatItem(stack, displayContext, poseStack, buffer, packedLight, packedOverlay);
            return;
        }
        if (displayContext == ItemDisplayContext.FIXED
                || displayContext == ItemDisplayContext.GROUND) {
            renderGeneratedItem(stack, displayContext, poseStack, buffer, packedLight, packedOverlay);
            return;
        }

        poseStack.pushPose();
        poseStack.scale(1.0F, -1.0F, -1.0F);
        VertexConsumer vertexConsumer = ItemRenderer.getFoilBufferDirect(
                buffer,
                getModel().renderType(TryzubRenderer.TEXTURE),
                false,
                stack.hasFoil());
        getModel().renderToBuffer(poseStack, vertexConsumer, packedLight,
                OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }

    private void renderGeneratedItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                                     MultiBufferSource buffer, int packedLight, int packedOverlay) {
        PixelMesh mesh = getItemMesh();
        if (mesh.width <= 0 || mesh.height <= 0) {
            renderFlatItem(stack, displayContext, poseStack, buffer, packedLight, packedOverlay);
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        float scale = displayContext == ItemDisplayContext.GROUND ? 0.55F : 0.75F;
        poseStack.scale(scale, scale, scale);

        RenderType renderType = RenderType.entityCutoutNoCull(ITEM_TEXTURE);
        VertexConsumer vertices = ItemRenderer.getFoilBufferDirect(buffer, renderType, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();

        renderGeneratedFaces(vertices, pose, packedLight, packedOverlay);
        renderHorizontalEdges(vertices, pose, mesh, true, packedLight, packedOverlay);
        renderHorizontalEdges(vertices, pose, mesh, false, packedLight, packedOverlay);
        renderVerticalEdges(vertices, pose, mesh, true, packedLight, packedOverlay);
        renderVerticalEdges(vertices, pose, mesh, false, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderGeneratedFaces(VertexConsumer vertices, PoseStack.Pose pose,
                                             int packedLight, int packedOverlay) {
        float z0 = -GENERATED_ITEM_HALF_DEPTH;
        float z1 = GENERATED_ITEM_HALF_DEPTH;
        addQuad(vertices, pose, -0.5F, 0.5F, z1, 0.0F, 0.0F,
                0.5F, 0.5F, z1, 1.0F, 0.0F,
                0.5F, -0.5F, z1, 1.0F, 1.0F,
                -0.5F, -0.5F, z1, 0.0F, 1.0F,
                packedLight, packedOverlay, 0.0F, 0.0F, 1.0F);
        addQuad(vertices, pose, -0.5F, -0.5F, z0, 0.0F, 1.0F,
                0.5F, -0.5F, z0, 1.0F, 1.0F,
                0.5F, 0.5F, z0, 1.0F, 0.0F,
                -0.5F, 0.5F, z0, 0.0F, 0.0F,
                packedLight, packedOverlay, 0.0F, 0.0F, -1.0F);
    }

    private static void renderHorizontalEdges(VertexConsumer vertices, PoseStack.Pose pose, PixelMesh mesh, boolean top,
                                              int packedLight, int packedOverlay) {
        float width = mesh.width;
        float height = mesh.height;
        float z0 = -GENERATED_ITEM_HALF_DEPTH;
        float z1 = GENERATED_ITEM_HALF_DEPTH;
        for (int y = 0; y < mesh.height; y++) {
            int x = 0;
            while (x < mesh.width) {
                if (!isHorizontalEdge(mesh, x, y, top)) {
                    x++;
                    continue;
                }
                int start = x;
                while (x < mesh.width && isHorizontalEdge(mesh, x, y, top)) {
                    x++;
                }
                int end = x;
                float x0 = -0.5F + start / width;
                float x1 = -0.5F + end / width;
                float yEdge = top ? 0.5F - y / height : 0.5F - (y + 1) / height;
                float u0 = start / width;
                float u1 = end / width;
                float v = (y + 0.5F) / height;
                if (top) {
                    addQuad(vertices, pose, x0, yEdge, z0, u0, v,
                            x1, yEdge, z0, u1, v,
                            x1, yEdge, z1, u1, v,
                            x0, yEdge, z1, u0, v,
                            packedLight, packedOverlay, 0.0F, 1.0F, 0.0F);
                } else {
                    addQuad(vertices, pose, x0, yEdge, z1, u0, v,
                            x1, yEdge, z1, u1, v,
                            x1, yEdge, z0, u1, v,
                            x0, yEdge, z0, u0, v,
                            packedLight, packedOverlay, 0.0F, -1.0F, 0.0F);
                }
            }
        }
    }

    private static boolean isHorizontalEdge(PixelMesh mesh, int x, int y, boolean top) {
        return mesh.isOpaque(x, y) && !mesh.isOpaque(x, top ? y - 1 : y + 1);
    }

    private static void renderVerticalEdges(VertexConsumer vertices, PoseStack.Pose pose, PixelMesh mesh, boolean left,
                                            int packedLight, int packedOverlay) {
        float width = mesh.width;
        float height = mesh.height;
        float z0 = -GENERATED_ITEM_HALF_DEPTH;
        float z1 = GENERATED_ITEM_HALF_DEPTH;
        for (int x = 0; x < mesh.width; x++) {
            int y = 0;
            while (y < mesh.height) {
                if (!isVerticalEdge(mesh, x, y, left)) {
                    y++;
                    continue;
                }
                int start = y;
                while (y < mesh.height && isVerticalEdge(mesh, x, y, left)) {
                    y++;
                }
                int end = y;
                float xEdge = left ? -0.5F + x / width : -0.5F + (x + 1) / width;
                float y0 = 0.5F - start / height;
                float y1 = 0.5F - end / height;
                float u = (x + 0.5F) / width;
                float v0 = start / height;
                float v1 = end / height;
                if (left) {
                    addQuad(vertices, pose, xEdge, y0, z1, u, v0,
                            xEdge, y1, z1, u, v1,
                            xEdge, y1, z0, u, v1,
                            xEdge, y0, z0, u, v0,
                            packedLight, packedOverlay, -1.0F, 0.0F, 0.0F);
                } else {
                    addQuad(vertices, pose, xEdge, y0, z0, u, v0,
                            xEdge, y1, z0, u, v1,
                            xEdge, y1, z1, u, v1,
                            xEdge, y0, z1, u, v0,
                            packedLight, packedOverlay, 1.0F, 0.0F, 0.0F);
                }
            }
        }
    }

    private static boolean isVerticalEdge(PixelMesh mesh, int x, int y, boolean left) {
        return mesh.isOpaque(x, y) && !mesh.isOpaque(left ? x - 1 : x + 1, y);
    }

    private static void renderFlatItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        float scale = displayContext == ItemDisplayContext.GROUND ? 0.55F
                : displayContext == ItemDisplayContext.FIXED ? 0.75F : 0.95F;
        poseStack.scale(scale, scale, scale);

        RenderType renderType = RenderType.entityCutoutNoCull(ITEM_TEXTURE);
        VertexConsumer vertices = ItemRenderer.getFoilBufferDirect(buffer, renderType, true, stack.hasFoil());
        PoseStack.Pose pose = poseStack.last();
        int light = displayContext == ItemDisplayContext.GUI ? LightTexture.FULL_BRIGHT : packedLight;
        addVertex(vertices, pose, -0.5F, 0.5F, 0.0F, 0.0F, 0.0F, light, packedOverlay);
        addVertex(vertices, pose, 0.5F, 0.5F, 0.0F, 1.0F, 0.0F, light, packedOverlay);
        addVertex(vertices, pose, 0.5F, -0.5F, 0.0F, 1.0F, 1.0F, light, packedOverlay);
        addVertex(vertices, pose, -0.5F, -0.5F, 0.0F, 0.0F, 1.0F, light, packedOverlay);
        poseStack.popPose();
    }

    private static void addVertex(VertexConsumer vertices, PoseStack.Pose pose,
                                  float x, float y, float z, float u, float v,
                                  int packedLight, int packedOverlay) {
        addVertex(vertices, pose, x, y, z, u, v, packedLight, packedOverlay, 0.0F, 0.0F, 1.0F);
    }

    private static void addVertex(VertexConsumer vertices, PoseStack.Pose pose,
                                  float x, float y, float z, float u, float v,
                                  int packedLight, int packedOverlay,
                                  float normalX, float normalY, float normalZ) {
        vertices.vertex(pose.pose(), x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(pose.normal(), normalX, normalY, normalZ)
                .endVertex();
    }

    private static void renderPixel(VertexConsumer vertices, PoseStack.Pose pose, int x, int y, PixelMesh mesh,
                                    int packedLight, int packedOverlay) {
        float width = mesh.width;
        float height = mesh.height;
        float x0 = -0.5F + x / width;
        float x1 = -0.5F + (x + 1) / width;
        float y0 = 0.5F - y / height;
        float y1 = 0.5F - (y + 1) / height;
        float z0 = -GENERATED_ITEM_HALF_DEPTH;
        float z1 = GENERATED_ITEM_HALF_DEPTH;
        float u0 = x / width;
        float u1 = (x + 1) / width;
        float v0 = y / height;
        float v1 = (y + 1) / height;

        addQuad(vertices, pose, x0, y0, z1, u0, v0, x1, y0, z1, u1, v0,
                x1, y1, z1, u1, v1, x0, y1, z1, u0, v1,
                packedLight, packedOverlay, 0.0F, 0.0F, 1.0F);
        addQuad(vertices, pose, x0, y1, z0, u0, v1, x1, y1, z0, u1, v1,
                x1, y0, z0, u1, v0, x0, y0, z0, u0, v0,
                packedLight, packedOverlay, 0.0F, 0.0F, -1.0F);

        if (!mesh.isOpaque(x, y - 1)) {
            addQuad(vertices, pose, x0, y0, z0, u0, v0, x1, y0, z0, u1, v0,
                    x1, y0, z1, u1, v0, x0, y0, z1, u0, v0,
                    packedLight, packedOverlay, 0.0F, 1.0F, 0.0F);
        }
        if (!mesh.isOpaque(x, y + 1)) {
            addQuad(vertices, pose, x0, y1, z1, u0, v1, x1, y1, z1, u1, v1,
                    x1, y1, z0, u1, v1, x0, y1, z0, u0, v1,
                    packedLight, packedOverlay, 0.0F, -1.0F, 0.0F);
        }
        if (!mesh.isOpaque(x - 1, y)) {
            addQuad(vertices, pose, x0, y0, z1, u0, v0, x0, y1, z1, u0, v1,
                    x0, y1, z0, u0, v1, x0, y0, z0, u0, v0,
                    packedLight, packedOverlay, -1.0F, 0.0F, 0.0F);
        }
        if (!mesh.isOpaque(x + 1, y)) {
            addQuad(vertices, pose, x1, y0, z0, u1, v0, x1, y1, z0, u1, v1,
                    x1, y1, z1, u1, v1, x1, y0, z1, u1, v0,
                    packedLight, packedOverlay, 1.0F, 0.0F, 0.0F);
        }
    }

    private static void addQuad(VertexConsumer vertices, PoseStack.Pose pose,
                                float x0, float y0, float z0, float u0, float v0,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                int packedLight, int packedOverlay,
                                float normalX, float normalY, float normalZ) {
        addVertex(vertices, pose, x0, y0, z0, u0, v0, packedLight, packedOverlay, normalX, normalY, normalZ);
        addVertex(vertices, pose, x1, y1, z1, u1, v1, packedLight, packedOverlay, normalX, normalY, normalZ);
        addVertex(vertices, pose, x2, y2, z2, u2, v2, packedLight, packedOverlay, normalX, normalY, normalZ);
        addVertex(vertices, pose, x3, y3, z3, u3, v3, packedLight, packedOverlay, normalX, normalY, normalZ);
    }

    private TridentModel getModel() {
        if (model == null) {
            model = new TridentModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.TRIDENT));
        }
        return model;
    }

    private PixelMesh getItemMesh() {
        if (itemMesh == null) {
            itemMesh = loadItemMesh();
        }
        return itemMesh;
    }

    private static PixelMesh loadItemMesh() {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(ITEM_TEXTURE);
        if (!resource.isPresent()) {
            return PixelMesh.empty();
        }

        try (InputStream input = resource.get().open()) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                return PixelMesh.empty();
            }
            boolean[] opaque = new boolean[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    opaque[y * image.getWidth() + x] = ((image.getRGB(x, y) >>> 24) & 0xFF) > 16;
                }
            }
            return new PixelMesh(image.getWidth(), image.getHeight(), opaque);
        } catch (IOException ignored) {
            return PixelMesh.empty();
        }
    }

    private static final class PixelMesh {
        private final int width;
        private final int height;
        private final boolean[] opaque;

        private PixelMesh(int width, int height, boolean[] opaque) {
            this.width = width;
            this.height = height;
            this.opaque = opaque;
        }

        private static PixelMesh empty() {
            return new PixelMesh(0, 0, new boolean[0]);
        }

        private boolean isOpaque(int x, int y) {
            return x >= 0 && y >= 0 && x < width && y < height && opaque[y * width + x];
        }
    }
}
