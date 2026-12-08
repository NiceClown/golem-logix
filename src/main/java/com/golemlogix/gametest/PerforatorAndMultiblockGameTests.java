package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PatternEncoderBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blocks.CryoMixerBlock;
import com.golemlogix.blocks.DistillationTowerBlock;
import com.golemlogix.blocks.EssentiaCauldronBlock;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.ConcentratorMenu;
import com.golemlogix.menu.GolemMenu;
import com.golemlogix.menu.PatternEncoderMenu;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.MultiblockTargetResolver;
import com.golemlogix.system.SaturatorStructure;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * GameTests for Copper Card Perforator inline CARD_IN unpack + x2 / /2 atomic processing batch multiplier,
 * and universal {@link MultiblockTargetResolver} detection across Golem Logix and external multiblocks.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public final class PerforatorAndMultiblockGameTests {
    private static final FluidStacksResourceHandler DUMMY_FLUID_HANDLER = new FluidStacksResourceHandler(1, 1000);

    private record Entry(String name, Consumer<GameTestHelper> body, int maxTicks) {
    }

    private static final List<Entry> TESTS = List.of(
            new Entry("perforatorinlineunpackandstamp", PerforatorAndMultiblockGameTests::perforatorInlineUnpackAndStamp, 60),
            new Entry("perforatorbatchmultiplierx2div2", PerforatorAndMultiblockGameTests::perforatorBatchMultiplierX2Div2, 60),
            new Entry("multiblocktargetresolveralltiers", PerforatorAndMultiblockGameTests::multiblockTargetResolverAllTiers, 120),
            new Entry("concentratorgroupssaturatorwingprovider", PerforatorAndMultiblockGameTests::concentratorGroupsSaturatorWingProvider, 120)
    );

    private PerforatorAndMultiblockGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        // Un-itemized vanilla dummy block with a BlockEntity for testing Tier 3 3x3x3 same-namespace fallback.
        event.registerBlock(Capabilities.Fluid.BLOCK,
                (level, pos, state, be, side) -> DUMMY_FLUID_HANDLER, Blocks.END_PORTAL);
    }

    @SubscribeEvent
    public static void onRegisterFunctions(RegisterEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Entry t : TESTS) {
                helper.register(id(t.name()), t.body());
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterTests(RegisterGameTestsEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(
                id("perforator_multiblock"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Entry t : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> fn = ResourceKey.create(Registries.TEST_FUNCTION, id(t.name()));
            event.registerTest(id(t.name()), new FunctionGameTestInstance(fn, new TestData<>(env, id("empty"), t.maxTicks(), 0, true)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    private static ServerPlayer fakePlayer(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
    }

    private static void buildAndFormSaturator(ServerLevel level, BlockPos controllerAbs, Direction facing) {
        for (int i = 0; i < SaturatorStructure.CELLS; i++) {
            BlockState s = SaturatorStructure.required(i).defaultBlockState();
            if (i == SaturatorStructure.CONTROLLER) {
                s = s.setValue(ManaSaturatorBlock.FACING, facing);
            }
            level.setBlock(SaturatorStructure.cellPos(controllerAbs, facing, i), s, 3);
        }
        SaturatorStructure.form(level, controllerAbs, facing);
    }

    private static final class MasterPosDelegatingChest extends ChestBlockEntity {
        private final BlockPos masterPos;

        MasterPosDelegatingChest(BlockPos pos, BlockState state, BlockPos masterPos) {
            super(pos, state);
            this.masterPos = masterPos;
        }

        @SuppressWarnings("unused")
        public BlockPos getMasterPos() {
            return masterPos;
        }
    }

    private static final class MainPosDelegatingChest extends ChestBlockEntity {
        private final BlockPos mainPos;

        MainPosDelegatingChest(BlockPos pos, BlockState state, BlockPos mainPos) {
            super(pos, state);
            this.mainPos = mainPos;
        }

        @SuppressWarnings("unused")
        public BlockPos getMainPos() {
            return mainPos;
        }
    }

    private static void perforatorInlineUnpackAndStamp(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "perf_unpack");
        player.getInventory().clearContent();
        BlockPos encPos = new BlockPos(2, 1, 2);
        helper.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get().defaultBlockState());
        PatternEncoderBlockEntity enc = helper.getBlockEntity(encPos, PatternEncoderBlockEntity.class);
        PatternEncoderMenu menu = new PatternEncoderMenu(201, player.getInventory(), enc.getItems(), enc.data(),
                ContainerLevelAccess.NULL);

        // 1. Place encoded PROCESSING card (with item + fluid + fuzzy tag + 2 outputs) into CARD_IN
        ItemStack procCard = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), new PatternData(
                PatternData.Mode.PROCESSING,
                List.of(new ItemStack(Items.OAK_PLANKS, 4), FluidGhostItem.of(new FluidStack(Fluids.WATER, 500))),
                List.of(new ItemStack(Items.STICK, 8), FluidGhostItem.of(new FluidStack(Fluids.LAVA, 250))),
                List.of("#" + ItemTags.PLANKS.location(), Fuzzy.EXACT)));
        menu.getSlot(PatternEncoderMenu.CARD_IN).setByPlayer(procCard, ItemStack.EMPTY);
        helper.assertTrue(menu.mode() == PatternData.Mode.PROCESSING && menu.isFuzzy(),
                "CARD_IN unpacks PROCESSING mode and fuzzy flag");
        helper.assertTrue(menu.getContainer().getItem(0).is(Items.OAK_PLANKS)
                && menu.getContainer().getItem(0).getCount() == 4
                && ItemTags.PLANKS.equals(Fuzzy.tag(menu.getContainer().getItem(0))),
                "CARD_IN unpacks processing input count and fuzzy tag");
        helper.assertTrue(FluidGhostItem.amount(menu.getContainer().getItem(1)) == 500
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 8
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 250,
                "CARD_IN unpacks fluid input and multiple outputs");

        // 2. Stamp while CARD_IN holds an encoded card and CARD_OUT is empty -> consumes CARD_IN, writes updated card to CARD_OUT
        menu.getContainer().setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_ENCODE);
        helper.assertTrue(menu.getContainer().getItem(PatternEncoderMenu.CARD_IN).isEmpty(),
                "Stamp consumes 1 encoded card from CARD_IN");
        ItemStack stamped = menu.getContainer().getItem(PatternEncoderMenu.CARD_OUT);
        PatternData stampedData = stamped.get(ModDataComponents.PATTERN.get());
        helper.assertTrue(stamped.is(ModItems.COPPER_PUNCH_CARD.get())
                && stamped.getItem() instanceof CopperPunchCardItem
                && stampedData != null
                && stampedData.mode() == PatternData.Mode.PROCESSING
                && stampedData.inputs().get(0).is(Items.COBBLESTONE)
                && stampedData.inputs().get(0).getCount() == 2,
                "Stamp writes updated pattern to CARD_OUT preserving card item class");

        // 3. Shift-click (quickMoveStack) an encoded STONECUTTING card while CARD_OUT is occupied -> moves into CARD_IN and unpacks
        ItemStack stoneCard = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), new PatternData(
                PatternData.Mode.STONECUTTING,
                List.of(new ItemStack(Items.STONE)),
                List.of(new ItemStack(Items.STONE_SLAB, 2)),
                List.of(Fuzzy.RECIPE)));
        int invSlot = PatternEncoderMenu.SLOT_COUNT; // first player inventory slot
        menu.slots.get(invSlot).set(stoneCard);
        menu.quickMoveStack(player, invSlot);
        helper.assertTrue(menu.slots.get(invSlot).getItem().isEmpty(),
                "quickMoveStack removes encoded card from player inventory");
        helper.assertTrue(CopperPunchCardItem.hasPattern(menu.getContainer().getItem(PatternEncoderMenu.CARD_IN)),
                "quickMoveStack places encoded card into CARD_IN when CARD_OUT is full");
        helper.assertTrue(menu.mode() == PatternData.Mode.STONECUTTING && menu.isFuzzy()
                && menu.getContainer().getItem(PatternEncoderMenu.STONECUT_SLOT).is(Items.STONE)
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.STONE_SLAB)
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2,
                "quickMoveStack into CARD_IN immediately unpacks STONECUTTING mode, fuzzy flag, input, and selected output");

        // 4. Place encoded SMITHING card into CARD_IN (replacing previous card) -> unpacks SMITHING mode
        ItemStack smithCard = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), new PatternData(
                PatternData.Mode.SMITHING,
                List.of(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                        new ItemStack(Items.DIAMOND_PICKAXE),
                        new ItemStack(Items.NETHERITE_INGOT)),
                List.of(new ItemStack(Items.NETHERITE_PICKAXE))));
        menu.getSlot(PatternEncoderMenu.CARD_IN).setByPlayer(smithCard, menu.getContainer().getItem(PatternEncoderMenu.CARD_IN));
        helper.assertTrue(menu.mode() == PatternData.Mode.SMITHING && !menu.isFuzzy()
                && menu.getContainer().getItem(PatternEncoderMenu.SMITH_TEMPLATE).is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)
                && menu.getContainer().getItem(PatternEncoderMenu.SMITH_BASE).is(Items.DIAMOND_PICKAXE)
                && menu.getContainer().getItem(PatternEncoderMenu.SMITH_ADDITION).is(Items.NETHERITE_INGOT)
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.NETHERITE_PICKAXE),
                "CARD_IN unpacks SMITHING mode and all 3 smithing inputs");

        // 5. Shift-click an encoded CRAFTING card when CARD_OUT is empty -> moves into CARD_OUT and unpacks CRAFTING mode
        menu.getContainer().setItem(PatternEncoderMenu.CARD_OUT, ItemStack.EMPTY);
        ItemStack craftCard = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), new PatternData(
                PatternData.Mode.CRAFTING,
                List.of(new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, ItemStack.EMPTY,
                        new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY, ItemStack.EMPTY,
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY),
                List.of(new ItemStack(Items.STICK, 4))));
        menu.slots.get(invSlot).set(craftCard);
        menu.quickMoveStack(player, invSlot);
        helper.assertTrue(CopperPunchCardItem.hasPattern(menu.getContainer().getItem(PatternEncoderMenu.CARD_OUT))
                && menu.mode() == PatternData.Mode.CRAFTING
                && menu.getContainer().getItem(0).is(Items.OAK_PLANKS)
                && menu.getContainer().getItem(3).is(Items.OAK_PLANKS)
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.STICK),
                "quickMoveStack into empty CARD_OUT unpacks CRAFTING recipe");

        helper.succeed();
    }

    private static void perforatorBatchMultiplierX2Div2(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "perf_batch");
        BlockPos encPos = new BlockPos(2, 1, 2);
        helper.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get().defaultBlockState());
        PatternEncoderBlockEntity enc = helper.getBlockEntity(encPos, PatternEncoderBlockEntity.class);
        PatternEncoderMenu menu = new PatternEncoderMenu(202, player.getInventory(), enc.getItems(), enc.data(),
                ContainerLevelAccess.NULL);

        // Non-processing mode: x2 and /2 disabled and no-op
        menu.getContainer().setItem(0, new ItemStack(Items.OAK_PLANKS));
        menu.getContainer().setItem(3, new ItemStack(Items.OAK_PLANKS));
        helper.assertTrue(!menu.canMultiply2() && !menu.canDivide2(), "x2 and /2 disabled in CRAFTING mode");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 1
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 4,
                "BUTTON_MULTIPLY_2 is a no-op outside PROCESSING mode");

        // Switch to PROCESSING mode and test empty / incomplete checks
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MODE_PROCESSING);
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_CLEAR);
        helper.assertTrue(!menu.canMultiply2() && !menu.canDivide2(), "empty processing grid disables x2 and /2");
        menu.getContainer().setItem(0, new ItemStack(Items.RAW_IRON, 4));
        helper.assertTrue(!menu.canMultiply2() && !menu.canDivide2(), "input without output disables x2 and /2");

        // Mixed item + fuzzy tag + fluid input + item/fluid outputs
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_FUZZY);
        menu.getContainer().setItem(0, Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS, 3), ItemTags.PLANKS));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, 500)));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.IRON_INGOT, 2));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START + 1, FluidGhostItem.of(new FluidStack(Fluids.LAVA, 250)));

        helper.assertTrue(menu.canMultiply2(), "x2 allowed for (3, 500mB -> 2, 250mB)");
        helper.assertTrue(!menu.canDivide2(), "/2 refused when an item count is odd (3)");

        // Refused /2 must leave every slot completely unchanged
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_DIVIDE_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 3
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 500
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 250,
                "refused /2 leaves all items and fluids untouched");

        // Atomic x2 scales items & fluids together and preserves fuzzy tag
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 6
                && ItemTags.PLANKS.equals(Fuzzy.tag(menu.getContainer().getItem(0)))
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 1000
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 4
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 500,
                "x2 doubles items and fluids atomically while preserving fuzzy tag");

        // Atomic /2 returns exact original ratio
        helper.assertTrue(menu.canDivide2(), "/2 allowed once every slot is even");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_DIVIDE_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 3
                && ItemTags.PLANKS.equals(Fuzzy.tag(menu.getContainer().getItem(0)))
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 500
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 250,
                "/2 halves items and fluids atomically");

        // Odd fluid mB prevents /2 atomically
        menu.getContainer().setItem(0, new ItemStack(Items.RAW_IRON, 4));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, 125)));
        helper.assertTrue(!menu.canDivide2(), "/2 refused when fluid mB is odd (125)");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_DIVIDE_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 4
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 125,
                "refused /2 on odd fluid leaves items untouched");

        // Overflowing item (50 * 2 = 100 > 99) prevents x2 atomically
        menu.getContainer().setItem(0, new ItemStack(Items.COBBLESTONE, 50));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000)));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.STONE, 2));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START + 1, ItemStack.EMPTY);
        helper.assertTrue(!menu.canMultiply2(), "x2 refused when item count 50 would exceed MAX_ITEM_GHOST (99)");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 50
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 1000
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 2,
                "overflowing item x2 leaves fluid and output untouched");

        // Overflowing fluid (500_001 * 2 > 1_000_000) prevents x2 atomically
        menu.getContainer().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, GolemMenu.MAX_FLUID_GHOST / 2 + 1)));
        helper.assertTrue(!menu.canMultiply2(), "x2 refused when fluid would exceed MAX_FLUID_GHOST");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 4
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == GolemMenu.MAX_FLUID_GHOST / 2 + 1,
                "overflowing fluid x2 leaves item count untouched");

        // Exact boundary (49 items, 500_000 mB -> 98 items, 1_000_000 mB) succeeds
        menu.getContainer().setItem(0, new ItemStack(Items.COBBLESTONE, 49));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, GolemMenu.MAX_FLUID_GHOST / 2)));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.STONE, 49));
        helper.assertTrue(menu.canMultiply2(), "x2 allowed at exact boundary (49 items, 500_000 mB)");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 98
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == GolemMenu.MAX_FLUID_GHOST
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 98
                && !menu.canMultiply2() && menu.canDivide2(),
                "exact boundary x2 succeeds and becomes divisible by 2");

        helper.succeed();
    }

    private static void multiblockTargetResolverAllTiers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // 1. Assembled Mana Saturator: resolve from a wing SaturatorPartBlock cell AND via machineOf ignoring SnowPipe
        BlockPos satCtlAbs = helper.absolutePos(new BlockPos(3, 3, 3));
        buildAndFormSaturator(level, satCtlAbs, Direction.NORTH);
        BlockPos wingAbs = SaturatorStructure.cellPos(satCtlAbs, Direction.NORTH, SaturatorStructure.index(0, 1, 0));
        BlockPos provNextToWingAbs = wingAbs.east();
        BlockPos pipeNextToProvAbs = provNextToWingAbs.south();
        level.setBlock(provNextToWingAbs, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
        level.setBlock(pipeNextToProvAbs, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.getBlockState(wingAbs).getBlock() instanceof SaturatorPartBlock,
                    "assembled saturator wing is SaturatorPartBlock, got " + level.getBlockState(wingAbs));
            ItemStack satDirect = MultiblockTargetResolver.resolveMachineIcon(level, wingAbs, Direction.EAST);
            helper.assertTrue(satDirect.is(ModBlocks.MANA_SATURATOR.get().asItem()),
                    "SaturatorPartBlock resolves to MANA_SATURATOR, got " + satDirect);
            ItemStack satViaProvider = MultiblockTargetResolver.machineOf(level, provNextToWingAbs, null);
            helper.assertTrue(satViaProvider.is(ModBlocks.MANA_SATURATOR.get().asItem()),
                    "machineOf next to Saturator wing + SnowPipe resolves to MANA_SATURATOR, got " + satViaProvider);

            // Non-processing GolemNode skipped
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, pipeNextToProvAbs, Direction.NORTH).isEmpty(),
                    "SnowPipe GolemNode is skipped");

            // 2. Cryo-Mixer upper half (section=1)
            BlockPos mixerBase = helper.absolutePos(new BlockPos(1, 1, 7));
            CryoMixerBlock.place(level, mixerBase, Direction.NORTH, ModBlocks.CRYO_MIXER.get());
            ItemStack mixerUpper = MultiblockTargetResolver.resolveMachineIcon(level, mixerBase.above(), Direction.NORTH);
            helper.assertTrue(mixerUpper.is(ModBlocks.CRYO_MIXER.get().asItem()),
                    "Cryo-Mixer upper half resolves to CRYO_MIXER, got " + mixerUpper);

            // 3. Distillation Tower upper cells (section=1 and section=2)
            BlockPos towerBase = helper.absolutePos(new BlockPos(3, 1, 7));
            DistillationTowerBlock.place(level, towerBase, Direction.NORTH, ModBlocks.CRYO_DISTILLATION_TOWER.get());
            ItemStack towerTop = MultiblockTargetResolver.resolveMachineIcon(level, towerBase.above(2), Direction.NORTH);
            helper.assertTrue(towerTop.is(ModBlocks.CRYO_DISTILLATION_TOWER.get().asItem()),
                    "Distillation Tower upper cell resolves to CRYO_DISTILLATION_TOWER, got " + towerTop);

            // 4. Essentia Cauldron upper half + Hollow Golem Head + Ouija Board
            BlockPos cauldronBase = helper.absolutePos(new BlockPos(5, 1, 7));
            EssentiaCauldronBlock.place(level, cauldronBase, Direction.NORTH, ModBlocks.ESSENTIA_CAULDRON.get());
            ItemStack cauldronUpper = MultiblockTargetResolver.resolveMachineIcon(level, cauldronBase.above(), Direction.NORTH);
            helper.assertTrue(cauldronUpper.is(ModBlocks.ESSENTIA_CAULDRON.get().asItem()),
                    "Essentia Cauldron upper half resolves to ESSENTIA_CAULDRON, got " + cauldronUpper);

            BlockPos headPos = helper.absolutePos(new BlockPos(7, 1, 7));
            level.setBlock(headPos, ModBlocks.HOLLOW_GOLEM_HEAD.get().defaultBlockState(), 3);
            ItemStack headIcon = MultiblockTargetResolver.resolveMachineIcon(level, headPos, Direction.NORTH);
            helper.assertTrue(headIcon.is(ModBlocks.ESSENTIA_CAULDRON.get().asItem()),
                    "HollowGolemHeadBlock resolves to ESSENTIA_CAULDRON, got " + headIcon);

            BlockPos ouijaPos = helper.absolutePos(new BlockPos(8, 1, 7));
            OuijaBoardBlock.place(level, ouijaPos, Direction.NORTH, ModBlocks.OUIJA_BOARD.get());
            ItemStack ouijaIcon = MultiblockTargetResolver.resolveMachineIcon(level, ouijaPos, Direction.NORTH);
            helper.assertTrue(ouijaIcon.is(ModBlocks.OUIJA_BOARD.get().asItem()),
                    "OuijaBoardBlock resolves to OUIJA_BOARD, got " + ouijaIcon);

            // 5. Fluid-only tank (CopperTankBlock)
            BlockPos tankPos = helper.absolutePos(new BlockPos(1, 1, 9));
            level.setBlock(tankPos, ModBlocks.COPPER_TANK.get().defaultBlockState(), 3);
            ItemStack tankIcon = MultiblockTargetResolver.resolveMachineIcon(level, tankPos, Direction.NORTH);
            helper.assertTrue(tankIcon.is(ModBlocks.COPPER_TANK.get().asItem()),
                    "Fluid-only CopperTank resolves to COPPER_TANK, got " + tankIcon);

            // 6. Tier 2: External controller-delegating BlockEntities (getMasterPos & getMainPos + custom name)
            BlockPos controllerPos = helper.absolutePos(new BlockPos(4, 3, 9));
            level.setBlock(controllerPos, Blocks.BLAST_FURNACE.defaultBlockState(), 3);
            if (level.getBlockEntity(controllerPos) instanceof BlastFurnaceBlockEntity furnaceBe) {
                ItemStack namedFurnace = new ItemStack(Items.BLAST_FURNACE);
                namedFurnace.set(DataComponents.CUSTOM_NAME, Component.literal("Cryo Smelter"));
                furnaceBe.applyComponentsFromItemStack(namedFurnace);
            }

            BlockPos masterPartPos = helper.absolutePos(new BlockPos(4, 1, 9));
            BlockState chestState = Blocks.CHEST.defaultBlockState();
            level.setBlock(masterPartPos, chestState, 3);
            level.setBlockEntity(new MasterPosDelegatingChest(masterPartPos, chestState, controllerPos));
            ItemStack resolvedMaster = MultiblockTargetResolver.resolveMachineIcon(level, masterPartPos, Direction.NORTH);
            helper.assertTrue(resolvedMaster.is(Items.BLAST_FURNACE)
                    && "Cryo Smelter".equals(resolvedMaster.getHoverName().getString()),
                    "getMasterPos() delegates to controller BlastFurnace + custom name, got "
                            + resolvedMaster + " / " + resolvedMaster.getHoverName().getString());

            BlockPos mainPartPos = helper.absolutePos(new BlockPos(6, 1, 9));
            level.setBlock(mainPartPos, chestState, 3);
            level.setBlockEntity(new MainPosDelegatingChest(mainPartPos, chestState, controllerPos));
            ItemStack resolvedMain = MultiblockTargetResolver.resolveMachineIcon(level, mainPartPos, Direction.NORTH);
            helper.assertTrue(resolvedMain.is(Items.BLAST_FURNACE),
                    "getMainPos() delegates to controller BlastFurnace, got " + resolvedMain);

            // 7. Tier 3: Un-itemized dummy block (END_PORTAL) falls back to nearest same-namespace MenuProvider (SMOKER)
            BlockPos dummyPos = helper.absolutePos(new BlockPos(8, 1, 9));
            BlockPos smokerPos = dummyPos.east();
            level.setBlock(dummyPos, Blocks.END_PORTAL.defaultBlockState(), 3);
            level.setBlock(smokerPos, Blocks.SMOKER.defaultBlockState(), 3);
            ItemStack tier3 = MultiblockTargetResolver.resolveMachineIcon(level, dummyPos, Direction.NORTH);
            helper.assertTrue(tier3.is(Items.SMOKER),
                    "Tier 3 un-itemized dummy block falls back to same-namespace MenuProvider SMOKER, got " + tier3);

            helper.succeed();
        });
    }

    private static void concentratorGroupsSaturatorWingProvider(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);

        BlockPos concPos = new BlockPos(6, 1, 7);
        helper.setBlock(concPos, ModBlocks.SCHEMATIC_CONCENTRATOR.get().defaultBlockState());
        for (BlockPos pipe : new BlockPos[]{
                new BlockPos(7, 1, 6), new BlockPos(8, 1, 6), new BlockPos(9, 1, 6),
                new BlockPos(10, 1, 6), new BlockPos(11, 1, 6), new BlockPos(11, 1, 7),
                new BlockPos(11, 1, 8), new BlockPos(11, 1, 9)
        }) {
            helper.setBlock(pipe, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState());
        }

        BlockPos provPos = new BlockPos(11, 2, 9);
        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState());
        BlockPos satCtlAbs = helper.absolutePos(new BlockPos(9, 3, 9));
        buildAndFormSaturator(helper.getLevel(), satCtlAbs, Direction.NORTH);

        PatternProviderBlockEntity provider = helper.getBlockEntity(provPos, PatternProviderBlockEntity.class);
        provider.setCustomName(Component.literal("Saturator Press Wing"));
        provider.getContainer().setItem(0, CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(),
                new PatternData(PatternData.Mode.PROCESSING,
                        List.of(new ItemStack(Items.IRON_BLOCK)),
                        List.of(new ItemStack(ModItems.FLATTENED_IRON_CORE.get(), 2)),
                        List.of(Fuzzy.EXACT))));

        helper.runAfterDelay(25, () -> {
            BlockPos absCore = helper.absolutePos(GolemGameTests.CORE);
            BlockPos absProv = helper.absolutePos(provPos);
            BlockPos absConc = helper.absolutePos(concPos);
            BlockPos absWing = absProv.west();
            helper.assertTrue(helper.getLevel().getBlockState(absWing).getBlock() instanceof SaturatorPartBlock,
                    "provider must be directly adjacent to assembled SaturatorPartBlock wing, got "
                            + helper.getLevel().getBlockState(absWing));

            GolemNetwork.refresh(helper.getLevel(), absCore);
            ServerPlayer player = GolemGameTests.testPlayer(helper);
            ConcentratorMenu menu = new ConcentratorMenu(204, player.getInventory(), helper.getLevel(), absConc);
            List<ConcentratorMenu.RowInfo> rows = menu.serverRows();
            int headerIdx = -1;
            int providerIdx = -1;
            Component expectedTitle = ModBlocks.MANA_SATURATOR.get().getName();
            for (int i = 0; i < rows.size(); i++) {
                ConcentratorMenu.RowInfo r = rows.get(i);
                if (r.header() && r.icon().is(ModBlocks.MANA_SATURATOR.get().asItem())
                        && expectedTitle.getString().equals(r.title().getString())) {
                    headerIdx = i;
                }
                if (!r.header() && absProv.equals(r.targetPos())) {
                    providerIdx = i;
                }
            }
            helper.assertTrue(headerIdx >= 0,
                    "ConcentratorMenu must group saturator wing provider under Mana Saturator header, rows=" + rows);
            helper.assertTrue(providerIdx == headerIdx + 1,
                    "Mana Saturator provider row must appear immediately under Mana Saturator header with valid targetPos");
            ConcentratorMenu.RowInfo provRow = rows.get(providerIdx);
            helper.assertTrue("Saturator Press Wing".equals(provRow.pingLabel().getString())
                            && "Saturator Press Wing".equals(provRow.customName()),
                    "provider row must preserve custom name for pingLabel and badge");

            menu.removed(player);
            helper.succeed();
        });
    }
}
