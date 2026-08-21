package cn.tryzub.mig29.network;

import cn.tryzub.mig29.Mig29Mod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Mig29Mod.MOD_ID, "mig29"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);
    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(FlightInputPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FlightInputPacket::encode).decoder(FlightInputPacket::decode)
                .consumerMainThread(FlightInputPacket::handle).add();
        CHANNEL.messageBuilder(MountPlanePacket.class, id, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MountPlanePacket::encode).decoder(MountPlanePacket::decode)
                .consumerMainThread(MountPlanePacket::handle).add();
    }
    public static void sendInput(FlightInputPacket packet) {
        CHANNEL.sendToServer(packet);
    }
    public static void requestMount(int planeId) { CHANNEL.sendToServer(new MountPlanePacket(planeId)); }
    private ModNetwork() {}
}
