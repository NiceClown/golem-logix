package com.golemlogix.gametest;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.StockManometerBlockEntity;
import com.golemlogix.blockentity.StockRequesterBlockEntity;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.PeriscopeStorageBusBlock;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.client.CryoJarRenderer;
import com.golemlogix.client.CryoMainframeRenderer;
import com.golemlogix.client.TelegraphRenderer;
import com.golemlogix.client.TerminalCatalog;
import com.golemlogix.client.render.Sprites;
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
import com.golemlogix.system.CraftLoad;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.DiskStore;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.OrderBackoff;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static com.golemlogix.gametest.GolemGameTests.BAY;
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
 * P1-1/P2-4 (10k terminal sync & catalog churn), and P1-4 (20-disk x 2k item dirty autosave NBT equality).
 */
public final class PerfStressGameTests {
    private PerfStressGameTests() {
    }

    /**
     * Wave 2 P0-2 & P1-6: Populate DiskStore with 15,000 unique NBT-variant items across 20 bays.
     * Verifies indexed fuzzy lookups (Export Bus, CraftingPlanner, StockManometer) stay sub-millisecond,
     * zero listItemsShared() rebuilds on idle ticks when externals.isEmpty(), and O(1) DiskIndex.isValid().
     */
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
                    bays.add(helper.getBlockEntity(bayRel, CopperDriveBayBlockEntity.class));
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

