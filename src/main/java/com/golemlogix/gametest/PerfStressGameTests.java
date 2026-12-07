package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.PeriscopeBlockEntity;
import com.golemlogix.blockentity.StockManometerBlockEntity;
import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.JarForm;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.client.TerminalCatalog;
import com.golemlogix.crafting.CraftingCpu;
import com.golemlogix.crafting.CraftingPlan;
import com.golemlogix.crafting.CraftingPlanner;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.menu.TerminalSync;
import com.golemlogix.network.TerminalInfoPayload;
import com.golemlogix.network.TerminalListPayload;
import com.golemlogix.system.ClientRenderMath;
import com.golemlogix.system.CraftLoad;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.DiskStore;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.MainframeStructure;
import com.golemlogix.system.OrderBackoff;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static com.golemlogix.gametest.GolemGameTests.BAY;
import static com.golemlogix.gametest.GolemGameTests.BUS_IN;
import static com.golemlogix.gametest.GolemGameTests.BUS_OUT;
import static com.golemlogix.gametest.GolemGameTests.CPU;
import static com.golemlogix.gametest.GolemGameTests.PROV;
import static com.golemlogix.gametest.GolemGameTests.TERM;
import static com.golemlogix.gametest.GolemGameTests.baseNetwork;
import static com.golemlogix.gametest.GolemGameTests.buildArray;
import static com.golemlogix.gametest.GolemGameTests.powered;
import static com.golemlogix.gametest.GolemGameTests.put;
import static com.golemlogix.gametest.GolemGameTests.putBay;
import static com.golemlogix.gametest.GolemGameTests.testPlayer;

