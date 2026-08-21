package com.tryzub.deathwithwings.event;

import com.tryzub.deathwithwings.entity.DeserterEntity;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class DeserterTargetEvents {
    private DeserterTargetEvents() {
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }

        Entity entity = event.getEntity();
        if (entity instanceof Mob mob
                && entity instanceof Enemy
                && !(entity instanceof InvaderEntity)) {
            mob.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                    mob,
                    DeserterEntity.class,
                    true));
        }
    }
}
