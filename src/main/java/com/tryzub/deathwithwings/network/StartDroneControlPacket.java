package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record StartDroneControlPacket(int droneId, float cameraPitch, double playerX, double playerY, double playerZ) {
    public static void encode(StartDroneControlPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeFloat(packet.cameraPitch);
        buf.writeDouble(packet.playerX);
        buf.writeDouble(packet.playerY);
        buf.writeDouble(packet.playerZ);
    }

    public static StartDroneControlPacket decode(FriendlyByteBuf buf) {
        return new StartDroneControlPacket(buf.readInt(), buf.readFloat(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static void handle(StartDroneControlPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientDroneController.start(packet.droneId, packet.cameraPitch, packet.playerX, packet.playerY, packet.playerZ));
    }
}
