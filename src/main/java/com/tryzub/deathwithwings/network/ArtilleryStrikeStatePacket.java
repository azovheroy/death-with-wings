package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ArtilleryClientState;
import net.minecraft.network.FriendlyByteBuf;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record ArtilleryStrikeStatePacket(
        int remainingTicks,
        int firstImpactTicks) {
    public static void encode(
            ArtilleryStrikeStatePacket packet,
        FriendlyByteBuf buf) {
        buf.writeVarInt(packet.remainingTicks);
        buf.writeVarInt(packet.firstImpactTicks);
    }

    public static ArtilleryStrikeStatePacket decode(FriendlyByteBuf buf) {
        return new ArtilleryStrikeStatePacket(
                buf.readVarInt(),
                buf.readVarInt());
    }

    public static void handle(
            ArtilleryStrikeStatePacket packet,
            LegacyPacketContext context) {
        if (context.isClientSide()) {
            ArtilleryClientState.update(
                        packet.remainingTicks,
                        packet.firstImpactTicks);
        }
    }
}
