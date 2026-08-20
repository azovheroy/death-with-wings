package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class TolokaItemState {
    private static final String HEALTH_KEY = "TolokaHealth";

    private TolokaItemState() {
    }

    public static void loadInto(ItemStack stack, TolokaEntity toloka) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        float health = tag.contains(HEALTH_KEY) ? tag.getFloat(HEALTH_KEY) : TolokaEntity.MAX_HEALTH;
        toloka.setDroneHealth(health);
    }

    public static ItemStack createStack(TolokaEntity toloka) {
        ItemStack stack = new ItemStack(toloka.isLavaVariant()
                ? ModItems.LAVA_TOLOKA.get()
                : ModItems.TOLOKA.get());
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putFloat(HEALTH_KEY, Mth.clamp(toloka.getDroneHealth(), 0.0F, TolokaEntity.MAX_HEALTH));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
