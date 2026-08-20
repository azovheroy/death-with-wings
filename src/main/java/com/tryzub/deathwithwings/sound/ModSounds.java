package com.tryzub.deathwithwings.sound;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DeathWithWingsMod.MODID);

    public static final RegistryObject<SoundEvent> DRONE_FLIGHT = SOUND_EVENTS.register("drone_flight",
            () -> SoundEvent.createVariableRangeEvent(DeathWithWingsMod.id("drone_flight")));
    public static final RegistryObject<SoundEvent> TOLOKA_SURFACE_ENGINE = registerVariable("toloka_surface_engine");
    public static final RegistryObject<SoundEvent> TOLOKA_ENGINE = registerVariable("toloka_engine");
    public static final RegistryObject<SoundEvent> LAVA_TOLOKA_ENGINE = registerVariable("lava_toloka_engine");
    public static final RegistryObject<SoundEvent> DRONE_DAMAGE = registerVariable("drone_damage");
    public static final RegistryObject<SoundEvent> AK47_SHOOT = registerVariable("ak47_shoot");
    public static final RegistryObject<SoundEvent> AK47_HIT = registerVariable("ak47_hit");
    public static final RegistryObject<SoundEvent> TRYZUB_THROW = registerVariable("tryzub_throw");
    public static final RegistryObject<SoundEvent> TRYZUB_RETURN = registerVariable("tryzub_return");
    public static final RegistryObject<SoundEvent> TRYZUB_HIT = registerVariable("tryzub_hit");
    public static final RegistryObject<SoundEvent> TRYZUB_HIT_GROUND = registerVariable("tryzub_hit_ground");
    public static final RegistryObject<SoundEvent> MISSILE_ENGINE =
            registerVariable("missile_engine");
    public static final RegistryObject<SoundEvent> MISSILE_BURN =
            registerVariable("missile_burn");
    public static final RegistryObject<SoundEvent> ROCKET_ENGINE =
            registerVariable("rocket_engine");
    public static final RegistryObject<SoundEvent> BOMB_WHISTLE =
            registerVariable("bomb_whistle");

    public static final RegistryObject<SoundEvent> INVADER_HURT = registerVariable("invader_hurt");
    public static final RegistryObject<SoundEvent> INVADER_DEATH = registerVariable("invader_death");
    public static final RegistryObject<SoundEvent> INVADER_STEP = registerVariable("invader_step");
    public static final RegistryObject<SoundEvent> DESERTER_HURT = registerVariable("deserter_hurt");
    public static final RegistryObject<SoundEvent> DESERTER_DEATH = registerVariable("deserter_death");
    public static final RegistryObject<SoundEvent> DESERTER_STEP = registerVariable("deserter_step");
    public static final RegistryObject<SoundEvent> DESERTER_PROMOTE = registerVariable("deserter_promote");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> registerVariable(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(DeathWithWingsMod.id(name)));
    }
}
