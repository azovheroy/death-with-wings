package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class LavaTolokaRecipe extends CustomRecipe {
    public LavaTolokaRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) {
            return false;
        }
        for (int slot : new int[]{0, 1, 2, 3, 5, 6, 8}) {
            if (!isNormalFireResistancePotion(input.getItem(slot % 3, slot / 3))) {
                return false;
            }
        }
        return input.getItem(1, 1).is(ModItems.TOLOKA.get())
                && input.getItem(1, 2).is(Items.TOTEM_OF_UNDYING);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = new ItemStack(ModItems.LAVA_TOLOKA.get());
        ItemStack toloka = input.getItem(1, 1);
        if (toloka.has(DataComponents.CUSTOM_DATA)) {
            result.set(DataComponents.CUSTOM_DATA, toloka.get(DataComponents.CUSTOM_DATA));
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot : new int[]{0, 1, 2, 3, 5, 6, 8}) {
            remaining.set(slot, new ItemStack(Items.GLASS_BOTTLE));
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.LAVA_TOLOKA.get();
    }

    private static boolean isNormalFireResistancePotion(ItemStack stack) {
        if (!stack.is(Items.POTION)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.is(Potions.FIRE_RESISTANCE);
    }
}
