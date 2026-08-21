package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record DropBombPacket(int droneId, boolean blank) {
    public static void encode(DropBombPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeBoolean(packet.blank);
    }

    public static DropBombPacket decode(FriendlyByteBuf buf) {
        return new DropBombPacket(buf.readInt(), buf.readBoolean());
    }

    public static void handle(DropBombPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        Entity entity = player.level().getEntity(packet.droneId);
        if (entity instanceof VampireDroneEntity drone && !drone.isWaterDisabled()) {
            drone.dropBomb(player, packet.blank);
        }
    }
}
