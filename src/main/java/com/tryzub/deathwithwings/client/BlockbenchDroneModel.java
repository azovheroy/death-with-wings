package com.tryzub.deathwithwings.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class BlockbenchDroneModel {
    private static final Gson GSON = new Gson();
    private static final float MIN_UV_SPAN = 1.0F;
    private static final float ROTOR_DEGREES_PER_TICK = 82.5F;
    private static final float MODEL_SCALE = 0.026F;
    private static final float COLLISION_BASE_OFFSET = 0.25F;
    private static final float VISUAL_DOWN_SHIFT = 0.0F;
    private static final float VISUAL_OFFSET_X = 0.0F;
    private static final float VISUAL_OFFSET_Z = 0.0F;

    private final List<Node> roots;
    private final float textureWidth;
    private final float textureHeight;
    private final float minY;
    private final float centerX;
    private final float centerY;
    private final float centerZ;

    private BlockbenchDroneModel(List<Node> roots, float textureWidth, float textureHeight, float minY,
                                 float centerX, float centerY, float centerZ) {
        this.roots = roots;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.minY = minY;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
    }

    static BlockbenchDroneModel load(ResourceLocation location) {
        try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
            if (resource.isEmpty()) {
                DeathWithWingsMod.LOGGER.warn("Missing Blockbench drone model: {}", location);
                return fallback();
            }

            try (InputStream stream = resource.get().open();
                 Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return parse(GSON.fromJson(reader, JsonObject.class));
            }
        } catch (Exception exception) {
            DeathWithWingsMod.LOGGER.error("Failed to load Blockbench drone model {}", location, exception);
            return fallback();
        }
    }

    void render(PoseStack poseStack, VertexConsumer consumer, int light, float ageInTicks) {
        render(poseStack, consumer, light, ageInTicks, Integer.MAX_VALUE);
    }

    void render(PoseStack poseStack, VertexConsumer consumer, int light, float ageInTicks, int visibleBombs) {
        poseStack.pushPose();
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        poseStack.translate(
                VISUAL_OFFSET_X / MODEL_SCALE,
                -minY + ((-COLLISION_BASE_OFFSET - VISUAL_DOWN_SHIFT) / MODEL_SCALE),
                VISUAL_OFFSET_Z / MODEL_SCALE);

        float rotorSpin = ageInTicks * ROTOR_DEGREES_PER_TICK;
        for (Node root : roots) {
            root.render(poseStack, consumer, light, textureWidth, textureHeight, rotorSpin, visibleBombs);
        }

        poseStack.popPose();
    }

    void renderPartCentered(PoseStack poseStack, VertexConsumer consumer, int light, String partName, float scale) {
        Bounds bounds = new Bounds();
        for (Node root : roots) {
            root.collectNamedBounds(partName, bounds, List.of());
        }
        if (!bounds.hasPoint) {
            return;
        }

        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-bounds.centerX(), -bounds.centerY(), -bounds.centerZ());
        for (Node root : roots) {
            root.renderNamedPart(partName, poseStack, consumer, light, textureWidth, textureHeight);
        }
        poseStack.popPose();
    }

    void renderCentered(PoseStack poseStack, VertexConsumer consumer, int light, float ageInTicks, float scale) {
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-centerX, -centerY, -centerZ);

        float rotorSpin = ageInTicks * ROTOR_DEGREES_PER_TICK;
        for (Node root : roots) {
            root.render(poseStack, consumer, light, textureWidth, textureHeight, rotorSpin, Integer.MAX_VALUE);
        }
        poseStack.popPose();
    }

    void renderFromModelOrigin(PoseStack poseStack, VertexConsumer consumer, int light,
                               float ageInTicks, float scale) {
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        float rotorSpin = ageInTicks * ROTOR_DEGREES_PER_TICK;
        for (Node root : roots) {
            root.render(poseStack, consumer, light, textureWidth, textureHeight,
                    rotorSpin, Integer.MAX_VALUE);
        }
        poseStack.popPose();
    }

    private static BlockbenchDroneModel parse(JsonObject root) {
        // Blockbench files declare their pixel resolution. Vanilla item model
        // UVs instead use the fixed 0..16 model coordinate space.
        float texWidth = 16.0F;
        float texHeight = 16.0F;
        if (root.has("resolution")) {
            JsonObject resolution = root.getAsJsonObject("resolution");
            texWidth = getFloat(resolution, "width", texWidth);
            texHeight = getFloat(resolution, "height", texHeight);
        }

        Map<String, Node> elements = new HashMap<>();
        List<Node> elementList = new ArrayList<>();
        for (JsonElement entry : root.getAsJsonArray("elements")) {
            JsonObject object = entry.getAsJsonObject();
            Node part = "mesh".equals(getString(object, "type", "cube"))
                    ? MeshPart.parse(object)
                    : ElementPart.parse(object);
            elements.put(getString(object, "uuid", ""), part);
            elementList.add(part);
        }

        Map<String, GroupPart> groups = new HashMap<>();
        if (root.has("groups")) {
            for (JsonElement entry : root.getAsJsonArray("groups")) {
                GroupPart group = GroupPart.parse(entry.getAsJsonObject());
                groups.put(group.uuid, group);
            }
        }

        List<Node> roots = new ArrayList<>();
        if (root.has("outliner")) {
            for (JsonElement entry : root.getAsJsonArray("outliner")) {
                Node node = parseNode(entry, elements, groups);
                if (node != null) {
                    roots.add(node);
                }
            }
        } else {
            // Vanilla item-model JSON has the same cube/face representation,
            // but no Blockbench outliner. Treat every element as a root.
            roots.addAll(elementList);
        }

        Bounds bounds = new Bounds();
        for (Node node : roots) {
            node.collectBounds(bounds, List.of());
        }

        return new BlockbenchDroneModel(
                roots,
                texWidth,
                texHeight,
                bounds.hasPoint ? bounds.minY : 0.0F,
                bounds.hasPoint ? bounds.centerX() : 0.0F,
                bounds.hasPoint ? bounds.centerY() : 0.0F,
                bounds.hasPoint ? bounds.centerZ() : 0.0F);
    }

    private static Node parseNode(JsonElement entry, Map<String, Node> elements, Map<String, GroupPart> groups) {
        if (entry.isJsonPrimitive()) {
            return elements.get(entry.getAsString());
        }

        JsonObject object = entry.getAsJsonObject();
        String uuid = getString(object, "uuid", "");
        GroupPart template = groups.get(uuid);
        if (template == null) {
            return null;
        }

        List<Node> children = new ArrayList<>();
        if (object.has("children")) {
            for (JsonElement child : object.getAsJsonArray("children")) {
                Node childNode = parseNode(child, elements, groups);
                if (childNode != null) {
                    children.add(childNode);
                }
            }
        }

        return new GroupPart(template.uuid, template.name, template.origin, template.rotation, children);
    }

    private static BlockbenchDroneModel fallback() {
        Map<String, FaceUv> faces = new HashMap<>();
        faces.put("north", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        faces.put("south", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        faces.put("east", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        faces.put("west", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        faces.put("up", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        faces.put("down", new FaceUv(0.0F, 0.0F, 16.0F, 16.0F));
        List<Node> roots = List.of(new ElementPart("fallback", new Vector3f(-8.0F, 0.0F, -8.0F),
                new Vector3f(8.0F, 16.0F, 8.0F), new Vector3f(), new Vector3f(), faces));
        return new BlockbenchDroneModel(roots, 16.0F, 16.0F, 0.0F, 0.0F, 8.0F, 0.0F);
    }

    private interface Node {
        void render(PoseStack poseStack, VertexConsumer consumer, int light, float texWidth, float texHeight,
                    float rotorSpin, int visibleBombs);

        boolean renderNamedPart(String partName, PoseStack poseStack, VertexConsumer consumer,
                                int light, float texWidth, float texHeight);

        void collectBounds(Bounds bounds, List<Transform> transforms);

        void collectNamedBounds(String partName, Bounds bounds, List<Transform> transforms);
    }

    private record GroupPart(String uuid, String name, Vector3f origin, Vector3f rotation, List<Node> children) implements Node {
        static GroupPart parse(JsonObject object) {
            return new GroupPart(
                    getString(object, "uuid", ""),
                    getString(object, "name", ""),
                    getVector(object, "origin", new Vector3f()),
                    getVector(object, "rotation", new Vector3f()),
                    List.of());
        }

        @Override
        public void render(PoseStack poseStack, VertexConsumer consumer, int light, float texWidth, float texHeight,
                           float rotorSpin, int visibleBombs) {
            if (shouldHideBombGroup(name, visibleBombs)) {
                return;
            }

            poseStack.pushPose();
            poseStack.translate(origin.x, origin.y, origin.z);
            applyRotation(poseStack, rotation);
            if (name.startsWith("rotor_")) {
                poseStack.mulPose(Axis.YP.rotationDegrees(rotorSpin));
            } else if (isLongitudinalPropeller(name)) {
                // TOLOKA's two rotor groups already have their origins at the
                // propeller hubs. Its hull axis is model Z, so rotate each rotor
                // about Z without moving the rest of the propulsion assembly.
                poseStack.mulPose(Axis.ZP.rotationDegrees(rotorSpin));
            }
            poseStack.translate(-origin.x, -origin.y, -origin.z);

            for (Node child : children) {
                child.render(poseStack, consumer, light, texWidth, texHeight, rotorSpin, visibleBombs);
            }
            poseStack.popPose();
        }

        private static boolean isLongitudinalPropeller(String name) {
            String normalized = name.toLowerCase(java.util.Locale.ROOT);
            return normalized.contains("rotor") && normalized.contains("rotatable");
        }

        @Override
        public boolean renderNamedPart(String partName, PoseStack poseStack, VertexConsumer consumer,
                                       int light, float texWidth, float texHeight) {
            if (name.equals(partName)) {
                render(poseStack, consumer, light, texWidth, texHeight, 0.0F, Integer.MAX_VALUE);
                return true;
            }

            boolean rendered = false;
            poseStack.pushPose();
            poseStack.translate(origin.x, origin.y, origin.z);
            applyRotation(poseStack, rotation);
            poseStack.translate(-origin.x, -origin.y, -origin.z);
            for (Node child : children) {
                rendered |= child.renderNamedPart(partName, poseStack, consumer, light, texWidth, texHeight);
            }
            poseStack.popPose();
            return rendered;
        }

        @Override
        public void collectBounds(Bounds bounds, List<Transform> transforms) {
            List<Transform> nextTransforms = new ArrayList<>(transforms);
            nextTransforms.add(new Transform(origin, rotation));
            for (Node child : children) {
                child.collectBounds(bounds, nextTransforms);
            }
        }

        @Override
        public void collectNamedBounds(String partName, Bounds bounds, List<Transform> transforms) {
            if (name.equals(partName)) {
                collectBounds(bounds, transforms);
                return;
            }

            List<Transform> nextTransforms = new ArrayList<>(transforms);
            nextTransforms.add(new Transform(origin, rotation));
            for (Node child : children) {
                child.collectNamedBounds(partName, bounds, nextTransforms);
            }
        }
    }

    private record ElementPart(String uuid, Vector3f from, Vector3f to, Vector3f origin,
                               Vector3f rotation, Map<String, FaceUv> faces) implements Node {
        static ElementPart parse(JsonObject object) {
            Map<String, FaceUv> faces = new HashMap<>();
            if (object.has("faces")) {
                JsonObject faceObject = object.getAsJsonObject("faces");
                for (String direction : faceObject.keySet()) {
                    JsonObject face = faceObject.getAsJsonObject(direction);
                    if (face.has("uv")) {
                        faces.put(direction, FaceUv.parse(face.getAsJsonArray("uv")));
                    }
                }
            }

            return new ElementPart(
                    getString(object, "uuid", ""),
                    getVector(object, "from", new Vector3f()),
                    getVector(object, "to", new Vector3f()),
                    getVector(object, "origin", new Vector3f()),
                    getVector(object, "rotation", new Vector3f()),
                    faces);
        }

        @Override
        public void render(PoseStack poseStack, VertexConsumer consumer, int light, float texWidth, float texHeight,
                           float rotorSpin, int visibleBombs) {
            poseStack.pushPose();
            if (rotation.lengthSquared() > 0.0001F) {
                poseStack.translate(origin.x, origin.y, origin.z);
                applyRotation(poseStack, rotation);
                poseStack.translate(-origin.x, -origin.y, -origin.z);
            }

            renderCube(poseStack, consumer, light, texWidth, texHeight);
            poseStack.popPose();
        }

        @Override
        public boolean renderNamedPart(String partName, PoseStack poseStack, VertexConsumer consumer,
                                       int light, float texWidth, float texHeight) {
            return false;
        }

        @Override
        public void collectBounds(Bounds bounds, List<Transform> transforms) {
            float x1 = Math.min(from.x, to.x);
            float y1 = Math.min(from.y, to.y);
            float z1 = Math.min(from.z, to.z);
            float x2 = Math.max(from.x, to.x);
            float y2 = Math.max(from.y, to.y);
            float z2 = Math.max(from.z, to.z);

            float[] xs = {x1, x2};
            float[] ys = {y1, y2};
            float[] zs = {z1, z2};
            for (float x : xs) {
                for (float y : ys) {
                    for (float z : zs) {
                        Vector3f point = new Vector3f(x, y, z);
                        if (rotation.lengthSquared() > 0.0001F) {
                            point = rotateAround(point, origin, rotation);
                        }
                        for (int i = transforms.size() - 1; i >= 0; i--) {
                            Transform transform = transforms.get(i);
                            point = rotateAround(point, transform.origin, transform.rotation);
                        }
                        bounds.include(point);
                    }
                }
            }
        }

        @Override
        public void collectNamedBounds(String partName, Bounds bounds, List<Transform> transforms) {
        }

        private void renderCube(PoseStack poseStack, VertexConsumer consumer, int light, float texWidth, float texHeight) {
            float x1 = Math.min(from.x, to.x);
            float y1 = Math.min(from.y, to.y);
            float z1 = Math.min(from.z, to.z);
            float x2 = Math.max(from.x, to.x);
            float y2 = Math.max(from.y, to.y);
            float z2 = Math.max(from.z, to.z);

            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("north"),
                    x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0.0F, 0.0F, -1.0F);
            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("south"),
                    x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0.0F, 0.0F, 1.0F);
            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("east"),
                    x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1.0F, 0.0F, 0.0F);
            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("west"),
                    x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1.0F, 0.0F, 0.0F);
            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("up"),
                    x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0.0F, 1.0F, 0.0F);
            renderFace(poseStack, consumer, light, texWidth, texHeight, faces.get("down"),
                    x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0.0F, -1.0F, 0.0F);
        }
    }

    private record MeshPart(String uuid, Vector3f origin, Vector3f rotation,
                            Map<String, Vector3f> vertices, List<MeshFace> faces) implements Node {
        static MeshPart parse(JsonObject object) {
            Map<String, Vector3f> vertices = new HashMap<>();
            if (object.has("vertices")) {
                JsonObject vertexObject = object.getAsJsonObject("vertices");
                for (String key : vertexObject.keySet()) {
                    vertices.put(key, getVector(vertexObject, key, new Vector3f()));
                }
            }

            List<MeshFace> faces = new ArrayList<>();
            if (object.has("faces")) {
                JsonObject faceObject = object.getAsJsonObject("faces");
                for (String key : faceObject.keySet()) {
                    faces.add(MeshFace.parse(faceObject.getAsJsonObject(key)));
                }
            }

            return new MeshPart(
                    getString(object, "uuid", ""),
                    getVector(object, "origin", new Vector3f()),
                    getVector(object, "rotation", new Vector3f()),
                    vertices,
                    faces);
        }

        @Override
        public void render(PoseStack poseStack, VertexConsumer consumer, int light,
                           float texWidth, float texHeight, float rotorSpin, int visibleBombs) {
            poseStack.pushPose();
            poseStack.translate(origin.x, origin.y, origin.z);
            applyRotation(poseStack, rotation);

            for (MeshFace face : faces) {
                face.render(poseStack, consumer, light, texWidth, texHeight, vertices);
            }
            poseStack.popPose();
        }

        @Override
        public boolean renderNamedPart(String partName, PoseStack poseStack, VertexConsumer consumer,
                                       int light, float texWidth, float texHeight) {
            return false;
        }

        @Override
        public void collectBounds(Bounds bounds, List<Transform> transforms) {
            for (Vector3f vertex : vertices.values()) {
                Vector3f point = new Vector3f(vertex);
                rotateVector(point, rotation);
                point.add(origin);
                for (int i = transforms.size() - 1; i >= 0; i--) {
                    Transform transform = transforms.get(i);
                    point = rotateAround(point, transform.origin, transform.rotation);
                }
                bounds.include(point);
            }
        }

        @Override
        public void collectNamedBounds(String partName, Bounds bounds, List<Transform> transforms) {
        }
    }

    private record MeshFace(List<String> vertices, Map<String, Vector2f> uv) {
        static MeshFace parse(JsonObject object) {
            List<String> vertices = new ArrayList<>();
            if (object.has("vertices")) {
                for (JsonElement entry : object.getAsJsonArray("vertices")) {
                    vertices.add(entry.getAsString());
                }
            }

            Map<String, Vector2f> uv = new HashMap<>();
            if (object.has("uv")) {
                JsonObject uvObject = object.getAsJsonObject("uv");
                for (String key : uvObject.keySet()) {
                    JsonArray coordinates = uvObject.getAsJsonArray(key);
                    float u = coordinates.size() > 0 ? coordinates.get(0).getAsFloat() : 0.0F;
                    float v = coordinates.size() > 1 ? coordinates.get(1).getAsFloat() : 0.0F;
                    uv.put(key, new Vector2f(u, v));
                }
            }
            return new MeshFace(vertices, uv);
        }

        void render(PoseStack poseStack, VertexConsumer consumer, int light,
                    float texWidth, float texHeight, Map<String, Vector3f> positions) {
            if (vertices.size() < 3) {
                return;
            }

            Vector3f first = positions.get(vertices.get(0));
            Vector3f second = positions.get(vertices.get(1));
            Vector3f third = positions.get(vertices.get(2));
            if (first == null || second == null || third == null) {
                return;
            }

            Vector3f normal = new Vector3f(second).sub(first).cross(new Vector3f(third).sub(first));
            if (normal.lengthSquared() < 0.000001F) {
                return;
            }
            normal.normalize();

            if (vertices.size() == 4) {
                renderQuad(poseStack, consumer, light, texWidth, texHeight, positions, normal,
                        vertices.get(0), vertices.get(1), vertices.get(2), vertices.get(3));
                return;
            }

            for (int i = 1; i < vertices.size() - 1; i++) {
                String a = vertices.get(0);
                String b = vertices.get(i);
                String c = vertices.get(i + 1);
                renderQuad(poseStack, consumer, light, texWidth, texHeight, positions, normal, a, b, c, c);
            }
        }

        private void renderQuad(PoseStack poseStack, VertexConsumer consumer, int light,
                                float texWidth, float texHeight, Map<String, Vector3f> positions,
                                Vector3f normal, String a, String b, String c, String d) {
            if (!positions.containsKey(a) || !positions.containsKey(b)
                    || !positions.containsKey(c) || !positions.containsKey(d)) {
                return;
            }
            PoseStack.Pose pose = poseStack.last();
            meshVertex(consumer, pose, positions.get(a), uv.get(a), texWidth, texHeight, light, normal);
            meshVertex(consumer, pose, positions.get(b), uv.get(b), texWidth, texHeight, light, normal);
            meshVertex(consumer, pose, positions.get(c), uv.get(c), texWidth, texHeight, light, normal);
            meshVertex(consumer, pose, positions.get(d), uv.get(d), texWidth, texHeight, light, normal);
        }
    }

    private record FaceUv(float u1, float v1, float u2, float v2) {
        static FaceUv parse(JsonArray array) {
            return new FaceUv(array.get(0).getAsFloat(), array.get(1).getAsFloat(),
                    array.get(2).getAsFloat(), array.get(3).getAsFloat());
        }
    }

    private record Transform(Vector3f origin, Vector3f rotation) {
    }

    private static final class Bounds {
        private boolean hasPoint;
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float minZ = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;
        private float maxZ = -Float.MAX_VALUE;

        private void include(Vector3f point) {
            hasPoint = true;
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }

        private float centerX() {
            return (minX + maxX) * 0.5F;
        }

        private float centerY() {
            return (minY + maxY) * 0.5F;
        }

        private float centerZ() {
            return (minZ + maxZ) * 0.5F;
        }
    }

    private static void renderFace(PoseStack poseStack, VertexConsumer consumer, int light, float texWidth, float texHeight,
                                   FaceUv uv, float x1, float y1, float z1, float x2, float y2, float z2,
                                   float x3, float y3, float z3, float x4, float y4, float z4,
                                   float nx, float ny, float nz) {
        if (uv == null) {
            return;
        }

        UvSpan uSpan = expandTinyUvSpan(uv.u1, uv.u2, texWidth);
        UvSpan vSpan = expandTinyUvSpan(uv.v1, uv.v2, texHeight);
        float u1 = uSpan.start / texWidth;
        float v1 = vSpan.start / texHeight;
        float u2 = uSpan.end / texWidth;
        float v2 = vSpan.end / texHeight;
        PoseStack.Pose pose = poseStack.last();

        vertex(consumer, pose, x1, y1, z1, u2, v2, light, nx, ny, nz);
        vertex(consumer, pose, x2, y2, z2, u1, v2, light, nx, ny, nz);
        vertex(consumer, pose, x3, y3, z3, u1, v1, light, nx, ny, nz);
        vertex(consumer, pose, x4, y4, z4, u2, v1, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int light, float nx, float ny, float nz) {
        consumer.vertex(pose.pose(), x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }

    private static void meshVertex(VertexConsumer consumer, PoseStack.Pose pose, Vector3f position,
                                   Vector2f uv, float texWidth, float texHeight, int light, Vector3f normal) {
        float u = uv == null ? 0.5F / texWidth : uv.x / texWidth;
        float v = uv == null ? 0.5F / texHeight : uv.y / texHeight;
        vertex(consumer, pose, position.x, position.y, position.z, u, v, light,
                normal.x, normal.y, normal.z);
    }

    private record UvSpan(float start, float end) {
    }

    private static UvSpan expandTinyUvSpan(float start, float end, float textureSize) {
        float span = Math.abs(end - start);
        if (span >= MIN_UV_SPAN) {
            return new UvSpan(start, end);
        }

        float low = (float) Math.floor(Math.min(start, end));
        low = Math.max(0.0F, Math.min(textureSize - MIN_UV_SPAN, low));
        float high = low + MIN_UV_SPAN;

        return start <= end ? new UvSpan(low, high) : new UvSpan(high, low);
    }

    private static boolean shouldHideBombGroup(String name, int visibleBombs) {
        int index = bombGroupIndex(name);
        return index > 0 && index > visibleBombs;
    }

    private static int bombGroupIndex(String name) {
        if (!name.startsWith("bomb_")) {
            return -1;
        }

        int index = 0;
        for (int i = 5; i < name.length(); i++) {
            char character = name.charAt(i);
            if (!Character.isDigit(character)) {
                return -1;
            }
            index = index * 10 + character - '0';
        }
        return index;
    }

    private static void applyRotation(PoseStack poseStack, Vector3f rotation) {
        if (rotation.z != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(rotation.z));
        }
        if (rotation.y != 0.0F) {
            poseStack.mulPose(Axis.YP.rotationDegrees(rotation.y));
        }
        if (rotation.x != 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(rotation.x));
        }
    }

    private static Vector3f rotateAround(Vector3f point, Vector3f origin, Vector3f rotation) {
        Vector3f result = new Vector3f(point).sub(origin);
        rotateVector(result, rotation);
        return result.add(origin);
    }

    private static void rotateVector(Vector3f vector, Vector3f rotation) {
        if (rotation.z != 0.0F) {
            vector.rotateZ((float) Math.toRadians(rotation.z));
        }
        if (rotation.y != 0.0F) {
            vector.rotateY((float) Math.toRadians(rotation.y));
        }
        if (rotation.x != 0.0F) {
            vector.rotateX((float) Math.toRadians(rotation.x));
        }
    }

    private static Vector3f getVector(JsonObject object, String key, Vector3f fallback) {
        if (!object.has(key) || !object.get(key).isJsonArray()) {
            return new Vector3f(fallback);
        }

        JsonArray array = object.getAsJsonArray(key);
        return new Vector3f(
                array.size() > 0 ? array.get(0).getAsFloat() : fallback.x,
                array.size() > 1 ? array.get(1).getAsFloat() : fallback.y,
                array.size() > 2 ? array.get(2).getAsFloat() : fallback.z);
    }

    private static String getString(JsonObject object, String key, String fallback) {
        return object.has(key) ? object.get(key).getAsString() : fallback;
    }

    private static float getFloat(JsonObject object, String key, float fallback) {
        return object.has(key) ? object.get(key).getAsFloat() : fallback;
    }
}
