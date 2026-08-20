package cn.tryzub.mig29.client;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.entity.Mig29Entity;
import cn.tryzub.mig29.network.FlightInputPacket;
import cn.tryzub.mig29.network.ModNetwork;
import cn.tryzub.mig29.registry.ModEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClientEvents {
    private static final Set<Integer> TARGET_HISTORY = new HashSet<>();
    private static int targetingPlaneId = -1;
    private static int retainedTargetId = -1;
    private static boolean targetingViewActive;
    private static boolean tabWasDown;

    @net.neoforged.fml.common.EventBusSubscriber(modid = Mig29Mod.HOST_MOD_ID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.MIG29.get(), Mig29Renderer::new);
            event.registerEntityRenderer(ModEntities.MISSILE.get(), MissileRenderer::new);
        }
        @SubscribeEvent public static void keyMappings(RegisterKeyMappingsEvent event) {
            Mig29KeyMappings.register(event);
        }
    }

    @net.neoforged.fml.common.EventBusSubscriber(modid = Mig29Mod.HOST_MOD_ID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent public static void clientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof Mig29Entity plane) {
                beginTargetingSession(plane);
                if (mc.screen != null) {
                    targetingViewActive = false;
                    tabWasDown = isTabDown(mc);
                    boolean impact = plane.consumeClientHighSpeedBlockImpact();
                    boolean unsafeLanding = plane.consumeClientUnsafeLandingAttitude();
                    plane.acceptPilotInput(0, -1, plane.onGround(), impact, unsafeLanding);
                    sendFlightInput(plane, 0, -1, impact, unsafeLanding);
                    return;
                }
                int controls = 0;
                boolean tabDown = isTabDown(mc);
                boolean cycleTarget = tabDown && !tabWasDown;
                tabWasDown = tabDown;
                if (Mig29KeyMappings.TOGGLE_ENGINE.isDown()) controls |= Mig29Entity.ENGINE;
                if (plane.isEngineRunning()) {
                    long window = mc.getWindow().getWindow();
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W)) controls |= Mig29Entity.FORWARD;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S)) controls |= Mig29Entity.BACK;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A)) controls |= Mig29Entity.LEFT;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D)) controls |= Mig29Entity.RIGHT;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_KP_5)) controls |= Mig29Entity.PITCH_UP;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_KP_8)) controls |= Mig29Entity.PITCH_DOWN;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_KP_4)) controls |= Mig29Entity.ROLL_LEFT;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_KP_6)) controls |= Mig29Entity.ROLL_RIGHT;
                    if (Mig29KeyMappings.TOGGLE_GEAR.isDown()) controls |= Mig29Entity.GEAR;
                    if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_SPACE)) controls |= Mig29Entity.FIRE;
                }
                int target;
                if (plane.isEngineRunning()) {
                    target = updateTargeting(plane, cycleTarget);
                } else {
                    targetingViewActive = false;
                    retainedTargetId = -1;
                    TARGET_HISTORY.clear();
                    target = -1;
                }
                // Boat.setInput updates the locally controlled vehicle before
                // LocalPlayer sends its vanilla vehicle-position packet. Do
                // the same here so W/S changes the client root vehicle that is
                // actually rendered, while the custom packet carries flight
                // controls and targeting state to the server.
                boolean impact = plane.consumeClientHighSpeedBlockImpact();
                boolean unsafeLanding = plane.consumeClientUnsafeLandingAttitude();
                plane.acceptPilotInput(controls, target, plane.onGround(), impact, unsafeLanding);
                sendFlightInput(plane, controls, target, impact, unsafeLanding);
            } else {
                resetTargetingSession();
            }
        }
    }

    private static void sendFlightInput(Mig29Entity plane, int controls, int target,
                                        boolean impact, boolean unsafeLanding) {
        Quaternionf q = plane.getOrientation();
        ModNetwork.sendInput(new FlightInputPacket(
                plane.getId(), controls, target, plane.onGround(), impact, unsafeLanding,
                plane.getX(), plane.getY(), plane.getZ(),
                q.x, q.y, q.z, q.w,
                plane.getSpeed(), plane.getThrottle(),
                plane.getRudder(), plane.getStabilator(), plane.getAileron(),
                plane.isAirborne(), plane.isStalled()));
    }

    public static boolean isTargetingViewActive(Mig29Entity plane) {
        return targetingViewActive && plane.getId() == targetingPlaneId;
    }

    private static void beginTargetingSession(Mig29Entity plane) {
        if (targetingPlaneId == plane.getId()) return;
        resetTargetingSession();
        targetingPlaneId = plane.getId();
    }

    private static void resetTargetingSession() {
        targetingPlaneId = -1;
        retainedTargetId = -1;
        targetingViewActive = false;
        tabWasDown = false;
        TARGET_HISTORY.clear();
    }

    private static boolean isTabDown(Minecraft minecraft) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_TAB);
    }

    private static int updateTargeting(Mig29Entity plane, boolean cycleRequested) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return -1;
        Vec3 aircraftCentre = new Vec3(plane.getX(), plane.getY() + Mig29Entity.ATTITUDE_PIVOT_Y, plane.getZ());
        if (!insideCameraViewport(mc, aircraftCentre, 1.12D)) {
            // Looking behind pauses targeting without forgetting the selected
            // target. Returning the aircraft to view reacquires it if it is
            // still a legal candidate.
            targetingViewActive = false;
            return -1;
        }
        targetingViewActive = true;

        List<LivingEntity> candidates = eligibleTargets(mc, plane);
        if (cycleRequested) return cycleTarget(candidates);

        for (LivingEntity candidate : candidates) {
            if (candidate.getId() == retainedTargetId) return retainedTargetId;
        }

        LivingEntity next = candidates.stream()
                .filter(candidate -> !TARGET_HISTORY.contains(candidate.getId()))
                .findFirst().orElse(candidates.isEmpty() ? null : candidates.getFirst());
        return selectTarget(next);
    }

    private static int cycleTarget(List<LivingEntity> candidates) {
        LivingEntity next = candidates.stream()
                .filter(candidate -> candidate.getId() != retainedTargetId)
                .filter(candidate -> !TARGET_HISTORY.contains(candidate.getId()))
                .findFirst().orElse(null);
        if (next == null && candidates.stream().anyMatch(candidate -> candidate.getId() != retainedTargetId)) {
            TARGET_HISTORY.clear();
            if (retainedTargetId >= 0) TARGET_HISTORY.add(retainedTargetId);
            next = candidates.stream()
                    .filter(candidate -> candidate.getId() != retainedTargetId)
                    .findFirst().orElse(null);
        }
        return next == null ? retainedTargetId : selectTarget(next);
    }

    private static int selectTarget(LivingEntity target) {
        retainedTargetId = target == null ? -1 : target.getId();
        if (retainedTargetId >= 0) TARGET_HISTORY.add(retainedTargetId);
        return retainedTargetId;
    }

    private static List<LivingEntity> eligibleTargets(Minecraft mc, Mig29Entity plane) {
        Vector3f nose = plane.getOrientation().transform(new Vector3f(0,0,-1)).normalize();
        List<LivingEntity> candidates = new ArrayList<>();
        for (LivingEntity target : mc.level.getEntitiesOfClass(LivingEntity.class, plane.getBoundingBox().inflate(128),
                e -> e instanceof Enemy && e.isAlive())) {
            if (!plane.isWithinMissileLockEnvelope(target)
                    || !insideCameraViewport(mc, target.getEyePosition(), 0.98D)
                    || !mc.player.hasLineOfSight(target)) continue;
            candidates.add(target);
        }
        candidates.sort(Comparator.comparingDouble(target -> targetScore(mc, plane, nose, target)));
        return candidates;
    }

    private static double targetScore(Minecraft mc, Mig29Entity plane, Vector3f nose, LivingEntity target) {
        Vec3 toTarget = target.getEyePosition().subtract(plane.position());
        Vec3 direction = toTarget.normalize();
        double noseDot = nose.x * direction.x + nose.y * direction.y + nose.z * direction.z;
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 fromCamera = target.getEyePosition().subtract(camera.getPosition()).normalize();
        var look = camera.getLookVector();
        double cameraDot = fromCamera.x * look.x + fromCamera.y * look.y + fromCamera.z * look.z;
        return (1.0D - cameraDot) * 500.0D + (1.0D - noseDot) * 250.0D + toTarget.length() * 0.02D;
    }

    private static boolean insideCameraViewport(Minecraft mc, Vec3 point, double margin) {
        var camera = mc.gameRenderer.getMainCamera();
        Vec3 relative = point.subtract(camera.getPosition());
        var look = camera.getLookVector();
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        double depth = relative.x * look.x + relative.y * look.y + relative.z * look.z;
        if (depth <= 0.05D) return false;
        double horizontal = relative.x * left.x + relative.y * left.y + relative.z * left.z;
        double vertical = relative.x * up.x + relative.y * up.y + relative.z * up.z;
        double tanHalfVerticalFov = Math.tan(Math.toRadians(mc.options.fov().get() * 0.5D));
        double aspect = (double)mc.getWindow().getGuiScaledWidth()
                / Math.max(1.0D, mc.getWindow().getGuiScaledHeight());
        return Math.abs(vertical / depth) <= tanHalfVerticalFov * margin
                && Math.abs(horizontal / depth) <= tanHalfVerticalFov * aspect * margin;
    }

    private ClientEvents() {}
}
