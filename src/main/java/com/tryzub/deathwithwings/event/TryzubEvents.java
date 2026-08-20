package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.advancement.ModAdvancements;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.item.TryzubItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class TryzubEvents {
    private TryzubEvents() {
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        Entity directEntity = event.getSource().getDirectEntity();
        if (!(event.getSource().getEntity() instanceof Player player)
                || directEntity != player
                || !player.getMainHandItem().is(ModItems.TRYZUB.get())) {
            return;
        }

        event.setNewDamage(Math.max(event.getNewDamage(), TryzubItem.scaledAttackDamage(player)));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        ItemStack tryzub = findTryzub(player);
        if (tryzub.isEmpty()) {
            return;
        }

        event.setCanceled(true);
        consumeRevivalCharge(player, tryzub);
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            ModAdvancements.awardTryzubRevival(serverPlayer);
        }
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        player.getFoodData().setExhaustion(0.0F);
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 60, 0));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 2));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 60, 4));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 30, 4));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 30, 1));
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.TOTEM_OF_UNDYING,
                    player.getX(),
                    player.getY() + player.getBbHeight() * 0.5D,
                    player.getZ(),
                    60,
                    0.45D,
                    0.65D,
                    0.45D,
                    0.25D);
            serverLevel.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.TOTEM_USE,
                    SoundSource.PLAYERS,
                    1.0F,
                    1.0F);
        }
    }

    private static ItemStack findTryzub(Player player) {
        ItemStack mainHand = player.getMainHandItem();
        if (isUsableTryzub(mainHand)) {
            return mainHand;
        }

        ItemStack offhand = player.getOffhandItem();
        if (isUsableTryzub(offhand)) {
            return offhand;
        }

        return ItemStack.EMPTY;
    }

    private static boolean isUsableTryzub(ItemStack stack) {
        return stack.is(ModItems.TRYZUB.get()) && stack.getDamageValue() < stack.getMaxDamage();
    }

    private static void consumeRevivalCharge(Player player, ItemStack tryzub) {
        int nextDamage = tryzub.getDamageValue() + 1;
        if (nextDamage >= tryzub.getMaxDamage()) {
            tryzub.shrink(1);
        } else {
            tryzub.setDamageValue(nextDamage);
        }
        player.containerMenu.broadcastChanges();
    }
}
