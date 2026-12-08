package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, GolemLogixMod.MOD_ID);

    public static final Supplier<BlockEntityType<ManaSaturatorBlockEntity>> MANA_SATURATOR =
            BLOCK_ENTITY_TYPES.register("mana_saturator", () ->
                    new BlockEntityType<>(ManaSaturatorBlockEntity::new, ModBlocks.MANA_SATURATOR.get()));

    public static final Supplier<BlockEntityType<SaturatorPartBlockEntity>> SATURATOR_PART =
            BLOCK_ENTITY_TYPES.register("saturator_part", () ->
                    new BlockEntityType<>(SaturatorPartBlockEntity::new, ModBlocks.SATURATOR_PART.get()));

    public static final Supplier<BlockEntityType<CreativeSourceJarBlockEntity>> CREATIVE_SOURCE_JAR =
            BLOCK_ENTITY_TYPES.register("creative_source_jar", () ->
                    new BlockEntityType<>(CreativeSourceJarBlockEntity::new, ModBlocks.CREATIVE_SOURCE_JAR.get()));

    public static final Supplier<BlockEntityType<EternalFrostResonatorBlockEntity>> ETERNAL_FROST_RESONATOR =
            BLOCK_ENTITY_TYPES.register("eternal_frost_resonator", () ->
                    new BlockEntityType<>(EternalFrostResonatorBlockEntity::new, ModBlocks.ETERNAL_FROST_RESONATOR.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.CryoJarBlockEntity>> CRYO_JAR =
            BLOCK_ENTITY_TYPES.register("cryo_source_jar", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.CryoJarBlockEntity::new, ModBlocks.CRYO_SOURCE_JAR.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.DistillationTowerBlockEntity>> DISTILLATION_TOWER =
            BLOCK_ENTITY_TYPES.register("cryo_distillation_tower", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.DistillationTowerBlockEntity::new, ModBlocks.CRYO_DISTILLATION_TOWER.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.CryoMixerBlockEntity>> CRYO_MIXER =
            BLOCK_ENTITY_TYPES.register("cryo_mixer", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.CryoMixerBlockEntity::new, ModBlocks.CRYO_MIXER.get()));

    public static final Supplier<BlockEntityType<CryoPumpBlockEntity>> CRYO_PUMP =
            BLOCK_ENTITY_TYPES.register("cryo_pump", () ->
                    new BlockEntityType<>(CryoPumpBlockEntity::new, ModBlocks.CRYO_PUMP.get()));

    public static final Supplier<BlockEntityType<VisCondenserBlockEntity>> VIS_CONDENSER =
            BLOCK_ENTITY_TYPES.register("vis_condenser", () ->
                    new BlockEntityType<>(VisCondenserBlockEntity::new, ModBlocks.VIS_CONDENSER.get()));

    public static final Supplier<BlockEntityType<EssentiaCauldronBlockEntity>> ESSENTIA_CAULDRON =
            BLOCK_ENTITY_TYPES.register("essentia_cryo_cauldron", () ->
                    new BlockEntityType<>(EssentiaCauldronBlockEntity::new, ModBlocks.ESSENTIA_CAULDRON.get()));

    public static final Supplier<BlockEntityType<PrometheusCageBlockEntity>> PROMETHEUS_CAGE =
            BLOCK_ENTITY_TYPES.register("prometheus_cage", () ->
                    new BlockEntityType<>(PrometheusCageBlockEntity::new, ModBlocks.PROMETHEUS_CAGE.get()));

    public static final Supplier<BlockEntityType<OuijaBoardBlockEntity>> OUIJA_BOARD =
            BLOCK_ENTITY_TYPES.register("ouija_board", () ->
                    new BlockEntityType<>(OuijaBoardBlockEntity::new, ModBlocks.OUIJA_BOARD.get()));

    public static final Supplier<BlockEntityType<LogicalManaReceiverBlockEntity>> LOGICAL_MANA_RECEIVER =
            BLOCK_ENTITY_TYPES.register("logical_mana_receiver", () ->
                    new BlockEntityType<>(LogicalManaReceiverBlockEntity::new, ModBlocks.LOGICAL_MANA_RECEIVER.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.TelegraphBlockEntity>> TELEGRAPH =
            BLOCK_ENTITY_TYPES.register("cryo_source_telegraph", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.TelegraphBlockEntity::new, ModBlocks.CRYO_SOURCE_TELEGRAPH.get()));

    public static final Supplier<BlockEntityType<AtlasCoreBlockEntity>> ATLAS_CORE =
            BLOCK_ENTITY_TYPES.register("atlas_core", () ->
                    new BlockEntityType<>(AtlasCoreBlockEntity::new, ModBlocks.ATLAS_CORE.get()));

    public static final Supplier<BlockEntityType<CopperDriveBayBlockEntity>> COPPER_DRIVE_BAY =
            BLOCK_ENTITY_TYPES.register("copper_drive_bay", () ->
                    new BlockEntityType<>(CopperDriveBayBlockEntity::new, ModBlocks.COPPER_DRIVE_BAY.get()));

    public static final Supplier<BlockEntityType<CryoVoidValveBlockEntity>> CRYO_VOID_VALVE =
            BLOCK_ENTITY_TYPES.register("cryo_void_valve", () ->
                    new BlockEntityType<>(CryoVoidValveBlockEntity::new, ModBlocks.CRYO_VOID_VALVE.get()));

    public static final Supplier<BlockEntityType<ReelRewinderBlockEntity>> REEL_REWINDER =
            BLOCK_ENTITY_TYPES.register("copper_reel_rewinder", () ->
                    new BlockEntityType<>(ReelRewinderBlockEntity::new, ModBlocks.COPPER_REEL_REWINDER.get()));

    public static final Supplier<BlockEntityType<PatternProviderBlockEntity>> PATTERN_PROVIDER =
            BLOCK_ENTITY_TYPES.register("pattern_provider", () ->
                    new BlockEntityType<>(PatternProviderBlockEntity::new, ModBlocks.PATTERN_PROVIDER.get()));

    public static final Supplier<BlockEntityType<CryoCalculatorBlockEntity>> CRYO_CALCULATOR =
            BLOCK_ENTITY_TYPES.register("cryo_calculator", () ->
                    new BlockEntityType<>(CryoCalculatorBlockEntity::new, ModBlocks.CRYO_CALCULATOR.get()));

    public static final Supplier<BlockEntityType<CryoMainframeBlockEntity>> CRYO_MAINFRAME =
            BLOCK_ENTITY_TYPES.register("cryo_mainframe", () ->
                    new BlockEntityType<>(CryoMainframeBlockEntity::new, ModBlocks.CRYO_MAINFRAME.get()));

    public static final Supplier<BlockEntityType<CardCatalogBlockEntity>> CARD_CATALOG =
            BLOCK_ENTITY_TYPES.register("punch_card_catalog", () ->
                    new BlockEntityType<>(CardCatalogBlockEntity::new, ModBlocks.CARD_CATALOG.get()));

    public static final Supplier<BlockEntityType<SchematicConcentratorBlockEntity>> SCHEMATIC_CONCENTRATOR =
            BLOCK_ENTITY_TYPES.register("schematic_concentrator", () ->
                    new BlockEntityType<>(SchematicConcentratorBlockEntity::new, ModBlocks.SCHEMATIC_CONCENTRATOR.get()));

    public static final Supplier<BlockEntityType<CoolingCoprocessorBlockEntity>> COOLING_COPROCESSOR =
            BLOCK_ENTITY_TYPES.register("cooling_coprocessor", () ->
                    new BlockEntityType<>(CoolingCoprocessorBlockEntity::new, ModBlocks.COOLING_COPROCESSOR.get()));

    public static final Supplier<BlockEntityType<RecipeMonitorBlockEntity>> RECIPE_MONITOR =
            BLOCK_ENTITY_TYPES.register("recipe_monitor", () ->
                    new BlockEntityType<>(RecipeMonitorBlockEntity::new, ModBlocks.RECIPE_MONITOR.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.ChannelCounterBlockEntity>> CHANNEL_COUNTER =
            BLOCK_ENTITY_TYPES.register("channel_counter", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.ChannelCounterBlockEntity::new, ModBlocks.CHANNEL_COUNTER.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.CopperTankBlockEntity>> COPPER_TANK =
            BLOCK_ENTITY_TYPES.register("copper_tank", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.CopperTankBlockEntity::new, ModBlocks.COPPER_TANK.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.FormationBusBlockEntity>> FORMATION_BUS =
            BLOCK_ENTITY_TYPES.register("formation_bus", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.FormationBusBlockEntity::new, ModBlocks.FORMATION_BUS.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.AnnihilationBusBlockEntity>> ANNIHILATION_BUS =
            BLOCK_ENTITY_TYPES.register("annihilation_bus", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.AnnihilationBusBlockEntity::new, ModBlocks.ANNIHILATION_BUS.get()));

    public static final Supplier<BlockEntityType<PipeBlockEntity>> SNOW_PIPE =
            BLOCK_ENTITY_TYPES.register("snow_pipe", () ->
                    new BlockEntityType<>(PipeBlockEntity::new,
                            ModBlocks.BASIC_SNOW_PIPE.get(), ModBlocks.DENSE_FROST_PIPE.get()));

    public static final Supplier<BlockEntityType<TerminalBlockEntity>> TERMINAL =
            BLOCK_ENTITY_TYPES.register("terminal", () ->
                    new BlockEntityType<>(TerminalBlockEntity::new,
                            ModBlocks.ANALOG_TERMINAL.get(), ModBlocks.CRAFTING_TERMINAL.get()));

    public static final Supplier<BlockEntityType<PeriscopeBlockEntity>> PERISCOPE =
            BLOCK_ENTITY_TYPES.register("periscope", () ->
                    new BlockEntityType<>(PeriscopeBlockEntity::new, ModBlocks.PERISCOPE_STORAGE_BUS.get()));

    public static final Supplier<BlockEntityType<PatternEncoderBlockEntity>> PATTERN_ENCODER =
            BLOCK_ENTITY_TYPES.register("pattern_encoder", () ->
                    new BlockEntityType<>(PatternEncoderBlockEntity::new, ModBlocks.PATTERN_ENCODER.get()));

    public static final Supplier<BlockEntityType<AtlantHeadBlockEntity>> ATLANT_HEAD =
            BLOCK_ENTITY_TYPES.register("atlant_head", () ->
                    new BlockEntityType<>(AtlantHeadBlockEntity::new, ModBlocks.ATLAS_ATLANT.get()));

    public static final Supplier<BlockEntityType<InterfaceBlockEntity>> INTERFACE =
            BLOCK_ENTITY_TYPES.register("golem_interface", () ->
                    new BlockEntityType<>(InterfaceBlockEntity::new, ModBlocks.GOLEM_INTERFACE.get()));

    public static final Supplier<BlockEntityType<BusBlockEntity>> BUS =
            BLOCK_ENTITY_TYPES.register("bus", () ->
                    new BlockEntityType<>(BusBlockEntity::new,
                            ModBlocks.VACUUM_IMPORT_BUS.get(), ModBlocks.INJECTOR_EXPORT_BUS.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.StockManometerBlockEntity>> STOCK_MANOMETER =
            BLOCK_ENTITY_TYPES.register("stock_manometer", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.StockManometerBlockEntity::new, ModBlocks.STOCK_MANOMETER.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.StockRequesterBlockEntity>> STOCK_REQUESTER =
            BLOCK_ENTITY_TYPES.register("stock_requester", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.StockRequesterBlockEntity::new, ModBlocks.STOCK_REQUESTER.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.CryoDiodeBlockEntity>> CRYO_DIODE =
            BLOCK_ENTITY_TYPES.register("cryo_diode", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.CryoDiodeBlockEntity::new, ModBlocks.CRYO_DIODE.get()));

    public static final Supplier<BlockEntityType<com.golemlogix.blockentity.SecurityTerminalBlockEntity>> SECURITY_TERMINAL =
            BLOCK_ENTITY_TYPES.register("security_terminal", () ->
                    new BlockEntityType<>(com.golemlogix.blockentity.SecurityTerminalBlockEntity::new, ModBlocks.SECURITY_TERMINAL.get()));
}
