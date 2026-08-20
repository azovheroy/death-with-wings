package com.tryzub.isometricatlas.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ClientKeyMappings {
    private static final String CATEGORY = "key.categories.deathwithwings";

    public static final KeyMapping OPEN_MAP = new KeyMapping(
            "key.isometricatlas.open_map",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_I,
            CATEGORY);

    public static final KeyMapping CYCLE_MINIMAP_ZOOM = new KeyMapping(
            "key.isometricatlas.cycle_minimap_zoom",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            CATEGORY);

    private ClientKeyMappings() {
    }
}
