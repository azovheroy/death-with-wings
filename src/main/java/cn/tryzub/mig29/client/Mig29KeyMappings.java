package cn.tryzub.mig29.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Aircraft bindings integrated into the host mod's single controls category. */
public final class Mig29KeyMappings {
    private static final String CATEGORY = "key.categories.deathwithwings";
    public static final KeyMapping TOGGLE_GEAR = key("key.deathwithwings.toggle_gear", GLFW.GLFW_KEY_G);
    public static final KeyMapping TOGGLE_ENGINE = key("key.deathwithwings.toggle_engine", GLFW.GLFW_KEY_U);

    private static KeyMapping key(String translation, int defaultKey) {
        return new KeyMapping(translation, InputConstants.Type.KEYSYM, defaultKey, CATEGORY);
    }
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_GEAR); event.register(TOGGLE_ENGINE);
    }
    private Mig29KeyMappings() {}
}
