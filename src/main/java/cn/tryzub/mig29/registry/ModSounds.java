package cn.tryzub.mig29.registry;

import cn.tryzub.mig29.Mig29Mod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> REGISTER =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Mig29Mod.MOD_ID);

    public static final RegistryObject<SoundEvent> ENGINE_LOOP = REGISTER.register("engine_loop",
            () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID, "engine_loop")));

    private ModSounds() {
    }
}
