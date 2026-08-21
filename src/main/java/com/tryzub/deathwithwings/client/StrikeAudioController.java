package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(
        modid = DeathWithWingsMod.MODID,
        value = Dist.CLIENT)
public final class StrikeAudioController {
    private static final double TRACKING_RANGE = 384.0D;
    private static final double ARTILLERY_AUDIBLE_RADIUS = 88.0D;
    private static final double MISSILE_AUDIBLE_RADIUS = 144.0D;
    private static final int TYPE_ARTILLERY = 0;
    private static final int TYPE_MISSILE = 1;
    private static final int TYPE_ROCKET = 2;
    private static final float MISSILE_FLIGHT_VOLUME = 0.8F;
    private static final float ARTILLERY_FLIGHT_VOLUME = 0.05F;
    private static final Map<Integer, SoundBundle> ACTIVE =
            new HashMap<>();
    private static boolean suspended;

    private StrikeAudioController() {
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || minecraft.screen != null || minecraft.isPaused()) {
            if (!suspended) {
                stopAll();
                suspended = true;
            }
            return;
        }
        suspended = false;

        Entity listener = minecraft.getCameraEntity() != null
                ? minecraft.getCameraEntity()
                : minecraft.player;
        AABB range = listener.getBoundingBox().inflate(TRACKING_RANGE);
        Set<Integer> seen = new HashSet<>();
        for (DroneBombEntity bomb : minecraft.level.getEntitiesOfClass(
                DroneBombEntity.class,
                range,
                bomb -> !bomb.isBlank())) {
            seen.add(bomb.getId());
            track(minecraft, bomb);
        }
        stopMissing(seen);
    }

    private static void track(
            Minecraft minecraft,
            DroneBombEntity bomb) {
        SoundBundle current = ACTIVE.get(bomb.getId());
        int flightType = bomb.isMissile()
                ? TYPE_MISSILE
                : bomb.isRocket()
                ? TYPE_ROCKET
                : TYPE_ARTILLERY;
        if (current != null && current.flightType == flightType) {
            return;
        }
        Entity listener = minecraft.getCameraEntity() != null
                ? minecraft.getCameraEntity()
                : minecraft.player;
        double audibleRadius = bomb.isMissile() || bomb.isRocket()
                ? MISSILE_AUDIBLE_RADIUS
                : ARTILLERY_AUDIBLE_RADIUS;
        if (current == null
                && listener.distanceToSqr(bomb) > audibleRadius * audibleRadius) {
            return;
        }
        if (current != null) {
            current.stop();
        }

        List<StrikeFlightSoundInstance> sounds = new ArrayList<>();
        float missileVolume = MISSILE_FLIGHT_VOLUME;
        if (bomb.isMissile()) {
            sounds.add(new StrikeFlightSoundInstance(
                    bomb,
                    ModSounds.MISSILE_ENGINE.get(),
                    missileVolume,
                    0.86F,
                    MISSILE_AUDIBLE_RADIUS));
            sounds.add(new StrikeFlightSoundInstance(
                    bomb,
                    ModSounds.MISSILE_BURN.get(),
                    missileVolume * 0.697F,
                    0.92F,
                    MISSILE_AUDIBLE_RADIUS));
        } else if (bomb.isRocket()) {
            sounds.add(new StrikeFlightSoundInstance(
                    bomb,
                    ModSounds.ROCKET_ENGINE.get(),
                    missileVolume,
                    0.86F,
                    MISSILE_AUDIBLE_RADIUS));
            sounds.add(new StrikeFlightSoundInstance(
                    bomb,
                    ModSounds.MISSILE_BURN.get(),
                    missileVolume * 0.697F,
                    0.92F,
                    MISSILE_AUDIBLE_RADIUS));
        } else {
            sounds.add(new StrikeFlightSoundInstance(
                    bomb,
                    ModSounds.BOMB_WHISTLE.get(),
                    ARTILLERY_FLIGHT_VOLUME,
                    1.0F,
                    ARTILLERY_AUDIBLE_RADIUS));
        }
        SoundBundle replacement =
                new SoundBundle(flightType, sounds);
        ACTIVE.put(bomb.getId(), replacement);
        for (StrikeFlightSoundInstance sound : sounds) {
            minecraft.getSoundManager().play(sound);
        }
    }

    private static void stopMissing(Set<Integer> seen) {
        Iterator<Map.Entry<Integer, SoundBundle>> iterator =
                ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, SoundBundle> entry = iterator.next();
            if (!seen.contains(entry.getKey())) {
                entry.getValue().stop();
                iterator.remove();
            }
        }
    }

    private static void stopAll() {
        for (SoundBundle bundle : ACTIVE.values()) {
            bundle.stop();
        }
        ACTIVE.clear();
    }

    static void clearTrackingAfterGlobalSoundStop() {
        ACTIVE.clear();
        suspended = true;
    }

    private record SoundBundle(
            int flightType,
            List<StrikeFlightSoundInstance> sounds) {
        private void stop() {
            for (StrikeFlightSoundInstance sound : sounds) {
                sound.stopSound();
            }
        }
    }
}
