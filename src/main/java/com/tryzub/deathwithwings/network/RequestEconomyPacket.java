package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

public record RequestEconomyPacket() {
    public static void encode(RequestEconomyPacket packet, FriendlyByteBuf buf) {
    }

    public static RequestEconomyPacket decode(FriendlyByteBuf buf) {
        return new RequestEconomyPacket();
    }

    public static void handle(RequestEconomyPacket packet, CustomPayloadEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.sync(player);
        }
    }
}
