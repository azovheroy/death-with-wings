package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.item.IntercomItem;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.tryzub.deathwithwings.network.compat.LegacyPacketContext;

public record ToggleIntercomModePacket() {
    public static void encode(ToggleIntercomModePacket packet, FriendlyByteBuf buf) {
    }

    public static ToggleIntercomModePacket decode(FriendlyByteBuf buf) {
        return new ToggleIntercomModePacket();
    }

    public static void handle(ToggleIntercomModePacket packet, LegacyPacketContext context) {
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (stack.is(ModItems.INTERCOM.get())) {
            IntercomItem.cycleMode(stack);
        }
    }
}
