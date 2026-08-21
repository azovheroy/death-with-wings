package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ReloadAk47Packet() {
    public static void encode(ReloadAk47Packet packet, FriendlyByteBuf buf) {
    }

    public static ReloadAk47Packet decode(FriendlyByteBuf buf) {
        return new ReloadAk47Packet();
    }

    public static void handle(ReloadAk47Packet packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.is(ModItems.AK47.get())) {
            Ak47Item.reloadFromInventory(player, stack);
        }
    }
}
