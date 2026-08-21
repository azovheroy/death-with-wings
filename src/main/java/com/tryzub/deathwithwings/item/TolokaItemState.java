package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class TolokaItemState {
    private static final String HEALTH_KEY = "TolokaHealth";

    private TolokaItemState() {
    }

    public static void loadInto(ItemStack stack, TolokaEntity toloka) {
        CompoundTag tag = stack.getOrCreateTag();
        float health = tag.contains(HEALTH_KEY) ? tag.getFloat(HEALTH_KEY) : TolokaEntity.MAX_HEALTH;
        toloka.setDroneHealth(health);
    }

    public static ItemStack createStack(TolokaEntity toloka) {
        ItemStack stack = new ItemStack(toloka.isLavaVariant()
                ? ModItems.LAVA_TOLOKA.get()
                : ModItems.TOLOKA.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putFloat(HEALTH_KEY, Mth.clamp(toloka.getDroneHealth(), 0.0F, TolokaEntity.MAX_HEALTH));
        return stack;
    }
}
