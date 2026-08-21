package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ArtilleryClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record ArtilleryStrikeStatePacket(
        int remainingTicks,
        int firstImpactTicks) {
    public static void encode(
            ArtilleryStrikeStatePacket packet,
        FriendlyByteBuf buf) {
        buf.writeVarInt(packet.remainingTicks);
        buf.writeVarInt(packet.firstImpactTicks);
    }

    public static ArtilleryStrikeStatePacket decode(FriendlyByteBuf buf) {
        return new ArtilleryStrikeStatePacket(
                buf.readVarInt(),
                buf.readVarInt());
    }

    public static void handle(
            ArtilleryStrikeStatePacket packet,
            Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ArtilleryClientState.update(
                        packet.remainingTicks,
                        packet.firstImpactTicks));
    }
}
