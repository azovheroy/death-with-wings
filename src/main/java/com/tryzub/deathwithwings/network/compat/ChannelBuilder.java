package com.tryzub.deathwithwings.network.compat;

import net.minecraft.resources.ResourceLocation;

/**
 * Small source-compatibility builder used while retaining the mod's established
 * packet codecs on NeoForge's payload networking API.
 */
public final class ChannelBuilder {
    private final ResourceLocation name;
    private int protocolVersion = 1;

    private ChannelBuilder(ResourceLocation name) {
        this.name = name;
    }

    public static ChannelBuilder named(ResourceLocation name) {
        return new ChannelBuilder(name);
    }

    public static ChannelBuilder named(String name) {
        return named(ResourceLocation.parse(name));
    }

    public ChannelBuilder networkProtocolVersion(int protocolVersion) {
        this.protocolVersion = protocolVersion;
        return this;
    }

    public SimpleChannel simpleChannel() {
        return new SimpleChannel(name, protocolVersion);
    }
}
