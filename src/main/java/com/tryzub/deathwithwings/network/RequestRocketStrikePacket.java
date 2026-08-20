package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.rocket.RocketStrikeService;
import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record RequestRocketStrikePacket(
        double targetX,
        int targetY,
        double targetZ,
        boolean dropDestroyedBlocks) {
    public static void encode(RequestRocketStrikePacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.targetX);
        buf.writeInt(packet.targetY);
        buf.writeDouble(packet.targetZ);
        buf.writeBoolean(packet.dropDestroyedBlocks);
    }

    public static RequestRocketStrikePacket decode(FriendlyByteBuf buf) {
        return new RequestRocketStrikePacket(
                buf.readDouble(),
                buf.readInt(),
                buf.readDouble(),
                buf.readBoolean());
    }

    public static void handle(
            RequestRocketStrikePacket packet,
            LegacyPacketContext context) {
        ServerPlayer player = context.getSender();
        if (player != null && EconomyService.requireReconnaissanceAccess(player)) {
            RocketStrikeService.request(
                    player,
                    packet.targetX,
                    packet.targetY,
                    packet.targetZ,
                    packet.dropDestroyedBlocks);
        }
    }
}
