package com.tryzub.deathwithwings.sound;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, DeathWithWingsMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_FLIGHT = SOUND_EVENTS.register("drone_flight",
            () -> SoundEvent.createVariableRangeEvent(DeathWithWingsMod.id("drone_flight")));
    public static final DeferredHolder<SoundEvent, SoundEvent> TOLOKA_SURFACE_ENGINE = registerVariable("toloka_surface_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOLOKA_ENGINE = registerVariable("toloka_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAVA_TOLOKA_ENGINE = registerVariable("lava_toloka_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_DAMAGE = registerVariable("drone_damage");
    public static final DeferredHolder<SoundEvent, SoundEvent> AK47_SHOOT = registerVariable("ak47_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> AK47_HIT = registerVariable("ak47_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRYZUB_THROW = registerVariable("tryzub_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRYZUB_RETURN = registerVariable("tryzub_return");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRYZUB_HIT = registerVariable("tryzub_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRYZUB_HIT_GROUND = registerVariable("tryzub_hit_ground");
    public static final DeferredHolder<SoundEvent, SoundEvent> MISSILE_ENGINE =
            registerVariable("missile_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> MISSILE_BURN =
            registerVariable("missile_burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ENGINE =
            registerVariable("rocket_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOMB_WHISTLE =
            registerVariable("bomb_whistle");

    public static final DeferredHolder<SoundEvent, SoundEvent> INVADER_HURT = registerVariable("invader_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVADER_DEATH = registerVariable("invader_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVADER_STEP = registerVariable("invader_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> DESERTER_HURT = registerVariable("deserter_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> DESERTER_DEATH = registerVariable("deserter_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> DESERTER_STEP = registerVariable("deserter_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> DESERTER_PROMOTE = registerVariable("deserter_promote");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> registerVariable(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(DeathWithWingsMod.id(name)));
    }
}
