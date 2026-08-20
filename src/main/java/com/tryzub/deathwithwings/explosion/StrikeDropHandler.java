package com.tryzub.deathwithwings.explosion;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.DroneBombEntity;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

/** Removes drops only for map-called cruise missiles and MLRS rockets. */
@net.neoforged.fml.common.EventBusSubscriber(modid = DeathWithWingsMod.MODID)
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
