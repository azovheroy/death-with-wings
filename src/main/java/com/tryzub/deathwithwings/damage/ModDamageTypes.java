package com.tryzub.deathwithwings.damage;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class ModDamageTypes {
    private ModDamageTypes() {
    }

    public static DamageSource tryzub(Level level, Entity direct, Entity owner) {
        Registry<DamageType> damageTypes = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        return new TryzubDamageSource(damageTypes.getHolderOrThrow(DamageTypes.GENERIC), direct, owner);
    }

    private static final class TryzubDamageSource extends DamageSource {
        private TryzubDamageSource(Holder<DamageType> type, Entity direct, Entity owner) {
            super(type, direct, owner);
        }

        @Override
        public Component getLocalizedDeathMessage(LivingEntity victim) {
            Entity owner = getEntity();
            return owner == null
                    ? Component.translatable("death.attack.tryzub", victim.getDisplayName())
                    : Component.translatable(
                            "death.attack.tryzub.player",
                            victim.getDisplayName(),
                            owner.getDisplayName());
        }
    }
}
