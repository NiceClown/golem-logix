package com.golemlogix.gametest;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.FormationBusBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.PeriscopeBlockEntity;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.BusMenu;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.Transfers;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * GameTests for Feature 2 (Copper Reel Rewinder) and Feature 3 (Brass Setting Caliper).
 */
public final class RewinderAndCaliperGameTests {
    private RewinderAndCaliperGameTests() {
    }

    private static void useCaliperOn(GameTestHelper helper, Player player, ItemStack caliper, BlockPos relPos, boolean shift) {
        player.setShiftKeyDown(shift);
        BlockPos abs = helper.absolutePos(relPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        caliper.getItem().onItemUseFirst(caliper, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setShiftKeyDown(false);
    }

    private static int countInInventory(Player player, net.minecraft.world.item.Item item) {
        int total = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    /**
     * Verifies Copper Reel Rewinder REEL_TO_NETWORK and NETWORK_TO_REEL for both Item Disks and Fluid Disks,
     * confirming cassettes inside the rewinder are never mounted as network storage and auto-eject when done.
     */
    public static void rewinderItemAndFluidBothDirections(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);
        BlockPos rewPos = GolemGameTests.BUS_IN;
        helper.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get());

        // Mount an empty 64k item disk and 64k fluid disk in the network's Drive Bay
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(GolemGameTests.BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));
        bay.getContainer().setItem(1, new ItemStack(ModItems.FLUID_DISK_64K.get()));

        // Prepare pre-loaded item disk (500 iron ingots) and fluid disk (12,000 mB water)
        ItemStack itemDisk = new ItemStack(ModItems.COPPER_DISK_4K.get());
        DiskStorage.insertItem(itemDisk, new ItemStack(Items.IRON_INGOT, 500), false);
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_16K.get());
        DiskStorage.insertFluid(fluidDisk, new FluidStack(Fluids.WATER, 12_000), false);

