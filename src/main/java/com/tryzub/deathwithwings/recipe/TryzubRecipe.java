package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class TryzubRecipe extends CustomRecipe {
    public TryzubRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        if (input.getWidth() != 3 || input.getHeight() != 3) {
            return false;
        }

        return isTotem(input.getItem(0))
                && isTotem(input.getItem(1))
                && isTotem(input.getItem(2))
                && isTotem(input.getItem(3))
                && isFullDurabilityTrident(input.getItem(4))
                && isTotem(input.getItem(5))
                && isEnchantedGoldenApple(input.getItem(6))
                && isEnchantedGoldenApple(input.getItem(7))
                && isEnchantedGoldenApple(input.getItem(8));
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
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
