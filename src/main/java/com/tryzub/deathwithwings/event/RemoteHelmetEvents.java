package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Carries over special vanilla helmet behaviour that vanilla checks by exact item identity. */
public final class RemoteHelmetEvents {
    private RemoteHelmetEvents() {
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!event.player.level().isClientSide
                && event.player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.TURTLE_REMOTE_CONTROL_HELMET.get())
                && !event.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) {
            event.player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,
                    200, 0, false, false, true));
        }
    }
}
