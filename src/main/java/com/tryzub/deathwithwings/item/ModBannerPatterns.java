package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModBannerPatterns {
    public static final DeferredRegister<BannerPattern> BANNER_PATTERNS =
            DeferredRegister.create(Registries.BANNER_PATTERN, DeathWithWingsMod.MODID);

    public static final RegistryObject<BannerPattern> TRYZUB = BANNER_PATTERNS.register("tryzub", () ->
            new BannerPattern("tryzub"));

    public static final TagKey<BannerPattern> TRYZUB_PATTERN_ITEM = TagKey.create(
            Registries.BANNER_PATTERN,
            new ResourceLocation(DeathWithWingsMod.MODID, "pattern_item/tryzub"));

    private ModBannerPatterns() {
    }
}
