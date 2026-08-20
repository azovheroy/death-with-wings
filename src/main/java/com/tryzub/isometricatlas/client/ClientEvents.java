package com.tryzub.isometricatlas.client;

import com.tryzub.isometricatlas.IsometricAtlas;
import com.tryzub.isometricatlas.client.screen.AtlasScreen;
import com.tryzub.isometricatlas.client.render.WorldSceneRenderer;
import com.tryzub.deathwithwings.client.ArtilleryClientState;
import com.tryzub.deathwithwings.client.MissileClientState;
import com.tryzub.deathwithwings.client.EconomyClientState;
import com.tryzub.deathwithwings.client.StrikeDropSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.util.List;

public final class ClientEvents {
    private ClientEvents() {
    }

    @net.neoforged.fml.common.EventBusSubscriber(
            modid = IsometricAtlas.MOD_ID,
            bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD,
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

    @net.neoforged.fml.common.EventBusSubscriber(
            modid = IsometricAtlas.MOD_ID,
            bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME,
            value = Dist.CLIENT)
    public static final class ForgeBus {
        private ForgeBus() {
        }

        @SubscribeEvent
        public static void clientTick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (LiveImageSettings.accessEnabled()) {
                MapManager.INSTANCE.tick(minecraft);
            }

            while (ClientKeyMappings.OPEN_MAP.consumeClick()) {
                if (LiveImageSettings.accessEnabled()
                        && minecraft.level != null
                        && minecraft.screen == null
                        && MapManager.INSTANCE.isRenderReady()) {
                    minecraft.setScreen(new AtlasScreen(MapManager.INSTANCE));
                }
            }

            while (ClientKeyMappings.CYCLE_MINIMAP_ZOOM.consumeClick()) {
                if (LiveImageSettings.accessEnabled()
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
            CycleButton<LiveImageSettings.Mode> button =
                     CycleButton.<LiveImageSettings.Mode>builder(
                                     mode -> Component.translatable(mode.translationKey()))
                            .withValues(List.of(LiveImageSettings.Mode.values()))
                            .withInitialValue(LiveImageSettings.mode())
                            .create(
                                    0,
                                    0,
                                    150,
                                    20,
                                     Component.translatable("options.isometricatlas.live_feed"),
                                    (cycleButton, mode) ->
                                            LiveImageSettings.setMode(mode));
            optionsList.addSmall(List.of(button));
            CycleButton<Boolean> strikeDrops = CycleButton.onOffBuilder(
                            StrikeDropSettings.dropDestroyedBlocks())
                    .create(0, 0, 150, 20,
                            Component.translatable("options.deathwithwings.strike_block_drops"),
                            (cycleButton, value) -> StrikeDropSettings.setDropDestroyedBlocks(value));
            optionsList.addSmall(List.of(strikeDrops));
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
