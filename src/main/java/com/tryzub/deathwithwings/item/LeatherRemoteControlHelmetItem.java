package com.tryzub.deathwithwings.item;

import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.DyeableLeatherItem;

/** 1.20.1 leather implementation that keeps vanilla cauldron and crafting dye support. */
public final class LeatherRemoteControlHelmetItem extends IntegratedRemoteControlHelmetItem
        implements DyeableLeatherItem {
    public LeatherRemoteControlHelmetItem(Properties properties) {
        super(ArmorMaterials.LEATHER, properties);
    }
}
