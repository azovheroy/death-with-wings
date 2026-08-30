package com.tryzub.deathwithwings;

import cn.tryzub.mig29.Mig29Mod;
import com.mojang.logging.LogUtils;
import com.tryzub.deathwithwings.client.ClientDroneController;
import com.tryzub.deathwithwings.client.ClientAk47Controller;
import com.tryzub.deathwithwings.client.ClientIntercomController;
import com.tryzub.deathwithwings.client.ClientHudOverlay;
import com.tryzub.deathwithwings.client.EconomyClientController;
import com.tryzub.deathwithwings.client.DroneBombRenderer;
import com.tryzub.deathwithwings.client.TryzubRenderer;
import com.tryzub.deathwithwings.client.VampireDroneRenderer;
import com.tryzub.deathwithwings.client.FpvDroneRenderer;
import com.tryzub.deathwithwings.client.InvaderRenderer;
import com.tryzub.deathwithwings.client.InvisibleEntityRenderer;
import com.tryzub.deathwithwings.client.TolokaRenderer;
import com.tryzub.deathwithwings.client.RemoteControlGogglesLayer;
import com.tryzub.deathwithwings.client.RemoteControlGogglesModel;
import com.tryzub.deathwithwings.artillery.ArtilleryStrikeService;
import com.tryzub.deathwithwings.missile.MissileStrikeService;
import com.tryzub.deathwithwings.rocket.RocketStrikeService;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.event.TryzubEvents;
import com.tryzub.deathwithwings.event.EconomyEvents;
import com.tryzub.deathwithwings.event.EconomyCommands;
import com.tryzub.deathwithwings.event.DeserterTargetEvents;
import com.tryzub.deathwithwings.event.InvaderDaySpawner;
import com.tryzub.deathwithwings.event.RemoteHelmetEvents;
import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.item.ModBannerPatterns;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.network.ModNetworking;
import com.tryzub.deathwithwings.particle.ModParticles;
import com.tryzub.deathwithwings.particle.SmallGustParticle;
import com.tryzub.deathwithwings.recipe.ModRecipeSerializers;
import com.tryzub.deathwithwings.sound.ModSounds;
import com.tryzub.deathwithwings.strike.StrikeCoordinator;
import com.tryzub.deathwithwings.strike.StrikeChunkTickets;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

