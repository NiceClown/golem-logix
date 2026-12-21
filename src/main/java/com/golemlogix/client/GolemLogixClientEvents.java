package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.book.BookModel;
import com.golemlogix.client.ghost.GhostProjection;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.init.ModMenus;
import com.golemlogix.integration.occultism.OccultismClientCompat;
import com.golemlogix.system.StaleLight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientResourceLoadFinishedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, value = Dist.CLIENT)
public class GolemLogixClientEvents {
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseScrolledPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseScrolled.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        double sx = event.getScrollDeltaX(), sy = event.getScrollDeltaY();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeModScroll(mx, my, sx, sy);
            case PatternEncoderScreen pes -> pes.consumeModScroll(mx, my, sx, sy);
            case ScrollSearchScreen<?> sss -> sss.consumeModScroll(mx, my, sx, sy);
            case InterfaceScreen ifs -> ifs.consumeModScroll();
            case GolemScreen<?> gs -> gs.consumeModScroll(mx, my, sx, sy);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseClickedPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        int btn = event.getButton();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeArbiterMouseClickPre(mx, my, btn);
            case PatternEncoderScreen pes -> pes.consumeArbiterMouseClickPre(mx, my, btn);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onScreenMouseDraggedPre(net.neoforged.neoforge.client.event.ScreenEvent.MouseDragged.Pre event) {
        net.minecraft.client.gui.screens.Screen s = event.getScreen();
        double mx = event.getMouseX(), my = event.getMouseY();
        boolean consumed = switch (s) {
            case TerminalScreen ts -> ts.consumeArbiterMouseDragPre(mx, my);
            case PatternEncoderScreen pes -> pes.consumeArbiterMouseDragPre(mx, my);
            default -> false;
        };
        if (consumed) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        com.golemlogix.client.render.BerBuffers.clientTick();
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            StaleLight.clientTick(level);
            WorldPingRenderer.clientTick(level);
            PhantomAspiratorGolemRenderer.clientTick(level);
        }
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        StaleLight.forgetClient();
        GhostProjection.clear();
        WorldPingRenderer.clear();
        PhantomAspiratorGolemRenderer.clear();
        HammerClientEvents.reset();
        PipeRunners.clear();
        SnowPipeRenderer.clearCaches();
        BookModel.invalidate();
        OccultismClientCompat.clearCache();
        com.golemlogix.client.render.BerBuffers.clearPool();
    }

    @SubscribeEvent
    public static void onClientLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            OccultismClientCompat.clearCache();
        }
    }

    @SubscribeEvent
    public static void onResourceReload(ClientResourceLoadFinishedEvent event) {
        com.golemlogix.client.render.Sprites.onAtlasReload();
        BookModel.invalidate();
        CopperGolemPuppet.invalidate();
        SnowmanPuppet.invalidate();
        InterfaceRenderer.clearBaked();
        SnowPipeRenderer.clearBaked();
        PipeRunnerRenderer.clearBaked();
        AtlasCoreRenderer.clearBaked();
        DriveBayRenderer.clearBaked();
        AtlantHeadRenderer.clearBaked();
        CoolingCoprocessorRenderer.clearBaked();
        CryoDiodeRenderer.clearBaked();
        CryoMainframeRenderer.clearBaked();
        ManaSaturatorRenderer.clearBaked();
        HoistTerminalRenderer.clearBaked();
        ForgeTerminalRenderer.clearBaked();
        SecurityTerminalRenderer.clearBaked();
        CryoCalculatorRenderer.clearBaked();
        PatternEncoderRenderer.clearBaked();
        CryoJarRenderer.clearBaked();
        JarWholeRenderer.clearBaked();
        CryoMixerRenderer.clearBaked();
        ChannelCounterRenderer.clearBaked();
        TelegraphRenderer.clearBaked();
        CardCatalogRenderer.clearBaked();
        DistillationTowerRenderer.clearBaked();
        VisCondenserRenderer.clearBaked();
        PrometheusCageRenderer.clearBaked();
        LogicalManaReceiverRenderer.clearBaked();
        ReelRewinderRenderer.clearBaked();
        ConcentratorRenderer.clearBaked();
        CryoPumpRenderer.clearBaked();
        EssentiaCauldronRenderer.clearBaked();
        OuijaBoardRenderer.clearBaked();
    }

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
        event.registerBlockEntityRenderer(ModBlockEntities.CHANNEL_COUNTER.get(), ChannelCounterRenderer::new);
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
        event.registerBlockEntityRenderer(ModBlockEntities.VIS_CONDENSER.get(), VisCondenserRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ESSENTIA_CAULDRON.get(), EssentiaCauldronRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PROMETHEUS_CAGE.get(), PrometheusCageRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.OUIJA_BOARD.get(), OuijaBoardRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LOGICAL_MANA_RECEIVER.get(), LogicalManaReceiverRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PERISCOPE.get(), PeriscopeEyeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STOCK_MANOMETER.get(), StockManometerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STOCK_REQUESTER.get(), StockRequesterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CRYO_DIODE.get(), CryoDiodeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SECURITY_TERMINAL.get(), SecurityTerminalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PATTERN_ENCODER.get(), PatternEncoderRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.REEL_REWINDER.get(), ReelRewinderRenderer::new);
    }

    @SubscribeEvent
    public static void registerPipelines(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event) {
        event.registerPipeline(com.golemlogix.client.render.GlowTypes.ADDITIVE_EYES);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CopperGolemPuppet.LAYER, CopperGolemPuppet::createLayer);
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
        event.register(ModMenus.VIS_CONDENSER.get(), VisCondenserScreen::new);
        event.register(ModMenus.ESSENTIA_CAULDRON.get(), EssentiaCauldronScreen::new);
        event.register(ModMenus.PROMETHEUS_CAGE.get(), PrometheusCageScreen::new);
        event.register(ModMenus.OUIJA_BOARD.get(), OuijaBoardScreen::new);
        event.register(ModMenus.LOGICAL_MANA_RECEIVER.get(), LogicalManaReceiverScreen::new);
        event.register(ModMenus.CARD_CATALOG.get(), CardCatalogScreen::new);
        event.register(ModMenus.CONCENTRATOR.get(), ConcentratorScreen::new);
        event.register(ModMenus.TELEGRAPH.get(), TelegraphScreen::new);
        event.register(ModMenus.STOCK_MANOMETER.get(), StockManometerScreen::new);
        event.register(ModMenus.STOCK_REQUESTER.get(), StockRequesterScreen::new);
        event.register(ModMenus.SECURITY_TERMINAL.get(), SecurityTerminalScreen::new);
        event.register(ModMenus.REEL_REWINDER.get(), ReelRewinderScreen::new);
        event.register(ModMenus.DIAMOND_CARD.get(), DiamondCardScreen::new);
        event.register(ModMenus.AETHERIAL_ASPIRATOR.get(), AetherialAspiratorScreen::new);
    }

    /** The runes of the mod's blocks glow (see GlowModels). */
    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        GlowModels.wrap(event.getBakingResult(), event.getTextureGetter());
    }

    /** A written punch card shows its result while Shift is held (items/copper_punch_card.json). */
    @SubscribeEvent
    public static void registerItemModels(net.neoforged.neoforge.client.event.RegisterItemModelsEvent event) {
        event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "punch_card"), PunchCardModel.Unbaked.MAP_CODEC);
    }

    /** Liquid Cryo-Source textures (the fluid in the world, tanks, basins, JEI, the planner). */
    @SubscribeEvent
    public static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        var still = net.minecraft.resources.Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/cryo_source_still");
        var flow = net.minecraft.resources.Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block/cryo_source_flow");
        event.register(new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                        new net.minecraft.client.resources.model.sprite.Material(still), new net.minecraft.client.resources.model.sprite.Material(flow),
                        null, (net.neoforged.neoforge.client.fluid.FluidTintSource) null),
                com.golemlogix.init.ModFluids.CRYO_SOURCE, com.golemlogix.init.ModFluids.CRYO_SOURCE_FLOWING);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(com.golemlogix.client.ghost.GolemKeys.CATEGORY);
        event.register(com.golemlogix.client.ghost.GolemKeys.GHOST_CONFIRM);
        event.register(com.golemlogix.client.ghost.GolemKeys.GHOST_CANCEL);
        event.register(com.golemlogix.client.ghost.GolemKeys.OPEN_CHRONOMETER);
        event.register(com.golemlogix.client.ghost.GolemKeys.CALIPER_ROTATE);
        com.golemlogix.items.BrassSettingCaliperItem.rotateKeyDisplay = com.golemlogix.client.ghost.GolemKeys::caliperKeyDisplayName;
    }

    @SubscribeEvent
    public static void registerPipRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(BlockStatePipRenderer.State.class, BlockStatePipRenderer::new);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(net.minecraft.resources.Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "ghost_hud"),
                com.golemlogix.client.ghost.GhostHud::render);
    }
}
