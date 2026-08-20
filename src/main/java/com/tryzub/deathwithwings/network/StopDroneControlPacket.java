package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.DistExecutor;

public record StopDroneControlPacket(int droneId, boolean destroyed) {
    public static void encode(StopDroneControlPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeBoolean(packet.destroyed);
    }

    public static StopDroneControlPacket decode(FriendlyByteBuf buf) {
        return new StopDroneControlPacket(buf.readInt(), buf.readBoolean());
    }

    public static void handle(StopDroneControlPacket packet, CustomPayloadEvent.Context context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDroneController.stop(packet.droneId, packet.destroyed));
    }
}
