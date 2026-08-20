package com.tryzub.deathwithwings.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public class LavaTolokaEntity extends TolokaEntity {
    public LavaTolokaEntity(EntityType<? extends LavaTolokaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean isLavaVariant() {
        return true;
    }
}
