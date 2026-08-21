package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.EconomyClientState;
import com.tryzub.deathwithwings.economy.EconomySnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

public record EconomySyncPacket(
        int pointTenths,
        long money,
        long fundraiserAmount,
        long fundraiserRemainingTicks,
        long fundraiserTotalTicks,
        long fundraiserCooldownTicks,
        boolean reconnaissanceUnlocked) {

    public EconomySyncPacket(EconomySnapshot snapshot) {
        this(snapshot.pointTenths(), snapshot.money(), snapshot.fundraiserAmount(),
                snapshot.fundraiserRemainingTicks(), snapshot.fundraiserTotalTicks(),
                snapshot.fundraiserCooldownTicks(), snapshot.reconnaissanceUnlocked());
    }

    public static void encode(EconomySyncPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.pointTenths);
        buf.writeVarLong(packet.money);
        buf.writeVarLong(packet.fundraiserAmount);
        buf.writeVarLong(packet.fundraiserRemainingTicks);
        buf.writeVarLong(packet.fundraiserTotalTicks);
        buf.writeVarLong(packet.fundraiserCooldownTicks);
        buf.writeBoolean(packet.reconnaissanceUnlocked);
    }

    public static EconomySyncPacket decode(FriendlyByteBuf buf) {
        return new EconomySyncPacket(
                buf.readVarInt(),
                buf.readVarLong(),
                buf.readVarLong(),
                buf.readVarLong(),
                buf.readVarLong(),
                buf.readVarLong(),
                buf.readBoolean());
    }

    public static void handle(EconomySyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EconomyClientState.update(packet));
    }
}
