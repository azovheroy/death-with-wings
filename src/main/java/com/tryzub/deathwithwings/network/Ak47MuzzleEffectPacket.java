package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ClientAk47Effects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record Ak47MuzzleEffectPacket(
        double x,
        double y,
        double z,
        double dx,
        double dy,
        double dz,
        float pitch) {
    public static void encode(Ak47MuzzleEffectPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
        buf.writeDouble(packet.dx);
        buf.writeDouble(packet.dy);
        buf.writeDouble(packet.dz);
        buf.writeFloat(packet.pitch);
    }

    public static Ak47MuzzleEffectPacket decode(FriendlyByteBuf buf) {
        return new Ak47MuzzleEffectPacket(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat());
    }

    public static void handle(Ak47MuzzleEffectPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientAk47Effects.playMuzzleEffect(
                        packet.x,
                        packet.y,
                        packet.z,
                        packet.dx,
                        packet.dy,
                        packet.dz,
                        packet.pitch));
    }
}
