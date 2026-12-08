package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blocks.*;
import com.golemlogix.items.CopperTankItem;
import com.golemlogix.items.ModBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.BiFunction;
import java.util.function.Supplier;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GolemLogixMod.MOD_ID);

    // Testing & Source Blocks
    public static final DeferredBlock<CreativeSourceJarBlock> CREATIVE_SOURCE_JAR = registerBlock("creative_source_jar",
            "tooltip.golem_logix.creative_source_jar",
            () -> new CreativeSourceJarBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<ManaSaturatorBlock> MANA_SATURATOR = registerBlock("mana_saturator",
            "tooltip.golem_logix.mana_saturator",
            () -> new ManaSaturatorBlock(BlockBehaviour.Properties.of()));

    /** Part of an assembled Saturator: it has no item and appears only when the machine is assembled. */
    public static final DeferredBlock<SaturatorPartBlock> SATURATOR_PART = BLOCKS.register("saturator_part",
            () -> new SaturatorPartBlock(BlockBehaviour.Properties.of()));

    // Central Core & Expansion Bushings
    public static final DeferredBlock<AtlasCoreBlock> ATLAS_CORE = registerBlock("atlas_core",
            "tooltip.golem_logix.atlas_core",
            () -> new AtlasCoreBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<AtlasCasingBlock> ATLAS_CASING = registerBlock("atlas_casing",
            "tooltip.golem_logix.atlas_casing",
            () -> new AtlasCasingBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<AtlasConduitBlock> ATLAS_CONDUIT = registerBlock("atlas_conduit",
            "tooltip.golem_logix.atlas_conduit",
            () -> new AtlasConduitBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<AtlantBlock> ATLAS_ATLANT = registerBlock("atlas_atlant",
            "tooltip.golem_logix.atlas_atlant",
            () -> new AtlantBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<ChannelExpanderBlock> CHANNEL_EXPANDER = registerBlock("channel_expander",
            "tooltip.golem_logix.channel_expander",
            () -> new ChannelExpanderBlock(false, BlockBehaviour.Properties.of()));

    public static final DeferredBlock<ChannelExpanderBlock> QUANTUM_CHANNEL_EXPANDER = registerBlock("quantum_channel_expander",
            "tooltip.golem_logix.quantum_channel_expander",
            () -> new ChannelExpanderBlock(true, BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CableBushingBlock> CABLE_BUSHING = registerBlock("cable_bushing",
            "tooltip.golem_logix.cable_bushing",
            () -> new CableBushingBlock(BlockBehaviour.Properties.of()));

    // Snow Cryo Pipes (16 & 64 Channels)
    /** A working pipe's soft glow (block light): the frost inside shines a little, as the lit model's faces do. */
    private static final int PIPE_GLOW = 6;

    public static final DeferredBlock<SnowPipeBlock> BASIC_SNOW_PIPE = registerBlock("basic_snow_pipe",
            "tooltip.golem_logix.basic_snow_pipe",
            () -> new SnowPipeBlock(16, false, BlockBehaviour.Properties.of().lightLevel(s -> s.getValue(GolemProperties.ACTIVE) ? PIPE_GLOW : 0)));

    public static final DeferredBlock<SnowPipeBlock> DENSE_FROST_PIPE = registerBlock("dense_frost_pipe",
            "tooltip.golem_logix.dense_frost_pipe",
            () -> new SnowPipeBlock(64, true, BlockBehaviour.Properties.of().lightLevel(s -> s.getValue(GolemProperties.ACTIVE) ? PIPE_GLOW : 0)));

    // Storage Cabinets
    public static final DeferredBlock<CopperDriveBayBlock> COPPER_DRIVE_BAY = registerBlock("copper_drive_bay",
            "tooltip.golem_logix.copper_drive_bay",
            () -> new CopperDriveBayBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CryoVoidValveBlock> CRYO_VOID_VALVE = registerBlock("cryo_void_valve",
            "tooltip.golem_logix.cryo_void_valve",
            () -> new CryoVoidValveBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<ReelRewinderBlock> COPPER_REEL_REWINDER = registerBlock("copper_reel_rewinder",
            "tooltip.golem_logix.copper_reel_rewinder",
            () -> new ReelRewinderBlock(BlockBehaviour.Properties.of()));

    // Terminals & Pattern Encoders
    public static final DeferredBlock<AnalogTerminalBlock> ANALOG_TERMINAL = registerBlock("analog_terminal",
            "tooltip.golem_logix.analog_terminal",
            () -> new AnalogTerminalBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CraftingTerminalBlock> CRAFTING_TERMINAL = registerBlock("crafting_terminal",
            "tooltip.golem_logix.crafting_terminal",
            () -> new CraftingTerminalBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<PatternEncoderBlock> PATTERN_ENCODER = registerBlock("pattern_encoder",
            "tooltip.golem_logix.pattern_encoder",
            () -> new PatternEncoderBlock(BlockBehaviour.Properties.of()));

    // Autocrafting & CPU
    public static final DeferredBlock<PatternProviderBlock> PATTERN_PROVIDER = registerBlock("pattern_provider",
            "tooltip.golem_logix.pattern_provider",
            () -> new PatternProviderBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CryoCalculatorBlock> CRYO_CALCULATOR = registerBlock("cryo_calculator",
            "tooltip.golem_logix.cryo_calculator",
            () -> new CryoCalculatorBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CoolingCoprocessorBlock> COOLING_COPROCESSOR = registerBlock("cooling_coprocessor",
            "tooltip.golem_logix.cooling_coprocessor",
            () -> new CoolingCoprocessorBlock(BlockBehaviour.Properties.of()));

    /** Cryo-Mainframe: a cabinet for many calculators between two atlants. */
    public static final DeferredBlock<CryoMainframeBlock> CRYO_MAINFRAME = registerBlock("cryo_mainframe",
            "tooltip.golem_logix.cryo_mainframe",
            () -> new CryoMainframeBlock(BlockBehaviour.Properties.of()));

    /** Part of an assembled mainframe (in place of glass and casings): no item. */
    public static final DeferredBlock<MainframePartBlock> MAINFRAME_PART = BLOCKS.register("mainframe_part",
            () -> new MainframePartBlock(BlockBehaviour.Properties.of()));

    /** Punch Card Catalog: a cabinet for hundreds of punch cards with crafting-table recipes between two copper golems. */
    public static final DeferredBlock<CardCatalogBlock> CARD_CATALOG = registerBlock("punch_card_catalog",
            "tooltip.golem_logix.punch_card_catalog",
            () -> new CardCatalogBlock(BlockBehaviour.Properties.of()));

    /** Part of an assembled catalog (in place of shelves, copper and statues): no item. */
    public static final DeferredBlock<CatalogPartBlock> CATALOG_PART = BLOCKS.register("catalog_part",
            () -> new CatalogPartBlock(BlockBehaviour.Properties.of()));

    /** Cryo Schematic Concentrator: all punch cards of the network's providers in one window, by machine category. */
    public static final DeferredBlock<SchematicConcentratorBlock> SCHEMATIC_CONCENTRATOR = registerBlock("schematic_concentrator",
            "tooltip.golem_logix.schematic_concentrator",
            () -> new SchematicConcentratorBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<RecipeMonitorBlock> RECIPE_MONITOR = registerBlock("recipe_monitor",
            "tooltip.golem_logix.recipe_monitor",
            () -> new RecipeMonitorBlock(BlockBehaviour.Properties.of()));

    // golems working the block in front: a copper golem sets blocks down, an iron golem breaks or clicks them
    public static final DeferredBlock<FormationBusBlock> FORMATION_BUS = registerBlock("formation_bus",
            "tooltip.golem_logix.formation_bus",
            () -> new FormationBusBlock(BlockBehaviour.Properties.of().noOcclusion()));
    public static final DeferredBlock<AnnihilationBusBlock> ANNIHILATION_BUS = registerBlock("annihilation_bus",
            "tooltip.golem_logix.annihilation_bus",
            () -> new AnnihilationBusBlock(BlockBehaviour.Properties.of().noOcclusion()));

    // a copper chest in glass: a fluid tank that keeps its fluid as an item, a bucket mode, joined in a crafting grid
    public static final DeferredBlock<CopperTankBlock> COPPER_TANK = registerBlock("copper_tank",
            () -> new CopperTankBlock(BlockBehaviour.Properties.of()),
            (block, props) -> new CopperTankItem(block, "tooltip.golem_logix.copper_tank", props.stacksTo(1)));

    // nixie tubes with the network's channels
    public static final DeferredBlock<ChannelCounterBlock> CHANNEL_COUNTER = registerBlock("channel_counter",
            "tooltip.golem_logix.channel_counter",
            () -> new ChannelCounterBlock(BlockBehaviour.Properties.of()));

    // World Interaction Buses
    public static final DeferredBlock<VacuumImportBusBlock> VACUUM_IMPORT_BUS = registerBlock("vacuum_import_bus",
            "tooltip.golem_logix.vacuum_import_bus",
            () -> new VacuumImportBusBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<InjectorExportBusBlock> INJECTOR_EXPORT_BUS = registerBlock("injector_export_bus",
            "tooltip.golem_logix.injector_export_bus",
            () -> new InjectorExportBusBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<PeriscopeStorageBusBlock> PERISCOPE_STORAGE_BUS = registerBlock("periscope_storage_bus",
            "tooltip.golem_logix.periscope_storage_bus",
            () -> new PeriscopeStorageBusBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<InterfaceBlock> GOLEM_INTERFACE = registerBlock("golem_interface",
            "tooltip.golem_logix.golem_interface",
            () -> new InterfaceBlock(BlockBehaviour.Properties.of()));

    // Late Game Resonator
    /** Cryo-Source Telegraph: links a distant part of the network to the base (Aetherial Linkage cards, range cards). */
    public static final DeferredBlock<TelegraphBlock> CRYO_SOURCE_TELEGRAPH = registerBlock("cryo_source_telegraph",
            "tooltip.golem_logix.cryo_source_telegraph",
            () -> new TelegraphBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<EternalFrostResonatorBlock> ETERNAL_FROST_RESONATOR = registerBlock("eternal_frost_resonator",
            "tooltip.golem_logix.eternal_frost_resonator",
            () -> com.golemlogix.integration.thaumaturge.ThaumaturgeCompat.createResonatorBlock(BlockBehaviour.Properties.of()));

    // Source without Ars Nouveau: blood distilled into Cryo-Source (Neo Vitae)
    public static final DeferredBlock<CryoJarBlock> CRYO_SOURCE_JAR = registerBlock("cryo_source_jar",
            "tooltip.golem_logix.cryo_source_jar",
            () -> com.golemlogix.integration.thaumaturge.ThaumaturgeCompat.createCryoJarBlock(BlockBehaviour.Properties.of()));
    public static final DeferredBlock<DistillationTowerBlock> CRYO_DISTILLATION_TOWER = registerBlock("cryo_distillation_tower",
            "tooltip.golem_logix.cryo_distillation_tower",
            () -> new DistillationTowerBlock(BlockBehaviour.Properties.of()));
    // water and Liquid Cryo-Source frozen into snow (for snow golems) or ice
    public static final DeferredBlock<CryoMixerBlock> CRYO_MIXER = registerBlock("cryo_mixer",
            "tooltip.golem_logix.cryo_mixer",
            () -> new CryoMixerBlock(BlockBehaviour.Properties.of()));
    // Standalone Cryo-Pump: draws water and freezes snow/ice catalysts into Cryo-Source when no magic Source mod is installed
    public static final DeferredBlock<CryoPumpBlock> CRYO_PUMP = registerBlock("cryo_pump",
            "tooltip.golem_logix.cryo_pump",
            () -> new CryoPumpBlock(BlockBehaviour.Properties.of()));
    // Fallback copper golem statue when no mod adding copper golems is installed
    public static final DeferredBlock<ChilledCopperGolemBlock> CHILLED_COPPER_GOLEM = registerBlock("chilled_copper_golem",
            () -> new ChilledCopperGolemBlock(BlockBehaviour.Properties.of()),
            (block, props) -> new ModBlockItem(block, "tooltip.golem_logix.chilled_copper_golem", props.stacksTo(16)));

    // Thaumaturge integration: chunk Vis condensation and ice-cooled Essentia alchemy into Cryo-Source
    public static final DeferredBlock<VisCondenserBlock> VIS_CONDENSER = registerBlock("vis_condenser",
            "tooltip.golem_logix.vis_condenser",
            () -> new VisCondenserBlock(BlockBehaviour.Properties.of()));
    public static final DeferredBlock<HollowGolemHeadBlock> HOLLOW_GOLEM_HEAD = BLOCKS.register("hollow_golem_head",
            () -> new HollowGolemHeadBlock(BlockBehaviour.Properties.of()));
    public static final DeferredBlock<EssentiaCauldronBlock> ESSENTIA_CAULDRON = registerBlock("essentia_cryo_cauldron",
            "tooltip.golem_logix.essentia_cryo_cauldron",
            () -> com.golemlogix.integration.thaumaturge.ThaumaturgeCompat.createCauldronBlock(BlockBehaviour.Properties.of()));

    // Occultism integration: Spirit-Fire Ouija Crucible and Prometheus Cage
    public static final DeferredBlock<OuijaBoardBlock> OUIJA_BOARD = registerBlock("ouija_board",
            "tooltip.golem_logix.ouija_board",
            () -> new OuijaBoardBlock(BlockBehaviour.Properties.of()));
    public static final DeferredBlock<PrometheusCageBlock> PROMETHEUS_CAGE = registerBlock("prometheus_cage",
            "tooltip.golem_logix.prometheus_cage",
            () -> new PrometheusCageBlock(BlockBehaviour.Properties.of()));

    // Botania integration: Overgrown Atlas Core (Pure Daisy) and Logical Mana Receiver (Runic Altar)
    public static final DeferredBlock<OvergrownAtlasCoreBlock> OVERGROWN_ATLAS_CORE = registerBlock("overgrown_atlas_core",
            "tooltip.golem_logix.overgrown_atlas_core",
            () -> new OvergrownAtlasCoreBlock(BlockBehaviour.Properties.of()));
    public static final DeferredBlock<LogicalManaReceiverBlock> LOGICAL_MANA_RECEIVER = registerBlock("logical_mana_receiver",
            "tooltip.golem_logix.logical_mana_receiver",
            () -> new LogicalManaReceiverBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<StockManometerBlock> STOCK_MANOMETER = registerBlock("stock_manometer",
            "tooltip.golem_logix.stock_manometer",
            () -> new StockManometerBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<StockRequesterBlock> STOCK_REQUESTER = registerBlock("stock_requester",
            "tooltip.golem_logix.stock_requester",
            () -> new StockRequesterBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<CryoDiodeBlock> CRYO_DIODE = registerBlock("cryo_diode",
            "tooltip.golem_logix.cryo_diode",
            () -> new CryoDiodeBlock(BlockBehaviour.Properties.of()));

    public static final DeferredBlock<SecurityTerminalBlock> SECURITY_TERMINAL = registerBlock("security_terminal",
            "tooltip.golem_logix.security_terminal",
            () -> new SecurityTerminalBlock(BlockBehaviour.Properties.of()));

    private static <T extends Block> DeferredBlock<T> registerBlock(String name, String tooltipKey, Supplier<T> blockSupplier) {
        return registerBlock(name, blockSupplier, (block, props) -> new ModBlockItem(block, tooltipKey, props));
    }

    /** A block with an item of its own kind. */
    private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> blockSupplier,
                                                                    BiFunction<T, Item.Properties, ? extends Item> item) {
        DeferredBlock<T> block = BLOCKS.register(name, blockSupplier);
        ModItems.ITEMS.register(name, () -> item.apply(block.get(), new Item.Properties()));
        return block;
    }
}
