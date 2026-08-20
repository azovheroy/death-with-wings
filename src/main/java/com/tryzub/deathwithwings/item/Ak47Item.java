package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.entity.AkBulletEntity;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Ak47Item extends Item {
    public static final int MAX_AMMO = 30;
    public static final float DAMAGE = 5.0F;
    public static final float BULLET_SPEED = 10.0F;
    private static final int COOLDOWN_TICKS = 20;
    private static final int AUTO_COOLDOWN_TICKS = 10;
    private static final String AUTOMATIC_TAG = "Automatic";

    public Ak47Item(Properties properties) {
        super(properties);
    }

    public static ItemStack createLoaded() {
        return createLoaded(false);
    }

    public static ItemStack createLoaded(boolean automatic) {
        ItemStack stack = new ItemStack(ModItems.AK47.get());
        setAmmo(stack, MAX_AMMO);
        setAutomatic(stack, automatic);
        return stack;
    }

    public static boolean isAutomatic(ItemStack stack) {
        if (!stack.is(ModItems.AK47.get())) {
            return false;
        }
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.copyTag().getBoolean(AUTOMATIC_TAG);
    }

    public static void setAutomatic(ItemStack stack, boolean automatic) {
        if (!stack.is(ModItems.AK47.get())) {
            return;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(AUTOMATIC_TAG, automatic);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean toggleAutomatic(ItemStack stack) {
        boolean automatic = !isAutomatic(stack);
        setAutomatic(stack, automatic);
        return automatic;
    }

    public static int getAmmo(ItemStack stack) {
        if (!stack.is(ModItems.AK47.get())) {
            return 0;
        }
        return Mth.clamp(stack.getMaxDamage() - stack.getDamageValue(), 0, MAX_AMMO);
    }

    public static void setAmmo(ItemStack stack, int ammo) {
        if (stack.is(ModItems.AK47.get())) {
            stack.setDamageValue(Mth.clamp(MAX_AMMO - ammo, 0, MAX_AMMO));
        }
    }

    public static boolean consumeAmmo(ItemStack stack) {
        int ammo = getAmmo(stack);
        if (ammo <= 0) {
            return false;
        }
        setAmmo(stack, ammo - 1);
        return true;
    }

    public static void reloadFromInventory(Player player, ItemStack stack) {
        if (player.level().isClientSide || !stack.is(ModItems.AK47.get())) {
            return;
        }

        int missing = MAX_AMMO - getAmmo(stack);
        if (missing <= 0) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.ak47_magazine_full"), true);
            return;
        }

        int available = player.getAbilities().instabuild ? missing : countInventoryBullets(player);
        int toLoad = Math.min(missing, available);
        if (toLoad <= 0) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.ak47_no_bullets"), true);
            return;
        }

        if (!player.getAbilities().instabuild) {
            removeInventoryBullets(player, toLoad);
        }
        setAmmo(stack, getAmmo(stack) + toLoad);
        player.displayClientMessage(Component.translatable("message.deathwithwings.ak47_reloaded", toLoad), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getAmmo(stack) <= 0) {
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    public static boolean shootFromPlayer(Player player, ItemStack stack) {
        return shootFromPlayer(player, stack, false);
    }

    public static boolean shootFromPlayer(Player player, ItemStack stack, boolean automatic) {
        if (player.level().isClientSide || getAmmo(stack) <= 0) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return false;
        }

        consumeAmmo(stack);
        player.getCooldowns().addCooldown(stack.getItem(), automatic ? AUTO_COOLDOWN_TICKS : COOLDOWN_TICKS);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.45D));
        fire(player.level(), player, muzzle, player.getLookAngle());
        return true;
    }

    public static void fire(Level level, LivingEntity shooter, Vec3 muzzle, Vec3 direction) {
        Vec3 normalized = direction.lengthSqr() < 1.0E-5D ? shooter.getLookAngle() : direction.normalize();
        float pitch = 1.55F + shooter.getRandom().nextFloat() * 0.18F;
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                ModSounds.AK47_SHOOT.get(), SoundSource.PLAYERS, 1.08F, pitch);
        if (level instanceof ServerLevel serverLevel) {
            AkBulletEntity bullet = new AkBulletEntity(level, shooter, muzzle.x, muzzle.y, muzzle.z);
            bullet.shoot(normalized.x, normalized.y, normalized.z, BULLET_SPEED, 0.7F);
            level.addFreshEntity(bullet);
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    muzzle.x, muzzle.y, muzzle.z, 5, 0.035D, 0.035D, 0.035D, 0.018D);
            if (!(shooter instanceof Player)) {
                ModNetworking.sendAk47MuzzleEffect(shooter, muzzle, normalized, pitch);
            }
        }
    }

    private static int countInventoryBullets(Player player) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.BULLET.get())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void removeInventoryBullets(Player player, int amount) {
        int remaining = amount;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.is(ModItems.BULLET.get())) {
                continue;
            }
            int removed = Math.min(remaining, stack.getCount());
            stack.shrink(removed);
            remaining -= removed;
            if (remaining <= 0) {
                return;
            }
        }
    }
}
