package com.tryzub.deathwithwings.recipe;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, DeathWithWingsMod.MODID);

    public static final RegistryObject<RecipeSerializer<TryzubRecipe>> TRYZUB = RECIPE_SERIALIZERS.register(
            "tryzub",
            () -> new SimpleCraftingRecipeSerializer<>(TryzubRecipe::new));

    public static final RegistryObject<RecipeSerializer<LavaTolokaRecipe>> LAVA_TOLOKA = RECIPE_SERIALIZERS.register(
            "lava_toloka",
            () -> new SimpleCraftingRecipeSerializer<>(LavaTolokaRecipe::new));

    public static final RegistryObject<RecipeSerializer<RemoteControlHelmetRecipe>> REMOTE_CONTROL_HELMET = RECIPE_SERIALIZERS.register(
            "remote_control_helmet",
            () -> new SimpleCraftingRecipeSerializer<>(RemoteControlHelmetRecipe::new));

    private ModRecipeSerializers() {
    }
}
