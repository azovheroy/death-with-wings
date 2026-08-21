package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record CancelFundraiserPacket() {
    public static void encode(CancelFundraiserPacket packet, FriendlyByteBuf buf) {
    }

    public static CancelFundraiserPacket decode(FriendlyByteBuf buf) {
        return new CancelFundraiserPacket();
    }

    public static void handle(CancelFundraiserPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            EconomyService.cancelFundraiser(player);
        }
    }
}
