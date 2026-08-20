package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class DroneItemState {
    private static final String AMMO_KEY = "VampireAmmo";
    private static final String BLANK_AMMO_KEY = "VampireBlankAmmo";
    private static final String HEALTH_KEY = "VampireHealth";

    private DroneItemState() {
    }

    public static void loadInto(ItemStack stack, VampireDroneEntity drone) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        int ammo = tag.contains(AMMO_KEY) ? tag.getInt(AMMO_KEY) : VampireDroneEntity.MAX_BOMBS;
        int blankAmmo = tag.contains(BLANK_AMMO_KEY) ? tag.getInt(BLANK_AMMO_KEY) : 0;
        float health = tag.contains(HEALTH_KEY) ? tag.getFloat(HEALTH_KEY) : VampireDroneEntity.MAX_HEALTH;
        drone.setAmmo(ammo);
        drone.setBlankAmmo(blankAmmo);
        drone.setDroneHealth(health);
    }

    public static ItemStack createStack(VampireDroneEntity drone) {
        ItemStack stack = new ItemStack(ModItems.VAMPIRE.get());
        saveInto(stack, drone.getAmmo(), drone.getBlankAmmo(), drone.getDroneHealth());
        return stack;
    }

    public static int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return Mth.clamp(tag.contains(AMMO_KEY) ? tag.getInt(AMMO_KEY) : VampireDroneEntity.MAX_BOMBS,
                0,
                VampireDroneEntity.MAX_BOMBS);
    }

    public static void saveInto(ItemStack stack, int ammo, float health) {
        saveInto(stack, ammo, 0, health);
    }

    public static void saveInto(ItemStack stack, int ammo, int blankAmmo, float health) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putInt(AMMO_KEY, Mth.clamp(ammo, 0, VampireDroneEntity.MAX_BOMBS));
        tag.putInt(BLANK_AMMO_KEY, Mth.clamp(blankAmmo, 0, VampireDroneEntity.MAX_PROPAGANDA));
        tag.putFloat(HEALTH_KEY, Mth.clamp(health, 0.0F, VampireDroneEntity.MAX_HEALTH));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}
