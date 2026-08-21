package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record TargetMarkerPacket(int droneId, String targetName) {
    public static void encode(TargetMarkerPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeUtf(packet.targetName, 128);
    }

    public static TargetMarkerPacket decode(FriendlyByteBuf buf) {
        return new TargetMarkerPacket(buf.readInt(), buf.readUtf(128));
    }

    public static void handle(TargetMarkerPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientDroneController.setTargetName(packet.droneId, packet.targetName));
    }
}
