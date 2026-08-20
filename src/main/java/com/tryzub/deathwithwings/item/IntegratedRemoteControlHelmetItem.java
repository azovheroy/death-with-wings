package com.tryzub.deathwithwings.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/**
 * An exact vanilla armour-material helmet with the remote-control visor added visually.
 * Passing the original material holder into ArmorItem keeps defence, toughness,
 * knockback resistance, enchantability, equip sound and repair ingredient in sync.
 */
public final class IntegratedRemoteControlHelmetItem extends ArmorItem implements RemoteControlHeadgear {
    public IntegratedRemoteControlHelmetItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.HELMET, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(RemoteControlVisorItem.rendererExtension());
    }
}
