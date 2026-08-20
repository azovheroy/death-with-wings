package com.tryzub.deathwithwings;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

public final class ModGameRules {
    public static final GameRules.Key<GameRules.BooleanValue> INFINITE_BOMBS;
    public static final GameRules.Key<GameRules.BooleanValue> INFINITE_POWER;
    public static final GameRules.Key<GameRules.BooleanValue> FASTER_FPV;
    public static final GameRules.Key<GameRules.BooleanValue> INVINCIBLE_DRONE;

    static {
        INFINITE_BOMBS = GameRules.register(
                "infiniteBombs",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false));
        INFINITE_POWER = GameRules.register(
                "infinitePower",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false, ModGameRules::onInfinitePowerChanged));
        FASTER_FPV = GameRules.register(
                "fasterFPV",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false, ModGameRules::onFasterFpvChanged));
        INVINCIBLE_DRONE = GameRules.register(
                "invincibleDrone",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false));
    }

    private ModGameRules() {
    }

    public static void bootstrap() {
    }

    private static void onInfinitePowerChanged(MinecraftServer server, GameRules.BooleanValue value) {
        if (!value.get()) {
            GameRules.BooleanValue fasterFpv = server.getGameRules().getRule(FASTER_FPV);
            if (fasterFpv.get()) {
                fasterFpv.set(false, server);
            }
        }
    }

    private static void onFasterFpvChanged(MinecraftServer server, GameRules.BooleanValue value) {
        if (value.get() && !server.getGameRules().getBoolean(INFINITE_POWER)) {
            value.set(false, server);
        }
    }
}
