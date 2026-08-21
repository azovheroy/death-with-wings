package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RequestEconomyPacket() {
    public static void encode(RequestEconomyPacket packet, FriendlyByteBuf buf) {
    }

    public static RequestEconomyPacket decode(FriendlyByteBuf buf) {
        return new RequestEconomyPacket();
    }

    public static void handle(RequestEconomyPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.sync(player);
        }
    }
}
