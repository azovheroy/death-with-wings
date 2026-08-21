package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientExplosionSound;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record PlayExplosionSoundPacket(double x, double y, double z, float power) {
    public static void encode(PlayExplosionSoundPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
        buf.writeFloat(packet.power);
    }

    public static PlayExplosionSoundPacket decode(FriendlyByteBuf buf) {
        return new PlayExplosionSoundPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat());
    }

    public static void handle(PlayExplosionSoundPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientExplosionSound.play(packet.x, packet.y, packet.z, packet.power));
    }
}
