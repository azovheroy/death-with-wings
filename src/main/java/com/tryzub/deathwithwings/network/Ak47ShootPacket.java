package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record Ak47ShootPacket(boolean automatic) {
    public static void encode(Ak47ShootPacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.automatic);
    }

    public static Ak47ShootPacket decode(FriendlyByteBuf buf) {
        return new Ak47ShootPacket(buf.readBoolean());
    }

    public static void handle(Ak47ShootPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.is(ModItems.AK47.get())) {
            Ak47Item.shootFromPlayer(player, stack, Ak47Item.isAutomatic(stack));
        }
    }
}
