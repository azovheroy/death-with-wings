package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.RocketClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.DistExecutor;

public record RocketStrikeStatePacket(
        int remainingTicks,
        int firstImpactTicks) {
    public static void encode(RocketStrikeStatePacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.remainingTicks);
        buf.writeVarInt(packet.firstImpactTicks);
    }

    public static RocketStrikeStatePacket decode(FriendlyByteBuf buf) {
        return new RocketStrikeStatePacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(
            RocketStrikeStatePacket packet,
            CustomPayloadEvent.Context context) {
        DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> RocketClientState.update(
                        packet.remainingTicks,
                        packet.firstImpactTicks));
    }
}
