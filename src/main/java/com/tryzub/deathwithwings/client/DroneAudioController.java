package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = DeathWithWingsMod.MODID, value = Dist.CLIENT)
public final class DroneAudioController {
    /** Pause noise was traced to repeated vanilla elytra sound creation, not these loops. */
    private static final boolean PROPELLER_AUDIO_ENABLED = true;
    private static final double AUDIBLE_RANGE = 32.0D;
    private static final Map<Integer, DroneFlightSoundInstance> ACTIVE_SOUNDS = new HashMap<>();
    private static final Map<Integer, TolokaEngineSoundInstance> ACTIVE_TOLOKA_SOUNDS = new HashMap<>();
    private static boolean suspended;

    private DroneAudioController() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!PROPELLER_AUDIO_ENABLED) {
            if (!suspended || !ACTIVE_SOUNDS.isEmpty() || !ACTIVE_TOLOKA_SOUNDS.isEmpty()) {
                stopAll();
                suspended = true;
            }
            return;
        }
        if (minecraft.level == null || minecraft.player == null
                || minecraft.screen != null || minecraft.isPaused()) {
            if (!suspended) {
                stopAll();
                suspended = true;
            }
            return;
        }
        suspended = false;
        Set<Integer> seen = new HashSet<>();
        Set<Integer> seenToloka = new HashSet<>();
        Entity listener = minecraft.getCameraEntity() != null ? minecraft.getCameraEntity() : minecraft.player;
        AABB range = listener.getBoundingBox().inflate(AUDIBLE_RANGE);
        for (VampireDroneEntity drone : minecraft.level.getEntitiesOfClass(VampireDroneEntity.class, range)) {
            trackDrone(minecraft, seen, drone);
        }
        for (FpvDroneEntity fpv : minecraft.level.getEntitiesOfClass(FpvDroneEntity.class, range)) {
            trackDrone(minecraft, seen, fpv);
        }

        Entity activeDrone = ClientDroneController.getActiveEntity();
        if (activeDrone != null) {
            if (activeDrone instanceof TolokaEntity toloka) {
                trackToloka(minecraft, seenToloka, toloka);
            } else {
                trackDrone(minecraft, seen, activeDrone);
            }
        }

        stopMissing(seen);
        stopMissingToloka(minecraft, seenToloka);
    }

    private static boolean shouldPlay(Entity drone) {
        return !drone.isRemoved()
                && (!(drone instanceof VampireDroneEntity vampire) || !vampire.isWaterDisabled());
    }

    private static void trackDrone(Minecraft minecraft, Set<Integer> seen, Entity drone) {
        if (!shouldPlay(drone)) {
            return;
        }

        int id = drone.getId();
        seen.add(id);
        if (!ACTIVE_SOUNDS.containsKey(id)) {
            DroneFlightSoundInstance sound = new DroneFlightSoundInstance(drone);
            ACTIVE_SOUNDS.put(id, sound);
            minecraft.getSoundManager().play(sound);
        }
    }

    private static void stopMissing(Set<Integer> seen) {
        Iterator<Map.Entry<Integer, DroneFlightSoundInstance>> iterator = ACTIVE_SOUNDS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, DroneFlightSoundInstance> entry = iterator.next();
            if (!seen.contains(entry.getKey())) {
                entry.getValue().stopSound();
                iterator.remove();
            }
        }
    }

    private static void trackToloka(Minecraft minecraft, Set<Integer> seen, TolokaEntity drone) {
        if (!shouldPlay(drone)) {
            return;
        }

        int id = drone.getId();
        seen.add(id);
        TolokaEngineSoundInstance current = ACTIVE_TOLOKA_SOUNDS.get(id);
        if (current != null && !current.matchesEnvironment()) {
            minecraft.getSoundManager().stop(current);
            current.stopSound();
            ACTIVE_TOLOKA_SOUNDS.remove(id);
            current = null;
        }
        if (current == null) {
            TolokaEngineSoundInstance sound = new TolokaEngineSoundInstance(
                    drone, TolokaEngineSoundInstance.Profile.forDrone(drone));
            ACTIVE_TOLOKA_SOUNDS.put(id, sound);
            minecraft.getSoundManager().play(sound);
        }
    }

    private static void stopMissingToloka(Minecraft minecraft, Set<Integer> seen) {
        Iterator<Map.Entry<Integer, TolokaEngineSoundInstance>> iterator =
                ACTIVE_TOLOKA_SOUNDS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, TolokaEngineSoundInstance> entry = iterator.next();
            if (!seen.contains(entry.getKey())) {
                minecraft.getSoundManager().stop(entry.getValue());
                entry.getValue().stopSound();
                iterator.remove();
            }
        }
    }

    private static void stopAll() {
        Minecraft minecraft = Minecraft.getInstance();
        for (DroneFlightSoundInstance sound : ACTIVE_SOUNDS.values()) {
            minecraft.getSoundManager().stop(sound);
            sound.stopSound();
        }
        ACTIVE_SOUNDS.clear();
        for (TolokaEngineSoundInstance sound : ACTIVE_TOLOKA_SOUNDS.values()) {
            minecraft.getSoundManager().stop(sound);
            sound.stopSound();
        }
        ACTIVE_TOLOKA_SOUNDS.clear();
        // Also stop by event id so an instance orphaned during a pause/audio-thread boundary
        // cannot survive after its Java-side tracking entry has already been cleared.
        minecraft.getSoundManager().stop(ModSounds.TOLOKA_SURFACE_ENGINE.getId(), net.minecraft.sounds.SoundSource.NEUTRAL);
        minecraft.getSoundManager().stop(ModSounds.TOLOKA_ENGINE.getId(), net.minecraft.sounds.SoundSource.NEUTRAL);
        minecraft.getSoundManager().stop(ModSounds.LAVA_TOLOKA_ENGINE.getId(), net.minecraft.sounds.SoundSource.NEUTRAL);
    }
}
