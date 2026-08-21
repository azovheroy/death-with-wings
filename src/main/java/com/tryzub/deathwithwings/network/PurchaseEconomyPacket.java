package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PurchaseEconomyPacket(int offerId, boolean usePoints) {
    public static void encode(PurchaseEconomyPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.offerId);
        buf.writeBoolean(packet.usePoints);
    }

    public static PurchaseEconomyPacket decode(FriendlyByteBuf buf) {
        return new PurchaseEconomyPacket(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(PurchaseEconomyPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.purchase(player, packet.offerId, packet.usePoints);
        }
    }
}
