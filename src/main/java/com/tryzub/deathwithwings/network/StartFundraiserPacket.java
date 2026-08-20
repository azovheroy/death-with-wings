package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record StartFundraiserPacket(long amount) {
    public static void encode(StartFundraiserPacket packet, FriendlyByteBuf buf) {
        buf.writeVarLong(packet.amount);
    }

    public static StartFundraiserPacket decode(FriendlyByteBuf buf) {
        return new StartFundraiserPacket(buf.readVarLong());
    }

    public static void handle(StartFundraiserPacket packet, LegacyPacketContext context) {
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.startFundraiser(player, packet.amount);
        }
    }
}
