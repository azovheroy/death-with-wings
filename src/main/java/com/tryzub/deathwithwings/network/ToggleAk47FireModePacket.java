package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ToggleAk47FireModePacket() {
    public static void encode(ToggleAk47FireModePacket packet, FriendlyByteBuf buf) {
    }

    public static ToggleAk47FireModePacket decode(FriendlyByteBuf buf) {
        return new ToggleAk47FireModePacket();
    }

    public static void handle(ToggleAk47FireModePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.is(ModItems.AK47.get())) {
            Ak47Item.toggleAutomatic(stack);
        }
    }
}
