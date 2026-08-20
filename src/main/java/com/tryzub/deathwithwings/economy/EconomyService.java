package com.tryzub.deathwithwings.economy;

import com.tryzub.deathwithwings.advancement.ModAdvancements;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class EconomyService {
    public static final int STRIKE_POINT_COST = 5;
    public static final int ROCKET_STRIKE_POINT_COST = 6;
    public static final int OFFER_VAMPIRE = 0;
    public static final int OFFER_BOMBS = 1;
    public static final int OFFER_FPV = 2;
    public static final int OFFER_REPAIR_KIT = 3;
    public static final int OFFER_BLANK_BOMB = 4;
    public static final int OFFER_BULLETS = 5;
    public static final int OFFER_INTERCOM = 6;
    public static final int OFFER_RECONNAISSANCE = 7;
    public static final int OFFER_MIG29_MISSILE = 8;
    public static final int OFFER_TOLOKA = 9;
    public static final int OFFER_REMOTE_CONTROL_VISOR = 10;
    public static final int RECONNAISSANCE_POINT_TENTHS_COST = 250;

    private EconomyService() {
    }

    public static void sync(ServerPlayer player) {
        EconomySnapshot snapshot = EconomySavedData.get(player.getServer()).snapshot(player);
        ModNetworking.sendEconomySnapshot(player, snapshot);
    }

    public static void addInvaderPoint(ServerPlayer player) {
        EconomySavedData.get(player.getServer()).addPoints(player, 1);
        player.displayClientMessage(Component.translatable("message.deathwithwings.point_gained", 1), true);
        sync(player);
    }

    public static void addPoints(ServerPlayer player, int amount) {
        EconomySavedData.get(player.getServer()).addPoints(player, amount);
        sync(player);
    }

    public static void addMoney(ServerPlayer player, long amount) {
        EconomySavedData.get(player.getServer()).addMoney(player, amount);
        sync(player);
    }

    public static boolean spendStrikePoints(ServerPlayer player) {
        return spendStrikePoints(player, STRIKE_POINT_COST);
    }

    public static boolean spendStrikePoints(ServerPlayer player, int pointCost) {
        int safeCost = Math.max(0, pointCost);
        EconomySavedData data = EconomySavedData.get(player.getServer());
        if (!data.spend(
                player,
                safeCost * 10,
                0L,
                true)) {
            player.displayClientMessage(
                    Component.translatable(
                            "message.deathwithwings.strike.insufficient_points",
                            safeCost),
                    true);
            sync(player);
            return false;
        }
        sync(player);
        return true;
    }

    public static void purchase(ServerPlayer player, int offerId, boolean usePoints) {
        if (offerId == OFFER_RECONNAISSANCE) {
            purchaseReconnaissance(player, usePoints);
            return;
        }
        Offer offer = Offer.fromId(offerId);
        if (offer == null) {
            return;
        }
        EconomySavedData data = EconomySavedData.get(player.getServer());
        if (!data.spend(player, offer.pointTenthsCost, offer.moneyCost, usePoints)) {
            player.displayClientMessage(Component.translatable(usePoints
                    ? "message.deathwithwings.insufficient_points"
                    : "message.deathwithwings.insufficient_money"), true);
            sync(player);
            return;
        }

        ItemStack stack = offer.createStack();
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false);
        }
        player.displayClientMessage(Component.translatable("message.deathwithwings.purchase_success"), true);
        sync(player);
    }

    public static boolean hasReconnaissanceAccess(ServerPlayer player) {
        return EconomySavedData.get(player.getServer()).isReconnaissanceUnlocked(player);
    }

    public static boolean requireReconnaissanceAccess(ServerPlayer player) {
        if (hasReconnaissanceAccess(player)) {
            return true;
        }
        player.displayClientMessage(
                Component.translatable("message.deathwithwings.reconnaissance.required"), true);
        sync(player);
        return false;
    }

    private static void purchaseReconnaissance(ServerPlayer player, boolean usePoints) {
        EconomySavedData data = EconomySavedData.get(player.getServer());
        if (!usePoints) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.reconnaissance.points_only"), true);
        } else if (data.isReconnaissanceUnlocked(player)) {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.reconnaissance.already_unlocked"), true);
        } else if (!data.unlockReconnaissance(player, RECONNAISSANCE_POINT_TENTHS_COST)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.insufficient_points"), true);
        } else {
            player.displayClientMessage(
                    Component.translatable("message.deathwithwings.reconnaissance.unlocked"), true);
        }
        sync(player);
    }

    public static void cancelFundraiser(ServerPlayer player) {
        EconomySavedData data = EconomySavedData.get(player.getServer());
        if (!data.cancelFundraiser(player)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.fundraiser_cancel_rejected"), true);
        } else {
            player.displayClientMessage(Component.translatable("message.deathwithwings.fundraiser_cancelled"), true);
        }
        sync(player);
    }

    public static void startFundraiser(ServerPlayer player, long amount) {
        EconomySavedData data = EconomySavedData.get(player.getServer());
        if (!data.startFundraiser(player, amount)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.fundraiser_rejected"), true);
        } else {
            player.displayClientMessage(Component.translatable("message.deathwithwings.fundraiser_started"), true);
        }
        sync(player);
    }

    public static void processAndSync(ServerPlayer player) {
        EconomySavedData data = EconomySavedData.get(player.getServer());
        long completedFundraiser = data.processAndGetCompletedFundraiser(player);
        if (completedFundraiser >= EconomyRules.MAX_FUNDRAISER) {
            ModAdvancements.awardSolidarity(player);
        }
        sync(player);
    }

    private enum Offer {
        VAMPIRE(OFFER_VAMPIRE, 100, 500_000L),
        TOLOKA(OFFER_TOLOKA, 50, 250_000L),
        FPV(OFFER_FPV, 10, 50_000L),
        BOMBS(OFFER_BOMBS, 2, 10_000L),
        REPAIR_KIT(OFFER_REPAIR_KIT, 2, 10_000L),
        BLANK_BOMB(OFFER_BLANK_BOMB, 1, 5_000L),
        BULLETS(OFFER_BULLETS, 1, 5_000L),
        INTERCOM(OFFER_INTERCOM, 5, 25_000L),
        MIG29_MISSILE(OFFER_MIG29_MISSILE, 20, 100_000L),
        REMOTE_CONTROL_VISOR(OFFER_REMOTE_CONTROL_VISOR, 8, 40_000L);

        private final int id;
        private final int pointTenthsCost;
        private final long moneyCost;

        Offer(int id, int pointTenthsCost, long moneyCost) {
            this.id = id;
            this.pointTenthsCost = pointTenthsCost;
            this.moneyCost = moneyCost;
        }

        private static Offer fromId(int id) {
            for (Offer offer : values()) {
                if (offer.id == id) {
                    return offer;
                }
            }
            return null;
        }

        private ItemStack createStack() {
            return switch (this) {
                case VAMPIRE -> new ItemStack(ModItems.VAMPIRE.get());
                case TOLOKA -> new ItemStack(ModItems.TOLOKA.get());
                case BOMBS -> new ItemStack(ModItems.BOMB.get());
                case FPV -> new ItemStack(ModItems.FPV.get());
                case REPAIR_KIT -> new ItemStack(ModItems.DRONE_REPAIR_KIT.get());
                case BLANK_BOMB -> new ItemStack(ModItems.BLANK_BOMB.get(), 10);
                case BULLETS -> new ItemStack(ModItems.BULLET.get(), 5);
                case INTERCOM -> new ItemStack(ModItems.INTERCOM.get());
                case MIG29_MISSILE -> new ItemStack(cn.tryzub.mig29.registry.ModItems.MISSILE.get());
                case REMOTE_CONTROL_VISOR -> new ItemStack(ModItems.REMOTE_CONTROL_VISOR.get());
            };
        }
    }
}
