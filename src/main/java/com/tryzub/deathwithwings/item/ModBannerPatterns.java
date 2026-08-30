package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BannerPattern;

public final class ModBannerPatterns {
    public static final ResourceKey<BannerPattern> TRYZUB = ResourceKey.create(
            Registries.BANNER_PATTERN,
            ResourceLocation.fromNamespaceAndPath(DeathWithWingsMod.MODID, "tryzub"));

    public static final TagKey<BannerPattern> TRYZUB_PATTERN_ITEM = TagKey.create(
            Registries.BANNER_PATTERN,
            ResourceLocation.fromNamespaceAndPath(DeathWithWingsMod.MODID, "pattern_item/tryzub"));

    private ModBannerPatterns() {
    }
}
