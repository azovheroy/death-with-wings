package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record StopDroneControlPacket(int droneId, boolean destroyed) {
    public static void encode(StopDroneControlPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeBoolean(packet.destroyed);
    }

    public static StopDroneControlPacket decode(FriendlyByteBuf buf) {
        return new StopDroneControlPacket(buf.readInt(), buf.readBoolean());
    }

    public static void handle(StopDroneControlPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientDroneController.stop(packet.droneId, packet.destroyed));
    }
}
