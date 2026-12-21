package com.golemlogix.init;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.items.*;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GolemLogixMod.MOD_ID);

    // Golem Crushed Plates (Early Game)
    public static final DeferredItem<ModItemWithTooltip> FLATTENED_IRON_CORE = ITEMS.register("flattened_iron_core",
            () -> new ModItemWithTooltip("tooltip.golem_logix.flattened_iron_core", new Item.Properties().stacksTo(64)));

    public static final DeferredItem<ModItemWithTooltip> FLATTENED_COPPER_MATRIX = ITEMS.register("flattened_copper_matrix",
            () -> new ModItemWithTooltip("tooltip.golem_logix.flattened_copper_matrix", new Item.Properties().stacksTo(64)));

    public static final DeferredItem<ModItemWithTooltip> FLATTENED_CRYO_SUBSTRATE = ITEMS.register("flattened_cryo_substrate",
            () -> new ModItemWithTooltip("tooltip.golem_logix.flattened_cryo_substrate", new Item.Properties().stacksTo(64)));

    // Golem minds: Dispel on a battered golem (Ars Nouveau) gives a raw mind, the Create mixer tears a block's mind
    public static final DeferredItem<ModItemWithTooltip> RAW_IRON_MIND = ITEMS.register("raw_iron_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.raw_mind", new Item.Properties().stacksTo(16)));

    public static final DeferredItem<ModItemWithTooltip> RAW_COPPER_MIND = ITEMS.register("raw_copper_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.raw_mind", new Item.Properties().stacksTo(16)));

    public static final DeferredItem<ModItemWithTooltip> RAW_SNOW_MIND = ITEMS.register("raw_snow_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.raw_mind", new Item.Properties().stacksTo(16)));

    public static final DeferredItem<ModItemWithTooltip> TORN_IRON_MIND = ITEMS.register("torn_iron_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.torn_mind", new Item.Properties().stacksTo(64)));

    public static final DeferredItem<ModItemWithTooltip> TORN_COPPER_MIND = ITEMS.register("torn_copper_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.torn_mind", new Item.Properties().stacksTo(64)));

    public static final DeferredItem<ModItemWithTooltip> TORN_SNOW_MIND = ITEMS.register("torn_snow_mind",
            () -> new ModItemWithTooltip("tooltip.golem_logix.torn_mind", new Item.Properties().stacksTo(64)));

    /** A fluid marker for ghost slots; never a real item (see FluidGhostItem). */
    public static final DeferredItem<FluidGhostItem> FLUID_GHOST = ITEMS.register("fluid_ghost",
            () -> new FluidGhostItem(new Item.Properties()));

    // Occult Catalysts & Secret Wither Drop
    public static final DeferredItem<ModItemWithTooltip> IMPLODED_WITHER_PLASMA = ITEMS.register("imploded_wither_plasma",
            () -> new ModItemWithTooltip("tooltip.golem_logix.imploded_wither_plasma", new Item.Properties().stacksTo(16)));

    public static final DeferredItem<ModItemWithTooltip> INTERDIMENSIONAL_OCCULT_MATRIX = ITEMS.register("interdimensional_occult_matrix",
            () -> new ModItemWithTooltip("tooltip.golem_logix.interdimensional_occult_matrix", new Item.Properties().stacksTo(16)));

    // Occultism integration: Spirit Gems and Cryo-Shackles
    public static final DeferredItem<SpiritGemItem> FOLIOT_SPIRIT_GEM = ITEMS.register("foliot_spirit_gem",
            () -> new SpiritGemItem(SpiritGemItem.SpiritTier.FOLIOT, new Item.Properties()));
    public static final DeferredItem<SpiritGemItem> DJINNI_SPIRIT_GEM = ITEMS.register("djinni_spirit_gem",
            () -> new SpiritGemItem(SpiritGemItem.SpiritTier.DJINNI, new Item.Properties()));
    public static final DeferredItem<SpiritGemItem> AFRIT_SPIRIT_GEM = ITEMS.register("afrit_spirit_gem",
            () -> new SpiritGemItem(SpiritGemItem.SpiritTier.AFRIT, new Item.Properties()));
    public static final DeferredItem<SpiritGemItem> MARID_SPIRIT_GEM = ITEMS.register("marid_spirit_gem",
            () -> new SpiritGemItem(SpiritGemItem.SpiritTier.MARID, new Item.Properties()));

    public static final DeferredItem<ModItemWithTooltip> DJINNI_CRYO_SHACKLE = ITEMS.register("djinni_cryo_shackle",
            () -> new ModItemWithTooltip("tooltip.golem_logix.djinni_cryo_shackle", new Item.Properties().stacksTo(64)));
    public static final DeferredItem<ModItemWithTooltip> AFRIT_CRYO_SHACKLE = ITEMS.register("afrit_cryo_shackle",
            () -> new ModItemWithTooltip("tooltip.golem_logix.afrit_cryo_shackle", new Item.Properties().stacksTo(64)));
    public static final DeferredItem<ModItemWithTooltip> MARID_CRYO_SHACKLE = ITEMS.register("marid_cryo_shackle",
            () -> new ModItemWithTooltip("tooltip.golem_logix.marid_cryo_shackle", new Item.Properties().stacksTo(64)));

    /** Thaumaturge Crucible craft: placeable hollowed Iron Golem skull used to assemble the Essentia Cryo-Cauldron. */
    public static final DeferredItem<ModBlockItem> HOLLOW_GOLEM_HEAD = ITEMS.register("hollow_golem_head",
            () -> new ModBlockItem(ModBlocks.HOLLOW_GOLEM_HEAD.get(), "tooltip.golem_logix.hollow_golem_head",
                    new Item.Properties().stacksTo(16)));

    // Guide Book / Occult Grimoire
    public static final DeferredItem<GuideBookItem> GUIDE_BOOK = ITEMS.register("guide_book",
            () -> new GuideBookItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> MUSIC_DISC_CLOCKWORK = ITEMS.register("music_disc_clockwork",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .jukeboxPlayable(ResourceKey.create(Registries.JUKEBOX_SONG,
                            ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "music_disc_clockwork")))));

    // Logistics & Autocrafting Items
    public static final DeferredItem<CopperPunchCardItem> COPPER_PUNCH_CARD = ITEMS.register("copper_punch_card",
            () -> new CopperPunchCardItem(new Item.Properties()));

    public static final DeferredItem<DiamondPunchCardItem> DIAMOND_PUNCH_CARD = ITEMS.register("diamond_punch_card",
            () -> new DiamondPunchCardItem(new Item.Properties()));

    public static final DeferredItem<IdentityPunchCardItem> IDENTITY_PUNCH_CARD = ITEMS.register("identity_punch_card",
            () -> new IdentityPunchCardItem(new Item.Properties()));

    /** Pipe Plug: closes a side of a pipe so neighbouring lines do not merge. */
    public static final DeferredItem<PipePlugItem> PIPE_PLUG = ITEMS.register("pipe_plug",
            () -> new PipePlugItem(new Item.Properties().stacksTo(64)));

    /** Brass Setting Caliper: copies and pastes machine settings, modes, filters, and upgrades. */
    public static final DeferredItem<BrassSettingCaliperItem> BRASS_SETTING_CALIPER = ITEMS.register("brass_setting_caliper",
            () -> new BrassSettingCaliperItem(new Item.Properties()));

    /** Forge Hammer: forges plates on the anvil (an unassembled Saturator); charged with Source from a jar. */
    public static final DeferredItem<ForgeHammerItem> FORGE_HAMMER = ITEMS.register("forge_hammer",
            () -> new ForgeHammerItem(new Item.Properties()));

    public static final DeferredItem<PortableChronometerItem> PORTABLE_CHRONOMETER = ITEMS.register("portable_chronometer",
            () -> new PortableChronometerItem(new Item.Properties().stacksTo(1)));

    /** Aetherial Aspirator: spectral vacuum golem upgrade module for the Portable Chronometer. */
    public static final DeferredItem<AetherialAspiratorItem> AETHERIAL_ASPIRATOR = ITEMS.register("aetherial_aspirator",
            () -> new AetherialAspiratorItem(new Item.Properties().stacksTo(1)));

    // Cryo-Source Telegraph cards: the link card and the two range cards (the same tiers as the Chronometer)
    public static final DeferredItem<TelegraphLinkCardItem> AETHERIAL_LINKAGE = ITEMS.register("aetherial_linkage",
            () -> new TelegraphLinkCardItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<TelegraphRangeCardItem> AETHER_RESONANCE_CORE = ITEMS.register("aether_resonance_core",
            () -> new TelegraphRangeCardItem(1, new Item.Properties().stacksTo(16)));

    public static final DeferredItem<TelegraphRangeCardItem> VOID_GLASS_PRISM = ITEMS.register("void_glass_prism",
            () -> new TelegraphRangeCardItem(2, new Item.Properties().stacksTo(16)));

    // Machine upgrades
    public static final DeferredItem<UpgradeItem> COMPRESSED_COPROCESSOR = ITEMS.register("compressed_coprocessor",
            () -> new UpgradeItem(UpgradeType.SPEED, "tooltip.golem_logix.compressed_coprocessor",
                    new Item.Properties().stacksTo(64)));
    /** The Co-Processor on Create's assembly line (the transitional item of its sequenced assembly recipe). */
    public static final DeferredItem<IncompleteAssemblyItem> INCOMPLETE_COMPRESSED_COPROCESSOR =
            ITEMS.register("incomplete_compressed_coprocessor", () -> new IncompleteAssemblyItem(new Item.Properties()));

    public static final DeferredItem<UpgradeItem> AUTOCRAFT_MODULE = ITEMS.register("autocraft_module",
            () -> new UpgradeItem(UpgradeType.CRAFTING, "tooltip.golem_logix.autocraft_module",
                    new Item.Properties().stacksTo(16)));

    public static final DeferredItem<UpgradeItem> REDSTONE_MODULE = ITEMS.register("redstone_module",
            () -> new UpgradeItem(UpgradeType.REDSTONE, "tooltip.golem_logix.redstone_module",
                    new Item.Properties().stacksTo(16)));
    /** Plasma Temper (secret, from the Wither's plasma): the Annihilation Bus's golem never wears its tool. */
    public static final DeferredItem<UpgradeItem> PLASMA_TEMPER = ITEMS.register("plasma_temper",
            () -> new UpgradeItem(UpgradeType.TEMPER, "tooltip.golem_logix.plasma_temper",
                    new Item.Properties().stacksTo(16)));

    /** Fuzzy Card: the filters of a bus or an interface match fuzzily (any components, or a tag chosen on the filter). */
    public static final DeferredItem<UpgradeItem> FUZZY_CARD = ITEMS.register("fuzzy_card",
            () -> new UpgradeItem(UpgradeType.FUZZY, "tooltip.golem_logix.fuzzy_card",
                    new Item.Properties().stacksTo(16)));

    // Magnetic Copper Storage Disks (Raw Item Count - RS style)
    public static final DeferredItem<MagneticDiskItem> COPPER_DISK_1K = ITEMS.register("copper_disk_1k",
            () -> new MagneticDiskItem(1000, false, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> COPPER_DISK_4K = ITEMS.register("copper_disk_4k",
            () -> new MagneticDiskItem(4000, false, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> COPPER_DISK_16K = ITEMS.register("copper_disk_16k",
            () -> new MagneticDiskItem(16000, false, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> COPPER_DISK_64K = ITEMS.register("copper_disk_64k",
            () -> new MagneticDiskItem(64000, false, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> COPPER_DISK_256K = ITEMS.register("copper_disk_256k",
            () -> new MagneticDiskItem(256000, false, new Item.Properties()));

    // Cryogenic Fluid Disks
    public static final DeferredItem<MagneticDiskItem> FLUID_DISK_1K = ITEMS.register("fluid_disk_1k",
            () -> new MagneticDiskItem(1000, true, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> FLUID_DISK_4K = ITEMS.register("fluid_disk_4k",
            () -> new MagneticDiskItem(4000, true, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> FLUID_DISK_16K = ITEMS.register("fluid_disk_16k",
            () -> new MagneticDiskItem(16000, true, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> FLUID_DISK_64K = ITEMS.register("fluid_disk_64k",
            () -> new MagneticDiskItem(64000, true, new Item.Properties()));

    public static final DeferredItem<MagneticDiskItem> FLUID_DISK_256K = ITEMS.register("fluid_disk_256k",
            () -> new MagneticDiskItem(256000, true, new Item.Properties()));
}
