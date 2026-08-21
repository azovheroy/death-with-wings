package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ControlInputPacket(int droneId, int forward, int strafe, int vertical, float yaw, float cameraPitch) {
    public static void encode(ControlInputPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.droneId);
        buf.writeInt(packet.forward);
        buf.writeInt(packet.strafe);
        buf.writeInt(packet.vertical);
        buf.writeFloat(packet.yaw);
        buf.writeFloat(packet.cameraPitch);
    }

    public static ControlInputPacket decode(FriendlyByteBuf buf) {
        return new ControlInputPacket(
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readFloat(),
                buf.readFloat());
    }

    public static void handle(ControlInputPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        Entity entity = player.level().getEntity(packet.droneId);
        if (entity instanceof VampireDroneEntity drone && !drone.isWaterDisabled()) {
            drone.applyControlInput(player, packet.forward, packet.strafe, packet.vertical, packet.yaw, packet.cameraPitch);
        } else if (entity instanceof FpvDroneEntity fpv) {
            fpv.applyControlInput(player, packet.forward, packet.yaw, packet.cameraPitch);
        } else if (entity instanceof TolokaEntity toloka) {
            toloka.applyControlInput(player, packet.forward, packet.strafe,
                    packet.vertical, packet.yaw, packet.cameraPitch);
        }
    }
}