        ReelRewinderBlockEntity rew = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rew.setDirectionMode(ReelRewinderBlockEntity.REEL_TO_NETWORK);
        rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_DONE);
        rew.getInput().setItem(0, itemDisk);
        rew.getInput().setItem(1, fluidDisk);

        // Before draining, cassettes in the rewinder must NOT be visible as network storage
        GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
        helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 0,
                "rewinder cassette must not be mounted as network storage");

        helper.runAfterDelay(25, () -> {
            GolemNetwork live = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
            helper.assertTrue(live.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 500,
                    "all 500 iron ingots drained from item disk into network");
            helper.assertTrue(live.fluidCountOf(Fluids.WATER) == 12_000,
                    "all 12000 mB water drained from fluid disk into network");
            helper.assertTrue(!rew.getOutput().getItem(0).isEmpty() && !rew.getOutput().getItem(1).isEmpty(),
                    "both drained cassettes ejected to output slots");
            helper.assertTrue(DiskStorage.storedItems(rew.getOutput().getItem(0)) == 0, "drained item disk is empty");
            helper.assertTrue(DiskStorage.storedItems(rew.getOutput().getItem(1)) == 0, "drained fluid disk is empty");

            // Now reverse direction: NETWORK_TO_REEL onto fresh 1k item disk (fills 500 -> stays until done? Use WHEN_IDLE!)
            // First test WHEN_DONE fills a 1k disk completely by adding 1,500 iron & 2,000 mB water
            live.insertItem(new ItemStack(Items.IRON_INGOT, 1000), false);
            rew.getOutput().clearContent();
            rew.setDirectionMode(ReelRewinderBlockEntity.NETWORK_TO_REEL);
            rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_DONE);
            rew.getInput().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));
            rew.getInput().setItem(1, new ItemStack(ModItems.FLUID_DISK_1K.get()));
        });

        helper.runAfterDelay(55, () -> {
            ItemStack outItem = rew.getOutput().getItem(0);
            ItemStack outFluid = rew.getOutput().getItem(1);
            helper.assertTrue(!outItem.isEmpty() && DiskStorage.storedItems(outItem) == 1000,
                    "1k item disk filled to 1000 and auto-ejected");
            helper.assertTrue(!outFluid.isEmpty() && DiskStorage.storedItems(outFluid) == 1000,
                    "1k fluid disk filled to 1000 mB and auto-ejected");
            GolemNetwork live = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
            helper.assertTrue(live.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 500,
                    "500 iron ingots remain in network after filling 1k disk");
            helper.assertTrue(live.fluidCountOf(Fluids.WATER) == 11_000,
                    "11000 mB water remain in network after filling 1k fluid disk");
            helper.succeed();
        });
    }

    /**
     * Verifies 0 vs 28 Compressed Cryo-Accelerators throughput scaling on Copper Reel Rewinder:
     * 28 modules drain 20,000 items almost instantaneously (65,536/t bulk), while 0 modules trickle at 128 per 4t.
     */
    public static void rewinderSpeedScaling0Vs28(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);
        BlockPos slowPos = GolemGameTests.BUS_IN;
        BlockPos fastPos = GolemGameTests.BUS_OUT;
        helper.setBlock(slowPos, ModBlocks.COPPER_REEL_REWINDER.get());
        helper.setBlock(fastPos, ModBlocks.COPPER_REEL_REWINDER.get());

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(GolemGameTests.BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));

        ItemStack slowDisk = new ItemStack(ModItems.COPPER_DISK_64K.get());
        DiskStorage.insertItem(slowDisk, new ItemStack(Items.COBBLESTONE, 20_000), false);
        ItemStack fastDisk = new ItemStack(ModItems.COPPER_DISK_64K.get());
        DiskStorage.insertItem(fastDisk, new ItemStack(Items.STONE, 20_000), false);

        ReelRewinderBlockEntity slow = helper.getBlockEntity(slowPos, ReelRewinderBlockEntity.class);
        ReelRewinderBlockEntity fast = helper.getBlockEntity(fastPos, ReelRewinderBlockEntity.class);
        fast.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));

        slow.getActive().setItem(0, slowDisk);
        fast.getActive().setItem(0, fastDisk);
        GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));

        helper.runAfterDelay(10, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
            long fastMoved = net.itemCountOf(ItemKey.of(new ItemStack(Items.STONE)));
            long slowMoved = net.itemCountOf(ItemKey.of(new ItemStack(Items.COBBLESTONE)));
            helper.assertTrue(fastMoved == 20_000, "28-module rewinder should drain all 20,000 stone in bulk, got " + fastMoved);
            helper.assertTrue(!fast.getOutput().getItem(0).isEmpty(), "fast cassette should already be ejected");
            helper.assertTrue(slowMoved > 0 && slowMoved < 1000,
                    "0-module rewinder should only move a few 128-item batches in 10 ticks, got " + slowMoved);
            helper.assertTrue(!slow.getActive().getItem(0).isEmpty(), "slow cassette should still be active");
            helper.succeed();
        });
    }

    /**
     * Verifies WHEN_DONE vs WHEN_IDLE auto-eject, RedstoneMode gating, manual eject,
     * and hopper/pipe capability rules (insert-only input queue, extract-only output slots, disks-only filter).
     */
    public static void rewinderPolicyRedstoneAndCapabilities(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);
        BlockPos rewPos = GolemGameTests.BUS_IN;
        helper.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get());
        ReelRewinderBlockEntity rew = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));

        // 1. Capability rules: non-disk rejected, disk inserts into input queue, cannot extract from input/active, can extract from output
        ResourceHandler<ItemResource> cap = helper.getLevel().getCapability(
                Capabilities.Item.BLOCK, helper.absolutePos(rewPos), Direction.UP);
        helper.assertTrue(cap != null, "rewinder exposes item capability");
        ItemStack rejected = Transfers.insertItem(cap, new ItemStack(Items.DIAMOND, 1), false, false);
        helper.assertTrue(rejected.getCount() == 1, "non-disk item must be rejected by capability");

        ItemStack disk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.insertItem(disk, new ItemStack(Items.GOLD_INGOT, 100), false);
        ItemStack rest = Transfers.insertItem(cap, disk, false, false);
        helper.assertTrue(rest.isEmpty(), "disk accepted into input queue via capability");
        helper.assertTrue(!rew.getInput().getItem(0).isEmpty(), "disk landed in input slot 0");

        try (Transaction tx = Transaction.openRoot()) {
            int stolen = cap.extract(ItemResource.of(disk), 1, tx);
            helper.assertTrue(stolen == 0, "external pipes must NOT extract from input queue");
        }

        // 2. Redstone gating (HIGH): without signal, must NOT drain even when network has space
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(GolemGameTests.BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));

        rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rew.getUpgrades().setItem(1, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        rew.redstone().setMode(RedstoneMode.HIGH);
        rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_DONE);

        helper.runAfterDelay(15, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 0,
                    "redstone HIGH without signal pauses rewinder");

            // Now remove network disk so network is full, disable redstone gating, verify WHEN_DONE holds cassette vs WHEN_IDLE ejects it
            bay.getContainer().setItem(0, ItemStack.EMPTY);
            rew.redstone().setMode(RedstoneMode.IGNORE);
            rew.wake();
        });

        helper.runAfterDelay(30, () -> {
            helper.assertTrue(!rew.getActive().getItem(0).isEmpty(),
                    "WHEN_DONE must NOT eject partially-full cassette when network is full");
            helper.assertTrue(rew.getOutput().getItem(0).isEmpty(), "output still empty in WHEN_DONE");

            // Switch to WHEN_IDLE -> next active pass transfers 0 and auto-ejects to output!
            rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_IDLE);
        });

        helper.runAfterDelay(45, () -> {
            helper.assertTrue(rew.getActive().getItem(0).isEmpty(), "WHEN_IDLE ejected idle cassette from active");
            ItemStack finished = rew.getOutput().getItem(0);
            helper.assertTrue(!finished.isEmpty(), "WHEN_IDLE placed cassette into output slot");

            // External capability CAN extract from output slot!
            try (Transaction tx = Transaction.openRoot()) {
                int pulled = cap.extract(ItemResource.of(finished), 1, tx);
                helper.assertTrue(pulled == 1, "external pipes can extract finished cassette from output");
                tx.commit();
            }
            helper.assertTrue(rew.getOutput().getItem(0).isEmpty(), "output slot empty after capability extract");

            // Manual eject button/action works on demand
            rew.getActive().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));
            helper.assertTrue(rew.ejectActive(), "manual eject succeeds");
            helper.assertTrue(rew.getActive().getItem(0).isEmpty() && !rew.getOutput().getItem(0).isEmpty(),
                    "manual eject moved active cassette into output");
            helper.succeed();
        });
    }

    /**
     * Verifies Brass Setting Caliper copying and pasting a Golem Interface with item + fluid stock amounts,
     * non-default RedstoneMode, and full Survival upgrade reconciliation (install from inventory + return excess without loss/duplication).
     */
    public static void caliperInterfaceAndSurvivalUpgrades(GameTestHelper helper) {
        BlockPos srcPos = new BlockPos(2, 1, 2);
        BlockPos dstPos = new BlockPos(4, 1, 2);
        BlockPos leanPos = new BlockPos(6, 1, 2);
        helper.setBlock(srcPos, ModBlocks.GOLEM_INTERFACE.get());
        helper.setBlock(dstPos, ModBlocks.GOLEM_INTERFACE.get());
        helper.setBlock(leanPos, ModBlocks.GOLEM_INTERFACE.get());

        InterfaceBlockEntity src = helper.getBlockEntity(srcPos, InterfaceBlockEntity.class);
        src.setSlot(0, new ItemStack(Items.IRON_INGOT), 32);
        src.setSlot(1, FluidGhostItem.of(new FluidStack(Fluids.WATER, 4000)), 4000);
        src.setSlot(2, new ItemStack(Items.OAK_PLANKS), 16);
        src.menuData().set(0, RedstoneMode.LOW.ordinal());
        // Install 4 speed + 1 autocraft + 1 redstone + 1 fuzzy into source interface
        for (int i = 0; i < 4; i++) {
            src.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }
        src.getUpgrades().setItem(4, new ItemStack(ModItems.AUTOCRAFT_MODULE.get()));
        src.getUpgrades().setItem(5, new ItemStack(ModItems.REDSTONE_MODULE.get()));
        src.getUpgrades().setItem(6, new ItemStack(ModItems.FUZZY_CARD.get()));

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack caliper = new ItemStack(ModItems.BRASS_SETTING_CALIPER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, caliper);

        // Give survival player exact upgrades needed for dst (slot 0 holds caliper, so upgrades go into slots 1+)
        player.getInventory().add(new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4));
        player.getInventory().add(new ItemStack(ModItems.AUTOCRAFT_MODULE.get(), 1));
        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        player.getInventory().add(new ItemStack(ModItems.FUZZY_CARD.get(), 1));

        // 1. Copy from src -> paste to dst
        useCaliperOn(helper, player, caliper, srcPos, true);
        helper.assertTrue(caliper.has(ModDataComponents.CALIPER_SETTINGS.get()), "caliper recorded settings");
        useCaliperOn(helper, player, caliper, dstPos, false);

        InterfaceBlockEntity dst = helper.getBlockEntity(dstPos, InterfaceBlockEntity.class);
        helper.assertTrue(dst.getConfig().getItem(0).is(Items.IRON_INGOT) && dst.wanted(0) == 32,
                "slot 0 item and exact amount 32 copied");
        helper.assertTrue(dst.isFluidSlot(1) && dst.wantedFluid(1) == 4000,
                "slot 1 fluid ghost and exact 4000 mB copied");
        helper.assertTrue(dst.getConfig().getItem(2).is(Items.OAK_PLANKS) && dst.wanted(2) == 16,
                "slot 2 item and exact amount 16 copied");
        helper.assertTrue(dst.menuData().get(0) == RedstoneMode.LOW.ordinal(), "RedstoneMode.LOW copied");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.SPEED) == 4, "4 speed upgrades auto-installed");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.CRAFTING) == 1, "autocraft module auto-installed");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.REDSTONE) == 1, "redstone module auto-installed");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.FUZZY) == 1, "fuzzy card auto-installed");
        helper.assertTrue(countInInventory(player, ModItems.COMPRESSED_COPROCESSOR.get()) == 0, "speed upgrades consumed from survival inventory");
        helper.assertTrue(countInInventory(player, ModItems.REDSTONE_MODULE.get()) == 0, "redstone module consumed from survival inventory");

        // 2. Copy leaner profile (1 speed upgrade, no other modules) and paste onto dst -> excess upgrades returned to inventory!
        InterfaceBlockEntity lean = helper.getBlockEntity(leanPos, InterfaceBlockEntity.class);
        lean.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        lean.menuData().set(0, RedstoneMode.IGNORE.ordinal());

        useCaliperOn(helper, player, caliper, leanPos, true);
        useCaliperOn(helper, player, caliper, dstPos, false);

        helper.assertTrue(dst.getUpgrades().count(UpgradeType.SPEED) == 1, "dst trimmed to 1 speed upgrade");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.CRAFTING) == 0, "dst autocraft removed");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.REDSTONE) == 0, "dst redstone removed");
        helper.assertTrue(dst.getUpgrades().count(UpgradeType.FUZZY) == 0, "dst fuzzy removed");
        helper.assertTrue(countInInventory(player, ModItems.COMPRESSED_COPROCESSOR.get()) == 3,
                "3 excess speed upgrades returned to survival inventory (zero loss/duplication)");
        helper.assertTrue(countInInventory(player, ModItems.AUTOCRAFT_MODULE.get()) == 1, "excess autocraft returned");
        helper.assertTrue(countInInventory(player, ModItems.REDSTONE_MODULE.get()) == 1, "excess redstone returned");
        helper.assertTrue(countInInventory(player, ModItems.FUZZY_CARD.get()) == 1, "excess fuzzy returned");
        helper.succeed();
    }

    /**
     * Verifies Brass Setting Caliper copying and pasting:
     * - Pattern Provider specific ProviderOutput direction + blocking + RedstoneMode + Redstone Module,
     * - Export Bus filters + KEEP_AMOUNT + order + Priority + 28 stacked Compressed Cryo-Accelerators,
     * - Periscope Storage Bus access + denyList + Priority + filters,
     * - Copper Reel Rewinder direction + policy + 28 speed upgrades,
     * - Shift + Right-Click in air clearing settings.
     */
    public static void caliperProviderBusesAndRewinder(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack caliper = new ItemStack(ModItems.BRASS_SETTING_CALIPER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, caliper);

        // --- 1. Pattern Provider (ProviderOutput.EAST + blocking + RedstoneMode.LOW + Redstone Module) ---
        BlockPos pSrcPos = new BlockPos(2, 1, 2);
        BlockPos pDstPos = new BlockPos(4, 1, 2);
        helper.setBlock(pSrcPos, ModBlocks.PATTERN_PROVIDER.get());
        helper.setBlock(pDstPos, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity pSrc = helper.getBlockEntity(pSrcPos, PatternProviderBlockEntity.class);
        pSrc.setOutput(ProviderOutput.EAST);
        pSrc.setBlocking(true);
        pSrc.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_MODULE.get()));
        pSrc.menuData().set(1, RedstoneMode.LOW.ordinal());

        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        useCaliperOn(helper, player, caliper, pSrcPos, true);
        useCaliperOn(helper, player, caliper, pDstPos, false);

        PatternProviderBlockEntity pDst = helper.getBlockEntity(pDstPos, PatternProviderBlockEntity.class);
        helper.assertTrue(pDst.output() == ProviderOutput.EAST, "PatternProvider ProviderOutput.EAST copied");
        helper.assertTrue(pDst.isBlocking(), "PatternProvider blocking mode copied");
        helper.assertTrue(pDst.menuData().get(1) == RedstoneMode.LOW.ordinal(), "PatternProvider RedstoneMode.LOW copied");
        helper.assertTrue(pDst.getUpgrades().count(UpgradeType.REDSTONE) == 1, "PatternProvider Redstone Module installed");

        // --- 2. Injector Export Bus (28 stacked speed + KEEP_AMOUNT + ROUND_ROBIN + Priority 42 + Redstone LOW) ---
        BlockPos bSrcPos = new BlockPos(2, 1, 4);
        BlockPos bDstPos = new BlockPos(4, 1, 4);
        helper.setBlock(bSrcPos, ModBlocks.INJECTOR_EXPORT_BUS.get());
        helper.setBlock(bDstPos, ModBlocks.INJECTOR_EXPORT_BUS.get());
        BusBlockEntity bSrc = helper.getBlockEntity(bSrcPos, BusBlockEntity.class);
        ItemStack filterWithKeep = new ItemStack(Items.DIAMOND);
        filterWithKeep.set(ModDataComponents.KEEP_AMOUNT.get(), 12);
        bSrc.getFilters().setItem(0, filterWithKeep);
        bSrc.setPriority(42);
        bSrc.menuData().set(1, RedstoneMode.LOW.ordinal());
        bSrc.menuData().set(2, FormationBusBlockEntity.ROUND_ROBIN);
        bSrc.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        bSrc.getUpgrades().setItem(1, new ItemStack(ModItems.AUTOCRAFT_MODULE.get(), 1));
        bSrc.getUpgrades().setItem(2, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        bSrc.getUpgrades().setItem(3, new ItemStack(ModItems.FUZZY_CARD.get(), 1));

        player.getInventory().add(new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        player.getInventory().add(new ItemStack(ModItems.AUTOCRAFT_MODULE.get(), 1));
        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        player.getInventory().add(new ItemStack(ModItems.FUZZY_CARD.get(), 1));

        useCaliperOn(helper, player, caliper, bSrcPos, true);
        useCaliperOn(helper, player, caliper, bDstPos, false);

        BusBlockEntity bDst = helper.getBlockEntity(bDstPos, BusBlockEntity.class);
        helper.assertTrue(bDst.getPriority() == 42, "Export Bus priority 42 copied");
        helper.assertTrue(bDst.menuData().get(1) == RedstoneMode.LOW.ordinal(), "Export Bus RedstoneMode.LOW copied");
        helper.assertTrue(bDst.menuData().get(2) == FormationBusBlockEntity.ROUND_ROBIN, "Export Bus ROUND_ROBIN copied");
        helper.assertTrue(bDst.getFilters().getItem(0).is(Items.DIAMOND)
                && BusMenu.keep(bDst.getFilters().getItem(0)) == 12, "Export Bus KEEP_AMOUNT=12 filter copied");
        helper.assertTrue(bDst.getUpgrades().count(UpgradeType.SPEED) == 28, "28 stacked speed upgrades installed");
        helper.assertTrue(bDst.getUpgrades().count(UpgradeType.CRAFTING) == 1, "autocraft installed");
        helper.assertTrue(bDst.getUpgrades().count(UpgradeType.REDSTONE) == 1, "redstone installed");
        helper.assertTrue(bDst.getUpgrades().count(UpgradeType.FUZZY) == 1, "fuzzy installed");

        // --- 3. Periscope Storage Bus (EXTRACT_ONLY + denyList + Priority -15 + Redstone LOW) ---
        BlockPos sSrcPos = new BlockPos(2, 1, 6);
        BlockPos sDstPos = new BlockPos(4, 1, 6);
        helper.setBlock(sSrcPos, ModBlocks.PERISCOPE_STORAGE_BUS.get());
        helper.setBlock(sDstPos, ModBlocks.PERISCOPE_STORAGE_BUS.get());
        PeriscopeBlockEntity sSrc = helper.getBlockEntity(sSrcPos, PeriscopeBlockEntity.class);
        sSrc.setPriority(-15);
        sSrc.menuData().set(1, RedstoneMode.LOW.ordinal());
        sSrc.menuData().set(2, PeriscopeBlockEntity.EXTRACT_ONLY);
        sSrc.menuData().set(3, 1); // denyList = true
        sSrc.getFilters().setItem(0, new ItemStack(Items.DIRT));
        sSrc.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_MODULE.get()));

        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        useCaliperOn(helper, player, caliper, sSrcPos, true);
        useCaliperOn(helper, player, caliper, sDstPos, false);

        PeriscopeBlockEntity sDst = helper.getBlockEntity(sDstPos, PeriscopeBlockEntity.class);
        helper.assertTrue(sDst.getPriority() == -15, "Periscope priority -15 copied");
        helper.assertTrue(sDst.menuData().get(1) == RedstoneMode.LOW.ordinal(), "Periscope RedstoneMode.LOW copied");
        helper.assertTrue(sDst.menuData().get(2) == PeriscopeBlockEntity.EXTRACT_ONLY, "Periscope EXTRACT_ONLY copied");
        helper.assertTrue(sDst.menuData().get(3) == 1, "Periscope denyList copied");
        helper.assertTrue(sDst.getFilters().getItem(0).is(Items.DIRT), "Periscope filter copied");
        helper.assertTrue(sDst.getUpgrades().count(UpgradeType.REDSTONE) == 1, "Periscope redstone installed");

        // --- 4. Copper Reel Rewinder (NETWORK_TO_REEL + WHEN_IDLE + 28 speed) ---
        BlockPos rSrcPos = new BlockPos(6, 1, 4);
        BlockPos rDstPos = new BlockPos(8, 1, 4);
        helper.setBlock(rSrcPos, ModBlocks.COPPER_REEL_REWINDER.get());
        helper.setBlock(rDstPos, ModBlocks.COPPER_REEL_REWINDER.get());
        ReelRewinderBlockEntity rSrc = helper.getBlockEntity(rSrcPos, ReelRewinderBlockEntity.class);
        rSrc.setDirectionMode(ReelRewinderBlockEntity.NETWORK_TO_REEL);
        rSrc.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_IDLE);
        rSrc.redstone().setMode(RedstoneMode.LOW);
        rSrc.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rSrc.getUpgrades().setItem(1, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));

        player.getInventory().add(new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        useCaliperOn(helper, player, caliper, rSrcPos, true);
        useCaliperOn(helper, player, caliper, rDstPos, false);

        ReelRewinderBlockEntity rDst = helper.getBlockEntity(rDstPos, ReelRewinderBlockEntity.class);
        helper.assertTrue(rDst.directionMode() == ReelRewinderBlockEntity.NETWORK_TO_REEL, "Rewinder NETWORK_TO_REEL copied");
        helper.assertTrue(rDst.completionPolicy() == ReelRewinderBlockEntity.WHEN_IDLE, "Rewinder WHEN_IDLE copied");
        helper.assertTrue(rDst.redstone().mode() == RedstoneMode.LOW, "Rewinder RedstoneMode.LOW copied");
        helper.assertTrue(rDst.getUpgrades().count(UpgradeType.SPEED) == 28, "Rewinder 28 speed upgrades installed");
        helper.assertTrue(rDst.getUpgrades().count(UpgradeType.REDSTONE) == 1, "Rewinder Redstone Module installed");

        // --- 5. Shift + Right-Click in air clears stored snapshot ---
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, caliper);
        caliper.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        helper.assertTrue(!caliper.has(ModDataComponents.CALIPER_SETTINGS.get()), "Shift+Right-Click air cleared Caliper");

        helper.succeed();
    }
}
