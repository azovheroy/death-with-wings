package com.tryzub.isometricatlas.client;

import com.mojang.logging.LogUtils;
import com.tryzub.isometricatlas.client.render.WorldSceneRenderer;
import com.tryzub.deathwithwings.client.EconomyClientState;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class LiveImageSettings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FILE_NAME = "deathwithwings-live-image.properties";
    private static Mode mode = Mode.ON;
    private static boolean loaded;

    private LiveImageSettings() {
    }

    public static Mode mode() {
        load();
        return mode;
    }

    public static boolean enabled() {
        return mode() != Mode.OFF;
    }

    public static boolean accessEnabled() {
        return enabled() && EconomyClientState.reconnaissanceUnlocked();
    }

    public static long minimapFrameIntervalNanos() {
        return mode() == Mode.LOW ? 200_000_000L : 50_000_000L;
    }

    public static long atlasIdleFrameIntervalNanos() {
        return mode() == Mode.LOW ? 250_000_000L : 66_666_667L;
    }

    public static long atlasDragFrameIntervalNanos() {
        return mode() == Mode.LOW ? 300_000_000L : 100_000_000L;
    }

    public static void setMode(Mode selectedMode) {
        load();
        mode = selectedMode;
        save();
        if (mode == Mode.OFF) {
            WorldSceneRenderer.INSTANCE.close();
        }
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            mode = Mode.valueOf(properties.getProperty("mode", Mode.ON.name()));
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not load live image settings", exception);
            mode = Mode.ON;
        }
    }

    private static void save() {
        Path path = configPath();
        Properties properties = new Properties();
        properties.setProperty("mode", mode.name());
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "Death with Wings live image settings");
            }
        } catch (IOException exception) {
            LOGGER.warn("Could not save live image settings", exception);
        }
    }

    private static Path configPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve(FILE_NAME);
    }

    public enum Mode {
        ON("options.isometricatlas.live_feed.on"),
        LOW("options.isometricatlas.live_feed.low"),
        OFF("options.isometricatlas.live_feed.off");

        private final String translationKey;

        Mode(String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            return translationKey;
        }
    }
}
