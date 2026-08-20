package com.tryzub.deathwithwings.network.compat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Adapter exposing the two context operations used by the original packets. */
public final class LegacyPacketContext {
    private final IPayloadContext delegate;

    LegacyPacketContext(IPayloadContext delegate) {
        this.delegate = delegate;
    }

    public ServerPlayer getSender() {
        return delegate.player() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    public boolean isClientSide() {
        return delegate.player().level().isClientSide();
    }

    public void setPacketHandled(boolean handled) {
        // NeoForge payload handlers are considered handled once this callback returns.
    }
}