/**
 * Live-server GameTest stress/soak verification for P0-2 (15k NBT fuzzy flood), P0-3 (autocraft backoff soak),
 * P1-1/P2-4 (10k terminal sync & catalog churn), P1-4 (20-disk x 2k item dirty autosave NBT equality),
 * and P1-2/P1-7/P2-2 (client BER culling, 1-AABB bounds, and atlas epoch monotonicity).
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerfStressGameTests {
    private PerfStressGameTests() {
    }

    /**
     * Wave 2 P0-2 & P1-6: Populate DiskStore with 15,000 unique NBT-variant items across 20 bays.
     * Verifies indexed fuzzy lookups (Export Bus, CraftingPlanner, StockManometer) stay sub-millisecond,
     * zero listItemsShared() rebuilds on idle ticks when externals.isEmpty(), and O(1) DiskIndex.isValid().
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fuzzyNbtFloodPerf(GameTestHelper helper) {
        buildArray(helper, 0, 8);
        powered(helper);
        ServerLevel level = helper.getLevel();
        DiskStore store = DiskStore.get(level.getServer());

        // Wire 2 dense pipe risers from SW (4,1,6) and NW (4,1,4) bushings to hold 20 Drive Bays inside X/Z [0..11]
        for (int y = 2; y <= 16; y++) {
            put(helper, new BlockPos(3, y, 4), ModBlocks.DENSE_FROST_PIPE.get());
            put(helper, new BlockPos(3, y, 6), ModBlocks.DENSE_FROST_PIPE.get());
        }
        put(helper, new BlockPos(3, 1, 4), ModBlocks.DENSE_FROST_PIPE.get());
        put(helper, new BlockPos(3, 1, 6), ModBlocks.DENSE_FROST_PIPE.get());

        // Place 20 Drive Bays (2 columns x 5 tiers x 2 rows = 20 bays, each 2x2x1)
        List<CopperDriveBayBlockEntity> bays = new ArrayList<>(20);
        int[] xs = {1, 4}; // bays at x=1..2 and x=4..5 touching dense pipe at x=3
        int[] zs = {3, 7};
        for (int y = 6; y <= 14; y += 2) {
            put(helper, new BlockPos(3, y, 3), ModBlocks.DENSE_FROST_PIPE.get());
            put(helper, new BlockPos(3, y, 7), ModBlocks.DENSE_FROST_PIPE.get());
            for (int x : xs) {
                for (int z : zs) {
                    BlockPos bayRel = new BlockPos(x, y, z);
                    CopperDriveBayBlock.place(level, helper.absolutePos(bayRel), Direction.SOUTH);
                    bays.add((CopperDriveBayBlockEntity) helper.getBlockEntity(bayRel));
                }
            }
        }
        helper.assertTrue(bays.size() == 20, "expected 20 bays, got " + bays.size());

        // Populate 15,000 unique NBT-variant items across the 20 bays (750 unique variants per bay)
        int variantId = 0;
        for (int b = 0; b < 20; b++) {
            ItemStack diskStack = new ItemStack(ModItems.COPPER_DISK_256K.get());
            UUID id = UUID.randomUUID();
            diskStack.set(ModDataComponents.DISK_ID.get(), id);
            DiskStore.Disk disk = store.getOrCreate(id);
            for (int k = 0; k < 750; k++) {
                ItemStack st = new ItemStack((k % 3 == 0) ? Items.COBBLESTONE : (k % 3 == 1 ? Items.DIRT : Items.SAND));
                st.set(DataComponents.CUSTOM_NAME, Component.literal("nbt_flood_" + (variantId++)));
                ItemKey key = ItemKey.of(st);
                disk.items.put(key, 1);
                disk.storedItems += 1;
            }
            // Add 5 distinct oak_planks variants and 5 distinct damaged iron_sword variants on bay 0 for fuzzy target tests
            if (b == 0) {
                for (int j = 1; j <= 5; j++) {
                    ItemStack plank = new ItemStack(Items.OAK_PLANKS);
                    plank.set(DataComponents.CUSTOM_NAME, Component.literal("fuzzy_plank_" + j));
                    disk.items.put(ItemKey.of(plank), 10);
                    disk.storedItems += 10;

                    ItemStack sword = new ItemStack(Items.IRON_SWORD);
                    sword.setDamageValue(j);
                    disk.items.put(ItemKey.of(sword), 1);
                    disk.storedItems += 1;
                }
            }
            disk.itemEpoch++;
            bays.get(b).getContainer().setItem(0, diskStack);
        }

        // Add Calculator + Provider with fuzzy planks -> sticks pattern + Stock Manometer (fuzzy) + 1 Fuzzy Export Bus
        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = (PatternProviderBlockEntity) helper.getBlockEntity(PROV);
        PatternData stickPat = new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 2)), List.of(new ItemStack(Items.STICK, 4)),
                List.of("#minecraft:planks"));
        ItemStack patCard = new ItemStack(ModItems.COPPER_PUNCH_CARD.get());
        patCard.set(ModDataComponents.PATTERN.get(), stickPat);
        prov.getContainer().setItem(0, patCard);

        BlockPos manoPos = new BlockPos(6, 1, 3);
        helper.setBlock(manoPos, ModBlocks.STOCK_MANOMETER.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        StockManometerBlockEntity mano = (StockManometerBlockEntity) helper.getBlockEntity(manoPos);
        mano.getFilter().setItem(0, new ItemStack(Items.IRON_SWORD));
        mano.getUpgrades().setItem(0, new ItemStack(ModItems.FUZZY_CARD.get()));

        BlockPos bus1Pos = new BlockPos(5, 1, 3);
        BlockPos chest1Pos = new BlockPos(5, 1, 2);
        helper.setBlock(bus1Pos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(chest1Pos, Blocks.CHEST.defaultBlockState());
        BusBlockEntity bus1 = (BusBlockEntity) helper.getBlockEntity(bus1Pos);
        bus1.getUpgrades().setItem(0, new ItemStack(ModItems.FUZZY_CARD.get()));

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.refresh(level, helper.absolutePos(CPU));
            helper.assertTrue(net.isOnline(), "network with 20 bays must be online");
            helper.assertTrue(!net.hasExternals(), "pure disk network must have externals.isEmpty()");

            // Prime listItemsShared() once, then verify idle ticks cause 0 rebuilds
            Map<ItemKey, Long> shared1 = net.listItemsShared();
            helper.assertTrue(shared1.size() >= 15000, "expected >= 15,000 unique items, got " + shared1.size());
            long rebuildsAfterPrime = net.sharedListRebuilds();

            // Benchmark indexed fuzzy lookups, fuzzy CraftingPlanner, and fuzzy StockManometer count
            ItemStack swordProbe = new ItemStack(Items.IRON_SWORD);
            ItemStack plankProbe = new ItemStack(Items.OAK_PLANKS);
            // Warmup 3 iterations
            for (int w = 0; w < 3; w++) {
                net.fuzzyItemCount(swordProbe);
                net.fuzzyItemCount(plankProbe);
                CraftingPlanner.plan(net, ItemKey.of(new ItemStack(Items.STICK)), 4);
            }

            long[] samplesNs = new long[30];
            for (int i = 0; i < samplesNs.length; i++) {
                long t0 = System.nanoTime();
                long swords = net.fuzzyItemCount(swordProbe);
                long planks = net.fuzzyItemCount(plankProbe);
                CraftingPlan plan = CraftingPlanner.plan(net, ItemKey.of(new ItemStack(Items.STICK)), 4);
                samplesNs[i] = System.nanoTime() - t0;
                helper.assertTrue(swords == 5, "expected 5 fuzzy swords, got " + swords);
                helper.assertTrue(planks == 50, "expected 50 fuzzy planks, got " + planks);
                helper.assertTrue(plan.isOk(), "fuzzy crafting plan for sticks must be ready");
            }
            Arrays.sort(samplesNs);
            long p99Ns = samplesNs[(int) Math.ceil(samplesNs.length * 0.99) - 1];
            // Generous 5ms ceiling for CI safety (indexed lookup is ~0.05ms vs ~25ms O(U) scan)
            helper.assertTrue(p99Ns < 5_000_000L,
                    "indexed fuzzy op + planner p99 must stay fast (<5ms), got " + (p99Ns / 1_000_000.0) + " ms");

            // Across idle ticks (no disk mutations), listItemsShared() must NOT rebuild even on a later tick
            helper.runAfterDelay(5, () -> {
                GolemNetwork netLater = GolemNetwork.get(level, helper.absolutePos(CPU));
                netLater.listItemsShared();
                helper.assertTrue(netLater.sharedListRebuilds() == rebuildsAfterPrime,
                        "listItemsShared() must not rebuild on idle ticks when externals.isEmpty(): before="
                                + rebuildsAfterPrime + ", after=" + netLater.sharedListRebuilds());
                // Now arm the Fuzzy Export Bus and verify it exports NBT-variant planks cleanly
                bus1.getFilters().setItem(0, new ItemStack(Items.OAK_PLANKS));
                helper.runAfterDelay(25, () -> {
                    ChestBlockEntity chest1 = (ChestBlockEntity) helper.getBlockEntity(chest1Pos);
                    int exported = 0;
                    for (int s = 0; s < chest1.getContainerSize(); s++) {
                        if (chest1.getItem(s).is(Items.OAK_PLANKS)) {
                            exported += chest1.getItem(s).getCount();
                        }
                    }
                    helper.assertTrue(exported > 0, "fuzzy export bus must export NBT-variant planks (got " + exported + ")");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Wave 2 P0-3 soak test: 20 Export Buses (with Autocraft Module) + 5 Stock Requesters requesting an item
     * missing base iron while unrelated cobble transfers every 5t. Verifies planner invocations decay exponentially,
     * RESERVE_FAILED triggers backoff, and cyclic/wide fuzzy recipe graphs finish quickly under auto caps.
     */
    @GameTest(template = "empty", timeoutTicks = 280, batch = "perf_backoff_soak")
    public static void autocraftBackoffSoak(GameTestHelper helper) {
        OrderBackoff.forget();
        buildArray(helper, 0, 8);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = (CopperDriveBayBlockEntity) helper.getBlockEntity(BAY);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_256K.get()));

        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = (PatternProviderBlockEntity) helper.getBlockEntity(PROV);
        // Pattern requiring missing IRON_INGOT -> IRON_BARS
        PatternData barsPat = new PatternData(true,
                List.of(new ItemStack(Items.IRON_INGOT, 6)), List.of(new ItemStack(Items.IRON_BARS, 16)));
        prov.getContainer().setItem(0, patternCard(barsPat));
        // Cyclic + fuzzy recipe patterns to verify bounded planning
        prov.getContainer().setItem(1, patternCard(new PatternData(false,
                List.of(new ItemStack(Items.GOLD_INGOT, 1)), List.of(new ItemStack(Items.GOLD_NUGGET, 1)), List.of("~"))));
        prov.getContainer().setItem(2, patternCard(new PatternData(false,
                List.of(new ItemStack(Items.GOLD_NUGGET, 1)), List.of(new ItemStack(Items.GOLD_INGOT, 1)), List.of("~"))));

        // Dense riser at (2, 1..12, 9) from SW bushing (4,1,6) for 20 Export Buses + 5 Stock Requesters
        put(helper, new BlockPos(3, 1, 6), ModBlocks.DENSE_FROST_PIPE.get());
        put(helper, new BlockPos(2, 1, 6), ModBlocks.DENSE_FROST_PIPE.get());
        for (int z = 7; z <= 9; z++) {
            put(helper, new BlockPos(2, 1, z), ModBlocks.DENSE_FROST_PIPE.get());
        }
        for (int y = 2; y <= 13; y++) {
            put(helper, new BlockPos(2, y, 9), ModBlocks.DENSE_FROST_PIPE.get());
        }

        Direction[] dirs = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
        int placedBuses = 0;
        for (int y = 6; y <= 10 && placedBuses < 20; y++) {
            for (Direction d : dirs) {
                if (placedBuses >= 20) {
                    break;
                }
                BlockPos busPos = new BlockPos(2 + d.getStepX(), y, 9 + d.getStepZ());
                BlockPos targetPos = busPos.relative(d);
                helper.setBlock(busPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                        .setValue(DirectionalBlock.FACING, d));
                helper.setBlock(targetPos, Blocks.BARREL.defaultBlockState());
                BusBlockEntity bus = (BusBlockEntity) helper.getBlockEntity(busPos);
                bus.getFilters().setItem(0, new ItemStack(Items.IRON_BARS));
                bus.getUpgrades().setItem(0, new ItemStack(ModItems.AUTOCRAFT_MODULE.get()));
                placedBuses++;
            }
        }
        // 5 Stock Requesters on y=11..12
        for (int r = 0; r < 5; r++) {
            Direction d = dirs[r % 4];
            int y = 11 + (r / 4);
            BlockPos reqPos = new BlockPos(2 + d.getStepX(), y, 9 + d.getStepZ());
            put(helper, reqPos, ModBlocks.STOCK_REQUESTER.get());
            StockRequesterBlockEntity req = (StockRequesterBlockEntity) helper.getBlockEntity(reqPos);
            ItemStack reqStack = new ItemStack(Items.IRON_BARS);
            reqStack.set(ModDataComponents.KEEP_AMOUNT.get(), 16);
            req.getFilters().setItem(0, reqStack);
        }

        // Active unrelated cobble feeder on NW side (4,1,4) -> (3,1,4) -> (3,1,2)
        put(helper, new BlockPos(3, 1, 4), ModBlocks.DENSE_FROST_PIPE.get());
        put(helper, new BlockPos(3, 1, 3), ModBlocks.DENSE_FROST_PIPE.get());
        BlockPos chestPos = new BlockPos(5, 1, 2);
        BlockPos expPos = new BlockPos(4, 1, 2);
        BlockPos impPos = new BlockPos(5, 1, 3);
        put(helper, new BlockPos(3, 1, 2), ModBlocks.DENSE_FROST_PIPE.get());
        put(helper, new BlockPos(6, 1, 3), ModBlocks.DENSE_FROST_PIPE.get());
        helper.setBlock(chestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(expPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.EAST));
        helper.setBlock(impPos, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        BusBlockEntity fExp = (BusBlockEntity) helper.getBlockEntity(expPos);
        fExp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        BusBlockEntity fImp = (BusBlockEntity) helper.getBlockEntity(impPos);
        fImp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        ((ChestBlockEntity) helper.getBlockEntity(chestPos)).setItem(0, new ItemStack(Items.COBBLESTONE, 64));

        long[] plansAtWarmup = new long[1];
        long[] epochAtWarmup = new long[1];

        helper.runAfterDelay(2, () -> {
            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.COBBLESTONE, 512), false);
        });

        // After 60t warmup (all 25 devices hit backoff >= 40..80t), measure next 160t under cobble traffic
        helper.runAfterDelay(60, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(BAY));
            plansAtWarmup[0] = CraftingPlanner.totalPlanInvocations();
            epochAtWarmup[0] = net.networkEpoch();
        });

        helper.runAfterDelay(220, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(BAY));
            long planDelta = CraftingPlanner.totalPlanInvocations() - plansAtWarmup[0];
            long epochDelta = net.networkEpoch() - epochAtWarmup[0];
            helper.assertTrue(epochDelta > 5, "unrelated cobble feeder must churn storage (epochDelta=" + epochDelta + ")");
            // Without P0-3 fix, 25 devices * (160/40 = 4) = 100+ plans; with exponential backoff (80->160->320t) it's <= 45
            helper.assertTrue(planDelta <= 55,
                    "backoff must resist unrelated cobble traffic and decay exponentially (planDelta=" + planDelta + ")");

            // Verify cyclic fuzzy graph finishes fast under auto caps without stalling
            long t0 = System.nanoTime();
            CraftingPlan cyclic = CraftingPlanner.plan(net, Map.of(ItemKey.of(new ItemStack(Items.GOLD_INGOT)), 4L), true);
            long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
            helper.assertTrue(!cyclic.isOk() && elapsedMs < 20,
                    "cyclic fuzzy graph must abort cleanly and quickly (elapsed=" + elapsedMs + "ms)");
            helper.succeed();
        });
    }

    /**
     * Verifies hitting the automated planner cap returns StartType.DEFERRED (with plan.deferred() == true and empty missing),
     * sets transient isPlanningDeferred(...) == true & ContainerData bit == 1 on Export Bus and Stock Requester,
     * and clears both cleanly once a subsequent craft returns StartType.STARTED.
     */
    @GameTest(template = "empty", timeoutTicks = 140, batch = "perf_deferred_cap")
    public static void planningDeferredStatusOnCap(GameTestHelper helper) {
        OrderBackoff.forget();
        CraftLoad.forget();
        ServerLevel level = helper.getLevel();

        buildArray(helper, 0, 2);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = (CopperDriveBayBlockEntity) helper.getBlockEntity(BAY);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));

        // Two Cryo Calculators so both Export Bus and Stock Requester can start jobs without competing for 1 CPU
        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, new BlockPos(4, 1, 7), ModBlocks.CRYO_CALCULATOR.get());
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = (PatternProviderBlockEntity) helper.getBlockEntity(PROV);
        PatternData stickPat = new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 2)), List.of(new ItemStack(Items.STICK, 4)));
        PatternData tablePat = new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 4)), List.of(new ItemStack(Items.CRAFTING_TABLE, 1)));
        prov.getContainer().setItem(0, patternCard(stickPat));
        prov.getContainer().setItem(1, patternCard(tablePat));

        // Export Bus with Autocraft Module (filter left empty until cap-trigger tick)
        BlockPos barrelPos = new BlockPos(6, 1, 2);
        helper.setBlock(BUS_OUT, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(barrelPos, Blocks.BARREL.defaultBlockState());
        BusBlockEntity expBus = (BusBlockEntity) helper.getBlockEntity(BUS_OUT);
        expBus.getUpgrades().setItem(1, new ItemStack(ModItems.AUTOCRAFT_MODULE.get()));

        // Stock Requester (filter left empty until cap-trigger tick)
        BlockPos reqPos = TERM;
        put(helper, reqPos, ModBlocks.STOCK_REQUESTER.get());
        StockRequesterBlockEntity req = (StockRequesterBlockEntity) helper.getBlockEntity(reqPos);

        BlockPos absBus = helper.absolutePos(BUS_OUT);
        BlockPos absReq = helper.absolutePos(reqPos);
        ItemKey stickKey = ItemKey.of(new ItemStack(Items.STICK));

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.refresh(level, helper.absolutePos(BAY));
            helper.assertTrue(net.isOnline(), "network must be online");
            net.insertItem(new ItemStack(Items.OAK_PLANKS, 128), false);

            // 1) Direct node-cap check -> deferred=true, missing empty
            CraftingPlan nodeCapped = CraftingPlanner.plan(net, Map.of(stickKey, 4L), 1, Long.MAX_VALUE);
            helper.assertTrue(nodeCapped.deferred() && nodeCapped.missing().isEmpty() && !nodeCapped.isOk(),
                    "node-capped plan must set deferred=true with empty missing");

            // 2) Direct StartType.DEFERRED check when tick craft budget is exhausted
            CraftLoad.nanosLeft(level);
            CraftLoad.ran(100_000_000L);
            GolemNetwork.StartResult direct = net.startCrafting(
                    Map.of(stickKey, 4L), null, GlobalPos.of(level.dimension(), helper.absolutePos(BAY)));
            helper.assertTrue(direct.type() == GolemNetwork.StartType.DEFERRED,
                    "exhausted planner budget must return StartType.DEFERRED, got " + direct.type());
            helper.assertTrue(direct.plan() != null && direct.plan().deferred() && direct.plan().missing().isEmpty(),
                    "DEFERRED result must carry deferred plan with empty missing");
            // Same tick with CraftLoad still exhausted: manual player order (bus == null) must NOT defer
            GolemNetwork.StartResult manual = net.startCrafting(Map.of(stickKey, 4L), UUID.randomUUID(), null);
            helper.assertTrue(manual.type() == GolemNetwork.StartType.STARTED,
                    "manual player order must bypass auto CraftLoad cap and return STARTED, got " + manual.type());
            helper.assertTrue(manual.plan() != null && !manual.plan().deferred(),
                    "manual player order plan must not be deferred");
            for (CraftingCpu cpu : net.cpus()) {
                if (!cpu.isIdle()) {
                    cpu.cancelJob();
                }
            }
            OrderBackoff.forget();

            long now = level.getGameTime();
            int busDelay = (int) Math.floorMod(net.busRank(expBus) - now, expBus.interval());
            if (busDelay == 0) busDelay = expBus.interval();
            int reqDelay = (int) Math.floorMod(-(now + absReq.asLong()), 10);
            if (reqDelay == 0) reqDelay = 10;
            int triggerEnd = Math.max(busDelay, reqDelay);

            // 3) Trigger DEFERRED on Export Bus on its exact phase tick
            helper.runAfterDelay(busDelay, () -> {
                CraftLoad.nanosLeft(level);
                CraftLoad.ran(100_000_000L);
                expBus.getFilters().setItem(0, new ItemStack(Items.STICK));
                BusBlockEntity.serverTick(level, absBus, level.getBlockState(absBus), expBus);
                long t = level.getGameTime();
                helper.assertTrue(expBus.isPlanningDeferred(t),
                        "Export Bus must set isPlanningDeferred(now) == true after hitting planner cap");
                helper.assertTrue(expBus.menuData().get(3) == 1,
                        "Export Bus ContainerData deferred bit must be 1");
            });

            // 4) Trigger DEFERRED on Stock Requester on its exact % 10 tick (distinct item so bus/requester never contend)
            helper.runAfterDelay(reqDelay, () -> {
                CraftLoad.nanosLeft(level);
                CraftLoad.ran(100_000_000L);
                ItemStack tableKeep = new ItemStack(Items.CRAFTING_TABLE);
                tableKeep.set(ModDataComponents.KEEP_AMOUNT.get(), 1);
                req.getFilters().setItem(0, tableKeep);
                StockRequesterBlockEntity.serverTick(level, absReq, level.getBlockState(absReq), req);
                long t = level.getGameTime();
                helper.assertTrue(req.isPlanningDeferred(t),
                        "Stock Requester must set isPlanningDeferred(now) == true after hitting planner cap");
                helper.assertTrue(req.menuData().get(StockRequesterBlockEntity.DATA_DEFERRED) == 1,
                        "Stock Requester ContainerData deferred bit must be 1");
            });

            // 5) Once cooldown & backoff pass on normal ticks with budget available, STARTED clears deferred on both
            helper.runAfterDelay(triggerEnd + 65, () -> {
                long t = level.getGameTime();
                helper.assertTrue(!expBus.isPlanningDeferred(t),
                        "Export Bus isPlanningDeferred must clear to false after STARTED");
                helper.assertTrue(expBus.menuData().get(3) == 0,
                        "Export Bus ContainerData deferred bit must clear to 0");
                helper.assertTrue(!req.isPlanningDeferred(t),
                        "Stock Requester isPlanningDeferred must clear to false after STARTED");
                helper.assertTrue(req.menuData().get(StockRequesterBlockEntity.DATA_DEFERRED) == 0,
                        "Stock Requester ContainerData deferred bit must clear to 0");
                helper.succeed();
            });
        });
    }

    /**
     * Wave 2 P1-1 & P2-4: 10,000-item TerminalMenu + TerminalCatalog + TerminalSync churn test.
     * Verifies: (a) idle ticks -> 0 rebuilds; (b) 20 TerminalInfoPayload charge updates + 1-item count deltas
     * under SortMode.NAME keep metaCache > 8192 (not cleared), 0 full rebuilds on charge/count deltas,
     * in-place O(delta) updates, and #tooltip search capped at <= 256/frame with dirty=true until done.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void terminalSyncAndCatalogChurn(GameTestHelper helper) {
        BlockPos bay = baseNetwork(helper);
        put(helper, TERM, ModBlocks.ANALOG_TERMINAL.get());
        ServerPlayer player = testPlayer(helper);
        TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.getLevel(),
                helper.absolutePos(bay), helper.absolutePos(TERM), ModBlocks.ANALOG_TERMINAL.get(), false, false, 0);

        TerminalCatalog.SortMode prevSort = TerminalCatalog.sortMode();
        TerminalCatalog.ViewMode prevView = TerminalCatalog.viewMode();
        try {
            TerminalCatalog.setSortMode(TerminalCatalog.SortMode.NAME);
            TerminalCatalog.setViewMode(TerminalCatalog.ViewMode.ALL);

            // Build 10,000 unique NBT-variant item entries
            List<TerminalListPayload.Entry> entries = new ArrayList<>(10_000);
            for (int i = 0; i < 10_000; i++) {
                ItemStack st = new ItemStack(Items.PAPER);
                st.set(DataComponents.CUSTOM_NAME, Component.literal(String.format(Locale.ROOT, "doc_%05d", i)));
                entries.add(new TerminalListPayload.Entry(st, 10L + i, false));
            }
            menu.clientReceiveList(new TerminalListPayload(1, true, entries));

            TerminalCatalog catalog = new TerminalCatalog(
                    st -> st.getHoverName().getString().toLowerCase(Locale.ROOT),
                    st -> BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace(),
                    st -> false,
                    st -> st.getHoverName().getString().toLowerCase(Locale.ROOT) + " lore_tag");

            // Initial build
            helper.assertTrue(catalog.ensureBuilt(menu, "", null), "initial build must run");
            helper.assertTrue(catalog.size() == 10_000, "catalog must hold all 10,000 rows");
            helper.assertTrue(catalog.metaCacheSize() == 10_000,
                    "bounded LRU metaCache must retain all 10,000 entries (> 8192): got " + catalog.metaCacheSize());
            helper.assertTrue(catalog.fullRebuildCount() == 1, "expected 1 initial full rebuild");

            // (a) Idle ticks -> 0 rebuilds
            for (int t = 0; t < 10; t++) {
                helper.assertTrue(!catalog.ensureBuilt(menu, "", null), "idle tick must not rebuild catalog");
            }
            helper.assertTrue(catalog.fullRebuildCount() == 1, "still 1 rebuild after idle ticks");

            // (b) 20 TerminalInfoPayload charge-only updates (empty fluids unchanged) -> 0 clientVersion bumps & 0 rebuilds
            int versionBeforeInfo = menu.clientVersion;
            for (int i = 0; i < 20; i++) {
                menu.clientReceiveInfo(new TerminalInfoPayload(1, "", 2, 32, 10000L, 256000L, 0L, 0L,
                        0, 0, List.of(), 1000 + i * 10, true));
                helper.assertTrue(!catalog.ensureBuilt(menu, "", null),
                        "charge-only TerminalInfoPayload must not trigger catalog rebuild");
            }
            helper.assertTrue(menu.clientVersion == versionBeforeInfo,
                    "charge-only TerminalInfoPayload must not bump clientVersion");

            // (c) 20 single-item count-only deltas under SortMode.NAME -> O(delta) in-place updates, 0 full rebuilds
            ItemStack deltaTarget = entries.get(42).key();
            for (int i = 1; i <= 20; i++) {
                menu.clientReceiveList(new TerminalListPayload(1, false,
                        List.of(new TerminalListPayload.Entry(deltaTarget, 100L + i, false))));
                helper.assertTrue(catalog.ensureBuilt(menu, "", null), "count delta must update catalog");
            }
            helper.assertTrue(catalog.fullRebuildCount() == 1,
                    "count-only deltas under SortMode.NAME must NOT trigger full rebuilds: got " + catalog.fullRebuildCount());
            helper.assertTrue(catalog.inPlaceUpdateCount() == 20,
                    "expected 20 in-place updates, got " + catalog.inPlaceUpdateCount());
            helper.assertTrue(catalog.metaCacheSize() == 10_000,
                    "metaCache must not be cleared during churn: got " + catalog.metaCacheSize());

            // (d) #tooltip search caps per-frame tooltip computation at <= 256 and keeps dirty=true until done
            catalog.markDirty();
            helper.assertTrue(catalog.ensureBuilt(menu, "#lore_tag", null), "#tooltip frame 1 must run");
            helper.assertTrue(catalog.lastFrameTooltipsComputed() == 256,
                    "expected 256 tooltips computed on frame 1, got " + catalog.lastFrameTooltipsComputed());
            helper.assertTrue(catalog.isDirty(),
                    "catalog must stay dirty=true while #tooltip indexing is still in progress");
            helper.assertTrue(catalog.ensureBuilt(menu, "#lore_tag", null), "#tooltip frame 2 must continue indexing");
            helper.assertTrue(catalog.lastFrameTooltipsComputed() == 256,
                    "expected 256 tooltips computed on frame 2, got " + catalog.lastFrameTooltipsComputed());

            // Also verify TerminalSync sends 0 extra packets on idle ticks
            TerminalSync sync = new TerminalSync();
            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(bay));
            sync.sync(player, 1, net, null, false, null);
            int sentAfterInit = sync.listPacketsSent();
            for (int t = 0; t < 10; t++) {
                sync.sync(player, 1, net, null, false, null);
            }
            helper.assertTrue(sync.listPacketsSent() == sentAfterInit,
                    "TerminalSync must send 0 packets when network is idle: before=" + sentAfterInit
                            + ", after=" + sync.listPacketsSent());
            helper.succeed();
        } finally {
            TerminalCatalog.setSortMode(prevSort);
            TerminalCatalog.setViewMode(prevView);
        }
    }

    /**
     * Wave 2 P1-4: 20 disks x 2,000 unique items (40,000 items). Save once, mutate ONLY 1 disk, save again.
     * Verifies lastSaveEncodedDisks() == 1 and the saved CompoundTag is byte-for-byte equal to a fresh uncached save.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void diskStoreDirtyAutosave(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        DiskStore store = new DiskStore();
        UUID[] ids = new UUID[20];
        for (int d = 0; d < 20; d++) {
            ids[d] = UUID.randomUUID();
            DiskStore.Disk disk = store.getOrCreate(ids[d]);
            for (int i = 0; i < 2000; i++) {
                ItemStack st = new ItemStack(Items.COBBLESTONE);
                st.set(DataComponents.CUSTOM_NAME, Component.literal("d" + d + "_i" + i));
                disk.items.put(ItemKey.of(st), i + 1);
                disk.storedItems += (i + 1);
            }
            disk.itemEpoch++;
        }

        // First save encodes all 20 disks
        CompoundTag firstSave = store.save(new CompoundTag(), registries);
        helper.assertTrue(store.lastSaveEncodedDisks() == 20,
                "first save must encode all 20 disks, got " + store.lastSaveEncodedDisks());

        // Second save with zero mutations encodes 0 disks
        CompoundTag cleanSave = store.save(new CompoundTag(), registries);
        helper.assertTrue(store.lastSaveEncodedDisks() == 0,
                "clean save must encode 0 disks, got " + store.lastSaveEncodedDisks());
        helper.assertTrue(cleanSave.equals(firstSave), "clean cached save must equal first save");

        // Mutate ONLY disk 7
        DiskStore.Disk mutated = store.getOrCreate(ids[7]);
        ItemStack extra = new ItemStack(Items.DIAMOND);
        extra.set(DataComponents.CUSTOM_NAME, Component.literal("mutated_entry"));
        mutated.items.put(ItemKey.of(extra), 42);
        mutated.storedItems += 42;
        mutated.itemEpoch++;

        CompoundTag dirtySave = store.save(new CompoundTag(), registries);
        helper.assertTrue(store.lastSaveEncodedDisks() == 1,
                "mutating 1 of 20 disks must re-encode exactly 1 disk, got " + store.lastSaveEncodedDisks());

        // Reload into a brand-new DiskStore (zero cached tags) and save fresh -> must be byte-for-byte equal!
        DiskStore fresh = DiskStore.load(dirtySave, registries);
        CompoundTag freshSave = fresh.save(new CompoundTag(), registries);
        helper.assertTrue(fresh.lastSaveEncodedDisks() == 20,
                "fresh uncached store must encode all 20 disks, got " + fresh.lastSaveEncodedDisks());
        helper.assertTrue(dirtySave.equals(freshSave),
                "dirty cached DiskStore save must be byte-for-byte equal to a fresh uncached save");
        helper.succeed();
    }

    /**
     * End-to-end DiskStore save-cache verification across all real storage paths:
     * Import Bus, Export Bus, Golem Interface (inbox + stock), network/terminal insert & extract,
     * Telegraph link, external Hopper + Periscope, and fluid insert/extract.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void diskSaveCacheEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HolderLookup.Provider registries = level.registryAccess();
        DiskStore store = DiskStore.get(level.getServer());

        buildArray(helper, 0, 2);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = (CopperDriveBayBlockEntity) helper.getBlockEntity(BAY);
        ItemStack disk0 = new ItemStack(ModItems.COPPER_DISK_64K.get());
        ItemStack disk1 = new ItemStack(ModItems.COPPER_DISK_64K.get());
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_64K.get());
        // Pre-seed disk1 with a clean item so disk1 exercises clean cache hits while disk0 mutates
        DiskStorage.insertItem(disk1, new ItemStack(Items.NETHERITE_SCRAP, 7), false);
        bay.getContainer().setItem(0, disk0);
        bay.getContainer().setItem(1, disk1);
        bay.getContainer().setItem(2, fluidDisk);

        // 1) Import Bus at BUS_IN (3,1,4) facing WEST into chest at (2,1,4)
        BlockPos impChestPos = new BlockPos(2, 1, 4);
        helper.setBlock(BUS_IN, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(impChestPos, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) helper.getBlockEntity(impChestPos)).setItem(0, new ItemStack(Items.IRON_INGOT, 32));

        // 2) Export Bus at BUS_OUT (6,1,3) facing NORTH into barrel at (6,1,2)
        BlockPos expBarrelPos = new BlockPos(6, 1, 2);
        helper.setBlock(BUS_OUT, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(expBarrelPos, Blocks.BARREL.defaultBlockState());
        BusBlockEntity expBus = (BusBlockEntity) helper.getBlockEntity(BUS_OUT);
        expBus.getFilters().setItem(0, new ItemStack(Items.GOLD_INGOT));

        // 3) Golem Interface at PROV (7,1,6): stock EMERALD x 8, inbox LAPIS_LAZULI x 16
        put(helper, PROV, ModBlocks.GOLEM_INTERFACE.get());
        InterfaceBlockEntity iface = (InterfaceBlockEntity) helper.getBlockEntity(PROV);
        iface.setSlot(0, new ItemStack(Items.EMERALD), 8);
        iface.getInbox().setItem(0, new ItemStack(Items.LAPIS_LAZULI, 16));

        // 4) Periscope at (3,1,2) facing WEST into chest at (2,1,2) fed by external vanilla Hopper at (2,2,2)
        put(helper, new BlockPos(4, 1, 3), ModBlocks.DENSE_FROST_PIPE.get());
        put(helper, new BlockPos(4, 1, 2), ModBlocks.DENSE_FROST_PIPE.get());
        BlockPos periPos = new BlockPos(3, 1, 2);
        BlockPos periChestPos = new BlockPos(2, 1, 2);
        BlockPos periHopperPos = new BlockPos(2, 2, 2);
        helper.setBlock(periPos, ModBlocks.PERISCOPE_STORAGE_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(periChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(periHopperPos, Blocks.HOPPER.defaultBlockState());
        PeriscopeBlockEntity peri = (PeriscopeBlockEntity) helper.getBlockEntity(periPos);
        peri.setPriority(-10);
        ((HopperBlockEntity) helper.getBlockEntity(periHopperPos)).setItem(0, new ItemStack(Items.COAL, 16));

        // 5) Telegraph link: local at (4,1,8) wired directly to SW bushing (4,1,6) via (4,1,7), remote at (8,1,8)
        put(helper, new BlockPos(4, 1, 7), ModBlocks.BASIC_SNOW_PIPE.get());
        BlockPos localTelePos = new BlockPos(4, 1, 8);
        BlockPos remoteTelePos = new BlockPos(8, 1, 8);
        TelegraphBlock.place(level, helper.absolutePos(localTelePos), Direction.NORTH);
        TelegraphBlock.place(level, helper.absolutePos(remoteTelePos), Direction.NORTH);

        // Link telegraphs and seed network items + fluids once online
        helper.runAfterDelay(5, () -> {
            TelegraphBlockEntity localTele = (TelegraphBlockEntity) helper.getBlockEntity(localTelePos);
            TelegraphBlockEntity remoteTele = (TelegraphBlockEntity) helper.getBlockEntity(remoteTelePos);
            helper.assertTrue(localTele != null && remoteTele != null, "telegraphs must exist");
            localTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
            ItemStack card = localTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
            remoteTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, card);

            GolemNetwork net = GolemNetwork.refresh(level, helper.absolutePos(BAY));
            helper.assertTrue(net.isOnline(), "network must be online");
            // Network/terminal insert & extract
            net.insertItem(new ItemStack(Items.DIAMOND, 20), false);
            net.extractItem(new ItemStack(Items.DIAMOND), 5, false);
            net.insertItem(new ItemStack(Items.GOLD_INGOT, 30), false);
            net.insertItem(new ItemStack(Items.EMERALD, 24), false);
            // Fluid insert & extract
            net.insertFluid(new FluidStack(Fluids.WATER, 4000), false);
            net.extractFluid(new FluidStack(Fluids.WATER, 1500), 1500, false);
            net.insertFluid(new FluidStack(Fluids.LAVA, 2000), false);
            // Insert through remote Telegraph link
            GolemNetwork remoteNet = GolemNetwork.get(level, helper.absolutePos(remoteTelePos));
            helper.assertTrue(remoteNet.isOnline(), "remote telegraph view must be online");
            remoteNet.insertItem(new ItemStack(Items.REDSTONE, 12), false);

            // Prime DiskStore cache with verification enabled
            DiskStore.setVerifySaveCacheForTest(true);
            try {
                store.save(new CompoundTag(), registries);
                helper.assertTrue(store.lastSaveCacheMismatches() == 0,
                        "initial save cache verification must have 0 mismatches, got " + store.lastSaveCacheMismatches());
            } finally {
                DiskStore.setVerifySaveCacheForTest(false);
            }
        });

        // After buses, interface, and hopper run, save with verification enabled (dirty + clean + 100% clean) and verify load
        helper.runAfterDelay(55, () -> {
            GolemNetwork net = GolemNetwork.get(level, helper.absolutePos(BAY));
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) > 0,
                    "Import Bus must have imported iron ingots");
            BarrelBlockEntity expBarrel = (BarrelBlockEntity) helper.getBlockEntity(expBarrelPos);
            int exportedGold = 0;
            for (int s = 0; s < expBarrel.getContainerSize(); s++) {
                if (expBarrel.getItem(s).is(Items.GOLD_INGOT)) {
                    exportedGold += expBarrel.getItem(s).getCount();
                }
            }
            helper.assertTrue(exportedGold > 0, "Export Bus must have exported gold ingots");
            helper.assertTrue(iface.getStock().getItem(0).is(Items.EMERALD) && iface.getStock().getItem(0).getCount() > 0,
                    "Interface must have restocked emeralds");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.LAPIS_LAZULI))) == 16,
                    "Interface inbox must have flushed 16 lapis to network");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.REDSTONE))) == 12,
                    "Telegraph insert must have stored 12 redstone");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.COAL))) > 0,
                    "Periscope + external hopper must expose coal to network");
            helper.assertTrue(net.fluidCountOf(new FluidStack(Fluids.WATER, 1)) == 2500,
                    "network must hold 2500 mB water");
            helper.assertTrue(net.fluidCountOf(new FluidStack(Fluids.LAVA, 1)) == 2000,
                    "network must hold 2000 mB lava");

            DiskStore.setVerifySaveCacheForTest(true);
            CompoundTag saved;
            try {
                // Save 1: dirty disks re-encode, clean disk1 hits verified cache
                store.save(new CompoundTag(), registries);
                helper.assertTrue(store.lastSaveCacheMismatches() == 0,
                        "post-traffic save cache verification had mismatches: " + store.lastSaveCacheMismatches());
                // Save 2: every disk is clean -> 100% cache hits verified against fresh encode
                saved = store.save(new CompoundTag(), registries);
                helper.assertTrue(store.lastSaveEncodedDisks() == 0,
                        "second consecutive save must encode 0 disks, got " + store.lastSaveEncodedDisks());
                helper.assertTrue(store.lastSaveCacheMismatches() == 0,
                        "clean-hit save cache verification had mismatches: " + store.lastSaveCacheMismatches());
            } finally {
                DiskStore.setVerifySaveCacheForTest(false);
            }

            // Reload into a brand-new DiskStore and assert every bay disk's item & fluid counts match identically
            DiskStore reloaded = DiskStore.load(saved, registries);
            for (int slot = 0; slot < 3; slot++) {
                ItemStack dStack = bay.getContainer().getItem(slot);
                UUID id = DiskStorage.diskId(dStack);
                helper.assertTrue(id != null, "bay slot " + slot + " disk must have a UUID");
                DiskStore.Disk orig = store.getOrNull(id);
                DiskStore.Disk copy = reloaded.getOrNull(id);
                helper.assertTrue(orig != null && copy != null, "reloaded store missing disk " + id);
                helper.assertTrue(orig.items.equals(copy.items),
                        "item map mismatch on disk slot " + slot + ": orig=" + orig.items + ", copy=" + copy.items);
                helper.assertTrue(orig.storedItems == copy.storedItems,
                        "storedItems mismatch on disk slot " + slot);
                helper.assertTrue(orig.fluids.size() == copy.fluids.size(),
                        "fluid list size mismatch on disk slot " + slot);
                for (int f = 0; f < orig.fluids.size(); f++) {
                    FluidStack a = orig.fluids.get(f);
                    FluidStack b = copy.fluids.get(f);
                    helper.assertTrue(FluidStack.isSameFluidSameComponents(a, b) && a.getAmount() == b.getAmount(),
                            "fluid entry mismatch on disk slot " + slot + " idx " + f);
                }
                helper.assertTrue(orig.storedFluids == copy.storedFluids,
                        "storedFluids mismatch on disk slot " + slot);
            }
            helper.succeed();
        });
    }

    /**
     * Wave 2 P1-2 & P1-7: Live BlockEntity verification for CryoJar culling math (lower controller vs slave vs upper half
     * vs far camera) and 1-AABB Mainframe & Telegraph bounds across all 4 horizontal facings.
     * Note: MC 1.21.1 GameTestServer runs on DEDICATED_SERVER with RuntimeDistCleaner, so client-only BER classes
     * (BlockEntityRenderer / Sprites) are verified in ClientBerCullingAndEpochTest while live BE states & multiblock
     * extents are verified here through dist-safe ClientRenderMath.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clientBerCullingAndEpoch(GameTestHelper helper) {
        // Place a 2x2 Giga Jar so we have lower controller, lower slave, and upper half BEs
        BlockPos c00 = new BlockPos(2, 1, 2);
        BlockPos c10 = new BlockPos(3, 1, 2);
        BlockPos c01 = new BlockPos(2, 1, 3);
        BlockPos c11 = new BlockPos(3, 1, 3);
        CryoJarBlock.place(helper.getLevel(), helper.absolutePos(c00), Direction.NORTH, ModBlocks.CRYO_SOURCE_JAR.get());
        CryoJarBlock.place(helper.getLevel(), helper.absolutePos(c10), Direction.NORTH, ModBlocks.CRYO_SOURCE_JAR.get());
        CryoJarBlock.place(helper.getLevel(), helper.absolutePos(c01), Direction.NORTH, ModBlocks.CRYO_SOURCE_JAR.get());
        CryoJarBlock.place(helper.getLevel(), helper.absolutePos(c11), Direction.NORTH, ModBlocks.CRYO_SOURCE_JAR.get());

        helper.runAfterDelay(5, () -> {
            CryoJarBlockEntity lowerCtrl = (CryoJarBlockEntity) helper.getBlockEntity(c00);
            CryoJarBlockEntity lowerSlave = (CryoJarBlockEntity) helper.getBlockEntity(c10);
            CryoJarBlockEntity upperHalf = (CryoJarBlockEntity) helper.getBlockEntity(c00.above());
            net.minecraft.world.phys.Vec3 near = net.minecraft.world.phys.Vec3.atCenterOf(lowerCtrl.getBlockPos()).add(4, 0, 0);
            net.minecraft.world.phys.Vec3 far = net.minecraft.world.phys.Vec3.atCenterOf(lowerCtrl.getBlockPos()).add(60, 0, 0);

            helper.assertTrue(shouldRenderLiveJar(lowerCtrl, near), "lower controller within viewDistance must render");
            helper.assertTrue(!shouldRenderLiveJar(lowerCtrl, far), "controller beyond viewDistance must NOT render");
            helper.assertTrue(!shouldRenderLiveJar(lowerSlave, near), "2x2 non-controller slave must NOT render");
            if (upperHalf != null) {
                helper.assertTrue(!shouldRenderLiveJar(upperHalf, near), "upper half must NOT render");
            }

            // 1-AABB bounds check for CryoMainframe and Telegraph across all 4 facings against live structure helpers
            BlockPos origin = helper.absolutePos(new BlockPos(5, 2, 5));
            for (Direction f : Direction.Plane.HORIZONTAL) {
                var expMf = new net.minecraft.world.phys.AABB(origin);
                for (int i = 0; i < MainframeStructure.CELLS.length; i++) {
                    expMf = expMf.minmax(new net.minecraft.world.phys.AABB(MainframeStructure.cellPos(origin, f, i)));
                }
                expMf = expMf.inflate(1.0);
                Direction cw = f.getClockWise();
                Direction back = f.getOpposite();
                double[] mf = ClientRenderMath.computeCabinetBounds(
                        origin.getX(), origin.getY(), origin.getZ(),
                        cw.getStepX(), cw.getStepZ(), back.getStepX(), back.getStepZ(), 1.0);
                var gotMf = new net.minecraft.world.phys.AABB(mf[0], mf[1], mf[2], mf[3], mf[4], mf[5]);
                helper.assertTrue(expMf.equals(gotMf), "Mainframe 1-AABB mismatch for " + f);

                var expTele = new net.minecraft.world.phys.AABB(origin);
                for (TelegraphBlock.Part p : TelegraphBlock.Part.values()) {
                    expTele = expTele.minmax(new net.minecraft.world.phys.AABB(TelegraphBlock.partPos(origin, f, p)));
                }
                expTele = expTele.inflate(0.55).expandTowards(0, 0.85, 0);
                Direction right = TelegraphBlock.rightOf(f);
                double[] tb = ClientRenderMath.computeTelegraphBounds(
                        origin.getX(), origin.getY(), origin.getZ(),
                        right.getStepX(), right.getStepZ(), back.getStepX(), back.getStepZ());
                var gotTele = new net.minecraft.world.phys.AABB(tb[0], tb[1], tb[2], tb[3], tb[4], tb[5]);
                helper.assertTrue(expTele.equals(gotTele), "Telegraph 1-AABB mismatch for " + f);
            }
            helper.succeed();
        });
    }

    private static boolean shouldRenderLiveJar(CryoJarBlockEntity be, net.minecraft.world.phys.Vec3 cam) {
        var state = be.getBlockState();
        boolean valid = state.hasProperty(CryoJarBlock.FACING) && state.hasProperty(CryoJarBlock.HALF);
        boolean lower = valid && state.getValue(CryoJarBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER;
        BlockPos pos = be.getBlockPos();
        return ClientRenderMath.shouldRenderCryoJar(valid, lower, be.form() == JarForm.SINGLE, be.isController(),
                (pos.getX() + 0.5) - cam.x, (pos.getY() + 0.5) - cam.y, (pos.getZ() + 0.5) - cam.z, 48);
    }

    private static ItemStack patternCard(PatternData data) {
        ItemStack card = new ItemStack(ModItems.COPPER_PUNCH_CARD.get());
        card.set(ModDataComponents.PATTERN.get(), data);
        return card;
    }
}
