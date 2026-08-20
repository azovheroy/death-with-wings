package com.tryzub.deathwithwings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import com.tryzub.deathwithwings.network.ControlInputPacket;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;

@Mod.EventBusSubscriber(modid = DeathWithWingsMod.MODID, value = Dist.CLIENT)
public final class ClientDroneController {
    private static final String KEY_CATEGORY = "key.categories.deathwithwings";
    private static final int DRONE_LOOKUP_GRACE_TICKS = 20;
    private static final int STARTUP_INPUT_LOCK_TICKS = 6;
    private static final int CONTROL_PACKET_KEEPALIVE_TICKS = 4;
    private static final float CONTROL_PACKET_ROTATION_EPSILON = 0.05F;
    private static final KeyMapping STOP_CONTROL = new KeyMapping(
            "key.deathwithwings.stop_control",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            KEY_CATEGORY);

    private static int activeDroneId = -1;
    private static float cameraPitch = 20.0F;
    private static float targetCameraPitch = 20.0F;
    private static float controlYaw = 0.0F;
    private static float cameraYaw = 0.0F;
    private static float previousCameraYaw = 0.0F;
    private static float previousCameraPitch = 20.0F;
    private static float hudYaw = 0.0F;
    private static float hudBodyPitch = 0.0F;
    private static float hudBodyRoll = 0.0F;
    private static float frozenPlayerYaw = 0.0F;
    private static float frozenPlayerPitch = 0.0F;
    private static double frozenPlayerX;
    private static double frozenPlayerY;
    private static double frozenPlayerZ;
    private static boolean frozenPlayerPositionSet;
    private static float lastKnownHealth = -1.0F;
    private static String targetName = "";
    private static int damageFlashTicks;
    private static int droneLookupGraceTicks;
    private static int startupInputLockTicks;
    private static int controlPacketKeepaliveTicks;
    private static int lastSentForward;
    private static int lastSentStrafe;
    private static int lastSentVertical;
    private static float lastSentYaw;
    private static float lastSentPitch;
    private static Entity previousCameraEntity;
    private static ArmorStand cameraProxy;
    private static CameraType previousCameraType;
    private static int frozenHotbarSlot = -1;
    private static int previousHotbarSlot = -1;
    private static Field guiLayersField;
    private static LayeredDraw savedLayers;
    private static boolean hudInstalled;
    private static boolean fpvControl;
    private static boolean tolokaControl;
    private static boolean tolokaDetonationHeld;
    private static int tolokaLookIdleTicks;
    private static boolean blankBombSelected;
    private static boolean screenOpenedDuringControl;

    private ClientDroneController() {
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(STOP_CONTROL);
    }

    public static void start(int droneId, float initialPitch, double playerX, double playerY, double playerZ) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean alreadyControllingThisDrone = activeDroneId == droneId;
        if (activeDroneId >= 0 && !alreadyControllingThisDrone) {
            stopLocal(false);
        }

