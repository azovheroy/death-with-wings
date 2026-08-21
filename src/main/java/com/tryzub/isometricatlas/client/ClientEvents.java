package com.tryzub.isometricatlas.client;

import com.tryzub.isometricatlas.IsometricAtlas;
import com.tryzub.isometricatlas.client.screen.AtlasScreen;
import com.tryzub.isometricatlas.client.render.WorldSceneRenderer;
import com.tryzub.deathwithwings.client.ArtilleryClientState;
import com.tryzub.deathwithwings.client.MissileClientState;
import com.tryzub.deathwithwings.client.EconomyClientState;
import com.tryzub.deathwithwings.client.StrikeDropSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import com.mojang.serialization.Codec;

public final class ClientEvents {
    private ClientEvents() {
    }

    @Mod.EventBusSubscriber(
            modid = IsometricAtlas.MOD_ID,
            bus = Mod.EventBusSubscriber.Bus.MOD,
            value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {
        }

        @SubscribeEvent
        public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(ClientKeyMappings.OPEN_MAP);
            event.register(ClientKeyMappings.CYCLE_MINIMAP_ZOOM);
        }

    }

    @Mod.EventBusSubscriber(
            modid = IsometricAtlas.MOD_ID,
            bus = Mod.EventBusSubscriber.Bus.FORGE,
            value = Dist.CLIENT)
    public static final class ForgeBus {
        private ForgeBus() {
        }

        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft minecraft = Minecraft.getInstance();
            MinimapHud.installHudLayer(minecraft);
            if (LiveImageSettings.accessEnabled()) {
                MapManager.INSTANCE.tick(minecraft);
            }

            boolean mapBlocked = MapAccessGuard.isBlocked(minecraft);
            if (mapBlocked && minecraft.screen instanceof AtlasScreen) {
                minecraft.setScreen(null);
            }

            while (ClientKeyMappings.OPEN_MAP.consumeClick()) {
                if (!mapBlocked
                        && LiveImageSettings.accessEnabled()
                        && minecraft.level != null
                        && minecraft.screen == null
                        && MapManager.INSTANCE.isRenderReady()) {
                    minecraft.setScreen(new AtlasScreen(MapManager.INSTANCE));
                }
            }

            while (ClientKeyMappings.CYCLE_MINIMAP_ZOOM.consumeClick()) {
                if (!mapBlocked
                        && LiveImageSettings.accessEnabled()
                        && minecraft.player != null
                        && minecraft.screen == null) {
                    MapManager.INSTANCE.cycleMinimapZoom();
                }
            }
        }

        @SubscribeEvent
        public static void addVideoSetting(ScreenEvent.Init.Post event) {
            if (!(event.getScreen() instanceof VideoSettingsScreen)) {
                return;
            }
            OptionsList optionsList = event.getScreen().children().stream()
                    .filter(OptionsList.class::isInstance)
                    .map(OptionsList.class::cast)
                    .findFirst()
                    .orElse(null);
            if (optionsList == null) {
                return;
            }
            OptionInstance<LiveImageSettings.Mode> liveFeed = new OptionInstance<>(
                    "options.isometricatlas.live_feed",
                    OptionInstance.noTooltip(),
                    (caption, mode) -> Options.genericValueLabel(
                            caption, Component.translatable(mode.translationKey())),
                    new OptionInstance.Enum<>(
                            List.of(LiveImageSettings.Mode.values()),
                            Codec.STRING.xmap(LiveImageSettings.Mode::valueOf, LiveImageSettings.Mode::name)),
                    LiveImageSettings.mode(),
                    LiveImageSettings::setMode);
            OptionInstance<Boolean> strikeDrops = OptionInstance.createBoolean(
                    "options.deathwithwings.strike_block_drops",
                    StrikeDropSettings.dropDestroyedBlocks(),
                    StrikeDropSettings::setDropDestroyedBlocks);
            optionsList.addSmall(new OptionInstance<?>[]{liveFeed, strikeDrops});
        }

        @SubscribeEvent
        public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            WorldSceneRenderer.INSTANCE.close();
            MapManager.INSTANCE.disconnect();
            ArtilleryClientState.update(0, 0);
            MissileClientState.update(0);
            EconomyClientState.reset();
        }

        @SubscribeEvent
        public static void chunkUnload(ChunkEvent.Unload event) {
            if (!LiveImageSettings.accessEnabled()) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            if (event.getLevel() instanceof ClientLevel level
                    && event.getChunk() instanceof LevelChunk chunk
                    && minecraft.level == level) {
                MapManager.INSTANCE.chunkUnloaded(level, chunk);
            }
        }

        @SubscribeEvent
        public static void chunkLoad(ChunkEvent.Load event) {
            if (!LiveImageSettings.accessEnabled()) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            if (event.getLevel() instanceof ClientLevel level
                    && event.getChunk() instanceof LevelChunk chunk
                    && minecraft.level == level) {
                MapManager.INSTANCE.chunkLoaded(level, chunk);
            }
        }
    }
}
