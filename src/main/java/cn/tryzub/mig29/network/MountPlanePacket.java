package cn.tryzub.mig29.network;

import cn.tryzub.mig29.entity.Mig29Entity;
import net.minecraft.network.FriendlyByteBuf;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record MountPlanePacket(int planeId) {
    public static MountPlanePacket decode(FriendlyByteBuf buf) { return new MountPlanePacket(buf.readVarInt()); }
    public static void encode(MountPlanePacket packet, FriendlyByteBuf buf) { buf.writeVarInt(packet.planeId); }
    public static void handle(MountPlanePacket packet, LegacyPacketContext context) {
        var player=context.getSender();
        if (player != null && !player.isPassenger()) {
            var entity=player.level().getEntity(packet.planeId);
            if (entity instanceof Mig29Entity plane && plane.getPassengers().isEmpty() && player.distanceToSqr(plane) <= 100.0) {
                player.startRiding(plane);
            }
        }
        context.setPacketHandled(true);
    }
}
