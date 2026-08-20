package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

public record PurchaseEconomyPacket(int offerId, boolean usePoints) {
    public static void encode(PurchaseEconomyPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.offerId);
        buf.writeBoolean(packet.usePoints);
    }

    public static PurchaseEconomyPacket decode(FriendlyByteBuf buf) {
        return new PurchaseEconomyPacket(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(PurchaseEconomyPacket packet, CustomPayloadEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.purchase(player, packet.offerId, packet.usePoints);
        }
    }
}
