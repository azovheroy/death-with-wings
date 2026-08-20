package cn.tryzub.mig29.network;

import cn.tryzub.mig29.Mig29Mod;
import net.minecraft.network.protocol.PacketFlow;
import com.tryzub.deathwithwings.network.compat.ChannelBuilder;
import com.tryzub.deathwithwings.network.compat.PacketDistributor;
import com.tryzub.deathwithwings.network.compat.SimpleChannel;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModNetwork {
    private static final SimpleChannel CHANNEL = ChannelBuilder.named(Mig29Mod.MOD_ID + ":mig29")
            // Protocol 5 carries the complete locally simulated flight state.
            // The server therefore takes over the exact final state on exit,
            // instead of snapping from client prediction to an older copy.
            .networkProtocolVersion(5).simpleChannel();
    public static void register() {
        CHANNEL.messageBuilder(FlightInputPacket.class).direction(PacketFlow.SERVERBOUND)
                .encoder(FlightInputPacket::encode).decoder(FlightInputPacket::decode)
                .consumerMainThread(FlightInputPacket::handle).add();
        CHANNEL.messageBuilder(MountPlanePacket.class).direction(PacketFlow.SERVERBOUND)
                .encoder(MountPlanePacket::encode).decoder(MountPlanePacket::decode)
                .consumerMainThread(MountPlanePacket::handle).add();
        CHANNEL.build();
    }
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        CHANNEL.registerPayloads(event);
    }
    public static void sendInput(FlightInputPacket packet) {
        CHANNEL.send(packet, PacketDistributor.SERVER.noArg());
    }
    public static void requestMount(int planeId) { CHANNEL.send(new MountPlanePacket(planeId), PacketDistributor.SERVER.noArg()); }
    private ModNetwork() {}
}
