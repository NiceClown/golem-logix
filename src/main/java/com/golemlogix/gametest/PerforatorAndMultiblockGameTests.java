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
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * GameTests for Copper Card Perforator inline CARD_IN unpack + x2 / /2 atomic processing batch multiplier,
 * and universal {@link MultiblockTargetResolver} detection across Golem Logix and external multiblocks.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class PerforatorAndMultiblockGameTests {
    private static final String T = "empty";
    private static final FluidTank DUMMY_FLUID_HANDLER = new FluidTank(1000);

    private PerforatorAndMultiblockGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> DUMMY_FLUID_HANDLER, Blocks.END_PORTAL);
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

    @GameTest(template = T, timeoutTicks = 60)
    public static void perforatorInlineUnpackAndStamp(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "perf_unpack");
        player.getInventory().clearContent();
        BlockPos encPos = new BlockPos(2, 1, 2);
        helper.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get().defaultBlockState());
        PatternEncoderBlockEntity enc = (PatternEncoderBlockEntity) helper.getBlockEntity(encPos);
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

        // 2. Stamp while CARD_IN holds an encoded card and CARD_OUT is empty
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
                "Stamp from encoded CARD_IN preserves card class and writes edited recipe to CARD_OUT");

        // 3. Shift-click an encoded CRAFTING card while CARD_OUT is occupied -> routes to CARD_IN and unpacks
        ItemStack craftCard = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), new PatternData(
                PatternData.Mode.CRAFTING,
                List.of(new ItemStack(Items.OAK_LOG), ItemStack.EMPTY, ItemStack.EMPTY,
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY),
                List.of(new ItemStack(Items.OAK_PLANKS, 4)),
                List.of()));
        player.getInventory().setItem(0, craftCard);
        int invSlotIndex = PatternEncoderMenu.SLOT_COUNT + 27;
        menu.quickMoveStack(player, invSlotIndex);
        helper.assertTrue(menu.mode() == PatternData.Mode.CRAFTING
                && menu.getContainer().getItem(0).is(Items.OAK_LOG)
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).is(Items.OAK_PLANKS),
                "Shift-clicking encoded card with CARD_OUT full routes to CARD_IN and unpacks CRAFTING recipe");

        // 4. Blank card into CARD_IN does NOT clear the existing grid
        menu.getContainer().setItem(PatternEncoderMenu.CARD_IN, ItemStack.EMPTY);
        menu.getSlot(PatternEncoderMenu.CARD_IN).setByPlayer(new ItemStack(ModItems.COPPER_PUNCH_CARD.get()), ItemStack.EMPTY);
        helper.assertTrue(menu.getContainer().getItem(0).is(Items.OAK_LOG),
                "Blank card in CARD_IN does not clear grid");

        helper.succeed();
    }

    @GameTest(template = T, timeoutTicks = 60)
    public static void perforatorBatchMultiplierX2Div2(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "perf_batch");
        BlockPos encPos = new BlockPos(2, 1, 2);
        helper.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get().defaultBlockState());
        PatternEncoderBlockEntity enc = (PatternEncoderBlockEntity) helper.getBlockEntity(encPos);
        PatternEncoderMenu menu = new PatternEncoderMenu(202, player.getInventory(), enc.getItems(), enc.data(),
                ContainerLevelAccess.NULL);

        // Disabled in non-Processing mode
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MODE_CRAFTING);
        menu.getContainer().setItem(0, new ItemStack(Items.OAK_LOG, 2));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.OAK_PLANKS, 8));
        helper.assertTrue(!menu.canMultiply2() && !menu.canDivide2(), "x2 and /2 disabled in Crafting mode");

        // Switch to Processing mode: mixed item + fluid inputs and outputs
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MODE_PROCESSING);
        menu.getContainer().setItem(0, new ItemStack(Items.RAW_IRON, 3));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, 250)));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.IRON_INGOT, 3));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START + 1, FluidGhostItem.of(new FluidStack(Fluids.LAVA, 100)));

        helper.assertTrue(menu.canMultiply2() && !menu.canDivide2(),
                "3 raw iron + 250 mB -> 3 ingot + 100 mB allows x2, forbids /2 (odd count)");

        // x2 -> 6 raw iron + 500 mB -> 6 ingot + 200 mB
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 6
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 500
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 6
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 200,
                "x2 doubles every item and fluid input and output");
        helper.assertTrue(menu.canDivide2(), "/2 becomes enabled after doubling");

        // /2 -> back to exact original counts
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_DIVIDE_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 3
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == 250
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 3
                && FluidGhostItem.amount(menu.getContainer().getItem(PatternEncoderMenu.OUT_START + 1)) == 100,
                "/2 restores exact original item and fluid counts");

        // Exact boundary (49 items, 500_000 mB -> 98 items, 1_000_000 mB) succeeds
        menu.getContainer().setItem(0, new ItemStack(Items.COBBLESTONE, 49));
        menu.getContainer().setItem(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, GolemMenu.MAX_FLUID_GHOST / 2)));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START, new ItemStack(Items.STONE, 49));
        menu.getContainer().setItem(PatternEncoderMenu.OUT_START + 1, ItemStack.EMPTY);
        helper.assertTrue(menu.canMultiply2(), "x2 allowed at exact boundary (49 items, 500_000 mB)");
        menu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        helper.assertTrue(menu.getContainer().getItem(0).getCount() == 98
                && FluidGhostItem.amount(menu.getContainer().getItem(1)) == GolemMenu.MAX_FLUID_GHOST
                && menu.getContainer().getItem(PatternEncoderMenu.OUT_START).getCount() == 98
                && !menu.canMultiply2() && menu.canDivide2(),
                "exact boundary x2 succeeds and becomes divisible by 2");

        helper.succeed();
    }

    @GameTest(template = T, timeoutTicks = 120)
    public static void multiblockTargetResolverAllTiers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // 1. Assembled Mana Saturator wing + SnowPipe ignored
        BlockPos satCtlAbs = helper.absolutePos(new BlockPos(3, 3, 3));
        buildAndFormSaturator(level, satCtlAbs, Direction.NORTH);
        BlockPos wingAbs = SaturatorStructure.cellPos(satCtlAbs, Direction.NORTH, SaturatorStructure.index(0, 1, 0));
        BlockPos provNextToWingAbs = wingAbs.east();
        BlockPos pipeNextToProvAbs = provNextToWingAbs.south();
        level.setBlock(provNextToWingAbs, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
        level.setBlock(pipeNextToProvAbs, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.getBlockState(wingAbs).getBlock() instanceof SaturatorPartBlock,
                    "assembled saturator wing is SaturatorPartBlock");
            ItemStack satDirect = MultiblockTargetResolver.resolveMachineIcon(level, wingAbs, Direction.EAST);
            helper.assertTrue(satDirect.is(ModBlocks.MANA_SATURATOR.get().asItem()),
                    "SaturatorPartBlock resolves to MANA_SATURATOR, got " + satDirect);
            ItemStack satViaProvider = MultiblockTargetResolver.machineOf(level, provNextToWingAbs, null);
            helper.assertTrue(satViaProvider.is(ModBlocks.MANA_SATURATOR.get().asItem()),
                    "machineOf next to Saturator wing + SnowPipe resolves to MANA_SATURATOR");
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, pipeNextToProvAbs, Direction.NORTH).isEmpty(),
                    "SnowPipe GolemNode is skipped");

            // 2. Cryo-Mixer upper half
            BlockPos mixerBase = helper.absolutePos(new BlockPos(1, 1, 7));
            CryoMixerBlock.place(level, mixerBase, Direction.NORTH, ModBlocks.CRYO_MIXER.get());
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, mixerBase.above(), Direction.NORTH)
                    .is(ModBlocks.CRYO_MIXER.get().asItem()), "Cryo-Mixer upper half resolves to CRYO_MIXER");

            // 3. Distillation Tower upper cell
            BlockPos towerBase = helper.absolutePos(new BlockPos(3, 1, 7));
            DistillationTowerBlock.place(level, towerBase, Direction.NORTH, ModBlocks.CRYO_DISTILLATION_TOWER.get());
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, towerBase.above(2), Direction.NORTH)
                    .is(ModBlocks.CRYO_DISTILLATION_TOWER.get().asItem()), "Distillation Tower resolves to CRYO_DISTILLATION_TOWER");

            // 4. Essentia Cauldron + Hollow Golem Head + Ouija Board
            BlockPos cauldronBase = helper.absolutePos(new BlockPos(5, 1, 7));
            EssentiaCauldronBlock.place(level, cauldronBase, Direction.NORTH, ModBlocks.ESSENTIA_CAULDRON.get());
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, cauldronBase.above(), Direction.NORTH)
                    .is(ModBlocks.ESSENTIA_CAULDRON.get().asItem()), "Essentia Cauldron resolves to ESSENTIA_CAULDRON");

            BlockPos headPos = helper.absolutePos(new BlockPos(7, 1, 7));
            level.setBlock(headPos, ModBlocks.HOLLOW_GOLEM_HEAD.get().defaultBlockState(), 3);
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, headPos, Direction.NORTH)
                    .is(ModBlocks.ESSENTIA_CAULDRON.get().asItem()), "HollowGolemHeadBlock resolves to ESSENTIA_CAULDRON");

            BlockPos ouijaPos = helper.absolutePos(new BlockPos(8, 1, 7));
            OuijaBoardBlock.place(level, ouijaPos, Direction.NORTH, ModBlocks.OUIJA_BOARD.get());
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, ouijaPos, Direction.NORTH)
                    .is(ModBlocks.OUIJA_BOARD.get().asItem()), "OuijaBoardBlock resolves to OUIJA_BOARD");

            // 5. Fluid-only CopperTank
            BlockPos tankPos = helper.absolutePos(new BlockPos(1, 1, 9));
            level.setBlock(tankPos, ModBlocks.COPPER_TANK.get().defaultBlockState(), 3);
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, tankPos, Direction.NORTH)
                    .is(ModBlocks.COPPER_TANK.get().asItem()), "Fluid-only CopperTank resolves to COPPER_TANK");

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
                    "getMasterPos() delegates to controller BlastFurnace + custom name");

            BlockPos mainPartPos = helper.absolutePos(new BlockPos(6, 1, 9));
            level.setBlock(mainPartPos, chestState, 3);
            level.setBlockEntity(new MainPosDelegatingChest(mainPartPos, chestState, controllerPos));
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, mainPartPos, Direction.NORTH)
                    .is(Items.BLAST_FURNACE), "getMainPos() delegates to controller BlastFurnace");

            // 7. Tier 3: Un-itemized dummy block (END_PORTAL) falls back to nearest same-namespace MenuProvider (SMOKER)
            BlockPos dummyPos = helper.absolutePos(new BlockPos(8, 1, 9));
            BlockPos smokerPos = dummyPos.east();
            level.setBlock(dummyPos, Blocks.END_PORTAL.defaultBlockState(), 3);
            level.setBlock(smokerPos, Blocks.SMOKER.defaultBlockState(), 3);
            helper.assertTrue(MultiblockTargetResolver.resolveMachineIcon(level, dummyPos, Direction.NORTH)
                    .is(Items.SMOKER), "Tier 3 un-itemized dummy block falls back to SMOKER");

            helper.succeed();
        });
    }

    @GameTest(template = T, timeoutTicks = 120)
    public static void concentratorGroupsSaturatorWingProvider(GameTestHelper helper) {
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

        PatternProviderBlockEntity provider = (PatternProviderBlockEntity) helper.getBlockEntity(provPos);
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
                    "provider must be directly adjacent to assembled SaturatorPartBlock wing");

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
                    "ConcentratorMenu must group saturator wing provider under Mana Saturator header");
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