@Mod(DeathWithWingsMod.MODID)
public class DeathWithWingsMod {
    public static final String MODID = "deathwithwings";
    public static final Logger LOGGER = LogUtils.getLogger();
    private MobSpawnSettings.SpawnerData commonInvaderSpawns;
    private MobSpawnSettings.SpawnerData sunflowerInvaderSpawns;

    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main", () ->
            CreativeModeTab.builder()
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .title(Component.translatable("itemGroup.deathwithwings"))
                    .icon(() -> ModItems.TAB_ICON.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.VAMPIRE.get());
                        output.accept(ModItems.FPV.get());
                        output.accept(ModItems.TOLOKA.get());
                        output.accept(ModItems.LAVA_TOLOKA.get());
                        output.accept(ModItems.REMOTE_CONTROL_VISOR.get());
                        output.accept(ModItems.LEATHER_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.CHAINMAIL_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.IRON_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.GOLDEN_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.DIAMOND_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.NETHERITE_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.TURTLE_REMOTE_CONTROL_HELMET.get());
                        output.accept(ModItems.INTERCOM.get());
                        output.accept(ModItems.BOMB.get());
                        output.accept(ModItems.BLANK_BOMB.get());
                        output.accept(ModItems.BULLET.get());
                        output.accept(ModItems.DRONE_REPAIR_KIT.get());
                        output.accept(ModItems.TRYZUB.get());
                        output.accept(ModItems.TRYZUB_BANNER_PATTERN.get());
                        output.accept(Ak47Item.createLoaded());
                        output.accept(ModItems.INVADER_SPAWN_EGG.get());
                        output.accept(cn.tryzub.mig29.registry.ModItems.MIG29_DEPLOYER.get());
                        output.accept(cn.tryzub.mig29.registry.ModItems.MISSILE.get());
                    })
                    .build());

    public DeathWithWingsMod(FMLJavaModLoadingContext context) {
        Mig29Mod.integrate(context);
        ModGameRules.bootstrap();
        IEventBus modBus = context.getModEventBus();
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::registerAttributes);
        modBus.addListener(this::registerSpawnPlacements);
        ModEntities.ENTITY_TYPES.register(modBus);
        ModBannerPatterns.BANNER_PATTERNS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUND_EVENTS.register(modBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        CREATIVE_TABS.register(modBus);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(TryzubEvents.class);
        MinecraftForge.EVENT_BUS.register(EconomyEvents.class);
        MinecraftForge.EVENT_BUS.register(EconomyCommands.class);
        MinecraftForge.EVENT_BUS.register(DeserterTargetEvents.class);
        MinecraftForge.EVENT_BUS.register(RemoteHelmetEvents.class);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetworking.register();
            StrikeChunkTickets.registerCleanupCallback();
        });
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.INVADER.get(), InvaderEntity.createAttributes().build());
        event.put(ModEntities.DESERTER.get(), InvaderEntity.createAttributes().build());
    }

    private void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(
                ModEntities.INVADER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                InvaderEntity::checkInvaderSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    @SubscribeEvent
    public void addInvaderSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != net.minecraft.world.entity.MobCategory.MONSTER) {
            return;
        }

        Holder<Biome> biome = event.getLevel().getBiome(event.getPos());
        if (!isInvaderSpawnBiome(biome)
                || event.getSpawnerDataList().stream().anyMatch(data -> data.type == ModEntities.INVADER.get())) {
            return;
        }

        if (biome.is(Biomes.SUNFLOWER_PLAINS)) {
            if (sunflowerInvaderSpawns == null) {
                sunflowerInvaderSpawns = new MobSpawnSettings.SpawnerData(ModEntities.INVADER.get(), 95, 4, 4);
            }
            event.addSpawnerData(sunflowerInvaderSpawns);
        } else {
            if (commonInvaderSpawns == null) {
                commonInvaderSpawns = new MobSpawnSettings.SpawnerData(ModEntities.INVADER.get(), 95, 2, 2);
            }
            event.addSpawnerData(commonInvaderSpawns);
        }
    }

    @SubscribeEvent
    public void tickInvaderDaySpawner(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        InvaderDaySpawner.tick(event);
        if (event.level instanceof ServerLevel serverLevel) {
            ArtilleryStrikeService.tick(serverLevel);
            MissileStrikeService.tick(serverLevel);
            RocketStrikeService.tick(serverLevel);
        }
    }

    @SubscribeEvent
    public void serverStopped(ServerStoppedEvent event) {
        ArtilleryStrikeService.reset();
        MissileStrikeService.reset();
        RocketStrikeService.reset();
        StrikeCoordinator.reset();
    }

    public static boolean isInvaderSpawnBiome(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_FOREST)
                || biome.is(BiomeTags.IS_TAIGA)
                || biome.is(Biomes.PLAINS)
                || biome.is(Biomes.SUNFLOWER_PLAINS)
                || biome.is(Biomes.SNOWY_PLAINS)
                || biome.is(Biomes.MEADOW);
    }

    @SubscribeEvent
    public void allowInvaderSpawnerPlacement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType() == ModEntities.INVADER.get()
                && event.getSpawnType() == MobSpawnType.SPAWNER) {
            event.setResult(Event.Result.ALLOW);
        }
    }

    @SubscribeEvent
    public void allowInvaderSpawnerPosition(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType() == ModEntities.INVADER.get()
                && event.getSpawnType() == MobSpawnType.SPAWNER) {
            event.setResult(Event.Result.ALLOW);
        }
    }

    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(
                    ModItems.TRYZUB.get(),
                    new ResourceLocation("minecraft", "throwing"),
                    (stack, level, livingEntity, seed) -> livingEntity != null
                            && livingEntity.isUsingItem()
                            && livingEntity.getUseItem() == stack ? 1.0F : 0.0F));
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.VAMPIRE.get(), VampireDroneRenderer::new);
            event.registerEntityRenderer(ModEntities.FPV.get(), FpvDroneRenderer::new);
            event.registerEntityRenderer(ModEntities.TOLOKA.get(), TolokaRenderer::new);
            event.registerEntityRenderer(ModEntities.LAVA_TOLOKA.get(), TolokaRenderer::new);
            event.registerEntityRenderer(ModEntities.DRONE_BOMB.get(), DroneBombRenderer::new);
            event.registerEntityRenderer(ModEntities.TRYZUB.get(), TryzubRenderer::new);
            event.registerEntityRenderer(ModEntities.AK_BULLET.get(), InvisibleEntityRenderer::new);
            event.registerEntityRenderer(ModEntities.INVADER.get(), InvaderRenderer::new);
            event.registerEntityRenderer(ModEntities.DESERTER.get(), InvaderRenderer::new);
        }

        @SubscribeEvent
        public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(RemoteControlGogglesModel.LAYER, RemoteControlGogglesModel::createLayer);
        }

        @SubscribeEvent
        public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                var renderer = event.<net.minecraft.client.renderer.entity.player.PlayerRenderer>getPlayerSkin(skin);
                if (renderer != null) {
                    renderer.addLayer(new RemoteControlGogglesLayer(renderer, event.getEntityModels()));
                }
            }
        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            ClientDroneController.registerKeys(event);
            EconomyClientController.registerKeys(event);
            ClientAk47Controller.register();
            ClientIntercomController.register();
        }

        @SubscribeEvent
        public static void registerGuiOverlays(RegisterGuiOverlaysEvent event) {
            ClientHudOverlay.register(event);
        }

        @SubscribeEvent
        public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModParticles.SMALL_GUST.get(), SmallGustParticle.Provider::new);
        }
    }
}
