package com.tryzub.deathwithwings.network.compat;

import net.minecraft.server.level.ServerPlayer;

/** Compatibility targets mirroring the two destinations used by this mod. */
public final class PacketDistributor {
    public static final ServerTarget SERVER = new ServerTarget();
    public static final PlayerTarget PLAYER = new PlayerTarget();

    private PacketDistributor() {
    }

    public sealed interface Target permits ToServer, ToPlayer {
    }

    public record ToServer() implements Target {
    }

    public record ToPlayer(ServerPlayer player) implements Target {
    }

    public static final class ServerTarget {
        public Target noArg() {
            return new ToServer();
        }
    }

    public static final class PlayerTarget {
        public Target with(ServerPlayer player) {
            return new ToPlayer(player);
        }
    }
}
