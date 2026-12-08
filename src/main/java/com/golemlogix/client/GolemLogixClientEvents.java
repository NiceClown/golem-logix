package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class GolemLogixClientEvents {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.MANA_SATURATOR.get(), ManaSaturatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ATLAS_CORE.get(), AtlasCoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SNOW_PIPE.get(), SnowPipeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COPPER_DRIVE_BAY.get(), DriveBayRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TERMINAL.get(), TerminalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_CALCULATOR.get(), CryoCalculatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COOLING_COPROCESSOR.get(), CoolingCoprocessorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RECIPE_MONITOR.get(), RecipeMonitorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COPPER_TANK.get(), CopperTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FORMATION_BUS.get(), FormationBusRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANNIHILATION_BUS.get(), AnnihilationBusRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.INTERFACE.get(), InterfaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ATLANT_HEAD.get(), AtlantHeadRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_MAINFRAME.get(), CryoMainframeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ETERNAL_FROST_RESONATOR.get(), EternalFrostResonatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARD_CATALOG.get(), CardCatalogRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SCHEMATIC_CONCENTRATOR.get(), ConcentratorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TELEGRAPH.get(), TelegraphRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_JAR.get(), CryoJarRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DISTILLATION_TOWER.get(), DistillationTowerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_MIXER.get(), CryoMixerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_PUMP.get(), CryoPumpRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STOCK_MANOMETER.get(), StockManometerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STOCK_REQUESTER.get(), StockRequesterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_DIODE.get(), CryoDiodeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CHANNEL_COUNTER.get(), ChannelCounterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PERISCOPE.get(), PeriscopeEyeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.VIS_CONDENSER.get(), VisCondenserRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ESSENTIA_CAULDRON.get(), EssentiaCauldronRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PROMETHEUS_CAGE.get(), PrometheusCageRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.OUIJA_BOARD.get(), OuijaBoardRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SECURITY_TERMINAL.get(), SecurityTerminalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PATTERN_ENCODER.get(), PatternEncoderRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LOGICAL_MANA_RECEIVER.get(), LogicalManaReceiverRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.REEL_REWINDER.get(), ReelRewinderRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CopperGolemPuppet.LAYER, CopperGolemPuppet::createLayer);
    }

    /** Moving parts from separate models: coprocessor fins, interface turbines, atlant head, pipe plugs. */
    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(CoolingCoprocessorRenderer.FIN);
        event.register(InterfaceRenderer.TURBINE);
        event.register(InterfaceRenderer.PENDULUM);
        event.register(AtlantHeadRenderer.HEAD);
        event.register(SnowPipeRenderer.PLUG_BASIC);
        event.register(SnowPipeRenderer.PLUG_DENSE);
        event.register(SnowPipeRenderer.DOCK_BASIC);
        event.register(SnowPipeRenderer.DOCK_DENSE);
        event.register(CryoDiodeRenderer.WHEEL);
        event.register(SnowPipeRenderer.LAMP_BASIC);
        event.register(SnowPipeRenderer.LAMP_DENSE);
        event.register(SnowPipeRenderer.LAMP_BASIC_WIDE);
        event.register(SnowPipeRenderer.LAMP_DENSE_WIDE);
    }

    /** Rune glow layers on top of the mod's models. */
    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        GlowModels.wrap(event.getModels());
        // a written punch card shows its result while Shift is held
        var card = net.minecraft.client.resources.model.ModelResourceLocation.inventory(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.golemlogix.GolemLogixMod.MOD_ID, "copper_punch_card"));
        event.getModels().computeIfPresent(card, (k, m) -> new PunchCardModel(m));
        var diamondCard = net.minecraft.client.resources.model.ModelResourceLocation.inventory(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.golemlogix.GolemLogixMod.MOD_ID, "diamond_punch_card"));
        event.getModels().computeIfPresent(diamondCard, (k, m) -> new PunchCardModel(m));
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TERMINAL.get(), TerminalScreen::new);
        event.register(ModMenus.DRIVE_BAY.get(), DriveBayScreen::new);
        event.register(ModMenus.CRYO_VOID_VALVE.get(), CryoVoidValveScreen::new);
        event.register(ModMenus.BUS.get(), BusScreen::new);
        event.register(ModMenus.ANNIHILATION_BUS.get(), AnnihilationBusScreen::new);
        event.register(ModMenus.PATTERN_ENCODER.get(), PatternEncoderScreen::new);
        event.register(ModMenus.PATTERN_PROVIDER.get(), PatternProviderScreen::new);
        event.register(ModMenus.CALCULATOR.get(), CalculatorScreen::new);
        event.register(ModMenus.RECIPE_MONITOR.get(), RecipeMonitorScreen::new);
        event.register(ModMenus.INTERFACE.get(), InterfaceScreen::new);
        event.register(ModMenus.MAINFRAME.get(), MainframeScreen::new);
        event.register(ModMenus.DISTILLATION_TOWER.get(), DistillationTowerScreen::new);
        event.register(ModMenus.CRYO_MIXER.get(), CryoMixerScreen::new);
        event.register(ModMenus.CRYO_PUMP.get(), CryoPumpScreen::new);
        event.register(ModMenus.CARD_CATALOG.get(), CardCatalogScreen::new);
        event.register(ModMenus.CONCENTRATOR.get(), ConcentratorScreen::new);
        event.register(ModMenus.TELEGRAPH.get(), TelegraphScreen::new);
        event.register(ModMenus.STOCK_MANOMETER.get(), StockManometerScreen::new);
        event.register(ModMenus.STOCK_REQUESTER.get(), StockRequesterScreen::new);
        event.register(ModMenus.SECURITY_TERMINAL.get(), SecurityTerminalScreen::new);
        event.register(ModMenus.VIS_CONDENSER.get(), VisCondenserScreen::new);
        event.register(ModMenus.ESSENTIA_CAULDRON.get(), EssentiaCauldronScreen::new);
        event.register(ModMenus.PROMETHEUS_CAGE.get(), PrometheusCageScreen::new);
        event.register(ModMenus.OUIJA_BOARD.get(), OuijaBoardScreen::new);
        event.register(ModMenus.LOGICAL_MANA_RECEIVER.get(), LogicalManaReceiverScreen::new);
        event.register(ModMenus.REEL_REWINDER.get(), ReelRewinderScreen::new);
        event.register(ModMenus.DIAMOND_CARD.get(), DiamondCardScreen::new);
        event.register(ModMenus.AETHERIAL_ASPIRATOR.get(), AetherialAspiratorScreen::new);
    }

    @SubscribeEvent
    public static void registerClientCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        com.golemlogix.integration.botania.BotaniaCompat.registerClientCapabilities(event);
    }

    /** Liquid Cryo-Source textures (tanks, basins, JEI, the planner). */
    @SubscribeEvent
    public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        var still = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/cryo_source_still");
        var flow = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/cryo_source_flow");
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override
            public net.minecraft.resources.ResourceLocation getStillTexture() {
                return still;
            }

            @Override
            public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                return flow;
            }
        }, com.golemlogix.init.ModFluids.CRYO_SOURCE_TYPE.get());
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return PunchCardModel.renderer();
            }
        }, com.golemlogix.init.ModItems.COPPER_PUNCH_CARD.get(), com.golemlogix.init.ModItems.DIAMOND_PUNCH_CARD.get());
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(com.golemlogix.client.ghost.GolemKeys.GHOST_CONFIRM);
        event.register(com.golemlogix.client.ghost.GolemKeys.GHOST_CANCEL);
        event.register(com.golemlogix.client.ghost.GolemKeys.OPEN_CHRONOMETER);
        event.register(com.golemlogix.client.ghost.GolemKeys.CALIPER_ROTATE);
        com.golemlogix.items.BrassSettingCaliperItem.rotateKeyDisplay = com.golemlogix.client.ghost.GolemKeys::caliperKeyDisplayName;
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "ghost_hud"),
                com.golemlogix.client.ghost.GhostHud::render);
    }

    /** Reset cached puppet models, baked renderer meshes, and guidebook pages on client resource reload (F3+T / resource pack change). */
    @SubscribeEvent
    public static void registerReloadListeners(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
            com.golemlogix.client.render.Sprites.onAtlasReload();
            CopperGolemPuppet.clearCache();
            SnowmanPuppet.invalidate();
            SnowPipeRenderer.clearBaked();
            PipeRunnerRenderer.clearBaked();
            InterfaceRenderer.clearBaked();
            AtlasCoreRenderer.clearBaked();
            DriveBayRenderer.clearBaked();
            AtlantHeadRenderer.clearBaked();
            CoolingCoprocessorRenderer.clearBaked();
            CryoDiodeRenderer.clearBaked();
            CryoJarRenderer.clearBaked();
            JarWholeRenderer.clearBaked();
            CryoMixerRenderer.clearBaked();
            ChannelCounterRenderer.clearBaked();
            TelegraphRenderer.clearBaked();
            CardCatalogRenderer.clearBaked();
            DistillationTowerRenderer.clearBaked();
            ManaSaturatorRenderer.clearBaked();
            CatalogCabinetMesh.clearBaked();
            CryoMainframeRenderer.clearBaked();
            VisCondenserRenderer.clearBaked();
            EssentiaCauldronRenderer.clearBaked();
            CryoPumpRenderer.clearBaked();
            PrometheusCageRenderer.clearBaked();
            OuijaBoardRenderer.clearBaked();
            HoistTerminalRenderer.clearBaked();
            ForgeTerminalRenderer.clearBaked();
            SecurityTerminalRenderer.clearBaked();
            CryoCalculatorRenderer.clearBaked();
            PatternEncoderRenderer.clearBaked();
            LogicalManaReceiverRenderer.clearBaked();
            ReelRewinderRenderer.clearBaked();
            com.golemlogix.client.book.BookModel.invalidate();
        });
    }

    @EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static class ClientGameEvents {
        /** On /reload the client mutates its RecipeManager in place: drop cached recipe lookups so they re-read. */
        @SubscribeEvent
        public static void onRecipesUpdated(net.neoforged.neoforge.client.event.RecipesUpdatedEvent event) {
            com.golemlogix.integration.ars.ArsImbuement.clearCache();
            com.golemlogix.system.Fuzzy.clearCache();
        }

        /** Clear world-bound client caches when leaving a world / server. */
        @SubscribeEvent
        public static void onClientLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            com.golemlogix.client.ghost.GhostProjection.clear();
            HammerClientEvents.reset();
            PipeRunners.clear();
            SnowPipeRenderer.clearCaches();
            com.golemlogix.client.book.BookModel.invalidate();
            WorldPingRenderer.clear();
            PhantomAspiratorGolemRenderer.clear();
        }
    }
}
