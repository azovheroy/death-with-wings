package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Carries over special vanilla helmet behaviour that vanilla checks by exact item identity. */
public final class RemoteHelmetEvents {
    private RemoteHelmetEvents() {
    }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!player.level().isClientSide
                && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.TURTLE_REMOTE_CONTROL_HELMET.get())
                && !player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                    200, 0, false, false, true));
        }
    }
}
