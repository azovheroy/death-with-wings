package cn.tryzub.mig29;

import cn.tryzub.mig29.network.ModNetwork;
import cn.tryzub.mig29.registry.ModEntities;
import cn.tryzub.mig29.registry.ModItems;
import cn.tryzub.mig29.registry.ModSounds;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;

public final class Mig29Mod {
    /** All integrated aircraft registries and assets live under the host mod namespace. */
    public static final String MOD_ID = "deathwithwings";
    /** Event subscribers belong to the single visible host mod in the integrated build. */
    public static final String HOST_MOD_ID = "deathwithwings";
    public static final GameRules.Key<GameRules.BooleanValue> RULE_INFINITE_MISSILES =
            GameRules.register("infiniteMissiles", GameRules.Category.MISC, GameRules.BooleanValue.create(false));

    public static void integrate(IEventBus bus, ModContainer modContainer) {
        ModNetwork.register();
        bus.addListener(ModNetwork::registerPayloads);
        ModEntities.REGISTER.register(bus);
        ModItems.REGISTER.register(bus);
        ModSounds.REGISTER.register(bus);
    }

    private Mig29Mod() {}
}
