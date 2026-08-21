package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class LavaTolokaRecipe extends CustomRecipe {
    public LavaTolokaRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        if (input.getWidth() != 3 || input.getHeight() != 3) {
            return false;
        }
        for (int slot : new int[]{0, 1, 2, 3, 5, 6, 8}) {
            if (!isNormalFireResistancePotion(input.getItem(slot))) {
                return false;
            }
        }
        return input.getItem(4).is(ModItems.TOLOKA.get())
                && input.getItem(7).is(Items.TOTEM_OF_UNDYING);
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        ItemStack result = new ItemStack(ModItems.LAVA_TOLOKA.get());
        ItemStack toloka = input.getItem(4);
        if (toloka.hasTag()) {
            result.setTag(toloka.getTag().copy());
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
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
        return PotionUtils.getPotion(stack) == Potions.FIRE_RESISTANCE;
    }
}
