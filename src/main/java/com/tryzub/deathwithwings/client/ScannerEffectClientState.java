package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.network.ScannerEffectsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

import java.util.List;
import java.util.Locale;

/** Small client cache backed by an authoritative server response. */
public final class ScannerEffectClientState {
    private static int entityId = Integer.MIN_VALUE;
    private static long lastRequestTick = Long.MIN_VALUE;
    private static List<ScannerEffectsPacket.EffectEntry> effects = List.of();

    public static String getLine(int requestedEntityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return "";
        }
        long tick = minecraft.level.getGameTime();
        if (requestedEntityId != entityId || tick - lastRequestTick >= 5L) {
            if (requestedEntityId != entityId) {
                entityId = requestedEntityId;
                effects = List.of();
            }
            lastRequestTick = tick;
            ModNetworking.requestScannerEffects(requestedEntityId);
        }

        StringBuilder line = new StringBuilder();
        for (ScannerEffectsPacket.EffectEntry effect : effects) {
            if (!line.isEmpty()) line.append(", ");
            line.append(I18n.get(effect.descriptionId()));
            if (effect.amplifier() > 0) line.append(' ').append(toRoman(effect.amplifier() + 1));
            if (!effect.infinite()) {
                int seconds = Math.max(0, effect.duration() / 20);
                line.append(String.format(Locale.ROOT, " %d:%02d", seconds / 60, seconds % 60));
            }
        }
        return line.toString();
    }

    private static String toRoman(int value) {
        if (value <= 0 || value > 3999) return Integer.toString(value);
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] numerals = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            while (value >= values[i]) {
                value -= values[i];
                result.append(numerals[i]);
            }
        }
        return result.toString();
    }

    public static void update(ScannerEffectsPacket packet) {
        if (packet.entityId() == entityId) {
            effects = List.copyOf(packet.effects());
        }
    }

    private ScannerEffectClientState() {
    }
}
