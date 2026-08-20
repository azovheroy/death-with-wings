package cn.tryzub.mig29.client;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.entity.Mig29Entity;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.lang.reflect.Field;

/**
 * Owns the external flight-view session independently of the player's normal
 * camera and HUD.  This follows the proven camera-entity/HUD-layer structure
 * used by the user's Death With Wings drone controller, with an invisible
 * client-only proxy so the MiG itself remains renderable in chase view.
 */
@Mod.EventBusSubscriber(modid = Mig29Mod.HOST_MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FlightViewController {
    public static final double CAMERA_DISTANCE = 22.0;
    private static final float CAMERA_HEIGHT = 6.0F;
    private static final float DEFAULT_DOWNWARD_PITCH = 16.0F;
    private static final int RECENTER_DELAY_TICKS = 10;
    private static final Logger LOGGER = LogUtils.getLogger();

    private static int activePlaneId = -1;
    private static Entity previousCameraEntity;
    private static CameraType previousCameraType;
    private static ArmorStand cameraProxy;
    private static int frozenHotbarSlot = -1;
    private static float frozenPlayerYaw;
    private static float frozenPlayerPitch;
    private static float cameraYawOffset;
    private static float previousCameraYawOffset;
    private static float cameraPitchOffset;
    private static float previousCameraPitchOffset;
    private static int mouseIdleTicks;
    private static Field guiLayersField;
    private static LayeredDraw savedLayers;
    private static boolean hudInstalled;
    private static Mig29EngineSoundInstance engineSound;

    private FlightViewController() {}

    public static boolean isActive() {
        return activePlaneId >= 0;
    }

    public static Mig29Entity getActivePlane() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isActive() || minecraft.level == null) return null;
        Entity entity = minecraft.level.getEntity(activePlaneId);
        if (entity instanceof Mig29Entity plane) return plane;
        return minecraft.player != null && minecraft.player.getVehicle() instanceof Mig29Entity plane
                ? plane : null;
    }

    public static boolean isCameraViewer(Entity viewer) {
        return isActive() && viewer == cameraProxy;
    }

    public static float getCameraYaw(Mig29Entity plane, float partialTick) {
        Quaternionf attitude = plane.getRenderOrientation(partialTick);
        Vector3f nose = attitude.transform(new Vector3f(0, 0, -1)).normalize();
        float aircraftHeading = (float)Math.toDegrees(Math.atan2(-nose.x, nose.z));
        float offset = Mth.rotLerp(partialTick, previousCameraYawOffset, cameraYawOffset);
        return aircraftHeading + offset;
    }

    public static float getCameraPitch(Mig29Entity plane, float partialTick) {
        Quaternionf attitude = plane.getRenderOrientation(partialTick);
        Vector3f nose = attitude.transform(new Vector3f(0, 0, -1)).normalize();
        float aircraftPitch = -(float)Math.toDegrees(Math.asin(Mth.clamp(nose.y, -1F, 1F)));
        float lookOffset = Mth.lerp(partialTick, previousCameraPitchOffset, cameraPitchOffset);
        return Mth.clamp(aircraftPitch + DEFAULT_DOWNWARD_PITCH + lookOffset, -89F, 89F);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Mig29Entity riddenPlane = minecraft.player != null
                && minecraft.player.getVehicle() instanceof Mig29Entity plane ? plane : null;
        if (riddenPlane != null && riddenPlane.isWaterDisabled()) {
            // WATER_DISABLED and the vanilla passenger list are separate
            // packets.  Do not let their arrival order keep the old aircraft
            // camera/input owner alive for even one more client tick.
            minecraft.player.stopRiding();
            if (isActive()) stop();
            return;
        }
        if (riddenPlane == null) {
            if (isActive()) stop();
            return;
        }
        if (!isActive() || activePlaneId != riddenPlane.getId()) start(riddenPlane);
        maintainView(minecraft, riddenPlane);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!isActive() || Minecraft.getInstance().screen != null) return;
        event.setCanceled(true);
        freezeHotbar(Minecraft.getInstance());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!isActive() || Minecraft.getInstance().screen != null) return;
        event.setCanceled(true);
        freezeHotbar(Minecraft.getInstance());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyInput(InputEvent.Key event) {
        if (!isActive() || Minecraft.getInstance().screen != null || event.getKey() == GLFW.GLFW_KEY_ESCAPE) return;
        Minecraft minecraft = Minecraft.getInstance();
        boolean blocksDismount = minecraft.player != null
                && minecraft.player.getVehicle() instanceof Mig29Entity plane
                && plane.isEngineRunning()
                && minecraft.options.keyShift.matches(event.getKey(), event.getScanCode());
        if (blocksDismount
                || minecraft.options.keyTogglePerspective.matches(event.getKey(), event.getScanCode())
                || isBlockedGameplayKey(minecraft, event.getKey(), event.getScanCode())) {
            if (event.isCancelable()) event.setCanceled(true);
            if (blocksDismount) drainKey(minecraft.options.keyShift);
            forceFlightCamera(minecraft);
            drainBlockedGameplayInputs(minecraft);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isActive() || Minecraft.getInstance().screen != null) return;
        if (event.isAttack() || event.isUseItem() || event.isPickBlock()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        if (isActive()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (isActive() && event.getEntity() == minecraft.player) event.setCanceled(true);
    }

    /**
     * The proxy supplies only a stable camera position.  Render-time camera
     * angles are applied independently, exactly like a person's eyes turning
     * at a fixed seat: looking around must never move the camera mount around
     * the aircraft.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        Mig29Entity plane = getActivePlane();
        if (plane == null || minecraft.screen != null || minecraft.getCameraEntity() != cameraProxy) return;
        float partialTick = (float)event.getPartialTick();
        event.setYaw(getCameraYaw(plane, partialTick));
        event.setPitch(getCameraPitch(plane, partialTick));
        event.setRoll(0F);
    }

    private static void start(Mig29Entity plane) {
        Minecraft minecraft = Minecraft.getInstance();
        if (isActive()) stop();
        activePlaneId = plane.getId();
        previousCameraEntity = minecraft.getCameraEntity();
        previousCameraType = minecraft.options.getCameraType();
        if (minecraft.player != null) {
            frozenHotbarSlot = minecraft.player.getInventory().selected;
            frozenPlayerYaw = minecraft.player.getYRot();
            frozenPlayerPitch = minecraft.player.getXRot();
        }
        cameraYawOffset = previousCameraYawOffset = 0F;
        cameraPitchOffset = previousCameraPitchOffset = 0F;
        mouseIdleTicks = RECENTER_DELAY_TICKS;
        cameraProxy = new ArmorStand(minecraft.level, plane.getX(), plane.getY(), plane.getZ());
        cameraProxy.setInvisible(true);
        cameraProxy.setNoGravity(true);
        updateCameraProxy(plane, true);
        installHudLayer(minecraft);
        forceFlightCamera(minecraft);
        resetPlayerView(minecraft);
    }

    private static void maintainView(Minecraft minecraft, Mig29Entity plane) {
        if (plane.isEngineRunning() && engineSound == null) {
            engineSound = new Mig29EngineSoundInstance(plane);
            minecraft.getSoundManager().play(engineSound);
        } else if (!plane.isEngineRunning() && engineSound != null) {
            engineSound.stopSound();
            engineSound = null;
        }
        forceFlightCamera(minecraft);
        if (plane.isEngineRunning()) {
            drainKey(minecraft.options.keyShift);
        }
        drainBlockedGameplayInputs(minecraft);
        freezeHotbar(minecraft);
        if (minecraft.screen != null || minecraft.player == null) {
            updateCameraProxy(plane, false);
            return;
        }

        previousCameraYawOffset = cameraYawOffset;
        previousCameraPitchOffset = cameraPitchOffset;
        float yawDelta = Mth.wrapDegrees(minecraft.player.getYRot() - frozenPlayerYaw);
        float pitchDelta = minecraft.player.getXRot() - frozenPlayerPitch;
        boolean mouseMoved = Math.abs(yawDelta) > 0.001F || Math.abs(pitchDelta) > 0.001F;
        if (mouseMoved) {
            cameraYawOffset = Mth.wrapDegrees(cameraYawOffset + yawDelta);
            cameraPitchOffset = Mth.clamp(cameraPitchOffset + pitchDelta, -72F, 55F);
            mouseIdleTicks = 0;
        } else if (++mouseIdleTicks >= RECENTER_DELAY_TICKS) {
            cameraYawOffset = Mth.rotLerp(0.28F, cameraYawOffset, 0F);
            cameraPitchOffset = Mth.lerp(0.28F, cameraPitchOffset, 0F);
            if (Math.abs(cameraYawOffset) < 0.05F) cameraYawOffset = 0F;
            if (Math.abs(cameraPitchOffset) < 0.05F) cameraPitchOffset = 0F;
        }
        resetPlayerView(minecraft);
        updateCameraProxy(plane, false);
    }

    private static void updateCameraProxy(Mig29Entity plane, boolean snap) {
        if (cameraProxy == null) return;
        // This is a rigid camera mount in aircraft-local coordinates.  Mouse
        // yaw/pitch is intentionally absent here; it changes only the view
        // angles in onCameraAngles and can therefore never orbit the camera.
        Quaternionf attitude = plane.getOrientation();
        Vector3f nose = attitude.transform(new Vector3f(0, 0, -1)).normalize();
        float yaw = getCameraYaw(plane, 1F);
        float pitch = getCameraPitch(plane, 1F);
        // Follow behind the nose, but keep camera height in world-up rather
        // than aircraft-up. Roll must rotate the aircraft around its own
        // centre in-frame, not carry the camera around a circular orbit.
        double wantedX = plane.getX() - nose.x * CAMERA_DISTANCE;
        double wantedY = plane.getY() + Mig29Entity.ATTITUDE_PIVOT_Y
                - nose.y * CAMERA_DISTANCE + CAMERA_HEIGHT - cameraProxy.getEyeHeight();
        double wantedZ = plane.getZ() - nose.z * CAMERA_DISTANCE;

        float oldYaw = cameraProxy.getYRot();
        float oldPitch = cameraProxy.getXRot();
        double oldX = snap ? wantedX : cameraProxy.getX();
        double oldY = snap ? wantedY : cameraProxy.getY();
        double oldZ = snap ? wantedZ : cameraProxy.getZ();
        cameraProxy.setPos(wantedX, wantedY, wantedZ);
        // Camera.setup interpolates Entity.xo/yo/zo, not the similarly named
        // xOld/yOld/zOld movement-history fields.  Keeping both histories in
        // sync prevents the view from interpolating from the proxy's spawn
        // point (or a stale prior location) and momentarily entering the jet.
        cameraProxy.xo = oldX;
        cameraProxy.yo = oldY;
        cameraProxy.zo = oldZ;
        cameraProxy.xOld = oldX;
        cameraProxy.yOld = oldY;
        cameraProxy.zOld = oldZ;
        cameraProxy.setYRot(yaw);
        cameraProxy.setXRot(pitch);
        cameraProxy.yHeadRot = yaw;
        cameraProxy.yHeadRotO = snap ? yaw : oldYaw;
        cameraProxy.yBodyRot = yaw;
        cameraProxy.yBodyRotO = snap ? yaw : oldYaw;
        cameraProxy.yRotO = snap ? yaw : oldYaw;
        cameraProxy.xRotO = snap ? pitch : oldPitch;
    }

    private static void stop() {
        Minecraft minecraft = Minecraft.getInstance();
        // Mouse press/release callbacks are deliberately consumed in flight.
        // Explicitly clear their mappings before returning control to the
        // player, otherwise a canceled release can leave use/attack held.
        drainBlockedGameplayInputs(minecraft);
        if (minecraft.getCameraEntity() == cameraProxy) {
            minecraft.setCameraEntity(previousCameraEntity != null ? previousCameraEntity : minecraft.player);
        }
        if (previousCameraType != null) minecraft.options.setCameraType(previousCameraType);
        if (minecraft.player != null && frozenHotbarSlot >= 0) {
            minecraft.player.getInventory().selected = frozenHotbarSlot;
            resetPlayerView(minecraft);
        }
        restoreHudLayer(minecraft);
        if (engineSound != null) {
            engineSound.stopSound();
            engineSound = null;
        }
        activePlaneId = -1;
        previousCameraEntity = null;
        previousCameraType = null;
        cameraProxy = null;
        frozenHotbarSlot = -1;
        cameraYawOffset = previousCameraYawOffset = 0F;
        cameraPitchOffset = previousCameraPitchOffset = 0F;
        mouseIdleTicks = 0;
    }

    private static void forceFlightCamera(Minecraft minecraft) {
        if (minecraft.options.getCameraType() != CameraType.FIRST_PERSON) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        while (minecraft.options.keyTogglePerspective.consumeClick()) {
            // The flight camera owns perspective while the player is seated.
        }
        minecraft.options.keyTogglePerspective.setDown(false);
        if (cameraProxy != null && minecraft.getCameraEntity() != cameraProxy) {
            minecraft.setCameraEntity(cameraProxy);
            minecraft.mouseHandler.grabMouse();
        }
    }

    private static void resetPlayerView(Minecraft minecraft) {
        if (minecraft.player == null) return;
        minecraft.player.setYRot(frozenPlayerYaw);
        minecraft.player.setXRot(frozenPlayerPitch);
        minecraft.player.yRotO = frozenPlayerYaw;
        minecraft.player.xRotO = frozenPlayerPitch;
        minecraft.player.yHeadRot = frozenPlayerYaw;
        minecraft.player.yHeadRotO = frozenPlayerYaw;
        minecraft.player.yBodyRot = frozenPlayerYaw;
        minecraft.player.yBodyRotO = frozenPlayerYaw;
    }

    private static void freezeHotbar(Minecraft minecraft) {
        if (minecraft.player != null && frozenHotbarSlot >= 0) {
            minecraft.player.getInventory().selected = frozenHotbarSlot;
        }
    }

    private static boolean isBlockedGameplayKey(Minecraft minecraft, int key, int scanCode) {
        if (minecraft.options.keyDrop.matches(key, scanCode)
                || minecraft.options.keyPlayerList.matches(key, scanCode)
                || minecraft.options.keySwapOffhand.matches(key, scanCode)
                || minecraft.options.keyInventory.matches(key, scanCode)
                || minecraft.options.keyPickItem.matches(key, scanCode)
                || minecraft.options.keyAttack.matches(key, scanCode)
                || minecraft.options.keyUse.matches(key, scanCode)) return true;
        for (KeyMapping hotbarKey : minecraft.options.keyHotbarSlots) {
            if (hotbarKey.matches(key, scanCode)) return true;
        }
        return false;
    }

    private static void drainBlockedGameplayInputs(Minecraft minecraft) {
        drainKey(minecraft.options.keyAttack);
        drainKey(minecraft.options.keyUse);
        drainKey(minecraft.options.keyDrop);
        drainKey(minecraft.options.keyPlayerList);
        drainKey(minecraft.options.keySwapOffhand);
        drainKey(minecraft.options.keyInventory);
        drainKey(minecraft.options.keyPickItem);
        for (KeyMapping hotbarKey : minecraft.options.keyHotbarSlots) drainKey(hotbarKey);
    }

    private static void drainKey(KeyMapping keyMapping) {
        while (keyMapping.consumeClick()) {
            // Discard queued player actions while the aircraft owns input.
        }
        keyMapping.setDown(false);
    }

    private static void installHudLayer(Minecraft minecraft) {
        if (hudInstalled) return;
        try {
            Field field = findGuiLayersField();
            savedLayers = (LayeredDraw)field.get(minecraft.gui);
            field.set(minecraft.gui, new LayeredDraw()
                    .add(savedLayers, () -> !isActive() || Minecraft.getInstance().screen != null)
                    .add(FlightHud::render));
            hudInstalled = true;
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Unable to install the independent MiG-29 flight HUD", exception);
        }
    }

    private static void restoreHudLayer(Minecraft minecraft) {
        if (!hudInstalled || savedLayers == null) return;
        try {
            findGuiLayersField().set(minecraft.gui, savedLayers);
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Unable to restore vanilla HUD after MiG-29 flight", exception);
        } finally {
            hudInstalled = false;
            savedLayers = null;
        }
    }

    private static Field findGuiLayersField() throws NoSuchFieldException {
        if (guiLayersField != null) return guiLayersField;
        for (Field field : Gui.class.getDeclaredFields()) {
            if (field.getType() == LayeredDraw.class) {
                field.setAccessible(true);
                guiLayersField = field;
                return field;
            }
        }
        throw new NoSuchFieldException("LayeredDraw field on Gui");
    }
}
