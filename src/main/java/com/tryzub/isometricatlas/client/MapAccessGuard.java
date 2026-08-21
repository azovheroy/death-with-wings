package com.tryzub.isometricatlas.client;

import cn.tryzub.mig29.entity.Mig29Entity;
import com.tryzub.deathwithwings.client.ClientDroneController;
import net.minecraft.client.Minecraft;

/** Central visibility/input guard for views that must own the complete screen. */
public final class MapAccessGuard {
    private MapAccessGuard() {
    }

    public static boolean isBlocked(Minecraft minecraft) {
        return ClientDroneController.isControlling()
                || minecraft.player != null
                && minecraft.player.getVehicle() instanceof Mig29Entity;
    }
}
