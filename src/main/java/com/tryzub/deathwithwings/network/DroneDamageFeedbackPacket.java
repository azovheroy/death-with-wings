package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.DistExecutor;

public record DroneDamageFeedbackPacket(int droneId, double x, double y, double z, float pitch) {
    public static void encode(DroneDamageFeedbackPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
        buf.writeFloat(packet.pitch);
    }

    public static DroneDamageFeedbackPacket decode(FriendlyByteBuf buf) {
        return new DroneDamageFeedbackPacket(
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat());
    }

    public static void handle(DroneDamageFeedbackPacket packet, CustomPayloadEvent.Context context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientDroneController.handleDamageFeedback(packet.droneId, packet.x, packet.y, packet.z, packet.pitch));
    }
}