        activeDroneId = droneId;
        targetName = "";
        droneLookupGraceTicks = DRONE_LOOKUP_GRACE_TICKS;
        startupInputLockTicks = STARTUP_INPUT_LOCK_TICKS;
        resetControlPacketState();
        Entity initialEntity = getActiveEntity();
        fpvControl = initialEntity instanceof FpvDroneEntity;
        tolokaControl = initialEntity instanceof TolokaEntity;
        tolokaDetonationHeld = false;
        tolokaLookIdleTicks = 0;
        blankBombSelected = false;
        screenOpenedDuringControl = false;
        cameraPitch = clampCameraPitch(initialPitch, fpvControl || tolokaControl);
        targetCameraPitch = cameraPitch;
        previousCameraPitch = cameraPitch;
        if (!alreadyControllingThisDrone) {
            previousCameraEntity = minecraft.getCameraEntity();
            previousCameraType = minecraft.options.getCameraType();
        }
        drainInteractionInputs(minecraft);
        Entity drone = getActiveEntity();
        controlYaw = drone != null ? drone.getYRot() : minecraft.player != null ? minecraft.player.getYRot() : 0.0F;
        cameraYaw = controlYaw;
        previousCameraYaw = cameraYaw;
        hudYaw = controlYaw;
        hudBodyPitch = getBodyPitch(drone);
        hudBodyRoll = getBodyRoll(drone);
        if (minecraft.player != null) {
            previousHotbarSlot = minecraft.player.getInventory().selected;
            frozenHotbarSlot = previousHotbarSlot;
            frozenPlayerX = playerX;
            frozenPlayerY = playerY;
            frozenPlayerZ = playerZ;
            frozenPlayerPositionSet = true;
            stabilizeLocalPlayer(minecraft);
            frozenPlayerYaw = minecraft.player.getYRot();
            frozenPlayerPitch = minecraft.player.getXRot();
            resetPlayerView(minecraft);
        }
        lastKnownHealth = getDroneHealth(drone);
        damageFlashTicks = 0;
        installHudLayer(minecraft);
        if (drone != null) {
            ensureCameraProxy(minecraft, drone, true);
        }
        forceDroneCamera(minecraft);
    }

    public static void stop(int droneId) {
        stop(droneId, false);
    }

    public static void stop(int droneId, boolean destroyed) {
        if (activeDroneId == droneId || droneId < 0) {
            stopLocal(destroyed);
        }
    }

    public static boolean isControlling() {
        return activeDroneId >= 0;
    }

    /**
     * The old first-person path used the drone itself as Minecraft's camera entity, so vanilla
     * automatically omitted that entity from the camera pass. The unified proxy camera must keep
     * the same behaviour for the airborne drones or their mesh would surround the lens. TOLOKA is
     * intentionally excluded because looking down and seeing its hull is part of its camera setup.
     */
    public static boolean shouldHideControlledModel(Entity entity) {
        return isControlling()
                && entity != null
                && entity.getId() == activeDroneId
                && !(entity instanceof TolokaEntity);
    }

    public static float getHudYaw() {
        return hudYaw;
    }

    public static float getHudBodyPitch() {
        return hudBodyPitch;
    }

    public static float getHudBodyRoll() {
        return hudBodyRoll;
    }

    public static float getControlYaw() {
        return controlYaw;
    }

    public static float getCameraPitch() {
        return cameraPitch;
    }

    public static float getDamageFlashAlpha() {
        return damageFlashTicks <= 0 ? 0.0F : damageFlashTicks / 10.0F;
    }

    public static String getTargetName() {
        return targetName;
    }

    public static boolean isBlankBombSelected() {
        return blankBombSelected;
    }

    public static void setTargetName(int droneId, String name) {
        if (activeDroneId == droneId) {
            targetName = name;
        }
    }

    public static void handleDamageFeedback(int droneId, double x, double y, double z, float pitch) {
        if (activeDroneId != droneId) {
            return;
        }
        damageFlashTicks = 10;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            minecraft.level.playLocalSound(x, y, z, ModSounds.DRONE_DAMAGE.get(),
                    SoundSource.NEUTRAL, 0.78F, pitch, false);
        }
    }

    public static VampireDroneEntity getActiveDrone() {
        Entity entity = getActiveEntity();
        return entity instanceof VampireDroneEntity drone ? drone : null;
    }

    public static FpvDroneEntity getActiveFpv() {
        Entity entity = getActiveEntity();
        return entity instanceof FpvDroneEntity fpv ? fpv : null;
    }

    public static TolokaEntity getActiveToloka() {
        Entity entity = getActiveEntity();
        return entity instanceof TolokaEntity toloka ? toloka : null;
    }

    public static Entity getActiveEntity() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isControlling() || minecraft.level == null) {
            return null;
        }

        Entity entity = minecraft.level.getEntity(activeDroneId);
        return entity instanceof VampireDroneEntity
                || entity instanceof FpvDroneEntity
                || entity instanceof TolokaEntity ? entity : null;
    }

    /**
     * Keeps the locally controlled TOLOKA hull rigidly attached to its camera mount at render
     * time. The server entity and the client-only camera proxy otherwise interpolate independently;
     * at CCTV distance even a tiny correction makes the hull alternate across the near plane and
     * appear to flicker.
     */
    public static Vec3 getControlledTolokaRenderOffset(TolokaEntity toloka, float partialTick) {
        if (toloka == null || toloka.getId() != activeDroneId || cameraProxy == null
                || minecraftLevelMismatch(toloka)) {
            return Vec3.ZERO;
        }

        double droneX = Mth.lerp(partialTick, toloka.xOld, toloka.getX());
        double droneY = Mth.lerp(partialTick, toloka.yOld, toloka.getY());
        double droneZ = Mth.lerp(partialTick, toloka.zOld, toloka.getZ());
        double proxyX = Mth.lerp(partialTick, cameraProxy.xOld, cameraProxy.getX());
        double proxyY = Mth.lerp(partialTick, cameraProxy.yOld, cameraProxy.getY());
        double proxyZ = Mth.lerp(partialTick, cameraProxy.zOld, cameraProxy.getZ());
        double anchoredBaseY = proxyY + cameraProxy.getEyeHeight()
                - TolokaEntity.CAMERA_HEIGHT_FROM_BASE;
        return new Vec3(proxyX - droneX, anchoredBaseY - droneY, proxyZ - droneZ);
    }

    private static boolean minecraftLevelMismatch(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null || entity.level() != minecraft.level
                || cameraProxy.level() != minecraft.level;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        if (!isControlling()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            stopLocal(false);
            return;
        }

        if (!minecraft.player.isAlive() || minecraft.player.isDeadOrDying()) {
            stopLocal(false);
            return;
        }

        freezeLocalPlayerTransform(minecraft);
        if (minecraft.screen != null) {
            screenOpenedDuringControl = true;
            Entity pausedEntity = getActiveEntity();
            if (pausedEntity != null) {
                ensureCameraProxy(minecraft, pausedEntity, false);
                forceDroneCamera(minecraft);
            }
            return;
        }
        if (screenOpenedDuringControl) {
            drainInteractionInputs(minecraft);
            screenOpenedDuringControl = false;
        }

        forceDroneCamera(minecraft);
        drainBlockedGameplayInputs(minecraft);
        freezeHotbarSelection(minecraft);
        if (startupInputLockTicks > 0) {
            drainInteractionInputs(minecraft);
            startupInputLockTicks--;
        }

        Entity controlledEntity = getActiveEntity();
        if (controlledEntity == null) {
            if (droneLookupGraceTicks > 0) {
                droneLookupGraceTicks--;
                resetPlayerView(minecraft);
                return;
            }
            stopLocal(true);
            return;
        }
        if (controlledEntity instanceof VampireDroneEntity vampire && vampire.isWaterDisabled()) {
            stopLocal(false);
            return;
        }
        fpvControl = controlledEntity instanceof FpvDroneEntity;
        tolokaControl = controlledEntity instanceof TolokaEntity;
        if (droneLookupGraceTicks > 0) {
            alignCameraToDrone(controlledEntity);
        }
        droneLookupGraceTicks = 0;

        ensureCameraProxy(minecraft, controlledEntity, false);
        forceDroneCamera(minecraft);
        syncViewFromMouse(minecraft, controlledEntity);
        updateDamageFlash(controlledEntity);

        int forward;
        int strafe;
        int vertical;
        if (controlledEntity instanceof VampireDroneEntity drone) {
            if (STOP_CONTROL.consumeClick()) {
                requestStopIfParked(drone);
            }
            forward = boolToAxis(minecraft.options.keyUp.isDown(), minecraft.options.keyDown.isDown());
            strafe = boolToAxis(minecraft.options.keyRight.isDown(), minecraft.options.keyLeft.isDown());
            vertical = boolToAxis(minecraft.options.keyJump.isDown(), minecraft.options.keyShift.isDown());
            applyVampireClientControl(minecraft, drone, forward, strafe, vertical);
            updateHudSmoothing(drone, forward, strafe, vertical);
        } else if (controlledEntity instanceof FpvDroneEntity fpv) {
            forward = minecraft.options.keyUp.isDown() ? 1 : 0;
            strafe = 0;
            vertical = 0;
            updateFpvHudSmoothing(fpv);
            fpv.applyClientControl(controlYaw, cameraPitch, forward > 0);
        } else if (controlledEntity instanceof TolokaEntity toloka) {
            if (STOP_CONTROL.consumeClick()) {
                ModNetworking.sendStopRequest(activeDroneId);
            }
            forward = boolToAxis(minecraft.options.keyUp.isDown(), minecraft.options.keyDown.isDown());
            strafe = boolToAxis(minecraft.options.keyRight.isDown(), minecraft.options.keyLeft.isDown());
            vertical = boolToAxis(minecraft.options.keyJump.isDown(), minecraft.options.keyShift.isDown());
            toloka.applyClientControlInput(forward, strafe, vertical, cameraPitch);
            updateTolokaHudSmoothing(toloka);
        } else {
            return;
        }
        advanceCameraYaw(controlledEntity);
        resetPlayerView(minecraft);
        sendControlInputIfNeeded(forward, strafe, vertical);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!isControlling()) {
            return;
        }

        if (event.getEntity() != Minecraft.getInstance().player) {
            return;
        }

        event.getInput().leftImpulse = 0.0F;
        event.getInput().forwardImpulse = 0.0F;
        event.getInput().up = false;
        event.getInput().down = false;
        event.getInput().left = false;
        event.getInput().right = false;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!isControlling()) {
            return;
        }

        if (Minecraft.getInstance().screen != null) {
            return;
        }

        event.setCanceled(true);
        freezeHotbarSelection(Minecraft.getInstance());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!isControlling()) {
            return;
        }

        if (Minecraft.getInstance().screen != null) {
            return;
        }

        event.setCanceled(true);
        freezeHotbarSelection(Minecraft.getInstance());
        TolokaEntity toloka = getActiveToloka();
        if (toloka != null && startupInputLockTicks <= 0
                && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (event.getAction() == GLFW.GLFW_PRESS && !tolokaDetonationHeld) {
                tolokaDetonationHeld = true;
                ModNetworking.sendTolokaDetonation(activeDroneId, true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE && tolokaDetonationHeld) {
                tolokaDetonationHeld = false;
                ModNetworking.sendTolokaDetonation(activeDroneId, false);
            }
            return;
        }
        if (startupInputLockTicks <= 0
                && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && event.getAction() == GLFW.GLFW_PRESS
                && getActiveDrone() != null) {
            ModNetworking.sendDropBomb(activeDroneId, blankBombSelected);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyInput(InputEvent.Key event) {
        if (!isControlling()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null) {
            return;
        }
        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            return;
        }

        if (minecraft.options.keyTogglePerspective.matches(event.getKey(), event.getScanCode())) {
            cancelIfPossible(event);
            forceDroneCamera(minecraft);
            return;
        }

        if (event.getAction() == GLFW.GLFW_PRESS
                && event.getKey() == GLFW.GLFW_KEY_TAB
                && getActiveDrone() != null) {
            cancelIfPossible(event);
            blankBombSelected = !blankBombSelected;
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable(blankBombSelected
                        ? "message.deathwithwings.selected_blank_bomb"
                        : "message.deathwithwings.selected_bomb"), true);
            }
            drainBlockedGameplayInputs(minecraft);
            return;
        }

        if (event.getAction() == GLFW.GLFW_PRESS && STOP_CONTROL.matches(event.getKey(), event.getScanCode())) {
            cancelIfPossible(event);
            VampireDroneEntity drone = getActiveDrone();
            if (drone != null) {
                requestStopIfParked(drone);
            } else if (getActiveToloka() != null) {
                ModNetworking.sendStopRequest(activeDroneId);
            }
            drainStopInput();
            return;
        }

        if (isBlockedGameplayKey(minecraft, event.getKey(), event.getScanCode())) {
            cancelIfPossible(event);
            drainBlockedGameplayInputs(minecraft);
        }
    }

    @SubscribeEvent
    public static void onMouseAction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isControlling()) {
            return;
        }

        if (Minecraft.getInstance().screen != null) {
            return;
        }

        if (startupInputLockTicks > 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        if (event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            if (getActiveDrone() != null) {
                ModNetworking.sendDropBomb(activeDroneId, blankBombSelected);
            }
        } else if (event.isUseItem() || event.isPickBlock()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        if (isControlling()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity drone = getActiveEntity();
        // Match the aircraft camera lifecycle: once a screen pauses control, leave the final
        // rendered camera frame untouched instead of continuously rewriting its angles.
        if (drone == null || minecraft.screen != null || minecraft.getCameraEntity() != cameraProxy) {
            return;
        }

        forceDroneCamera(minecraft);
        float partialTick = (float) event.getPartialTick();
        float renderYaw = drone instanceof FpvDroneEntity fpv
                ? fpv.getClientViewYaw(partialTick)
                : Mth.rotLerp(partialTick, previousCameraYaw, cameraYaw);
        float renderPitch = drone instanceof FpvDroneEntity fpv
                ? fpv.getClientViewPitch(partialTick)
                : Mth.lerp(partialTick, previousCameraPitch, cameraPitch);
        event.setYaw(renderYaw);
        event.setPitch(renderPitch);
        event.setRoll(0.0F);
    }

    private static int boolToAxis(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    private static float clampCameraPitch(float pitch, boolean fpv) {
        return fpv ? Mth.clamp(pitch, -85.0F, 85.0F) : Mth.clamp(pitch, 0.0F, 90.0F);
    }

    private static void syncViewFromMouse(Minecraft minecraft, Entity drone) {
        if (minecraft.player != null) {
            float yawDelta = Mth.wrapDegrees(minecraft.player.getYRot() - frozenPlayerYaw);
            float pitchDelta = minecraft.player.getXRot() - frozenPlayerPitch;
            if (drone instanceof TolokaEntity toloka) {
                previousCameraYaw = cameraYaw;
                if (Math.abs(yawDelta) > 0.001F || Math.abs(pitchDelta) > 0.001F) {
                    cameraYaw = Mth.wrapDegrees(cameraYaw + yawDelta);
                    targetCameraPitch = clampCameraPitch(targetCameraPitch + pitchDelta, true);
                    tolokaLookIdleTicks = 0;
                } else if (++tolokaLookIdleTicks > 10) {
                    cameraYaw = Mth.rotLerp(0.22F, cameraYaw, toloka.getYRot());
                    targetCameraPitch = Mth.lerp(0.20F, targetCameraPitch, 0.0F);
                }
                controlYaw = cameraYaw;
                previousCameraPitch = cameraPitch;
                cameraPitch = Mth.lerp(0.62F, cameraPitch, targetCameraPitch);
                if (Math.abs(cameraPitch - targetCameraPitch) < 0.035F) {
                    cameraPitch = targetCameraPitch;
                }
                resetPlayerView(minecraft);
                return;
            }
            boolean canTurn = !(drone instanceof VampireDroneEntity vampire) || !vampire.isParkedOnGround();
            if (canTurn && Math.abs(yawDelta) > 0.001F) {
                controlYaw = Mth.wrapDegrees(controlYaw + yawDelta);
            }
            if (Math.abs(pitchDelta) > 0.001F) {
                targetCameraPitch = clampCameraPitch(targetCameraPitch + pitchDelta, drone instanceof FpvDroneEntity);
            }
        }
        previousCameraPitch = cameraPitch;
        float pitchInputResponse = drone instanceof FpvDroneEntity ? 0.90F : 0.62F;
        cameraPitch = Mth.lerp(pitchInputResponse, cameraPitch, targetCameraPitch);
        if (Math.abs(cameraPitch - targetCameraPitch) < 0.035F) {
            cameraPitch = targetCameraPitch;
        }
        resetPlayerView(minecraft);
    }

    private static void advanceCameraYaw(Entity drone) {
        if (drone instanceof TolokaEntity) {
            return;
        }
        if (drone instanceof FpvDroneEntity fpv) {
            previousCameraYaw = cameraYaw;
            cameraYaw = fpv.getClientViewYaw(1.0F);
            return;
        }
        previousCameraYaw = cameraYaw;
        if (drone instanceof VampireDroneEntity vampire && vampire.isParkedOnGround()) {
            cameraYaw = vampire.getYRot();
            controlYaw = cameraYaw;
        } else {
            cameraYaw = controlYaw;
        }
        drone.yRotO = previousCameraYaw;
        drone.setYRot(cameraYaw);
    }

    private static float getRenderCameraYaw(float partialTick) {
        return cameraYaw;
    }

    private static void forceDroneCamera(Minecraft minecraft) {
        if (minecraft.options.getCameraType() != CameraType.FIRST_PERSON) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        while (minecraft.options.keyTogglePerspective.consumeClick()) {
            // Drain queued F5 clicks so vanilla cannot leave the drone camera in third person.
        }
        minecraft.options.keyTogglePerspective.setDown(false);
        if (cameraProxy != null && minecraft.getCameraEntity() != cameraProxy) {
            minecraft.setCameraEntity(cameraProxy);
            if (minecraft.screen == null) {
                minecraft.mouseHandler.grabMouse();
            }
        }
    }

    private static void drainInteractionInputs(Minecraft minecraft) {
        drainStopInput();
        while (minecraft.options.keyUse.consumeClick()) {
            // Ignore the pairing click after the drone camera takes over.
        }
        while (minecraft.options.keyAttack.consumeClick()) {
            // Prevent a queued attack from dropping a bomb on the first control tick.
        }
        minecraft.options.keyUse.setDown(false);
        minecraft.options.keyAttack.setDown(false);
        drainBlockedGameplayInputs(minecraft);
        freezeHotbarSelection(minecraft);
    }

    private static void drainStopInput() {
        while (STOP_CONTROL.consumeClick()) {
            // Prevent a queued stop-control key press from closing the next pairing attempt.
        }
        STOP_CONTROL.setDown(false);
    }

    private static boolean isBlockedGameplayKey(Minecraft minecraft, int key, int scanCode) {
        if (minecraft.options.keyDrop.matches(key, scanCode)
                || minecraft.options.keySwapOffhand.matches(key, scanCode)
                || minecraft.options.keyInventory.matches(key, scanCode)
                || minecraft.options.keyPickItem.matches(key, scanCode)
                || minecraft.options.keyAttack.matches(key, scanCode)
                || minecraft.options.keyUse.matches(key, scanCode)) {
            return true;
        }

        for (KeyMapping hotbarKey : minecraft.options.keyHotbarSlots) {
            if (hotbarKey.matches(key, scanCode)) {
                return true;
            }
        }
        return false;
    }

    private static void drainBlockedGameplayInputs(Minecraft minecraft) {
        drainKey(minecraft.options.keyDrop);
        drainKey(minecraft.options.keySwapOffhand);
        drainKey(minecraft.options.keyInventory);
        drainKey(minecraft.options.keyPickItem);
        for (KeyMapping hotbarKey : minecraft.options.keyHotbarSlots) {
            drainKey(hotbarKey);
        }
    }

    private static void drainKey(KeyMapping keyMapping) {
        while (keyMapping.consumeClick()) {
            // Drain queued vanilla gameplay actions while the drone owns the controls.
        }
        keyMapping.setDown(false);
    }

    private static void cancelIfPossible(InputEvent event) {
        if (event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    private static void alignCameraToDrone(Entity drone) {
        if (drone instanceof FpvDroneEntity fpv) {
            fpvControl = true;
            cameraPitch = fpv.getCameraPitch();
            targetCameraPitch = cameraPitch;
        }
        tolokaControl = drone instanceof TolokaEntity;
        if (drone instanceof TolokaEntity toloka) {
            cameraPitch = toloka.getCameraPitch();
            targetCameraPitch = cameraPitch;
            tolokaLookIdleTicks = 0;
        }
        controlYaw = drone.getYRot();
        cameraYaw = controlYaw;
        previousCameraYaw = controlYaw;
        previousCameraPitch = cameraPitch;
        hudYaw = controlYaw;
        hudBodyPitch = getBodyPitch(drone);
        hudBodyRoll = getBodyRoll(drone);
        lastKnownHealth = getDroneHealth(drone);
    }

    private static void resetPlayerView(Minecraft minecraft) {
        if (minecraft.player == null) {
            return;
        }

        minecraft.player.setYRot(frozenPlayerYaw);
        minecraft.player.setXRot(frozenPlayerPitch);
        minecraft.player.yRotO = frozenPlayerYaw;
        minecraft.player.xRotO = frozenPlayerPitch;
        minecraft.player.yHeadRot = frozenPlayerYaw;
        minecraft.player.yHeadRotO = frozenPlayerYaw;
        minecraft.player.yBodyRot = frozenPlayerYaw;
        minecraft.player.yBodyRotO = frozenPlayerYaw;
    }

    private static void freezeLocalPlayerTransform(Minecraft minecraft) {
        if (minecraft.player == null || !frozenPlayerPositionSet) {
            return;
        }

        minecraft.player.setPos(frozenPlayerX, frozenPlayerY, frozenPlayerZ);
        minecraft.player.xo = frozenPlayerX;
        minecraft.player.yo = frozenPlayerY;
        minecraft.player.zo = frozenPlayerZ;
        minecraft.player.xOld = frozenPlayerX;
        minecraft.player.yOld = frozenPlayerY;
        minecraft.player.zOld = frozenPlayerZ;
        minecraft.player.setDeltaMovement(Vec3.ZERO);
        minecraft.player.walkDist = 0.0F;
        minecraft.player.walkDistO = 0.0F;
        minecraft.player.walkAnimation.setSpeed(0.0F);
        minecraft.player.walkAnimation.update(0.0F, 1.0F);
        // Do not write movement flags unconditionally every client tick. In particular,
        // stopFallFlying() updates synced entity flags and makes LocalPlayer recreate the vanilla
        // ElytraOnPlayerSoundInstance even when the player was never gliding. That previously
        // produced roughly twenty new looping sound instances per second during drone control.
        if (minecraft.player.isSprinting()) {
            minecraft.player.setSprinting(false);
        }
        if (minecraft.player.isShiftKeyDown()) {
            minecraft.player.setShiftKeyDown(false);
        }
        if (minecraft.player.isSwimming()) {
            minecraft.player.setSwimming(false);
        }
        if (minecraft.player.isFallFlying()) {
            minecraft.player.stopFallFlying();
        }
        if (minecraft.player.getPose() != Pose.STANDING) {
            minecraft.player.setPose(Pose.STANDING);
            minecraft.player.refreshDimensions();
        }
    }

    private static void stabilizeLocalPlayer(Minecraft minecraft) {
        if (minecraft.player == null) {
            return;
        }

        minecraft.player.setDeltaMovement(Vec3.ZERO);
        if (minecraft.player.isSprinting()) {
            minecraft.player.setSprinting(false);
        }
        if (minecraft.player.isShiftKeyDown()) {
            minecraft.player.setShiftKeyDown(false);
        }
        if (minecraft.player.isSwimming()) {
            minecraft.player.setSwimming(false);
        }
        if (minecraft.player.isFallFlying()) {
            minecraft.player.stopFallFlying();
        }
        minecraft.player.stopUsingItem();
        freezeLocalPlayerTransform(minecraft);
        if (minecraft.player.input != null) {
            minecraft.player.input.leftImpulse = 0.0F;
            minecraft.player.input.forwardImpulse = 0.0F;
            minecraft.player.input.up = false;
            minecraft.player.input.down = false;
            minecraft.player.input.left = false;
            minecraft.player.input.right = false;
            minecraft.player.input.jumping = false;
            minecraft.player.input.shiftKeyDown = false;
        }
    }

    private static void freezeHotbarSelection(Minecraft minecraft) {
        if (minecraft.player == null || frozenHotbarSlot < 0) {
            return;
        }
        minecraft.player.getInventory().selected = frozenHotbarSlot;
    }

    private static void updateDamageFlash(Entity drone) {
        float health = getDroneHealth(drone);
        if (lastKnownHealth >= 0.0F && health < lastKnownHealth) {
            damageFlashTicks = 10;
        } else if (damageFlashTicks > 0) {
            damageFlashTicks--;
        }
        lastKnownHealth = health;
    }

    private static void updateHudSmoothing(VampireDroneEntity drone, int forward, int strafe, int vertical) {
        boolean parked = drone.isParkedOnGround();
        int effectiveForward = parked ? 0 : forward;
        int effectiveStrafe = parked ? 0 : strafe;
        int effectiveVertical = parked ? Math.max(vertical, 0) : vertical;
        float wantedPitch = Mth.clamp(-effectiveForward * 14.0F - effectiveVertical * 4.0F, -20.0F, 20.0F);
        float wantedRoll = Mth.clamp(effectiveStrafe * 16.0F, -22.0F, 22.0F);
        hudYaw = Mth.rotLerp(0.62F, hudYaw, cameraYaw);
        hudBodyPitch = Mth.lerp(0.42F, hudBodyPitch, wantedPitch);
        hudBodyRoll = Mth.lerp(0.42F, hudBodyRoll, wantedRoll);

        if (Math.abs(hudBodyPitch - drone.getBodyPitch()) > 28.0F) {
            hudBodyPitch = drone.getBodyPitch();
        }
        if (Math.abs(hudBodyRoll - drone.getBodyRoll()) > 30.0F) {
            hudBodyRoll = drone.getBodyRoll();
        }
    }

    private static void updateFpvHudSmoothing(FpvDroneEntity fpv) {
        hudYaw = Mth.rotLerp(0.72F, hudYaw, cameraYaw);
        hudBodyPitch = Mth.lerp(0.52F, hudBodyPitch, fpv.getClientViewPitch(1.0F));
        hudBodyRoll = Mth.lerp(0.52F, hudBodyRoll, fpv.getBodyRoll());
    }

    private static void updateTolokaHudSmoothing(TolokaEntity toloka) {
        hudYaw = Mth.rotLerp(0.72F, hudYaw, cameraYaw);
        hudBodyPitch = Mth.lerp(0.45F, hudBodyPitch, toloka.getBodyPitch());
        hudBodyRoll = Mth.lerp(0.45F, hudBodyRoll, toloka.getBodyRoll());
    }

    private static void requestStopIfParked(VampireDroneEntity drone) {
        if (drone.isParkedOnGround()) {
            ModNetworking.sendStopRequest(activeDroneId);
        }
    }

    /**
     * A single client-only proxy owns the camera for every remote vehicle.
     * This mirrors the MiG flight camera lifecycle: the controlled entity is
     * never installed as Minecraft.cameraEntity, and mouse look only changes
     * render angles. The proxy is not added to ClientLevel, so it cannot tick,
     * collide, emit ambient sounds, or retain a second world identity.
     */
    private static void ensureCameraProxy(Minecraft minecraft, Entity drone, boolean snap) {
        if (minecraft.level == null) {
            return;
        }
        if (cameraProxy == null || cameraProxy.level() != minecraft.level) {
            cameraProxy = new ArmorStand(minecraft.level, drone.getX(), drone.getY(), drone.getZ());
            cameraProxy.setInvisible(true);
            cameraProxy.setNoGravity(true);
            snap = true;
        }
        updateCameraProxy(drone, snap);
    }

    private static void updateCameraProxy(Entity drone, boolean snap) {
        if (cameraProxy == null) {
            return;
        }

        double wantedX = drone.getX();
        double wantedY = getCameraMountY(drone) - cameraProxy.getEyeHeight();
        double wantedZ = drone.getZ();
        double oldX = snap ? wantedX : cameraProxy.getX();
        double oldY = snap ? wantedY : cameraProxy.getY();
        double oldZ = snap ? wantedZ : cameraProxy.getZ();
        float oldYaw = snap ? cameraYaw : cameraProxy.getYRot();
        float oldPitch = snap ? cameraPitch : cameraProxy.getXRot();

        cameraProxy.setPos(wantedX, wantedY, wantedZ);
        cameraProxy.xo = oldX;
        cameraProxy.yo = oldY;
        cameraProxy.zo = oldZ;
        cameraProxy.xOld = oldX;
        cameraProxy.yOld = oldY;
        cameraProxy.zOld = oldZ;
        cameraProxy.setYRot(cameraYaw);
        cameraProxy.setXRot(cameraPitch);
        cameraProxy.yHeadRot = cameraYaw;
        cameraProxy.yHeadRotO = oldYaw;
        cameraProxy.yBodyRot = cameraYaw;
        cameraProxy.yBodyRotO = oldYaw;
        cameraProxy.yRotO = oldYaw;
        cameraProxy.xRotO = oldPitch;
    }

    private static double getCameraMountY(Entity drone) {
        if (drone instanceof TolokaEntity) {
            return drone.getY() + TolokaEntity.CAMERA_HEIGHT_FROM_BASE;
        }
        // Preserve the exact eye/camera height formerly supplied by using the
        // drone entity itself as the camera, without retaining its lifecycle.
        return drone.getEyeY();
    }

    private static void applyVampireClientControl(Minecraft minecraft, VampireDroneEntity drone, int forward, int strafe, int vertical) {
        drone.applyClientControlInput(forward, strafe, vertical, controlYaw, cameraPitch);
    }

    private static void sendControlInputIfNeeded(int forward, int strafe, int vertical) {
        boolean changed = forward != lastSentForward
                || strafe != lastSentStrafe
                || vertical != lastSentVertical
                || Math.abs(Mth.wrapDegrees(controlYaw - lastSentYaw)) > CONTROL_PACKET_ROTATION_EPSILON
                || Math.abs(cameraPitch - lastSentPitch) > CONTROL_PACKET_ROTATION_EPSILON;

        if (!changed && controlPacketKeepaliveTicks > 0) {
            controlPacketKeepaliveTicks--;
            return;
        }

        ModNetworking.sendControlInput(new ControlInputPacket(
                activeDroneId,
                forward,
                strafe,
                vertical,
                controlYaw,
                cameraPitch));
        lastSentForward = forward;
        lastSentStrafe = strafe;
        lastSentVertical = vertical;
        lastSentYaw = controlYaw;
        lastSentPitch = cameraPitch;
        controlPacketKeepaliveTicks = CONTROL_PACKET_KEEPALIVE_TICKS;
    }

    private static void resetControlPacketState() {
        controlPacketKeepaliveTicks = 0;
        lastSentForward = Integer.MIN_VALUE;
        lastSentStrafe = Integer.MIN_VALUE;
        lastSentVertical = Integer.MIN_VALUE;
        lastSentYaw = Float.NaN;
        lastSentPitch = Float.NaN;
    }

    private static void stopLocal(boolean destroyed) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean wasFpv = fpvControl;
        if (tolokaDetonationHeld && activeDroneId >= 0) {
            ModNetworking.sendTolokaDetonation(activeDroneId, false);
        }
        drainInteractionInputs(minecraft);
        if (minecraft.getCameraEntity() == cameraProxy) {
            minecraft.setCameraEntity(previousCameraEntity != null ? previousCameraEntity : minecraft.player);
        }
        if (previousCameraType != null) {
            minecraft.options.setCameraType(previousCameraType);
        }
        if (minecraft.player != null && previousHotbarSlot >= 0) {
            minecraft.player.getInventory().selected = previousHotbarSlot;
        }
        resetPlayerView(minecraft);
        restoreHudLayer(minecraft);
        if (destroyed && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable(wasFpv
                    ? "message.deathwithwings.fpv_signal_lost"
                    : "message.deathwithwings.drone_signal_lost").withStyle(ChatFormatting.RED), true);
        }
        activeDroneId = -1;
        droneLookupGraceTicks = 0;
        startupInputLockTicks = 0;
        resetControlPacketState();
        previousCameraEntity = null;
        cameraProxy = null;
        previousCameraType = null;
        frozenHotbarSlot = -1;
        previousHotbarSlot = -1;
        frozenPlayerPositionSet = false;
        cameraYaw = 0.0F;
        previousCameraYaw = 0.0F;
        previousCameraPitch = 20.0F;
        hudBodyPitch = 0.0F;
        hudBodyRoll = 0.0F;
        lastKnownHealth = -1.0F;
        targetName = "";
        damageFlashTicks = 0;
        fpvControl = false;
        tolokaControl = false;
        tolokaDetonationHeld = false;
        tolokaLookIdleTicks = 0;
        blankBombSelected = false;
        screenOpenedDuringControl = false;
    }

    private static float getBodyPitch(Entity entity) {
        if (entity instanceof VampireDroneEntity drone) {
            return drone.getBodyPitch();
        }
        if (entity instanceof FpvDroneEntity fpv) {
            return fpv.getBodyPitch();
        }
        if (entity instanceof TolokaEntity toloka) {
            return toloka.getBodyPitch();
        }
        return 0.0F;
    }

    private static float getBodyRoll(Entity entity) {
        if (entity instanceof VampireDroneEntity drone) {
            return drone.getBodyRoll();
        }
        if (entity instanceof FpvDroneEntity fpv) {
            return fpv.getBodyRoll();
        }
        if (entity instanceof TolokaEntity toloka) {
            return toloka.getBodyRoll();
        }
        return 0.0F;
    }

    private static float getDroneHealth(Entity entity) {
        if (entity instanceof VampireDroneEntity drone) {
            return drone.getDroneHealth();
        }
        if (entity instanceof FpvDroneEntity fpv) {
            return fpv.getDroneHealth();
        }
        if (entity instanceof TolokaEntity toloka) {
            return toloka.getDroneHealth();
        }
        return -1.0F;
    }

    private static void installHudLayer(Minecraft minecraft) {
        if (hudInstalled) {
            return;
        }

        try {
            Field field = findGuiLayersField();
            savedLayers = (LayeredDraw) field.get(minecraft.gui);
            field.set(minecraft.gui, new LayeredDraw()
                    .add(savedLayers, () -> !isControlling() || Minecraft.getInstance().screen != null)
                    .add(DroneHudOverlay::render));
            hudInstalled = true;
        } catch (ReflectiveOperationException ex) {
            DeathWithWingsMod.LOGGER.warn("Unable to replace vanilla HUD layers for Vampire drone view", ex);
        }
    }

    private static void restoreHudLayer(Minecraft minecraft) {
        if (!hudInstalled || savedLayers == null) {
            return;
        }

        try {
            findGuiLayersField().set(minecraft.gui, savedLayers);
        } catch (ReflectiveOperationException ex) {
            DeathWithWingsMod.LOGGER.warn("Unable to restore vanilla HUD layers after Vampire drone control", ex);
        } finally {
            hudInstalled = false;
            savedLayers = null;
        }
    }

    private static Field findGuiLayersField() throws NoSuchFieldException {
        if (guiLayersField != null) {
            return guiLayersField;
        }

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
