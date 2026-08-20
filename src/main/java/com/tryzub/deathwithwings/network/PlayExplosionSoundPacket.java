package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientExplosionSound;
import net.minecraft.network.FriendlyByteBuf;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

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

    public static void handle(PlayExplosionSoundPacket packet, LegacyPacketContext context) {
        if (context.isClientSide()) {
            ClientExplosionSound.play(packet.x, packet.y, packet.z, packet.power);
        }
    }
}
