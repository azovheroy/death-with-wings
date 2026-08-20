package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.MissileClientState;
import net.minecraft.network.FriendlyByteBuf;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record MissileStrikeStatePacket(int remainingTicks) {
    public static void encode(
            MissileStrikeStatePacket packet,
            FriendlyByteBuf buf) {
        buf.writeVarInt(packet.remainingTicks);
    }

    public static MissileStrikeStatePacket decode(FriendlyByteBuf buf) {
        return new MissileStrikeStatePacket(buf.readVarInt());
    }

    public static void handle(
            MissileStrikeStatePacket packet,
            LegacyPacketContext context) {
        if (context.isClientSide()) {
            MissileClientState.update(packet.remainingTicks);
        }
    }
}
