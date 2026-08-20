package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record CancelFundraiserPacket() {
    public static void encode(CancelFundraiserPacket packet, FriendlyByteBuf buf) {
    }

    public static CancelFundraiserPacket decode(FriendlyByteBuf buf) {
        return new CancelFundraiserPacket();
    }

    public static void handle(CancelFundraiserPacket packet, LegacyPacketContext context) {
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.cancelFundraiser(player);
        }
    }
}
