package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record StopDroneControlPacket(int droneId, boolean destroyed) {
    public static void encode(StopDroneControlPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeBoolean(packet.destroyed);
    }

    public static StopDroneControlPacket decode(FriendlyByteBuf buf) {
        return new StopDroneControlPacket(buf.readInt(), buf.readBoolean());
    }

    public static void handle(StopDroneControlPacket packet, LegacyPacketContext context) {
        if (context.isClientSide()) {
            ClientDroneController.stop(packet.droneId, packet.destroyed);
        }
    }
}
