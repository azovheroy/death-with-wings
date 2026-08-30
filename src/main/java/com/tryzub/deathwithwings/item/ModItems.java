package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, DeathWithWingsMod.MODID);

    public static final DeferredHolder<Item, Item> VAMPIRE = ITEMS.register("vampire", () ->
            new VampireDroneItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, Item> FPV = ITEMS.register("fpv", () ->
            new FpvDroneItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, Item> TOLOKA = ITEMS.register("toloka", () ->
            new TolokaItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, Item> LAVA_TOLOKA = ITEMS.register("lava_toloka", () ->
            new TolokaItem(new Item.Properties().stacksTo(1).fireResistant(), true));

    public static final DeferredHolder<Item, Item> TAB_ICON = ITEMS.register("tab_icon", () ->
            new Item(new Item.Properties()));

    public static final DeferredHolder<Item, Item> FREEDOM_LEGION_ICON = ITEMS.register("freedom_legion_icon", () ->
            new Item(new Item.Properties()));

    public static final DeferredHolder<Item, Item> STILL_ALIVE_ICON = ITEMS.register("still_alive_icon", () ->
            new Item(new Item.Properties()));

    public static final DeferredHolder<Item, Item> SOLIDARITY_ICON = ITEMS.register("solidarity_icon", () ->
            new Item(new Item.Properties()));

    public static final DeferredHolder<Item, Item> REMOTE_CONTROL_VISOR = ITEMS.register("remote_control_visor", () ->
            new RemoteControlVisorItem(new Item.Properties()));

    public static final DeferredHolder<Item, Item> LEATHER_REMOTE_CONTROL_HELMET = ITEMS.register("leather_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.LEATHER,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(5))
                            .component(DataComponents.DYED_COLOR,
                                    new DyedItemColor(DyedItemColor.LEATHER_COLOR, false))));

    public static final DeferredHolder<Item, Item> CHAINMAIL_REMOTE_CONTROL_HELMET = ITEMS.register("chainmail_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.CHAIN,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(15))));

    public static final DeferredHolder<Item, Item> IRON_REMOTE_CONTROL_HELMET = ITEMS.register("iron_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.IRON,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(15))));

    public static final DeferredHolder<Item, Item> GOLDEN_REMOTE_CONTROL_HELMET = ITEMS.register("golden_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.GOLD,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(7))));

    public static final DeferredHolder<Item, Item> DIAMOND_REMOTE_CONTROL_HELMET = ITEMS.register("diamond_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.DIAMOND,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(33))));

    public static final DeferredHolder<Item, Item> NETHERITE_REMOTE_CONTROL_HELMET = ITEMS.register("netherite_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.NETHERITE,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(37)).fireResistant()));

    public static final DeferredHolder<Item, Item> TURTLE_REMOTE_CONTROL_HELMET = ITEMS.register("turtle_remote_control_helmet", () ->
            new IntegratedRemoteControlHelmetItem(ArmorMaterials.TURTLE,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(25))));

    public static final DeferredHolder<Item, Item> INTERCOM = ITEMS.register("intercom", () ->
            new IntercomItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, Item> BOMB = ITEMS.register("bomb", () ->
            new BombItem(new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<Item, Item> BLANK_BOMB = ITEMS.register("blank_bomb", () ->
            new Item(new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<Item, Item> BULLET = ITEMS.register("bullet", () ->
            new BulletItem(new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<Item, Item> DRONE_REPAIR_KIT = ITEMS.register("drone_repair_kit", () ->
            new Item(new Item.Properties().stacksTo(1).durability(30)));

    public static final DeferredHolder<Item, Item> TRYZUB = ITEMS.register("tryzub", () ->
            new TryzubItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(TryzubItem.REVIVAL_CHARGES)
                    .rarity(Rarity.EPIC)
                    .attributes(TryzubItem.createAttributes())));

    public static final DeferredHolder<Item, Item> TRYZUB_BANNER_PATTERN = ITEMS.register("tryzub_banner_pattern", () ->
            new BannerPatternItem(ModBannerPatterns.TRYZUB_PATTERN_ITEM,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final DeferredHolder<Item, Item> INVADER_SPAWN_EGG = ITEMS.register("invader_spawn_egg", () ->
            new DeferredSpawnEggItem(com.tryzub.deathwithwings.entity.ModEntities.INVADER,
                    0x4B5320, 0x78845A, new Item.Properties()));

    public static final DeferredHolder<Item, Item> AK47 = ITEMS.register("ak47", () ->
            new Ak47Item(new Item.Properties().stacksTo(1).durability(Ak47Item.MAX_AMMO)));

    private ModItems() {
    }
}
