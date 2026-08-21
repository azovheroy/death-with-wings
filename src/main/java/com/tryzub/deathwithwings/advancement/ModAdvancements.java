package com.tryzub.deathwithwings.advancement;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.DeserterEntity;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.item.RemoteControlHeadgear;
import com.tryzub.deathwithwings.world.InvaderSpawnUnlockData;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ModAdvancements {
    private static final String CRITERION = "done";
    private static final Map<Integer, Integer> BOMB_KILLS = new HashMap<>();
    private static final Map<Integer, Integer> FPV_KILLS = new HashMap<>();

    private ModAdvancements() {
    }

    public static void awardRoot(ServerPlayer player) {
        award(player, "root");
    }

    public static void checkInventory(ServerPlayer player) {
        if (hasRemoteControlHeadgear(player)) {
            InvaderSpawnUnlockData.get(player.server).unlock();
            award(player, "control_death");
        } else if (hasAdvancement(player, "control_death")) {
            // Migration path for worlds created before the spawn gate existed.
            InvaderSpawnUnlockData.get(player.server).unlock();
        }
        if (hasItem(player, ModItems.VAMPIRE.get())) {
            award(player, "heavy_bomber");
        }
        if (hasItem(player, ModItems.FPV.get())) {
            award(player, "death_scream");
        }
        if (hasItem(player, ModItems.TRYZUB.get())) {
            award(player, "glory_forever");
        }
    }

    public static void awardInvaderKill(ServerPlayer player) {
        award(player, "cargo_200");
    }

    public static void awardTurnToFreedom(ServerPlayer player) {
        award(player, "turn_to_freedom");
        checkFreedomLegion(player);
    }

    public static void checkFreedomLegion(ServerPlayer player) {
        if (player == null || player.server == null) {
            return;
        }
        UUID owner = player.getUUID();
        int living = 0;
        for (var level : player.server.getAllLevels()) {
            living += level.getEntitiesOfClass(
                    DeserterEntity.class,
                    player.getBoundingBox().inflate(4096.0D),
                    deserter -> deserter.isAlive() && deserter.isOwnedBy(owner)).size();
            if (living >= 10) {
                award(player, "freedom_legion");
                return;
            }
        }
    }

    public static void recordInvaderDeath(ServerPlayer player, Entity direct, Entity source) {
        if (player == null) {
            return;
        }
        if (direct instanceof DroneBombEntity bomb) {
            recordMultiKill(player, bomb.getId(), BOMB_KILLS, 2, "two_birds_one_stone");
        } else if (source instanceof DroneBombEntity bomb) {
            recordMultiKill(player, bomb.getId(), BOMB_KILLS, 2, "two_birds_one_stone");
        }

        if (direct instanceof FpvDroneEntity fpv) {
            recordMultiKill(player, fpv.getId(), FPV_KILLS, 4, "four_generations");
        } else if (source instanceof FpvDroneEntity fpv) {
            recordMultiKill(player, fpv.getId(), FPV_KILLS, 4, "four_generations");
        }
    }

    public static void awardTryzubRevival(ServerPlayer player) {
        award(player, "still_alive");
    }

    public static void awardSolidarity(ServerPlayer player) {
        award(player, "solidarity");
    }

    private static void recordMultiKill(
            ServerPlayer player,
            int entityId,
            Map<Integer, Integer> counts,
            int required,
            String advancement) {
        int next = counts.getOrDefault(entityId, 0) + 1;
        counts.put(entityId, next);
        if (next >= required) {
            award(player, advancement);
            counts.remove(entityId);
        }
    }

    private static void award(ServerPlayer player, String path) {
        MinecraftServer server = player.server;
        Advancement advancement = server.getAdvancements().getAdvancement(DeathWithWingsMod.id(path));
        if (advancement == null) {
            return;
        }
        player.getAdvancements().award(advancement, CRITERION);
    }

    private static boolean hasAdvancement(ServerPlayer player, String path) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(DeathWithWingsMod.id(path));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static boolean hasItem(ServerPlayer player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasRemoteControlHeadgear(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof RemoteControlHeadgear) {
                return true;
            }
        }
        return false;
    }
}
