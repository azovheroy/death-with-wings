package com.tryzub.deathwithwings.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Marker shared by the visor and every vanilla-helmet/visor combination. */
public interface RemoteControlHeadgear {
    static boolean isWearing(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && head.getItem() instanceof RemoteControlHeadgear;
    }
}
