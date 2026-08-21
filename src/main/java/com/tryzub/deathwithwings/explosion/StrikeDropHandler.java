package com.tryzub.deathwithwings.explosion;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Removes drops only for map-called cruise missiles and MLRS rockets. */
@Mod.EventBusSubscriber(modid = DeathWithWingsMod.MODID)
public final class StrikeDropHandler {
    private StrikeDropHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void suppressConfiguredDrops(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getDirectSourceEntity() instanceof DroneBombEntity bomb
                && bomb.suppressesBlockDrops()) {
            for (var pos : java.util.List.copyOf(event.getAffectedBlocks())) {
                event.getLevel().destroyBlock(pos, false, bomb);
            }
            event.getAffectedBlocks().clear();
        }
    }
}
