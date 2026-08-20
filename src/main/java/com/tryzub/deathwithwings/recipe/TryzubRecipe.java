package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class TryzubRecipe extends CustomRecipe {
    public TryzubRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) {
            return false;
        }

        return isTotem(input.getItem(0, 0))
                && isTotem(input.getItem(1, 0))
                && isTotem(input.getItem(2, 0))
                && isTotem(input.getItem(0, 1))
                && isFullDurabilityTrident(input.getItem(1, 1))
                && isTotem(input.getItem(2, 1))
                && isEnchantedGoldenApple(input.getItem(0, 2))
                && isEnchantedGoldenApple(input.getItem(1, 2))
                && isEnchantedGoldenApple(input.getItem(2, 2));
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(ModItems.TRYZUB.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.TRYZUB.get();
    }

    private static boolean isTotem(ItemStack stack) {
        return stack.is(Items.TOTEM_OF_UNDYING);
    }

    private static boolean isEnchantedGoldenApple(ItemStack stack) {
        return stack.is(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private static boolean isFullDurabilityTrident(ItemStack stack) {
        return stack.is(Items.TRIDENT) && stack.isDamageableItem() && stack.getDamageValue() == 0;
    }
}