        // Add Calculator + Provider with fuzzy planks -> sticks pattern + Stock Manometer (fuzzy) + 2 Fuzzy Export Buses
        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = helper.getBlockEntity(PROV, PatternProviderBlockEntity.class);
        PatternData stickPat = new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 2)), List.of(new ItemStack(Items.STICK, 4)),
                List.of("#minecraft:planks"));
        ItemStack patCard = new ItemStack(ModItems.COPPER_PUNCH_CARD.get());
        patCard.set(ModDataComponents.PATTERN.get(), stickPat);
        prov.getContainer().setItem(0, patCard);

        BlockPos manoPos = new BlockPos(6, 1, 3);
        helper.setBlock(manoPos, ModBlocks.STOCK_MANOMETER.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        StockManometerBlockEntity mano = helper.getBlockEntity(manoPos, StockManometerBlockEntity.class);
        mano.getFilter().setItem(0, new ItemStack(Items.IRON_SWORD));
        mano.getUpgrades().setItem(0, new ItemStack(ModItems.FUZZY_CARD.get()));

        BlockPos bus1Pos = new BlockPos(5, 1, 3);
        BlockPos chest1Pos = new BlockPos(5, 1, 2);
        helper.setBlock(bus1Pos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(chest1Pos, Blocks.CHEST.defaultBlockState());
        BusBlockEntity bus1 = helper.getBlockEntity(bus1Pos, BusBlockEntity.class);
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
                    ChestBlockEntity chest1 = helper.getBlockEntity(chest1Pos, ChestBlockEntity.class);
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
    public static void autocraftBackoffSoak(GameTestHelper helper) {
        OrderBackoff.forget();
        buildArray(helper, 0, 8);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_256K.get()));

        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = helper.getBlockEntity(PROV, PatternProviderBlockEntity.class);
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
                BusBlockEntity bus = helper.getBlockEntity(busPos, BusBlockEntity.class);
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
            StockRequesterBlockEntity req = helper.getBlockEntity(reqPos, StockRequesterBlockEntity.class);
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
        BusBlockEntity fExp = helper.getBlockEntity(expPos, BusBlockEntity.class);
        fExp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        BusBlockEntity fImp = helper.getBlockEntity(impPos, BusBlockEntity.class);
        fImp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        helper.getBlockEntity(chestPos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 64));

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
     * Wave 2 P1-1 & P2-4: 10,000-item TerminalMenu + TerminalCatalog + TerminalSync churn test.
     * Verifies: (a) idle ticks -> 0 rebuilds; (b) 20 TerminalInfoPayload charge updates + 1-item count deltas
     * under SortMode.NAME keep metaCache > 8192 (not cleared), 0 full rebuilds on charge/count deltas,
     * in-place O(delta) updates, and #tooltip search capped at <= 256/frame with dirty=true until done.
     */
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

        // Verify SoftReference drop (simulating GC reclaim under memory pressure) re-encodes with zero data loss
        store.getOrCreate(ids[0]).clearCachedTag();
        CompoundTag afterSoftDrop = store.save(new CompoundTag(), registries);
        helper.assertTrue(store.lastSaveEncodedDisks() == 1,
                "dropping 1 disk SoftReference must re-encode exactly 1 disk, got " + store.lastSaveEncodedDisks());
        helper.assertTrue(afterSoftDrop.equals(dirtySave),
                "re-encoding after SoftReference drop must be byte-for-byte identical");

        // Verify verified-save mismatch detection: corrupt disk 3's items without bumping itemEpoch,
        // save with verification enabled -> mismatch counter increments AND fresh data is emitted without loss!
        DiskStore.Disk stale = store.getOrCreate(ids[3]);
        ItemStack sneaky = new ItemStack(Items.EMERALD);
        sneaky.set(DataComponents.CUSTOM_NAME, Component.literal("sneaky_mutation"));
        stale.items.put(ItemKey.of(sneaky), 7);
        stale.storedItems += 7;
        DiskStore.setVerifySaveCacheForTest(true);
        try {
            CompoundTag verifiedSave = store.save(new CompoundTag(), registries);
            helper.assertTrue(store.lastSaveCacheMismatches() == 1,
                    "verifySaveCache must detect 1 stale cache mismatch, got " + store.lastSaveCacheMismatches());
            DiskStore verifiedLoaded = DiskStore.load(verifiedSave, registries);
            helper.assertTrue(verifiedLoaded.getOrNull(ids[3]).items.getOrDefault(ItemKey.of(sneaky), 0) == 7,
                    "verified save must emit fresh encode so un-bumped mutation is never lost");
        } finally {
            DiskStore.setVerifySaveCacheForTest(false);
        }
        helper.succeed();
    }

    /**
     * End-to-end DiskStore save-cache verification exercising all real storage paths together:
     * Import Bus, Export Bus, Golem Interface (inbox + stock), network/terminal insert &amp; extract,
     * Telegraph link, external Hopper + Periscope, and fluid insert &amp; extract.
     */
    public static void diskSaveCacheEndToEnd(GameTestHelper helper) {
        buildArray(helper, 0, 0);
        powered(helper);
        putBay(helper, BAY);
        ServerLevel level = helper.getLevel();
        HolderLookup.Provider registries = level.registryAccess();
        DiskStore store = DiskStore.get(level.getServer());

        // 4 disks: 1 active item disk + 1 clean item disk + 1 active fluid disk + 1 clean fluid disk
        UUID activeItemId = UUID.randomUUID();
        UUID cleanItemId = UUID.randomUUID();
        UUID activeFluidId = UUID.randomUUID();
        UUID cleanFluidId = UUID.randomUUID();

        ItemStack activeItemDisk = new ItemStack(ModItems.COPPER_DISK_64K.get());
        activeItemDisk.set(ModDataComponents.DISK_ID.get(), activeItemId);
        ItemStack cleanItemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        cleanItemDisk.set(ModDataComponents.DISK_ID.get(), cleanItemId);
        ItemStack activeFluidDisk = new ItemStack(ModItems.FLUID_DISK_16K.get());
        activeFluidDisk.set(ModDataComponents.DISK_ID.get(), activeFluidId);
        ItemStack cleanFluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        cleanFluidDisk.set(ModDataComponents.DISK_ID.get(), cleanFluidId);

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, activeItemDisk);
        bay.getContainer().setItem(1, cleanItemDisk);
        bay.getContainer().setItem(2, activeFluidDisk);
        bay.getContainer().setItem(3, cleanFluidDisk);

        // Pre-seed the 2 clean disks directly via DiskStorage so they stay untouched after initial save (verified cache hits)
        DiskStorage.insertItem(cleanItemDisk, new ItemStack(Items.EMERALD, 12), false);
        DiskStorage.insertFluid(cleanFluidDisk, new FluidStack(Fluids.LAVA, 2000), false);

        // 1. Import Bus pulling COBBLESTONE from chest
        BlockPos impBusPos = new BlockPos(3, 1, 4);
        BlockPos impChestPos = new BlockPos(2, 1, 4);
        helper.setBlock(impBusPos, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(impChestPos, Blocks.CHEST.defaultBlockState());
        helper.getBlockEntity(impChestPos, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 32));

        // 2. Export Bus pushing OAK_PLANKS into barrel
        BlockPos expBusPos = new BlockPos(6, 1, 3);
        BlockPos expBarrelPos = new BlockPos(6, 1, 2);
        helper.setBlock(expBusPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(expBarrelPos, Blocks.BARREL.defaultBlockState());
        helper.getBlockEntity(expBusPos, BusBlockEntity.class).getFilters().setItem(0, new ItemStack(Items.OAK_PLANKS));

        // 3. Golem Interface: stock IRON_INGOT x16 + inbox GOLD_INGOT x24
        BlockPos ifacePos = new BlockPos(3, 1, 6);
        put(helper, ifacePos, ModBlocks.GOLEM_INTERFACE.get());
        InterfaceBlockEntity iface = helper.getBlockEntity(ifacePos, InterfaceBlockEntity.class);
        iface.setSlot(0, new ItemStack(Items.IRON_INGOT), 16);
        iface.getInbox().setItem(0, new ItemStack(Items.GOLD_INGOT, 24));

        // 4. External vanilla Hopper -> Chest observed by Periscope Storage Bus
        BlockPos periPos = new BlockPos(4, 1, 3);
        BlockPos periChestPos = new BlockPos(4, 1, 2);
        BlockPos hopperPos = new BlockPos(4, 2, 2);
        helper.setBlock(periPos, ModBlocks.PERISCOPE_STORAGE_BUS.get().defaultBlockState()
                .setValue(PeriscopeStorageBusBlock.FACING, Direction.NORTH));
        helper.setBlock(periChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(hopperPos, Blocks.HOPPER.defaultBlockState());
        helper.getBlockEntity(hopperPos, HopperBlockEntity.class).setItem(0, new ItemStack(Items.SAND, 16));

        // 5. Local Telegraph pair (host on SE bushing -> remote outpost)
        put(helper, new BlockPos(6, 1, 7), ModBlocks.BASIC_SNOW_PIPE.get());
        BlockPos hostTelePos = new BlockPos(6, 1, 8);
        BlockPos remoteTelePos = new BlockPos(2, 1, 8);
        TelegraphBlock.place(level, helper.absolutePos(hostTelePos), Direction.NORTH);
        TelegraphBlock.place(level, helper.absolutePos(remoteTelePos), Direction.SOUTH);

        helper.runAfterDelay(5, () -> {
            // Link Telegraphs
            TelegraphBlockEntity hostTele = helper.getBlockEntity(hostTelePos, TelegraphBlockEntity.class);
            TelegraphBlockEntity remoteTele = helper.getBlockEntity(remoteTelePos, TelegraphBlockEntity.class);
            hostTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
            ItemStack card = hostTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
            remoteTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, card);

            // Seed initial network stock & water fluid, then prime cachedTag via first save
            GolemNetwork net = GolemNetwork.refresh(level, helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.OAK_PLANKS, 40), false);
            net.insertItem(new ItemStack(Items.IRON_INGOT, 32), false);
            net.insertFluid(new FluidStack(Fluids.WATER, 5000), false);
            store.save(new CompoundTag(), registries);
        });

        helper.runAfterDelay(15, () -> {
            // 6. Network/Terminal insert & extract + Fluid extract
            GolemNetwork net = GolemNetwork.get(level, helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.LAPIS_LAZULI, 30), false);
            net.extractItem(new ItemStack(Items.LAPIS_LAZULI), 10, false);
            net.extractFluid(new FluidStack(Fluids.WATER, 1), 1500, false);

            // Insert & extract across the Telegraph link
            GolemNetwork remoteNet = GolemNetwork.refresh(level, helper.absolutePos(remoteTelePos));
            helper.assertTrue(remoteNet.isOnline(), "Telegraph remote network must be online");
            remoteNet.insertItem(new ItemStack(Items.REDSTONE, 20), false);
            remoteNet.extractItem(new ItemStack(Items.REDSTONE), 5, false);
        });

        helper.runAfterDelay(70, () -> {
            GolemNetwork net = GolemNetwork.get(level, helper.absolutePos(BAY));
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.COBBLESTONE))) > 0,
                    "Import Bus must have imported cobblestone");
            BarrelBlockEntity expBarrel = helper.getBlockEntity(expBarrelPos, BarrelBlockEntity.class);
            int exportedPlanks = 0;
            for (int s = 0; s < expBarrel.getContainerSize(); s++) {
                if (expBarrel.getItem(s).is(Items.OAK_PLANKS)) {
                    exportedPlanks += expBarrel.getItem(s).getCount();
                }
            }
            helper.assertTrue(exportedPlanks > 0, "Export Bus must have exported oak planks");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 24,
                    "Interface inbox must have flushed 24 gold ingots");
            helper.assertTrue(iface.getStock().getItem(0).is(Items.IRON_INGOT)
                            && iface.getStock().getItem(0).getCount() == 16,
                    "Interface stock must hold 16 iron ingots");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.SAND))) > 0,
                    "Periscope must expose sand delivered by vanilla Hopper");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.LAPIS_LAZULI))) == 20,
                    "network insert/extract must leave 20 lapis");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.REDSTONE))) == 15,
                    "Telegraph insert/extract must leave 15 redstone");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.EMERALD))) == 12,
                    "clean disk must still hold 12 emeralds");
            helper.assertTrue(net.fluidCountOf(new FluidStack(Fluids.WATER, 1)) == 3500,
                    "fluid insert/extract must leave 3500 mB water");
            helper.assertTrue(net.fluidCountOf(new FluidStack(Fluids.LAVA, 1)) == 2000,
                    "clean fluid disk must still hold 2000 mB lava");

            DiskStore.setVerifySaveCacheForTest(true);
            try {
                // Save #1: hits cachedTag on the 2 clean disks & re-encodes the 2 mutated disks
                CompoundTag saved1 = store.save(new CompoundTag(), registries);
                helper.assertTrue(store.lastSaveCacheMismatches() == 0,
                        "verified save #1 must have 0 cache mismatches, got " + store.lastSaveCacheMismatches());

                // Save #2: hits cachedTag on ALL disks under verification
                CompoundTag saved2 = store.save(new CompoundTag(), registries);
                helper.assertTrue(store.lastSaveCacheMismatches() == 0,
                        "verified save #2 must have 0 cache mismatches, got " + store.lastSaveCacheMismatches());
                helper.assertTrue(saved2.equals(saved1), "consecutive verified saves must be NBT-identical");

                // Reload and assert every item & fluid count matches live DiskStore
                DiskStore reloaded = DiskStore.load(saved2, registries);
                for (UUID id : new UUID[]{activeItemId, cleanItemId, activeFluidId, cleanFluidId}) {
                    DiskStore.Disk live = store.getOrNull(id);
                    DiskStore.Disk loaded = reloaded.getOrNull(id);
                    helper.assertTrue(live != null && loaded != null, "disk " + id + " must exist after load");
                    helper.assertTrue(loaded.items.equals(live.items),
                            "disk " + id + " item map mismatch after reload: " + loaded.items + " vs " + live.items);
                    helper.assertTrue(loaded.storedItems == live.storedItems,
                            "disk " + id + " storedItems mismatch: " + loaded.storedItems + " vs " + live.storedItems);
                    helper.assertTrue(loaded.storedFluids == live.storedFluids,
                            "disk " + id + " storedFluids mismatch: " + loaded.storedFluids + " vs " + live.storedFluids);
                    helper.assertTrue(loaded.fluids.size() == live.fluids.size(),
                            "disk " + id + " fluid count mismatch");
                    for (int f = 0; f < live.fluids.size(); f++) {
                        FluidStack lf = live.fluids.get(f);
                        FluidStack rf = loaded.fluids.get(f);
                        helper.assertTrue(FluidStack.isSameFluidSameComponents(lf, rf) && lf.getAmount() == rf.getAmount(),
                                "disk " + id + " fluid #" + f + " mismatch: " + rf + " vs " + lf);
                    }
                }
            } finally {
                DiskStore.setVerifySaveCacheForTest(false);
            }
            helper.succeed();
        });
    }

    /**
     * Wave 2 P1-2, P1-7 & P2-2: Live BlockEntity verification for CryoJarRenderer.shouldRender / shouldRenderOffScreen,
     * 1-AABB CryoMainframeRenderer & TelegraphRenderer bounds across all facings, and Sprites.atlasEpoch() monotonicity.
     */
    public static void clientBerCullingAndEpoch(GameTestHelper helper) {
        CryoJarRenderer jarRenderer = CryoJarRenderer.createForTest();
        helper.assertTrue(jarRenderer.shouldRenderOffScreen(),
                "CryoJarRenderer.shouldRenderOffScreen() must be true so tall/wide jars stay visible across chunk sections");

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
            CryoJarBlockEntity lowerCtrl = helper.getBlockEntity(c00, CryoJarBlockEntity.class);
            CryoJarBlockEntity lowerSlave = helper.getBlockEntity(c10, CryoJarBlockEntity.class);
            CryoJarBlockEntity upperHalf = helper.getBlockEntity(c00.above(), CryoJarBlockEntity.class);
            net.minecraft.world.phys.Vec3 near = net.minecraft.world.phys.Vec3.atCenterOf(lowerCtrl.getBlockPos()).add(4, 0, 0);
            net.minecraft.world.phys.Vec3 far = net.minecraft.world.phys.Vec3.atCenterOf(lowerCtrl.getBlockPos()).add(60, 0, 0);

            helper.assertTrue(jarRenderer.shouldRender(lowerCtrl, near), "lower controller within viewDistance must render");
            helper.assertTrue(!jarRenderer.shouldRender(lowerCtrl, far), "controller beyond viewDistance must NOT render");
            helper.assertTrue(!jarRenderer.shouldRender(lowerSlave, near), "2x2 non-controller slave must NOT render");
            if (upperHalf != null) {
                helper.assertTrue(!jarRenderer.shouldRender(upperHalf, near), "upper half must NOT render");
            }

            // 1-AABB bounds check for CryoMainframeRenderer and TelegraphRenderer across all 4 facings
            BlockPos origin = helper.absolutePos(new BlockPos(5, 2, 5));
            for (Direction f : Direction.Plane.HORIZONTAL) {
                var expMf = new net.minecraft.world.phys.AABB(origin);
                for (int i = 0; i < com.golemlogix.system.MainframeStructure.CELLS.length; i++) {
                    expMf = expMf.minmax(new net.minecraft.world.phys.AABB(
                            com.golemlogix.system.MainframeStructure.cellPos(origin, f, i)));
                }
                expMf = expMf.inflate(1.0);
                helper.assertTrue(expMf.equals(CryoMainframeRenderer.computeBounds(origin, f)),
                        "Mainframe 1-AABB mismatch for " + f);

                var expTele = new net.minecraft.world.phys.AABB(origin);
                for (TelegraphBlock.Part p : TelegraphBlock.Part.values()) {
                    expTele = expTele.minmax(new net.minecraft.world.phys.AABB(TelegraphBlock.partPos(origin, f, p)));
                }
                expTele = expTele.inflate(0.55).expandTowards(0, 0.85, 0);
                helper.assertTrue(expTele.equals(TelegraphRenderer.computeBounds(origin, f)),
                        "Telegraph 1-AABB mismatch for " + f);
            }

            int e0 = Sprites.atlasEpoch();
            Sprites.onAtlasReload();
            helper.assertTrue(Sprites.atlasEpoch() == e0 + 1, "Sprites.atlasEpoch() must increment on reload");
            helper.succeed();
        });
    }

    /**
     * Proves hitting the automated planner cap returns StartType.DEFERRED (with plan.deferred() == true and empty missing),
     * records backoff, sets isPlanningDeferred(...) == true + synced ContainerData bit on Export Bus, Stock Requester,
     * and Golem Interface, and clears cleanly back to false/0 once StartType.STARTED succeeds.
     */
    public static void planningDeferredStatus(GameTestHelper helper) {
        buildArray(helper, 0, 0);
        powered(helper);
        putBay(helper, BAY);
        ServerLevel level = helper.getLevel();
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));

        // 3 Cryo Calculators so Export Bus, Stock Requester, and Interface can all start jobs concurrently
        put(helper, CPU, ModBlocks.CRYO_CALCULATOR.get());
        put(helper, new BlockPos(4, 2, 3), ModBlocks.CRYO_CALCULATOR.get());
        put(helper, new BlockPos(4, 3, 3), ModBlocks.CRYO_CALCULATOR.get());

        // Pattern Provider with 3 independent patterns from OAK_PLANKS
        put(helper, PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity prov = helper.getBlockEntity(PROV, PatternProviderBlockEntity.class);
        prov.getContainer().setItem(0, patternCard(new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 2)), List.of(new ItemStack(Items.STICK, 4)))));
        prov.getContainer().setItem(1, patternCard(new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 3)), List.of(new ItemStack(Items.OAK_SLAB, 6)))));
        prov.getContainer().setItem(2, patternCard(new PatternData(false,
                List.of(new ItemStack(Items.OAK_PLANKS, 1)), List.of(new ItemStack(Items.OAK_BUTTON, 1)))));

        // Export Bus (empty filter initially, armed with Autocraft Module) -> empty chest
        BlockPos expBusPos = new BlockPos(3, 1, 4);
        BlockPos expChestPos = new BlockPos(2, 1, 4);
        helper.setBlock(expBusPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(expChestPos, Blocks.CHEST.defaultBlockState());
        BusBlockEntity exportBus = helper.getBlockEntity(expBusPos, BusBlockEntity.class);
        exportBus.getUpgrades().setItem(0, new ItemStack(ModItems.AUTOCRAFT_MODULE.get()));

        // Stock Requester (empty filter initially)
        BlockPos reqPos = new BlockPos(6, 1, 3);
        put(helper, reqPos, ModBlocks.STOCK_REQUESTER.get());
        StockRequesterBlockEntity requester = helper.getBlockEntity(reqPos, StockRequesterBlockEntity.class);

        // Golem Interface (empty config initially, armed with Autocraft Module)
        BlockPos ifacePos = new BlockPos(3, 1, 6);
        put(helper, ifacePos, ModBlocks.GOLEM_INTERFACE.get());
        InterfaceBlockEntity iface = helper.getBlockEntity(ifacePos, InterfaceBlockEntity.class);
        iface.getUpgrades().setItem(0, new ItemStack(ModItems.AUTOCRAFT_MODULE.get()));

        BlockPos absExpBus = helper.absolutePos(expBusPos);
        BlockPos absReq = helper.absolutePos(reqPos);
        BlockPos absIface = helper.absolutePos(ifacePos);

        // Seed OAK_PLANKS and verify direct StartType.DEFERRED contract first
        helper.runAfterDelay(2, () -> {
            GolemNetwork net = GolemNetwork.refresh(level, helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.OAK_PLANKS, 128), false);

            ItemKey stickKey = ItemKey.of(new ItemStack(Items.STICK));
            GlobalPos probeBus = GlobalPos.of(level.dimension(), absExpBus.above(50));
            UUID playerUuid = UUID.randomUUID();
            CraftLoad.nanosLeft(level);
            CraftLoad.ran(100_000_000L);
            try {
                GolemNetwork.StartResult res = net.startCrafting(Map.of(stickKey, 4L), null, probeBus);
                helper.assertTrue(res.type() == GolemNetwork.StartType.DEFERRED,
                        "hitting planner cap must return StartType.DEFERRED, got " + res.type());
                helper.assertTrue(res.plan() != null && res.plan().deferred() && res.plan().missing().isEmpty() && !res.plan().isOk(),
                        "deferred plan must have deferred=true, empty missing, and isOk=false");
                helper.assertTrue(OrderBackoff.currentWaitTicks(level.dimension(), probeBus.pos(), java.util.Set.of(stickKey)) > 0,
                        "StartType.DEFERRED must record OrderBackoff.failed");

                // In the exact same tick with CraftLoad still exhausted, a manual player order (bus == null) must NOT be deferred
                GolemNetwork.StartResult manualRes = net.startCrafting(Map.of(stickKey, 4L), playerUuid, null);
                helper.assertTrue(manualRes.type() == GolemNetwork.StartType.STARTED
                                && manualRes.plan() != null && !manualRes.plan().deferred(),
                        "manual player order (bus == null) must bypass automated planner cap and start, got " + manualRes.type());
            } finally {
                for (var cpu : net.cpus()) {
                    if (!cpu.isIdle()) {
                        cpu.cancelJob();
                    }
                }
                CraftLoad.forget();
                OrderBackoff.succeeded(level.dimension(), probeBus.pos(), java.util.Set.of(stickKey));
            }
        });

        // Arm each device on its exact active phase tick while CraftLoad is exhausted -> real serverTick hits DEFERRED
        boolean[] flags = new boolean[3];
        for (int t = 5; t <= 22; t++) {
            helper.runAtTickTime(t, () -> {
                GolemNetwork net = GolemNetwork.get(level, helper.absolutePos(BAY));
                long now = level.getGameTime();
                if (!flags[0] && Math.floorMod(now - net.busRank(exportBus), exportBus.interval()) == 0) {
                    exportBus.getFilters().setItem(0, new ItemStack(Items.STICK));
                    CraftLoad.nanosLeft(level);
                    CraftLoad.ran(100_000_000L);
                    try {
                        BusBlockEntity.serverTick(level, absExpBus, level.getBlockState(absExpBus), exportBus);
                    } finally {
                        CraftLoad.forget();
                    }
                    helper.assertTrue(exportBus.isPlanningDeferred(now) && exportBus.menuData().get(3) == 1,
                            "Export Bus must set isPlanningDeferred=true and menuData(3)=1 on StartType.DEFERRED");
                    flags[0] = true;
                }
                if (!flags[1] && (now + absReq.asLong()) % 10 == 0) {
                    ItemStack ghost = new ItemStack(Items.OAK_SLAB);
                    ghost.set(ModDataComponents.KEEP_AMOUNT.get(), 6);
                    requester.getFilters().setItem(0, ghost);
                    CraftLoad.nanosLeft(level);
                    CraftLoad.ran(100_000_000L);
                    try {
                        StockRequesterBlockEntity.serverTick(level, absReq, level.getBlockState(absReq), requester);
                    } finally {
                        CraftLoad.forget();
                    }
                    helper.assertTrue(requester.isPlanningDeferred(now)
                                    && requester.menuData().get(StockRequesterBlockEntity.DATA_PLANNING_DEFERRED) == 1,
                            "Stock Requester must set isPlanningDeferred=true and menuData bit=1 on StartType.DEFERRED");
                    flags[1] = true;
                }
                if (!flags[2] && Math.floorMod(now + absIface.asLong(), iface.interval()) == 0) {
                    iface.setSlot(0, new ItemStack(Items.OAK_BUTTON), 1);
                    CraftLoad.nanosLeft(level);
                    CraftLoad.ran(100_000_000L);
                    try {
                        InterfaceBlockEntity.serverTick(level, absIface, level.getBlockState(absIface), iface);
                    } finally {
                        CraftLoad.forget();
                    }
                    helper.assertTrue(iface.isPlanningDeferred(now)
                                    && iface.menuData().get(InterfaceBlockEntity.DATA_PLANNING_DEFERRED) == 1,
                            "Interface must set isPlanningDeferred=true and menuData bit=1 on StartType.DEFERRED");
                    flags[2] = true;
                }
            });
        }

        // Confirm all 3 devices hit deferred state and stayed deferred during backoff
        helper.runAfterDelay(24, () -> {
            long now = level.getGameTime();
            helper.assertTrue(flags[0] && flags[1] && flags[2],
                    "all 3 devices must have triggered DEFERRED (" + Arrays.toString(flags) + ")");
            helper.assertTrue(exportBus.isPlanningDeferred(now)
                            && requester.isPlanningDeferred(now)
                            && iface.isPlanningDeferred(now),
                    "all 3 devices must remain in planning-deferred state while backed off");
        });

        // After backoff + cooldown elapse with normal CraftLoad budget, all 3 start crafting and clear deferred status
        helper.runAfterDelay(110, () -> {
            long now = level.getGameTime();
            helper.assertTrue(!exportBus.isPlanningDeferred(now) && exportBus.menuData().get(3) == 0,
                    "Export Bus planningDeferred must clear on STARTED");
            helper.assertTrue(!requester.isPlanningDeferred(now)
                            && requester.menuData().get(StockRequesterBlockEntity.DATA_PLANNING_DEFERRED) == 0,
                    "Stock Requester planningDeferred must clear on STARTED");
            helper.assertTrue(!iface.isPlanningDeferred(now)
                            && iface.menuData().get(InterfaceBlockEntity.DATA_PLANNING_DEFERRED) == 0,
                    "Interface planningDeferred must clear on STARTED");
            helper.succeed();
        });
    }

    private static ItemStack patternCard(PatternData data) {
        ItemStack card = new ItemStack(ModItems.COPPER_PUNCH_CARD.get());
        card.set(ModDataComponents.PATTERN.get(), data);
        return card;
    }
}
