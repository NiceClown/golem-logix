package com.golemlogix.gametest;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.FormationBusBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.PeriscopeBlockEntity;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.CryoDiodeBlock;
import com.golemlogix.blocks.CryoMixerBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.PatternProviderBlock;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.blocks.ReelRewinderBlock;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.BusMenu;
import com.golemlogix.system.CaliperRotations;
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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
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

    private static int findCandidateIndex(List<CaliperRotations.RotationCandidate> list,
                                          java.util.function.Predicate<BlockState> match) {
        for (int i = 0; i < list.size(); i++) {
            if (match.test(list.get(i).state())) {
                return i;
            }
        }
        return -1;
    }

    private static Player positionedCaliperPlayer(GameTestHelper helper, BlockPos relPos) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos abs = helper.absolutePos(relPos);
        player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 2.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BRASS_SETTING_CALIPER.get()));
        return player;
    }

    /**
     * Verifies rotating a stocked Copper Reel Rewinder with the Brass Setting Caliper changes FACING
     * while preserving 100% of its cassettes, 28 Compressed Cryo-Accelerators, Redstone Module, and non-default modes.
     */
    public static void caliperRotateRewinderPreservesStateAndUpgrades(GameTestHelper helper) {
        BlockPos rewPos = new BlockPos(3, 1, 3);
        helper.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get().defaultBlockState()
                .setValue(ReelRewinderBlock.FACING, Direction.NORTH));

        ReelRewinderBlockEntity rew = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        ItemStack inDisk = new ItemStack(ModItems.COPPER_DISK_4K.get());
        DiskStorage.insertItem(inDisk, new ItemStack(Items.IRON_INGOT, 321), false);
        ItemStack actDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        DiskStorage.insertFluid(actDisk, new FluidStack(Fluids.WATER, 2500), false);
        ItemStack outDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.insertItem(outDisk, new ItemStack(Items.GOLD_INGOT, 42), false);

        rew.getInput().setItem(0, inDisk);
        rew.getActive().setItem(0, actDisk);
        rew.getOutput().setItem(0, outDisk);
        rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rew.getUpgrades().setItem(1, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        rew.redstone().setMode(RedstoneMode.LOW);
        rew.setDirectionMode(ReelRewinderBlockEntity.NETWORK_TO_REEL);
        rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_IDLE);

        BlockPos abs = helper.absolutePos(rewPos);
        List<CaliperRotations.RotationCandidate> cands = CaliperRotations.candidates(helper.getLevel(), abs);
        helper.assertTrue(cands.size() == 4, "ReelRewinder exposes 4 horizontal rotation candidates, got " + cands.size());
        int eastIdx = findCandidateIndex(cands, s -> s.getValue(ReelRewinderBlock.FACING) == Direction.EAST);
        helper.assertTrue(eastIdx >= 0, "EAST candidate present for ReelRewinder");

        // Player NOT holding Caliper must be rejected
        Player emptyHandPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
        emptyHandPlayer.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 2.0);
        helper.assertTrue(!CaliperRotations.apply(helper.getLevel(), abs, emptyHandPlayer, eastIdx),
                "rotation rejected without Brass Setting Caliper in hand");
        helper.assertTrue(helper.getBlockState(rewPos).getValue(ReelRewinderBlock.FACING) == Direction.NORTH,
                "facing unchanged after rejected rotation");

        // Holding Caliper applies lossless in-place rotation
        Player player = positionedCaliperPlayer(helper, rewPos);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), abs, player, eastIdx),
                "caliper rotation to EAST succeeded");
        helper.assertTrue(helper.getBlockState(rewPos).getValue(ReelRewinderBlock.FACING) == Direction.EAST,
                "ReelRewinder now faces EAST");

        ReelRewinderBlockEntity after = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        helper.assertTrue(after == rew, "same BlockEntity instance preserved in-place");
        helper.assertTrue(DiskStorage.storedItems(after.getInput().getItem(0)) == 321, "input cassette preserved");
        helper.assertTrue(DiskStorage.storedItems(after.getActive().getItem(0)) == 2500, "active fluid cassette preserved");
        helper.assertTrue(DiskStorage.storedItems(after.getOutput().getItem(0)) == 42, "output cassette preserved");
        helper.assertTrue(after.getUpgrades().count(UpgradeType.SPEED) == 28, "28 Compressed Cryo-Accelerators preserved");
        helper.assertTrue(after.getUpgrades().count(UpgradeType.REDSTONE) == 1, "Redstone Module preserved");
        helper.assertTrue(after.redstone().mode() == RedstoneMode.LOW, "RedstoneMode.LOW preserved");
        helper.assertTrue(after.directionMode() == ReelRewinderBlockEntity.NETWORK_TO_REEL, "NETWORK_TO_REEL preserved");
        helper.assertTrue(after.completionPolicy() == ReelRewinderBlockEntity.WHEN_IDLE, "WHEN_IDLE preserved");

        helper.succeed();
    }

    /**
     * Verifies Caliper rotation across PatternProviderBlock (7 ProviderOutput modes), CryoDiodeBlock (6-way FACING),
     * CryoVoidValveBlock (live ATTACHED snapping onto adjacent CopperDriveBay and detaching away),
     * vanilla HopperBlock (5-way FACING_HOPPER with inventory preserved), and RotatedPillarBlock (3-way AXIS).
     */
    public static void caliperRotateGolemAndVanillaBlocks(GameTestHelper helper) {
        Player player = positionedCaliperPlayer(helper, new BlockPos(4, 1, 4));

        // 1. PatternProviderBlock: 7 modes (ALL + 6 directions)
        BlockPos provPos = new BlockPos(3, 1, 3);
        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity provBe = helper.getBlockEntity(provPos, PatternProviderBlockEntity.class);
        provBe.setBlocking(true);
        BlockPos provAbs = helper.absolutePos(provPos);
        List<CaliperRotations.RotationCandidate> provCands = CaliperRotations.candidates(helper.getLevel(), provAbs);
        helper.assertTrue(provCands.size() == 7, "PatternProvider exposes all 7 ProviderOutput modes, got " + provCands.size());
        int upIdx = findCandidateIndex(provCands, s -> s.getValue(PatternProviderBlock.OUTPUT) == ProviderOutput.UP);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), provAbs, player, upIdx), "PatternProvider rotated to UP");
        helper.assertTrue(helper.getBlockState(provPos).getValue(PatternProviderBlock.OUTPUT) == ProviderOutput.UP, "PatternProvider OUTPUT == UP");
        helper.assertTrue(helper.getBlockEntity(provPos, PatternProviderBlockEntity.class).isBlocking(), "PatternProvider blocking preserved");

        // 2. CryoDiodeBlock: 6-way FACING
        BlockPos diodePos = new BlockPos(5, 1, 3);
        helper.setBlock(diodePos, ModBlocks.CRYO_DIODE.get().defaultBlockState().setValue(CryoDiodeBlock.FACING, Direction.NORTH));
        BlockPos diodeAbs = helper.absolutePos(diodePos);
        List<CaliperRotations.RotationCandidate> diodeCands = CaliperRotations.candidates(helper.getLevel(), diodeAbs);
        helper.assertTrue(diodeCands.size() == 6, "CryoDiode exposes 6-way FACING, got " + diodeCands.size());
        int downIdx = findCandidateIndex(diodeCands, s -> s.getValue(CryoDiodeBlock.FACING) == Direction.DOWN);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), diodeAbs, player, downIdx), "CryoDiode rotated to DOWN");
        helper.assertTrue(helper.getBlockState(diodePos).getValue(CryoDiodeBlock.FACING) == Direction.DOWN, "CryoDiode FACING == DOWN");

        // 3. Standalone CryoVoidValveBlock next to a CopperDriveBay -> rotating back onto bay snaps ATTACHED=true!
        BlockPos bayPos = new BlockPos(3, 1, 5);
        GolemGameTests.putBay(helper, bayPos);
        // CopperDriveBay faces NORTH at (3,1,5): occupies (3,1,5), (4,1,5), (3,2,5), (4,2,5). Place valve at (3,1,4) (NORTH of bay).
        BlockPos valvePos = new BlockPos(3, 1, 4);
        helper.setBlock(valvePos, ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                .setValue(CryoVoidValveBlock.FACING, Direction.SOUTH)
                .setValue(CryoVoidValveBlock.ATTACHED, false));
        CryoVoidValveBlockEntity valveBe = helper.getBlockEntity(valvePos, CryoVoidValveBlockEntity.class);
        valveBe.getDiskSlot().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));

        BlockPos valveAbs = helper.absolutePos(valvePos);
        List<CaliperRotations.RotationCandidate> valveCands = CaliperRotations.candidates(helper.getLevel(), valveAbs);
        helper.assertTrue(valveCands.size() == 4, "CryoVoidValve exposes 4 horizontal directions");
        // Facing NORTH means its back (SOUTH, at (3,1,5)) touches the CopperDriveBay -> ATTACHED must be true!
        int attachIdx = findCandidateIndex(valveCands, s -> s.getValue(CryoVoidValveBlock.FACING) == Direction.NORTH);
        helper.assertTrue(attachIdx >= 0 && valveCands.get(attachIdx).state().getValue(CryoVoidValveBlock.ATTACHED),
                "NORTH candidate computes ATTACHED=true against adjacent CopperDriveBay");
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), valveAbs, player, attachIdx), "valve rotated to snap onto bay");
        helper.assertTrue(helper.getBlockState(valvePos).getValue(CryoVoidValveBlock.ATTACHED), "valve snapped ATTACHED=true live");
        helper.assertTrue(helper.getBlockEntity(valvePos, CryoVoidValveBlockEntity.class).getDiskSlot().getItem(0)
                .is(ModItems.COPPER_DISK_1K.get()), "valve bench cassette preserved across attach rotation");

        // Rotating away (EAST) detaches cleanly
        int detachIdx = findCandidateIndex(valveCands, s -> s.getValue(CryoVoidValveBlock.FACING) == Direction.EAST);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), valveAbs, player, detachIdx), "valve rotated away to EAST");
        helper.assertTrue(!helper.getBlockState(valvePos).getValue(CryoVoidValveBlock.ATTACHED), "valve detached cleanly");

        // 4. Vanilla HopperBlock: 5-way FACING_HOPPER with contents preserved
        BlockPos hopperPos = new BlockPos(5, 1, 5);
        helper.setBlock(hopperPos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopperBe = helper.getBlockEntity(hopperPos, HopperBlockEntity.class);
        hopperBe.setItem(0, new ItemStack(Items.EMERALD, 17));
        BlockPos hopperAbs = helper.absolutePos(hopperPos);
        List<CaliperRotations.RotationCandidate> hopperCands = CaliperRotations.candidates(helper.getLevel(), hopperAbs);
        helper.assertTrue(hopperCands.size() == 5, "Hopper exposes 5 FACING_HOPPER candidates, got " + hopperCands.size());
        int hopperWestIdx = findCandidateIndex(hopperCands, s -> s.getValue(HopperBlock.FACING) == Direction.WEST);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), hopperAbs, player, hopperWestIdx), "Hopper rotated to WEST");
        helper.assertTrue(helper.getBlockState(hopperPos).getValue(HopperBlock.FACING) == Direction.WEST, "Hopper FACING == WEST");
        helper.assertTrue(helper.getBlockEntity(hopperPos, HopperBlockEntity.class).getItem(0).getCount() == 17, "Hopper contents preserved");

        // 5. Vanilla RotatedPillarBlock (Oak Log): 3-way AXIS
        BlockPos logPos = new BlockPos(6, 1, 4);
        helper.setBlock(logPos, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        BlockPos logAbs = helper.absolutePos(logPos);
        List<CaliperRotations.RotationCandidate> logCands = CaliperRotations.candidates(helper.getLevel(), logAbs);
        helper.assertTrue(logCands.size() == 3, "Oak Log exposes 3 AXIS candidates, got " + logCands.size());
        int axisXIdx = findCandidateIndex(logCands, s -> s.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), logAbs, player, axisXIdx), "Oak Log rotated to AXIS X");
        helper.assertTrue(helper.getBlockState(logPos).getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, "Oak Log AXIS == X");

        helper.succeed();
    }

    /**
     * Verifies unsafe/multiblock blocks (CopperDriveBay 2x2, CryoMixer 2-tall, double chests, beds, doors,
     * extended pistons, unbreakable bedrock) return 0 rotation candidates and refuse server rotation.
     */
    public static void caliperRotateRefusesUnsafeBlocks(GameTestHelper helper) {
        Player player = positionedCaliperPlayer(helper, new BlockPos(4, 1, 4));

        // 1. CopperDriveBay (2x2 multiblock)
        BlockPos bayPos = new BlockPos(2, 1, 2);
        GolemGameTests.putBay(helper, bayPos);
        BlockPos bayAbs = helper.absolutePos(bayPos);
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), bayAbs).isEmpty(), "CopperDriveBay returns 0 candidates");
        helper.assertTrue(!CaliperRotations.apply(helper.getLevel(), bayAbs, player, 0), "CopperDriveBay refuses rotation");

        // 2. CryoMixer (2-tall multiblock)
        BlockPos mixerPos = new BlockPos(5, 1, 2);
        CryoMixerBlock.place(helper.getLevel(), helper.absolutePos(mixerPos), Direction.NORTH, ModBlocks.CRYO_MIXER.get());
        BlockPos mixerAbs = helper.absolutePos(mixerPos);
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), mixerAbs).isEmpty(), "CryoMixer lower returns 0 candidates");
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), mixerAbs.above()).isEmpty(), "CryoMixer upper returns 0 candidates");

        // 3. Double Chest (LEFT + RIGHT)
        BlockPos chestL = new BlockPos(2, 1, 5);
        BlockPos chestR = new BlockPos(3, 1, 5);
        helper.setBlock(chestL, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.setBlock(chestR, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(chestL)).isEmpty(), "double chest right returns 0 candidates");
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(chestR)).isEmpty(), "double chest left returns 0 candidates");

        // 4. Bed (2-block)
        BlockPos bedFoot = new BlockPos(5, 1, 5);
        helper.setBlock(bedFoot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(bedFoot.north(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(bedFoot)).isEmpty(), "Bed returns 0 candidates");

        // 5. Door (2-tall)
        BlockPos doorPos = new BlockPos(7, 1, 2);
        helper.setBlock(doorPos, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(doorPos.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(doorPos)).isEmpty(), "Door returns 0 candidates");

        // 6. Extended Piston & Unbreakable Bedrock
        BlockPos pistonPos = new BlockPos(7, 1, 5);
        helper.setBlock(pistonPos, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.UP).setValue(PistonBaseBlock.EXTENDED, true));
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(pistonPos)).isEmpty(), "Extended piston returns 0 candidates");

        BlockPos bedrockPos = new BlockPos(7, 1, 7);
        helper.setBlock(bedrockPos, Blocks.BEDROCK);
        helper.assertTrue(CaliperRotations.candidates(helper.getLevel(), helper.absolutePos(bedrockPos)).isEmpty(), "Bedrock returns 0 candidates");

        helper.succeed();
    }

    /**
     * Verifies Copper Reel Rewinder overwrites a standard Music Disc into the Clockwork master disc for Source,
     * refuses re-inserting an already-recorded Clockwork disc into input, and CopperTankBlock GAUGE_AXIS rotates
     * cleanly via CaliperRotations while preserving stored fluid.
     */
    public static void rewinderRecordsClockworkDiscAndTankRotates(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        BlockPos rewPos = GolemGameTests.BUS_IN;
        helper.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get());

        ReelRewinderBlockEntity rew = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        helper.assertTrue(ReelRewinderBlockEntity.isRecordableDisc(new ItemStack(Items.MUSIC_DISC_13)),
                "vanilla music disc must be accepted as recordable");
        helper.assertTrue(!ReelRewinderBlockEntity.isRecordableDisc(new ItemStack(ModItems.MUSIC_DISC_CLOCKWORK.get())),
                "already-recorded Clockwork disc must not be re-accepted as recordable input");

        rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 14));
        rew.getInput().setItem(0, new ItemStack(Items.MUSIC_DISC_13));

        // Also verify CopperTankBlock GAUGE_AXIS default & Caliper rotation preserving fluid
        BlockPos tankPos = new BlockPos(6, 1, 2);
        helper.setBlock(tankPos, ModBlocks.COPPER_TANK.get());
        helper.assertTrue(helper.getBlockState(tankPos)
                        .getValue(com.golemlogix.blocks.CopperTankBlock.GAUGE_AXIS) == Direction.Axis.Z,
                "CopperTankBlock default GAUGE_AXIS must be Z for save compatibility");
        var tankBe = helper.getBlockEntity(tankPos, com.golemlogix.blockentity.CopperTankBlockEntity.class);
        try (var tx = Transaction.openRoot()) {
            tankBe.tank().insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(Fluids.WATER), 4_000, tx);
            tx.commit();
        }
        Player player = positionedCaliperPlayer(helper, new BlockPos(5, 1, 2));
        BlockPos tankAbs = helper.absolutePos(tankPos);
        List<CaliperRotations.RotationCandidate> cands = CaliperRotations.candidates(helper.getLevel(), tankAbs);
        helper.assertTrue(cands.size() == 2, "CopperTankBlock exposes 2 HORIZONTAL_AXIS candidates");
        int xIdx = findCandidateIndex(cands,
                s -> s.getValue(com.golemlogix.blocks.CopperTankBlock.GAUGE_AXIS) == Direction.Axis.X);
        helper.assertTrue(CaliperRotations.apply(helper.getLevel(), tankAbs, player, xIdx), "CopperTank rotated to X");
        helper.assertTrue(helper.getBlockEntity(tankPos, com.golemlogix.blockentity.CopperTankBlockEntity.class)
                .fluid().getAmount() == 4_000, "CopperTank preserved 4000 mB fluid across axis rotation");

        helper.runAfterDelay(20, () -> {
            ItemStack out = rew.getOutput().getItem(0);
            helper.assertTrue(out.is(ModItems.MUSIC_DISC_CLOCKWORK.get()),
                    "Rewinder must output Clockwork music disc, got " + out);
            helper.assertTrue(rew.getActive().getItem(0).isEmpty(), "Active slot must be empty after ejection");
            helper.succeed();
        });
    }

    /**
     * Verifies Export Bus / Import Bus / Periscope [Fluid / Container Item] toggle on buckets, per-slot KEEP_AMOUNT
     * stock regulation of filled Water Buckets in a chest vs fluid mB in a Copper Tank, Fuzzy.plain stripping
     * FILTER_ITEM_MODE, and unit filter ghost clicks never inflating dummy stack count > 1.
     */
    public static void exportBusBucketItemModeStockAndGhostUx(GameTestHelper helper) {
        BlockPos bay = GolemGameTests.baseNetwork(helper);
        helper.getBlockEntity(bay, CopperDriveBayBlockEntity.class).getContainer()
                .setItem(1, new ItemStack(ModItems.FLUID_DISK_16K.get()));
        BlockPos busPos = GolemGameTests.BUS_OUT;
        BlockPos front = new BlockPos(6, 1, 2);
        helper.setBlock(busPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(front, Blocks.CHEST);

        BusBlockEntity bus = helper.getBlockEntity(busPos, BusBlockEntity.class);
        var player = GolemGameTests.testPlayer(helper);
        BusMenu menu = new BusMenu(88, player.getInventory(), bus.getFilters(), bus.getUpgrades(),
                BusMenu.KIND_EXPORT, bus.menuData());

        // 1. Bare-handed left-click on a filled unit filter slot keeps count == 1; bare-handed right-click clears
        bus.getFilters().setItem(1, new ItemStack(Items.COAL));
        menu.clicked(1, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(bus.getFilters().getItem(1).getCount() == 1,
                "bare-handed left-click on unit filter ghost must not inflate count > 1");
        menu.clicked(1, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(bus.getFilters().getItem(1).isEmpty(),
                "bare-handed right-click on unit filter ghost must still clear the slot");

        // 2. FluidGhostItem (Water 2000 mB, keep=2000) toggles to Water Bucket in Item mode (keep=2)
        ItemStack fluidGhost = com.golemlogix.items.FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000));
        fluidGhost.set(ModDataComponents.KEEP_AMOUNT.get(), 2000);
        bus.getFilters().setItem(0, fluidGhost);
        helper.assertTrue(BusMenu.isFluidFilter(bus.getFilters().getItem(0)) && BusMenu.fluidSwitchable(bus.getFilters().getItem(0)),
                "Water fluid ghost starts as switchable fluid filter");

        menu.setKeep(0, com.golemlogix.menu.StockRequesterMenu.TOGGLE_FLUID);
        ItemStack toggledItem = bus.getFilters().getItem(0);
        helper.assertTrue(toggledItem.is(Items.WATER_BUCKET) && BusMenu.isItemMode(toggledItem) && !BusMenu.isFluidFilter(toggledItem),
                "toggled Water ghost becomes Water Bucket in Item mode, got " + toggledItem);
        helper.assertTrue(BusMenu.keep(toggledItem) == 2,
                "keep amount scaled from 2000 mB to 2 buckets, got " + BusMenu.keep(toggledItem));
        helper.assertTrue(com.golemlogix.system.Fuzzy.matches(toggledItem, new ItemStack(Items.WATER_BUCKET), false),
                "Fuzzy.matches must match plain Water Bucket after stripping FILTER_ITEM_MODE");

        // Periscope & Import Bus also respect FILTER_ITEM_MODE as item filter rather than fluid filter
        BlockPos periPos = new BlockPos(2, 1, 5);
        helper.setBlock(periPos, ModBlocks.PERISCOPE_STORAGE_BUS.get());
        PeriscopeBlockEntity peri = helper.getBlockEntity(periPos, PeriscopeBlockEntity.class);
        peri.getFilters().setItem(0, toggledItem.copy());
        helper.assertTrue(peri.passes(new ItemStack(Items.WATER_BUCKET)) && !peri.passes(new FluidStack(Fluids.WATER, 1000)),
                "Periscope with item-mode Water Bucket passes bucket items and rejects raw water fluid");

        // 3. Stock-keeping 2 Water Buckets as items inside the adjacent chest
        net.minecraft.world.Container chest = (net.minecraft.world.Container) helper.getBlockEntity(
                front, net.minecraft.world.level.block.entity.BlockEntity.class);
        helper.runAfterDelay(5, () -> {
            GolemGameTests.net(helper, bay).insertItem(new ItemStack(Items.WATER_BUCKET, 6), false);
            GolemGameTests.net(helper, bay).insertFluid(new FluidStack(Fluids.WATER, 8000), false);
        });
        java.util.function.IntSupplier bucketsInChest = () -> {
            int n = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(Items.WATER_BUCKET)) {
                    n += chest.getItem(i).getCount();
                }
            }
            return n;
        };

        helper.runAfterDelay(55, () -> {
            helper.assertTrue(bucketsInChest.getAsInt() == 2,
                    "Export Bus in Item mode must keep exactly 2 Water Buckets in chest, got " + bucketsInChest.getAsInt());
            // Remove 1 bucket -> bus should top back up to 2
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(Items.WATER_BUCKET)) {
                    chest.setItem(i, ItemStack.EMPTY);
                    break;
                }
            }
        });

        helper.runAfterDelay(105, () -> {
            helper.assertTrue(bucketsInChest.getAsInt() == 2,
                    "Export Bus topped chest back up to 2 Water Buckets, got " + bucketsInChest.getAsInt());
            // 4. Toggle back to Fluid mode -> scales keep=2 back to 2000 mB and regulates a Copper Fluid Tank
            menu.setKeep(0, com.golemlogix.menu.StockRequesterMenu.TOGGLE_FLUID);
            ItemStack backToFluid = bus.getFilters().getItem(0);
            helper.assertTrue(BusMenu.isFluidFilter(backToFluid) && !BusMenu.isItemMode(backToFluid) && BusMenu.keep(backToFluid) == 2000,
                    "toggling back restores Fluid mode with keep=2000 mB, got keep=" + BusMenu.keep(backToFluid));
            chest.clearContent();
            helper.setBlock(front, ModBlocks.COPPER_TANK.get());
        });

        helper.runAfterDelay(160, () -> {
            var tank = helper.getBlockEntity(front, com.golemlogix.blockentity.CopperTankBlockEntity.class);
            helper.assertTrue(tank.fluid().getFluid() == Fluids.WATER && tank.fluid().getAmount() == 2000,
                    "Export Bus in Fluid mode must keep exactly 2000 mB Water in Copper Tank, got " + tank.fluid().getAmount());
            helper.succeed();
        });
    }
}
