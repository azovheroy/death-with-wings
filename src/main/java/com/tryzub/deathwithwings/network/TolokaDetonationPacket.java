package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TolokaDetonationPacket(int droneId, boolean held) {
    public static void encode(TolokaDetonationPacket packet, FriendlyByteBuf buffer) {
        buffer.writeInt(packet.droneId);
        buffer.writeBoolean(packet.held);
    }

    public static TolokaDetonationPacket decode(FriendlyByteBuf buffer) {
        return new TolokaDetonationPacket(buffer.readInt(), buffer.readBoolean());
    }

    public static void handle(TolokaDetonationPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }
        Entity entity = player.level().getEntity(packet.droneId);
        if (entity instanceof TolokaEntity toloka) {
            toloka.setDetonationHeld(player, packet.held);
        }
    }
}
