package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RequestStopControlPacket(int droneId) {
    public static void encode(RequestStopControlPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
    }

    public static RequestStopControlPacket decode(FriendlyByteBuf buf) {
        return new RequestStopControlPacket(buf.readInt());
    }

    public static void handle(RequestStopControlPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        Entity entity = player.level().getEntity(packet.droneId);
        if (entity instanceof VampireDroneEntity drone) {
            drone.requestStopControl(player);
        } else if (entity instanceof TolokaEntity toloka) {
            toloka.requestStopControl(player);
        }
    }
}
