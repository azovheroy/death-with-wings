package com.tryzub.deathwithwings.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Requests authoritative mob-effect data for the entity under the visor crosshair. */
public record RequestScannerEffectsPacket(int entityId) {
    public static void encode(RequestScannerEffectsPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
    }

    public static RequestScannerEffectsPacket decode(FriendlyByteBuf buf) {
        return new RequestScannerEffectsPacket(buf.readVarInt());
    }

    public static void handle(RequestScannerEffectsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }
        Entity entity = player.level().getEntity(packet.entityId);
        if (entity instanceof LivingEntity living && living.isAlive()) {
            ModNetworking.sendScannerEffects(player, ScannerEffectsPacket.from(living));
        } else {
            ModNetworking.sendScannerEffects(player, new ScannerEffectsPacket(packet.entityId, java.util.List.of()));
        }
    }
}
