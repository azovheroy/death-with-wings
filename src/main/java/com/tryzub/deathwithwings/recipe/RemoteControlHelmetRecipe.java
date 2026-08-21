package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Dynamic assembly/disassembly recipe that keeps the vanilla helmet's wear level. */
public final class RemoteControlHelmetRecipe extends CustomRecipe {
    public RemoteControlHelmetRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        ItemStack visor = ItemStack.EMPTY;
        ItemStack helmet = ItemStack.EMPTY;
        ItemStack integrated = ItemStack.EMPTY;
        int occupied = 0;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            occupied++;
            if (stack.is(ModItems.REMOTE_CONTROL_VISOR.get())) visor = stack;
            else if (integratedToVanilla(stack.getItem()) != null) integrated = stack;
            else if (vanillaToIntegrated(stack.getItem()) != null) helmet = stack;
            else return false;
        }
        return occupied == 1 && !integrated.isEmpty()
                || occupied == 2 && !visor.isEmpty() && !helmet.isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            Item integrated = vanillaToIntegrated(stack.getItem());
            if (integrated != null) {
                ItemStack result = new ItemStack(integrated);
                if (stack.hasTag()) result.setTag(stack.getTag().copy());
                return result;
            }
            if (integratedToVanilla(stack.getItem()) != null) {
                return new ItemStack(ModItems.REMOTE_CONTROL_VISOR.get());
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            Item vanilla = integratedToVanilla(stack.getItem());
            if (vanilla != null) {
                ItemStack returned = new ItemStack(vanilla);
                if (stack.hasTag()) returned.setTag(stack.getTag().copy());
                remaining.set(i, returned);
            }
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.REMOTE_CONTROL_HELMET.get();
    }

    private static Item vanillaToIntegrated(Item item) {
        if (item == Items.LEATHER_HELMET) return ModItems.LEATHER_REMOTE_CONTROL_HELMET.get();
        if (item == Items.CHAINMAIL_HELMET) return ModItems.CHAINMAIL_REMOTE_CONTROL_HELMET.get();
        if (item == Items.IRON_HELMET) return ModItems.IRON_REMOTE_CONTROL_HELMET.get();
        if (item == Items.GOLDEN_HELMET) return ModItems.GOLDEN_REMOTE_CONTROL_HELMET.get();
        if (item == Items.DIAMOND_HELMET) return ModItems.DIAMOND_REMOTE_CONTROL_HELMET.get();
        if (item == Items.NETHERITE_HELMET) return ModItems.NETHERITE_REMOTE_CONTROL_HELMET.get();
        if (item == Items.TURTLE_HELMET) return ModItems.TURTLE_REMOTE_CONTROL_HELMET.get();
        return null;
    }

    private static Item integratedToVanilla(Item item) {
        if (item == ModItems.LEATHER_REMOTE_CONTROL_HELMET.get()) return Items.LEATHER_HELMET;
        if (item == ModItems.CHAINMAIL_REMOTE_CONTROL_HELMET.get()) return Items.CHAINMAIL_HELMET;
        if (item == ModItems.IRON_REMOTE_CONTROL_HELMET.get()) return Items.IRON_HELMET;
        if (item == ModItems.GOLDEN_REMOTE_CONTROL_HELMET.get()) return Items.GOLDEN_HELMET;
        if (item == ModItems.DIAMOND_REMOTE_CONTROL_HELMET.get()) return Items.DIAMOND_HELMET;
        if (item == ModItems.NETHERITE_REMOTE_CONTROL_HELMET.get()) return Items.NETHERITE_HELMET;
        if (item == ModItems.TURTLE_REMOTE_CONTROL_HELMET.get()) return Items.TURTLE_HELMET;
        return null;
    }
}
