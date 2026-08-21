package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.MissileClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record MissileStrikeStatePacket(int remainingTicks) {
    public static void encode(
            MissileStrikeStatePacket packet,
            FriendlyByteBuf buf) {
        buf.writeVarInt(packet.remainingTicks);
    }

    public static MissileStrikeStatePacket decode(FriendlyByteBuf buf) {
        return new MissileStrikeStatePacket(buf.readVarInt());
    }

    public static void handle(
            MissileStrikeStatePacket packet,
            Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> MissileClientState.update(
                        packet.remainingTicks));
    }
}
