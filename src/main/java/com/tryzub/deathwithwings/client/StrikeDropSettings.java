package com.tryzub.deathwithwings.client;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StrikeDropSettings {
    private static final String FILE_NAME = "deathwithwings-client.properties";
    private static boolean loaded;
    private static boolean dropDestroyedBlocks = true;

    private StrikeDropSettings() {}

    public static boolean dropDestroyedBlocks() {
        load();
        return dropDestroyedBlocks;
    }

    public static void setDropDestroyedBlocks(boolean value) {
        load();
        dropDestroyedBlocks = value;
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE_NAME);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "strikeDestroyedBlocksDrop=" + value + System.lineSeparator());
        } catch (IOException ignored) {
        }
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) return;
        try {
            for (String line : Files.readAllLines(file)) {
                if (line.startsWith("strikeDestroyedBlocksDrop=")) {
                    dropDestroyedBlocks = Boolean.parseBoolean(line.substring(line.indexOf('=') + 1).trim());
                }
            }
        } catch (IOException ignored) {
        }
    }
}
