package com.tryzub.isometricatlas.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import com.tryzub.isometricatlas.client.MapManager;
import com.tryzub.isometricatlas.client.data.ChunkSnapshot;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class WorldSceneRenderer implements AutoCloseable {
    public static final WorldSceneRenderer INSTANCE = new WorldSceneRenderer();
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final float DEFAULT_CAMERA_YAW = 45.0f;
    // A true isometric projection makes all three world axes equally foreshortened.
    public static final float CAMERA_PITCH = 35.2643897f;
    private static final float SURFACE_CAMERA_DISTANCE = 1024.0f;
    private static final float UNDERGROUND_CAMERA_DISTANCE = 8.0f;
    private static final float UNDERGROUND_NEAR_PLANE = 0.72f;
    private static final float FAR_PLANE = 3072.0f;
    private static final long SECTION_COMPILE_INTERVAL_NANOS = 100_000_000L;
    private static final int SECTION_COMPILE_BUDGET = 2;

    private final AtlasCamera camera = new AtlasCamera();
    private TextureTarget target;
    private boolean rendering;
    private boolean frameAvailable;
    private long lastRenderNanos;
    private double lastCenterX = Double.NaN;
    private double lastCenterZ = Double.NaN;
    private double lastFocusY = Double.NaN;
    private double lastHalfSpan = Double.NaN;
    private float lastYaw = Float.NaN;
    private boolean lastUnderground;
    private boolean errorReported;
    private long lastSectionCompileNanos;
    private boolean lastFogOutsideLive;
    private double smoothedFollowFocusY = Double.NaN;
    private long lastFocusUpdateNanos;
    private double smoothedMapFocusY = Double.NaN;
    private long lastMapFocusUpdateNanos;
    private Area presentedArea;
    private double presentedScale = 1.0;
    private double presentedOffsetX;
    private double presentedOffsetY;
    private BlockPos lastRenderedHoveredBlock;

    private WorldSceneRenderer() {
    }

    public void renderAndBlit(
            GuiGraphics graphics,
            Area area,
            MapManager manager,
            double centerX,
            double centerZ,
            double halfSpan,
            long minimumFrameIntervalNanos,
            boolean fogOutsideLive,
            BlockPos hoveredBlock) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || rendering) {
            return;
        }

        try {
            graphics.flush();
            ensureTarget(minecraft, area);
            SceneState scene = sceneState(minecraft, manager, centerX, centerZ);
            float yaw = manager.mapYawDegrees();

            long now = System.nanoTime();
            BlockPos immutableHoveredBlock = hoveredBlock == null
                    ? null
                    : hoveredBlock.immutable();
            boolean hoverChanged = !Objects.equals(
                    immutableHoveredBlock,
                    lastRenderedHoveredBlock);
            boolean viewChanged = Math.abs(centerX - lastCenterX) > 0.01
                    || Math.abs(centerZ - lastCenterZ) > 0.01
                    || Math.abs(scene.focusY() - lastFocusY) > 0.01
                    || Math.abs(halfSpan - lastHalfSpan) > 0.01
                    || Float.isNaN(lastYaw)
                    || Math.abs(Mth.wrapDegrees(yaw - lastYaw)) > 0.01F
                    || scene.underground() != lastUnderground
                    || fogOutsideLive != lastFogOutsideLive
                    || hoverChanged;
            boolean verticalModeChanged = frameAvailable
                    && scene.underground() != lastUnderground;
            boolean renderDue = !frameAvailable
                    || verticalModeChanged
                    || now - lastRenderNanos >= minimumFrameIntervalNanos
                    || minimumFrameIntervalNanos == 0L && viewChanged;
            if (renderDue) {
                if (verticalModeChanged) {
                    // Never leave a cached surface frame visible after entering a cave,
                    // or a cached cave frame visible after returning to the surface.
                    frameAvailable = false;
                }
                renderScene(
                        minecraft,
                        manager,
                        centerX,
                        centerZ,
                        halfSpan,
                        yaw,
                        scene,
                        fogOutsideLive,
                        immutableHoveredBlock);
            }
            if (frameAvailable) {
                blitTarget(
                        graphics,
                        area,
                        centerX,
                        centerZ,
                        scene.focusY(),
                        halfSpan,
                        fogOutsideLive);
            }
            errorReported = false;
        } catch (RuntimeException exception) {
            frameAvailable = false;
            if (!errorReported) {
                LOGGER.error("Could not render the live isometric world view", exception);
                errorReported = true;
            }
        }
    }

    public Projection project(
            double worldX,
            double worldY,
            double worldZ,
            Area area,
            double centerX,
            double centerZ,
            double focusY,
            double halfSpan) {
        Basis basis = basis();
        Vec3 relative = new Vec3(worldX - centerX, worldY - focusY, worldZ - centerZ);
        double horizontal = dot(relative, basis.right());
        double vertical = dot(relative, basis.up());
        double halfWidth = halfSpan * area.aspect();
        double screenX = area.centerX() + horizontal / halfWidth * area.width() * 0.5;
        double screenY = area.centerY() - vertical / halfSpan * area.height() * 0.5;
        return new Projection(screenX, screenY);
    }

    /**
     * Projects an overlay onto the exact cached framebuffer image currently
     * visible to the player. This includes the framebuffer's vertical sampling
     * direction and any temporary pan/zoom transform applied between renders.
     */
    public Projection projectDisplayed(
            double worldX,
            double worldY,
            double worldZ,
            Area area,
            double currentCenterX,
            double currentCenterZ,
            double currentFocusY,
            double currentHalfSpan) {
        boolean hasPresentedFrame = frameAvailable
                && presentedArea != null
                && presentedArea.equals(area)
                && !Double.isNaN(lastHalfSpan)
                && lastHalfSpan > 0.0;
        Projection raw = hasPresentedFrame
                ? project(
                        worldX,
                        worldY,
                        worldZ,
                        area,
                        lastCenterX,
                        lastCenterZ,
                        lastFocusY,
                        lastHalfSpan)
                : project(
                        worldX,
                        worldY,
                        worldZ,
                        area,
                        currentCenterX,
                        currentCenterZ,
                        currentFocusY,
                        currentHalfSpan);
        double sourceX = raw.x();
        double sourceY = area.centerY()
                - (raw.y() - area.centerY());
        double scale = hasPresentedFrame ? presentedScale : 1.0;
        double offsetX = hasPresentedFrame ? presentedOffsetX : 0.0;
        double offsetY = hasPresentedFrame ? presentedOffsetY : 0.0;
        return new Projection(
                area.centerX()
                        + (sourceX - area.centerX()) * scale
                        + offsetX,
                area.centerY()
                        + (sourceY - area.centerY()) * scale
                        + offsetY);
    }

    /**
     * Selects the real loaded block visible under a map pixel instead of
     * estimating X/Z from a guessed terrain height.
     */
    public BlockPos pickDisplayedBlock(
            double screenX,
            double screenY,
            Area area) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!frameAvailable
                || presentedArea == null
                || !presentedArea.equals(area)
                || minecraft.level == null
                || minecraft.player == null
                || presentedScale <= 0.0
                || Double.isNaN(lastHalfSpan)
                || lastHalfSpan <= 0.0) {
            return null;
        }

        double sourceDisplayedX = area.centerX()
                + (screenX - area.centerX() - presentedOffsetX)
                / presentedScale;
        double sourceDisplayedY = area.centerY()
                + (screenY - area.centerY() - presentedOffsetY)
                / presentedScale;
        double rawScreenX = sourceDisplayedX;
        // The framebuffer image is already shown in GUI top-to-bottom order.
        // Mirroring Y a second time made an upward mouse movement select a
        // block below the cursor (and vice versa).
        double rawScreenY = sourceDisplayedY;

        Basis basis = basis();
        double horizontal = (rawScreenX - area.centerX())
                / (area.width() * 0.5)
                * lastHalfSpan
                * area.aspect();
        double vertical = -(rawScreenY - area.centerY())
                / (area.height() * 0.5)
                * lastHalfSpan;
        Vec3 pointOnFocusPlane = new Vec3(
                lastCenterX,
                lastFocusY,
                lastCenterZ)
                .add(basis.right().scale(horizontal))
                .add(basis.up().scale(vertical));
        double behind = lastUnderground
                ? 2.0
                : SURFACE_CAMERA_DISTANCE;
        double forward = lastUnderground
                ? 256.0
                : SURFACE_CAMERA_DISTANCE + 512.0;
        Vec3 start = pointOnFocusPlane.subtract(
                basis.look().scale(behind));
        Vec3 end = pointOnFocusPlane.add(
                basis.look().scale(forward));
        HitResult hit = minecraft.level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.ANY,
                minecraft.player));
        return hit instanceof BlockHitResult blockHit
                ? blockHit.getBlockPos()
                : null;
    }

    public WorldPoint unproject(
            double screenX,
            double screenY,
            MapManager manager,
            Area area,
            double centerX,
            double centerZ,
            double focusY,
            double halfSpan) {
        Basis basis = basis();
        double halfWidth = halfSpan * area.aspect();
        double horizontal = (screenX - area.centerX()) / (area.width() * 0.5) * halfWidth;
        double vertical = -(screenY - area.centerY()) / (area.height() * 0.5) * halfSpan;

        Vec3 center = new Vec3(centerX, focusY, centerZ);
        Vec3 rayOrigin = center
                .add(basis.right().scale(horizontal))
                .add(basis.up().scale(vertical))
                .subtract(basis.look().scale(SURFACE_CAMERA_DISTANCE));

        double height = isUnderground(manager)
                ? Minecraft.getInstance().player.getY()
                : focusY;
        double worldX = centerX;
        double worldZ = centerZ;
        for (int iteration = 0; iteration < 4; iteration++) {
            double denominator = basis.look().y;
            if (Math.abs(denominator) < 1.0e-5) {
                break;
            }
            double distance = (height - rayOrigin.y) / denominator;
            Vec3 point = rayOrigin.add(basis.look().scale(distance));
            worldX = point.x;
            worldZ = point.z;
            if (!isUnderground(manager)) {
                height = manager.heightAt(worldX, worldZ);
            }
        }
        return new WorldPoint(worldX, worldZ);
    }

    public PanDelta panDelta(double dragX, double dragY, Area area, double halfSpan) {
        Basis basis = basis();
        double worldPerPixel = halfSpan * 2.0 / Math.max(1, area.height());
        double horizontal = dragX * worldPerPixel;
        double vertical = -dragY * worldPerPixel;
        double determinant = basis.right().x * basis.up().z
                - basis.right().z * basis.up().x;
        if (Math.abs(determinant) < 1.0e-6) {
            return new PanDelta(0.0, 0.0);
        }
        double movementX = (horizontal * basis.up().z
                - basis.right().z * vertical) / determinant;
        double movementZ = (basis.right().x * vertical
                - horizontal * basis.up().x) / determinant;
        return new PanDelta(-movementX, -movementZ);
    }

    public float focusHeight(MapManager manager, double centerX, double centerZ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return manager.heightAt(centerX, centerZ) + 1.0f;
        }
        return sceneState(minecraft, manager, centerX, centerZ).focusY();
    }

    public boolean isUnderground(MapManager manager) {
        return manager.isUnderground();
    }

    public double fitLiveHalfSpan(MapManager manager, Area area) {
        double radius = (manager.liveRadius() + 0.75) * 16.0;
        double horizontal = Math.sqrt(2.0) * radius / Math.max(0.25, area.aspect());
        double vertical = Math.sin(Math.toRadians(CAMERA_PITCH)) * Math.sqrt(2.0) * radius;
        double elevationMargin = isUnderground(manager) ? 20.0 : 48.0;
        return Math.max(96.0, Math.max(horizontal, vertical + elevationMargin) * 1.03);
    }

    @Override
    public void close() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        frameAvailable = false;
        lastCenterX = Double.NaN;
        lastCenterZ = Double.NaN;
        lastFocusY = Double.NaN;
        lastHalfSpan = Double.NaN;
        lastYaw = Float.NaN;
        lastSectionCompileNanos = 0L;
        lastFogOutsideLive = false;
        smoothedFollowFocusY = Double.NaN;
        lastFocusUpdateNanos = 0L;
        smoothedMapFocusY = Double.NaN;
        lastMapFocusUpdateNanos = 0L;
        presentedArea = null;
        presentedScale = 1.0;
        presentedOffsetX = 0.0;
        presentedOffsetY = 0.0;
        lastRenderedHoveredBlock = null;
        errorReported = false;
    }

    private SceneState sceneState(
            Minecraft minecraft,
            MapManager manager,
            double centerX,
            double centerZ) {
        boolean underground = isUnderground(manager);
        boolean followsPlayer = Math.abs(centerX - minecraft.player.getX()) <= 2.5
                && Math.abs(centerZ - minecraft.player.getZ()) <= 2.5;
        double targetFocusY = underground || followsPlayer
                ? minecraft.player.getY() + 0.9
                : medianSurfaceHeight(manager, centerX, centerZ) + 1.0;
        float focusY = (float) (followsPlayer
                ? smoothFollowFocus(targetFocusY)
                : smoothMapFocus(targetFocusY));
        int sliceOriginY = SectionPos.sectionToBlockCoord(
                SectionPos.blockToSectionCoord(Mth.floor(minecraft.player.getY())));
        int verticalSections = manager.isNether() ? 4 : 3;
        int sliceFloorY = sliceOriginY - verticalSections * 16;
        return new SceneState(focusY, underground, sliceOriginY, sliceFloorY);
    }

    private void ensureTarget(Minecraft minecraft, Area area) {
        RenderTarget main = minecraft.getMainRenderTarget();
        double scaleX = main.width
                / (double) Math.max(1, minecraft.getWindow().getGuiScaledWidth());
        double scaleY = main.height
                / (double) Math.max(1, minecraft.getWindow().getGuiScaledHeight());
        int width = Math.max(1, (int) Math.ceil(area.width() * scaleX));
        int height = Math.max(1, (int) Math.ceil(area.height() * scaleY));
        if (target == null) {
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_NEAREST);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
            target.setFilterMode(GL11.GL_NEAREST);
            frameAvailable = false;
        }
    }

    private void renderScene(
            Minecraft minecraft,
            MapManager manager,
            double centerX,
            double centerZ,
            double halfSpan,
            float yaw,
            SceneState scene,
            boolean fogOutsideLive,
            BlockPos hoveredBlock) {
        if (target == null || minecraft.level == null || minecraft.player == null) {
            return;
        }

        rendering = true;
        LevelRenderer levelRenderer = minecraft.levelRenderer;
        ObjectArrayList<LevelRenderer.RenderChunkInfo> visibleSections =
                levelRenderer.renderChunksInFrustum;
        ObjectArrayList<LevelRenderer.RenderChunkInfo> previousVisibleSections =
                new ObjectArrayList<>(visibleSections);
        boolean previousSmartCull = minecraft.smartCull;
        RenderTarget originalTarget = minecraft.mainRenderTarget;
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        PoseStack modelViewStack = RenderSystem.getModelViewStack();
        boolean pushedModelView = false;

        try {
            float partialTick = minecraft.getFrameTime();
            Matrix4f modelView = configureCameraAndView(
                    minecraft,
                    centerX,
                    centerZ,
                    scene,
                    halfSpan,
                    yaw,
                    partialTick);
            float aspect = target.viewWidth / (float) Math.max(1, target.viewHeight);
            float nearPlane = scene.underground()
                    ? UNDERGROUND_NEAR_PLANE
                    : 0.05f;
            Matrix4f projection = new Matrix4f().setOrtho(
                    (float) (-halfSpan * aspect),
                    (float) (halfSpan * aspect),
                    (float) -halfSpan,
                    (float) halfSpan,
                    nearPlane,
                    FAR_PLANE);

            target.setClearColor(
                    0.018f,
                    0.035f,
                    0.075f,
                    fogOutsideLive ? 0.0f : 1.0f);
            target.clear(Minecraft.ON_OSX);
            minecraft.mainRenderTarget = target;
            target.bindWrite(true);
            RenderSystem.viewport(0, 0, target.viewWidth, target.viewHeight);
            RenderSystem.setProjectionMatrix(projection, VertexSorting.ORTHOGRAPHIC_Z);

            modelViewStack.pushPose();
            pushedModelView = true;
            modelViewStack.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            FogRenderer.setupNoFog();

            minecraft.gameRenderer.lightTexture().turnOnLightLayer();
            minecraft.smartCull = false;
            PoseStack cullPose = new PoseStack();
            cullPose.mulPoseMatrix(modelView);
            levelRenderer.prepareCullFrustum(cullPose, camera.getPosition(), projection);
            Frustum frustum = levelRenderer.getFrustum();
            populateMapSections(
                    levelRenderer,
                    manager,
                    frustum,
                    centerX,
                    centerZ,
                    scene);
            scheduleSectionCompiles(minecraft, levelRenderer);

            renderOpaqueTerrainLayers(
                    minecraft,
                    modelView,
                    projection,
                    camera.getPosition());
            renderEntitiesAndBlockEntities(
                    minecraft,
                    manager,
                    centerX,
                    centerZ,
                    halfSpan,
                    aspect,
                    scene,
                    modelView,
                    partialTick);
            renderTranslucentTerrainLayers(
                    minecraft,
                    modelView,
                    projection,
                    camera.getPosition());
            renderHoveredBlockOutline(
                    minecraft,
                    manager,
                    modelView,
                    hoveredBlock);

            frameAvailable = true;
            lastRenderNanos = System.nanoTime();
            lastCenterX = centerX;
            lastCenterZ = centerZ;
            lastFocusY = scene.focusY();
            lastHalfSpan = halfSpan;
            lastYaw = yaw;
            lastUnderground = scene.underground();
            lastFogOutsideLive = fogOutsideLive;
            lastRenderedHoveredBlock = hoveredBlock;
        } finally {
            minecraft.gameRenderer.lightTexture().turnOffLightLayer();
            // GUI block-item models rely on the ambient 3D-item lights already
            // being installed. Leaving the level lights here made block icons in
            // advancement and recipe toasts alternate lighting on atlas refresh
            // frames, while flat item icons remained unaffected.
            Lighting.setupFor3DItems();
            minecraft.smartCull = previousSmartCull;
            visibleSections.clear();
            visibleSections.addAll(previousVisibleSections);
            minecraft.mainRenderTarget = originalTarget;
            originalTarget.bindWrite(true);
            if (pushedModelView) {
                modelViewStack.popPose();
                RenderSystem.applyModelViewMatrix();
            }
            RenderSystem.setProjectionMatrix(previousProjection, VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.viewport(0, 0, originalTarget.viewWidth, originalTarget.viewHeight);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            FogRenderer.setupNoFog();
            rendering = false;
        }
    }

    private void populateMapSections(
            LevelRenderer levelRenderer,
            MapManager manager,
            Frustum frustum,
            double centerX,
            double centerZ,
            SceneState scene) {
        ObjectArrayList<LevelRenderer.RenderChunkInfo> visibleSections =
                levelRenderer.renderChunksInFrustum;
        visibleSections.clear();

        ViewArea viewArea = levelRenderer.viewArea;
        if (viewArea == null) {
            return;
        }

        Map<Long, Integer> surfaceFloors = scene.underground()
                ? Map.of()
                : new HashMap<>();
        for (ChunkRenderDispatcher.RenderChunk section : viewArea.chunks) {
            BlockPos origin = section.getOrigin();
            int chunkX = SectionPos.blockToSectionCoord(origin.getX());
            int chunkZ = SectionPos.blockToSectionCoord(origin.getZ());
            long chunkKey = ChunkSnapshot.key(chunkX, chunkZ);
            if (!manager.liveChunks().contains(chunkKey)
                    || !frustum.isVisible(section.getBoundingBox())) {
                continue;
            }
            if (scene.underground()) {
                if (origin.getY() <= scene.sliceOriginY()
                        && origin.getY() >= scene.sliceFloorY()) {
                    visibleSections.add(new LevelRenderer.RenderChunkInfo(section, null, 0));
                }
            } else if (origin.getY() >= surfaceFloors.computeIfAbsent(
                    chunkKey,
                    ignored -> manager.surfaceRenderFloorY(chunkX, chunkZ))) {
                visibleSections.add(new LevelRenderer.RenderChunkInfo(section, null, 0));
            }
        }

        // Keep nearby sections first so the small asynchronous compile budget fills the
        // center of the map before its edges. RenderSectionLayer handles draw direction.
        visibleSections.sort((left, right) -> Double.compare(
                horizontalDistanceSquared(left.chunk.getOrigin(), centerX, centerZ),
                horizontalDistanceSquared(right.chunk.getOrigin(), centerX, centerZ)));
    }

    private static double horizontalDistanceSquared(
            BlockPos origin,
            double centerX,
            double centerZ) {
        double dx = origin.getX() + 8.0 - centerX;
        double dz = origin.getZ() + 8.0 - centerZ;
        return dx * dx + dz * dz;
    }

    private void scheduleSectionCompiles(
            Minecraft minecraft,
            LevelRenderer levelRenderer) {
        long now = System.nanoTime();
        if (now - lastSectionCompileNanos < SECTION_COMPILE_INTERVAL_NANOS) {
            return;
        }

        ChunkRenderDispatcher dispatcher = levelRenderer.getChunkRenderDispatcher();
        dispatcher.setCamera(minecraft.player.getEyePosition());
        dispatcher.uploadAllPendingUploads();
        RenderRegionCache regionCache = new RenderRegionCache();
        int scheduled = 0;
        for (LevelRenderer.RenderChunkInfo info : levelRenderer.renderChunksInFrustum) {
            ChunkRenderDispatcher.RenderChunk section = info.chunk;
            if (scheduled >= SECTION_COMPILE_BUDGET) {
                break;
            }
            SectionPos sectionPos = SectionPos.of(section.getOrigin());
            if (section.isDirty()
                    && section.hasAllNeighbors()
                    && minecraft.level.getLightEngine().lightOnInSection(sectionPos)) {
                section.rebuildChunkAsync(dispatcher, regionCache);
                section.setNotDirty();
                scheduled++;
            }
        }
        lastSectionCompileNanos = now;
    }

    private Matrix4f configureCameraAndView(
            Minecraft minecraft,
            double centerX,
            double centerZ,
            SceneState scene,
            double halfSpan,
            float yaw,
            float partialTick) {
        Vec3 targetPosition = new Vec3(centerX, scene.focusY(), centerZ);
        camera.configure(
                minecraft,
                centerX,
                scene.focusY(),
                centerZ,
                yaw,
                partialTick);
        /*
         * Camera's local basis changed between the two Minecraft versions. In
         * 1.21.1 FORWARDS is -Z and setRotation includes a PI yaw offset, while
         * 1.20.1 FORWARDS is +Z and its quaternion does not include that offset.
         * The world-space look/up/left vectors are equivalent, but directly
         * inverting the 1.20.1 camera quaternion puts the terrain on +Z in view
         * space, behind the OpenGL camera. Recreate the 1.21-compatible view
         * orientation explicitly so visible terrain lands on negative view Z.
         */
        float degreesToRadians = (float) Math.PI / 180.0F;
        Quaternionf inverseRotation = new Quaternionf()
                .rotationYXZ(
                        (float) Math.PI - yaw * degreesToRadians,
                        -CAMERA_PITCH * degreesToRadians,
                        0.0F)
                .conjugate();
        Vector3f look = camera.getLookVector();

        if (scene.underground()) {
            double desiredDistance = Mth.clamp(
                    halfSpan * 0.65,
                    UNDERGROUND_CAMERA_DISTANCE,
                    48.0);
            Vec3 cameraPosition = embeddedUndergroundCameraPosition(
                    minecraft,
                    targetPosition,
                    look,
                    desiredDistance);
            camera.position(
                    cameraPosition.x,
                    cameraPosition.y,
                    cameraPosition.z);
        } else {
            camera.position(
                    centerX - look.x * SURFACE_CAMERA_DISTANCE,
                    scene.focusY() - look.y * SURFACE_CAMERA_DISTANCE,
                    centerZ - look.z * SURFACE_CAMERA_DISTANCE);
        }
        return new Matrix4f().rotation(inverseRotation);
    }

    private static double medianSurfaceHeight(
            MapManager manager,
            double centerX,
            double centerZ) {
        int[] heights = new int[9];
        int index = 0;
        for (int deltaZ = -4; deltaZ <= 4; deltaZ += 4) {
            for (int deltaX = -4; deltaX <= 4; deltaX += 4) {
                heights[index++] = manager.heightAt(
                        centerX + deltaX,
                        centerZ + deltaZ);
            }
        }
        java.util.Arrays.sort(heights);
        return heights[heights.length / 2];
    }

    private double smoothFollowFocus(double targetFocusY) {
        long now = System.nanoTime();
        if (Double.isNaN(smoothedFollowFocusY)
                || Math.abs(targetFocusY - smoothedFollowFocusY) > 48.0
                || lastFocusUpdateNanos == 0L) {
            smoothedFollowFocusY = targetFocusY;
            lastFocusUpdateNanos = now;
            return smoothedFollowFocusY;
        }

        double elapsedSeconds = Mth.clamp(
                (now - lastFocusUpdateNanos) / 1_000_000_000.0,
                0.001,
                0.25);
        double response = 1.0 - Math.exp(-5.0 * elapsedSeconds);
        double requestedMovement =
                (targetFocusY - smoothedFollowFocusY) * response;
        double maximumMovement = 14.0 * elapsedSeconds + 0.12;
        smoothedFollowFocusY += Mth.clamp(
                requestedMovement,
                -maximumMovement,
                maximumMovement);
        lastFocusUpdateNanos = now;
        return smoothedFollowFocusY;
    }

    private double smoothMapFocus(double targetFocusY) {
        long now = System.nanoTime();
        if (Double.isNaN(smoothedMapFocusY)
                || Math.abs(targetFocusY - smoothedMapFocusY) > 96.0
                || lastMapFocusUpdateNanos == 0L) {
            smoothedMapFocusY = targetFocusY;
            lastMapFocusUpdateNanos = now;
            return smoothedMapFocusY;
        }

        double elapsedSeconds = Mth.clamp(
                (now - lastMapFocusUpdateNanos) / 1_000_000_000.0,
                0.001,
                0.25);
        double response = 1.0 - Math.exp(-7.0 * elapsedSeconds);
        double requestedMovement =
                (targetFocusY - smoothedMapFocusY) * response;
        double maximumMovement = 48.0 * elapsedSeconds + 0.25;
        smoothedMapFocusY += Mth.clamp(
                requestedMovement,
                -maximumMovement,
                maximumMovement);
        lastMapFocusUpdateNanos = now;
        return smoothedMapFocusY;
    }

    private static Vec3 embeddedUndergroundCameraPosition(
            Minecraft minecraft,
            Vec3 focus,
            Vector3f look,
            double desiredDistance) {
        Vec3 rayDirection = new Vec3(-look.x, -look.y, -look.z).normalize();
        double probeDistance = Math.max(64.0, desiredDistance);
        Vec3 desiredPosition = focus.add(rayDirection.scale(probeDistance));
        HitResult obstruction = minecraft.level.clip(new ClipContext(
                focus,
                desiredPosition,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                minecraft.player));
        if (obstruction.getType() == HitResult.Type.MISS) {
            return focus.add(rayDirection.scale(desiredDistance));
        }

        BlockPos hitBlock = ((BlockHitResult) obstruction).getBlockPos();
        VoxelShape collision = minecraft.level
                .getBlockState(hitBlock)
                .getCollisionShape(minecraft.level, hitBlock);
        double entryDistance = focus.distanceTo(obstruction.getLocation());
        double insideStart = Double.NaN;
        double insideEnd = Double.NaN;
        for (double distance = entryDistance + 0.03;
                distance <= Math.min(probeDistance, entryDistance + 3.0);
                distance += 0.04) {
            Vec3 point = focus.add(rayDirection.scale(distance));
            BlockPos pointBlock = BlockPos.containing(point);
            if (!pointBlock.equals(hitBlock)) {
                if (!Double.isNaN(insideStart)) {
                    break;
                }
                continue;
            }
            Vec3 localPoint = point.subtract(
                    hitBlock.getX(),
                    hitBlock.getY(),
                    hitBlock.getZ());
            boolean inside = !collision.isEmpty()
                    && collision.bounds().contains(localPoint);
            if (inside) {
                if (Double.isNaN(insideStart)) {
                    insideStart = distance;
                }
                insideEnd = distance;
            } else if (!Double.isNaN(insideStart)) {
                break;
            }
        }
        if (!Double.isNaN(insideStart) && !Double.isNaN(insideEnd)) {
            return focus.add(rayDirection.scale((insideStart + insideEnd) * 0.5));
        }

        // The collider was unusually thin or multipart. Move just beyond the hit
        // face so the camera still remains on the solid side of the cut.
        return focus.add(rayDirection.scale(entryDistance + 0.08));
    }

    private void renderOpaqueTerrainLayers(
            Minecraft minecraft,
            Matrix4f modelView,
            Matrix4f projection,
            Vec3 cameraPosition) {
        LevelRenderer renderer = minecraft.levelRenderer;
        if (minecraft.level.effects().constantAmbientLight()) {
            Lighting.setupNetherLevel(modelView);
        } else {
            Lighting.setupLevel(modelView);
        }
        PoseStack terrainPose = new PoseStack();
        terrainPose.mulPoseMatrix(modelView);

        renderer.renderChunkLayer(
                RenderType.solid(),
                terrainPose,
                cameraPosition.x,
                cameraPosition.y,
                cameraPosition.z,
                projection);
        TextureAtlas blockAtlas = minecraft.getModelManager()
                .getAtlas(TextureAtlas.LOCATION_BLOCKS);
        blockAtlas.setBlurMipmap(
                false,
                minecraft.options.mipmapLevels().get() > 0);
        try {
            renderer.renderChunkLayer(
                    RenderType.cutoutMipped(),
                    terrainPose,
                    cameraPosition.x,
                    cameraPosition.y,
                    cameraPosition.z,
                    projection);
        } finally {
            blockAtlas.restoreLastBlurMipmap();
        }
        renderer.renderChunkLayer(
                RenderType.cutout(),
                terrainPose,
                cameraPosition.x,
                cameraPosition.y,
                cameraPosition.z,
                projection);
    }

    private void renderTranslucentTerrainLayers(
            Minecraft minecraft,
            Matrix4f modelView,
            Matrix4f projection,
        Vec3 cameraPosition) {
        LevelRenderer renderer = minecraft.levelRenderer;
        PoseStack terrainPose = new PoseStack();
        terrainPose.mulPoseMatrix(modelView);
        renderer.renderChunkLayer(
                RenderType.translucent(),
                terrainPose,
                cameraPosition.x,
                cameraPosition.y,
                cameraPosition.z,
                projection);
        renderer.renderChunkLayer(
                RenderType.tripwire(),
                terrainPose,
                cameraPosition.x,
                cameraPosition.y,
                cameraPosition.z,
                projection);
    }

    private void renderEntitiesAndBlockEntities(
            Minecraft minecraft,
            MapManager manager,
            double centerX,
            double centerZ,
            double halfSpan,
            float aspect,
            SceneState scene,
            Matrix4f modelView,
            float partialTick) {
        ClientLevel level = minecraft.level;
        Vec3 cameraPosition = camera.getPosition();
        EntityRenderDispatcher entityDispatcher = minecraft.getEntityRenderDispatcher();
        BlockEntityRenderDispatcher blockEntityDispatcher =
                minecraft.getBlockEntityRenderDispatcher();
        entityDispatcher.prepare(level, camera, null);
        blockEntityDispatcher.prepare(level, camera, null);

        PoseStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushPose();
        modelViewStack.mulPoseMatrix(modelView);
        RenderSystem.applyModelViewMatrix();

        PoseStack poseStack = new PoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        try {
            for (Entity entity : level.entitiesForRendering()) {
                if (scene.underground()
                        && entity.getY() >= scene.sliceOriginY() + 16.0) {
                    continue;
                }
                double entityX = Mth.lerp(
                        (double) partialTick,
                        entity.xOld,
                        entity.getX());
                double entityY = Mth.lerp(
                        (double) partialTick,
                        entity.yOld,
                        entity.getY());
                double entityZ = Mth.lerp(
                        (double) partialTick,
                        entity.zOld,
                        entity.getZ());
                if (!scene.underground()
                        && entityY < manager.heightAt(entityX, entityZ) - 32.0) {
                    continue;
                }
                if (!withinView(
                        entityX,
                        entityY,
                        entityZ,
                        centerX,
                        scene.focusY(),
                        centerZ,
                        halfSpan,
                        aspect,
                        24.0)) {
                    continue;
                }
                float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
                entityDispatcher.render(
                        entity,
                        entityX - cameraPosition.x,
                        entityY - cameraPosition.y,
                        entityZ - cameraPosition.z,
                        yaw,
                        partialTick,
                        poseStack,
                        buffers,
                        entityDispatcher.getPackedLightCoords(entity, partialTick));
            }

            for (long key : manager.liveChunks()) {
                int chunkX = ChunkSnapshot.chunkX(key);
                int chunkZ = ChunkSnapshot.chunkZ(key);
                if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                int surfaceFloorY = scene.underground()
                        ? level.getMinBuildHeight()
                        : manager.surfaceRenderFloorY(chunkX, chunkZ);
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    BlockPos position = blockEntity.getBlockPos();
                    if (scene.underground()
                            && position.getY() >= scene.sliceOriginY() + 16) {
                        continue;
                    }
                    if (!scene.underground()
                            && position.getY() < surfaceFloorY) {
                        continue;
                    }
                    if (!withinView(
                            position.getX() + 0.5,
                            position.getY() + 0.5,
                            position.getZ() + 0.5,
                            centerX,
                            scene.focusY(),
                            centerZ,
                            halfSpan,
                            aspect,
                            16.0)) {
                        continue;
                    }
                    poseStack.pushPose();
                    poseStack.translate(
                            position.getX() - cameraPosition.x,
                            position.getY() - cameraPosition.y,
                            position.getZ() - cameraPosition.z);
                    blockEntityDispatcher.render(
                            blockEntity,
                            partialTick,
                            poseStack,
                            buffers);
                    poseStack.popPose();
                }
            }
        } finally {
            try {
                buffers.endBatch();
            } finally {
                modelViewStack.popPose();
                RenderSystem.applyModelViewMatrix();
            }
        }
    }

    private void renderHoveredBlockOutline(
            Minecraft minecraft,
            MapManager manager,
            Matrix4f modelView,
            BlockPos hoveredBlock) {
        ClientLevel level = minecraft.level;
        if (level == null || target == null) {
            return;
        }

        Vec3 cameraPosition = camera.getPosition();
        PoseStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushPose();
        modelViewStack.mulPoseMatrix(modelView);
        RenderSystem.applyModelViewMatrix();

        PoseStack poseStack = new PoseStack();
        MultiBufferSource.BufferSource buffers =
                minecraft.renderBuffers().bufferSource();
        try {
            if (hoveredBlock != null
                    && manager.isLiveAt(
                            hoveredBlock.getX() + 0.5,
                            hoveredBlock.getZ() + 0.5)) {
                BlockState state = level.getBlockState(hoveredBlock);
                VoxelShape shape = state.getShape(
                        level,
                        hoveredBlock,
                        CollisionContext.of(minecraft.player));
                VertexConsumer lines = buffers.getBuffer(RenderType.lines());
                if (shape.isEmpty()) {
                    poseStack.pushPose();
                    poseStack.translate(
                            hoveredBlock.getX() - cameraPosition.x,
                            hoveredBlock.getY() - cameraPosition.y,
                            hoveredBlock.getZ() - cameraPosition.z);
                    LevelRenderer.renderLineBox(
                            poseStack,
                            lines,
                            new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0),
                            0.0f,
                            0.0f,
                            0.0f,
                            1.0f);
                    poseStack.popPose();
                } else {
                    LevelRenderer.renderVoxelShape(
                            poseStack,
                            lines,
                            shape,
                            hoveredBlock.getX() - cameraPosition.x,
                            hoveredBlock.getY() - cameraPosition.y,
                            hoveredBlock.getZ() - cameraPosition.z,
                            0.0f,
                            0.0f,
                            0.0f,
                            1.0f,
                            false);
                }
            }

        } finally {
            try {
                buffers.endBatch();
            } finally {
                modelViewStack.popPose();
                RenderSystem.applyModelViewMatrix();
            }
        }
    }

    private boolean withinView(
            double worldX,
            double worldY,
            double worldZ,
            double centerX,
            double centerY,
            double centerZ,
            double halfSpan,
            double aspect,
            double margin) {
        Basis basis = basis();
        Vec3 relative = new Vec3(
                worldX - centerX,
                worldY - centerY,
                worldZ - centerZ);
        return Math.abs(dot(relative, basis.right())) <= halfSpan * aspect + margin
                && Math.abs(dot(relative, basis.up())) <= halfSpan + margin;
    }

    private void blitTarget(
            GuiGraphics graphics,
            Area area,
            double centerX,
            double centerZ,
            double focusY,
            double halfSpan,
            boolean fogOutsideLive) {
        if (target == null) {
            return;
        }

        float availableU = target.viewWidth / (float) target.width;
        float availableV = target.viewHeight / (float) target.height;
        float sourceAspect = target.viewWidth / (float) Math.max(1, target.viewHeight);
        float destinationAspect = (float) area.aspect();
        float u0 = 0.0f;
        float u1 = availableU;
        float v0 = 0.0f;
        float v1 = availableV;

        if (sourceAspect > destinationAspect) {
            float visibleFraction = destinationAspect / sourceAspect;
            float margin = availableU * (1.0f - visibleFraction) * 0.5f;
            u0 += margin;
            u1 -= margin;
        } else if (sourceAspect < destinationAspect) {
            float visibleFraction = sourceAspect / destinationAspect;
            float margin = availableV * (1.0f - visibleFraction) * 0.5f;
            v0 += margin;
            v1 -= margin;
        }

        RenderSystem.disableDepthTest();
        if (fogOutsideLive) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        } else {
            RenderSystem.disableBlend();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        double scale = 1.0;
        double offsetX = 0.0;
        double offsetY = 0.0;
        if (fogOutsideLive
                && !Double.isNaN(lastHalfSpan)
                && lastHalfSpan > 0.0
                && halfSpan > 0.0) {
            scale = lastHalfSpan / halfSpan;
            Basis basis = basis();
            Vec3 centerMovement = new Vec3(
                    centerX - lastCenterX,
                    focusY - lastFocusY,
                    centerZ - lastCenterZ);
            offsetX = -dot(centerMovement, basis.right())
                    / (halfSpan * area.aspect())
                    * area.width() * 0.5;
            offsetY = dot(centerMovement, basis.up())
                    / halfSpan
                    * area.height() * 0.5;
        }
        double drawLeft = area.centerX()
                + (area.x() - area.centerX()) * scale
                + offsetX;
        double drawRight = area.centerX()
                + (area.right() - area.centerX()) * scale
                + offsetX;
        double drawTop = area.centerY()
                + (area.y() - area.centerY()) * scale
                + offsetY;
        double drawBottom = area.centerY()
                + (area.bottom() - area.centerY()) * scale
                + offsetY;

        presentedArea = area;
        presentedScale = scale;
        presentedOffsetX = offsetX;
        presentedOffsetY = offsetY;

        graphics.enableScissor(area.x(), area.y(), area.right(), area.bottom());
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, (float) drawLeft, (float) drawBottom, 0).uv(u0, v0).endVertex();
        buffer.vertex(pose, (float) drawRight, (float) drawBottom, 0).uv(u1, v0).endVertex();
        buffer.vertex(pose, (float) drawRight, (float) drawTop, 0).uv(u1, v1).endVertex();
        buffer.vertex(pose, (float) drawLeft, (float) drawTop, 0).uv(u0, v1).endVertex();
        BufferUploader.drawWithShader(buffer.end());
        graphics.disableScissor();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    private Basis basis() {
        Vector3f leftVector = camera.isInitialized()
                ? camera.getLeftVector()
                : fallbackLeft();
        Vector3f upVector = camera.isInitialized()
                ? camera.getUpVector()
                : fallbackUp();
        Vector3f lookVector = camera.isInitialized()
                ? camera.getLookVector()
                : fallbackLook();
        return new Basis(
                new Vec3(-leftVector.x, -leftVector.y, -leftVector.z),
                new Vec3(upVector.x, upVector.y, upVector.z),
                new Vec3(lookVector.x, lookVector.y, lookVector.z));
    }

    private static Vector3f fallbackLook() {
        double yaw = Math.toRadians(DEFAULT_CAMERA_YAW);
        double pitch = Math.toRadians(CAMERA_PITCH);
        return new Vector3f(
                (float) (-Math.sin(yaw) * Math.cos(pitch)),
                (float) (-Math.sin(pitch)),
                (float) (Math.cos(yaw) * Math.cos(pitch))).normalize();
    }

    private static Vector3f fallbackLeft() {
        Vector3f look = fallbackLook();
        return new Vector3f(look.z, 0.0f, -look.x).normalize();
    }

    private static Vector3f fallbackUp() {
        Vector3f look = fallbackLook();
        Vector3f left = fallbackLeft();
        return new Vector3f(look).cross(left).normalize();
    }

    private static double dot(Vec3 first, Vec3 second) {
        return first.x * second.x + first.y * second.y + first.z * second.z;
    }

    private record Basis(Vec3 right, Vec3 up, Vec3 look) {
    }

    private record SceneState(
            float focusY,
            boolean underground,
            int sliceOriginY,
            int sliceFloorY) {
    }

    private static final class AtlasCamera extends Camera {
        void configure(
                Minecraft minecraft,
                double x,
                double y,
                double z,
                float yaw,
                float partialTick) {
            setup(minecraft.level, minecraft.player, true, false, partialTick);
            setRotation(yaw, CAMERA_PITCH);
            setPosition(x, y, z);
        }

        void position(double x, double y, double z) {
            setPosition(x, y, z);
        }
    }

    public record Area(int x, int y, int width, int height) {
        public int right() {
            return x + width;
        }

        public int bottom() {
            return y + height;
        }

        public double centerX() {
            return x + width * 0.5;
        }

        public double centerY() {
            return y + height * 0.5;
        }

        public double aspect() {
            return width / (double) Math.max(1, height);
        }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
    }

    public record Projection(double x, double y) {
    }

    public record WorldPoint(double x, double z) {
    }

    public record PanDelta(double x, double z) {
    }
}
