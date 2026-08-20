package cn.tryzub.mig29.registry;

import cn.tryzub.mig29.Mig29Mod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> REGISTER =
            DeferredRegister.create(Registries.SOUND_EVENT, Mig29Mod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ENGINE_LOOP = REGISTER.register("engine_loop",
            () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID, "engine_loop")));

    private ModSounds() {
    }
}
