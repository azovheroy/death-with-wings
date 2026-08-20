package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.DistExecutor;

public record TargetMarkerPacket(int droneId, String targetName) {
    public static void encode(TargetMarkerPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeUtf(packet.targetName, 128);
    }

    public static TargetMarkerPacket decode(FriendlyByteBuf buf) {
        return new TargetMarkerPacket(buf.readInt(), buf.readUtf(128));
    }

    public static void handle(TargetMarkerPacket packet, CustomPayloadEvent.Context context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientDroneController.setTargetName(packet.droneId, packet.targetName));
    }
}
