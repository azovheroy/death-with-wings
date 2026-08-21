package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.advancement.ModAdvancements;
import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class EconomyEvents {
    private EconomyEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModAdvancements.awardRoot(player);
            EconomyService.processAndSync(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ModAdvancements.awardRoot(player);
            ModAdvancements.checkInventory(player);
            EconomyService.processAndSync(player);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof InvaderEntity invader) || invader.isDeserter()) {
            return;
        }

        ServerPlayer creditedPlayer = null;
        Entity responsible = event.getSource().getEntity();
        if (responsible instanceof ServerPlayer player) {
            creditedPlayer = player;
        } else if (responsible instanceof FpvDroneEntity fpv) {
            creditedPlayer = fpv.getControllerForRewards();
        }
        if (creditedPlayer == null && event.getSource().getDirectEntity() instanceof FpvDroneEntity fpv) {
            creditedPlayer = fpv.getControllerForRewards();
        }
        if (creditedPlayer != null) {
            Entity direct = event.getSource().getDirectEntity();
            boolean strikeKill = direct instanceof DroneBombEntity bomb
                    && bomb.isArtillery();
            if (!strikeKill) {
                ModAdvancements.awardInvaderKill(creditedPlayer);
                ModAdvancements.recordInvaderDeath(
                        creditedPlayer,
                        direct,
                        responsible);
            }
            EconomyService.addInvaderPoint(creditedPlayer);
        }
    }
}
