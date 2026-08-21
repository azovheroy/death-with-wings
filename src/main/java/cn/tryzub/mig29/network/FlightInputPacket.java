package cn.tryzub.mig29.network;

import cn.tryzub.mig29.entity.Mig29Entity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record FlightInputPacket(int planeId, int controls, int targetId,
                                boolean grounded, boolean highSpeedBlockImpact,
                                boolean unsafeLandingAttitude,
                                double x, double y, double z,
                                float qx, float qy, float qz, float qw,
                                float speed, float throttle,
                                float rudder, float stabilator, float aileron,
                                boolean airborne, boolean stalled) {
    public static FlightInputPacket decode(FriendlyByteBuf buf) {
        return new FlightInputPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readBoolean(), buf.readBoolean());
    }
    public static void encode(FlightInputPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.planeId); buf.writeVarInt(packet.controls); buf.writeVarInt(packet.targetId);
        buf.writeBoolean(packet.grounded);
        buf.writeBoolean(packet.highSpeedBlockImpact);
        buf.writeBoolean(packet.unsafeLandingAttitude);
        buf.writeDouble(packet.x); buf.writeDouble(packet.y); buf.writeDouble(packet.z);
        buf.writeFloat(packet.qx); buf.writeFloat(packet.qy); buf.writeFloat(packet.qz); buf.writeFloat(packet.qw);
        buf.writeFloat(packet.speed); buf.writeFloat(packet.throttle);
        buf.writeFloat(packet.rudder); buf.writeFloat(packet.stabilator); buf.writeFloat(packet.aileron);
        buf.writeBoolean(packet.airborne); buf.writeBoolean(packet.stalled);
    }
    public static void handle(FlightInputPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        var sender = context.getSender();
        if (sender != null) {
            var entity = sender.level().getEntity(packet.planeId);
            if (entity instanceof Mig29Entity plane && plane.getControllingPassenger() == sender) {
                plane.acceptPilotInput(packet.controls, packet.targetId,
                        packet.grounded, packet.highSpeedBlockImpact,
                        packet.unsafeLandingAttitude);
                plane.acceptPilotSnapshot(packet.x, packet.y, packet.z,
                        packet.qx, packet.qy, packet.qz, packet.qw,
                        packet.speed, packet.throttle,
                        packet.rudder, packet.stabilator, packet.aileron,
                        packet.airborne, packet.stalled);
            }
        }
        context.setPacketHandled(true);
    }
}
