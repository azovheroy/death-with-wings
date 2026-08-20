package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, DeathWithWingsMod.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<TryzubRecipe>> TRYZUB = RECIPE_SERIALIZERS.register(
            "tryzub",
            () -> new SimpleCraftingRecipeSerializer<>(TryzubRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<LavaTolokaRecipe>> LAVA_TOLOKA = RECIPE_SERIALIZERS.register(
            "lava_toloka",
            () -> new SimpleCraftingRecipeSerializer<>(LavaTolokaRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RemoteControlHelmetRecipe>> REMOTE_CONTROL_HELMET = RECIPE_SERIALIZERS.register(
            "remote_control_helmet",
            () -> new SimpleCraftingRecipeSerializer<>(RemoteControlHelmetRecipe::new));

    private ModRecipeSerializers() {
    }
}
