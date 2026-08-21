package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.artillery.ArtilleryStrikeService;
import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RequestArtilleryStrikePacket(
        double targetX,
        int targetY,
        double targetZ) {
    public static void encode(
            RequestArtilleryStrikePacket packet,
        FriendlyByteBuf buf) {
        buf.writeDouble(packet.targetX);
        buf.writeInt(packet.targetY);
        buf.writeDouble(packet.targetZ);
    }

    public static RequestArtilleryStrikePacket decode(FriendlyByteBuf buf) {
        return new RequestArtilleryStrikePacket(
                buf.readDouble(),
                buf.readInt(),
                buf.readDouble());
    }

    public static void handle(
            RequestArtilleryStrikePacket packet,
            Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null && EconomyService.requireReconnaissanceAccess(player)) {
            ArtilleryStrikeService.request(
                    player,
                    packet.targetX,
                    packet.targetY,
                    packet.targetZ);
        }
    }
}
