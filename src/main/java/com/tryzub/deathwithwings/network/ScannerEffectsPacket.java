package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.client.ScannerEffectClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import net.minecraftforge.fml.DistExecutor;

import java.util.ArrayList;
import java.util.List;

public record ScannerEffectsPacket(int entityId, List<EffectEntry> effects) {
    public static ScannerEffectsPacket from(LivingEntity living) {
        List<EffectEntry> entries = new ArrayList<>();
        for (MobEffectInstance effect : living.getActiveEffects()) {
            entries.add(new EffectEntry(effect.getDescriptionId(), effect.getAmplifier(),
                    effect.getDuration(), effect.isInfiniteDuration()));
        }
        return new ScannerEffectsPacket(living.getId(), entries);
    }

    public static void encode(ScannerEffectsPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        buf.writeVarInt(packet.effects.size());
        for (EffectEntry effect : packet.effects) {
            buf.writeUtf(effect.descriptionId, 256);
            buf.writeVarInt(effect.amplifier);
            buf.writeVarInt(effect.duration);
            buf.writeBoolean(effect.infinite);
        }
    }

    public static ScannerEffectsPacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        int size = Math.min(128, buf.readVarInt());
        List<EffectEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new EffectEntry(buf.readUtf(256), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        }
        return new ScannerEffectsPacket(entityId, entries);
    }

    public static void handle(ScannerEffectsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ScannerEffectClientState.update(packet));
    }

    public record EffectEntry(String descriptionId, int amplifier, int duration, boolean infinite) {
    }
}
