package com.golemlogix.gametest;

import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blockentity.StockManometerBlockEntity;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.blocks.ReelRewinderBlock;
import com.golemlogix.blocks.StockManometerBlock;
import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cross-feature v2.6.0 integration GameTests covering synergy between Cryo-Void Relief Valve,
 * Copper Reel Rewinder, Brass Setting Caliper, and Pattern Provider (Stamping Gateway).
 */
public final class CrossFeatureV260GameTests {
    private CrossFeatureV260GameTests() {
    }

    private static void useCaliperOn(GameTestHelper helper, Player player, ItemStack caliper, BlockPos relPos, boolean shift) {
        player.setShiftKeyDown(shift);
        BlockPos abs = helper.absolutePos(relPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        caliper.getItem().onItemUseFirst(caliper, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setShiftKeyDown(false);
    }

    private static int countItem(Player player, net.minecraft.world.item.Item item) {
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
     * Rewinder in NETWORK_TO_REEL mode filling a partitioned cassette with voidMask set MUST strictly honor
     * the partition whitelist and NEVER void overflow inside the Rewinder. Overflow voiding happens ONLY when
     * that cassette is mounted in a Copper Drive Bay with an attached Cryo-Void Relief Valve.
     */
    public static void rewinderPartitionHonorAndNoVoid(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);
        BlockPos rewPos = GolemGameTests.BUS_IN;
        helper.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get());

        // Populate network storage with 2,000 Cobblestone and 500 Diamonds on a 64k disk
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(GolemGameTests.BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));
        GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
        net.insertItem(new ItemStack(Items.COBBLESTONE, 2000), false);
        net.insertItem(new ItemStack(Items.DIAMOND, 500), false);

        // Partition a 1k cassette: slot 0 = Cobblestone with voidMask bit 0 set!
        ItemStack targetDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        int cap = DiskStorage.capacity(targetDisk);
        int expectedLeft = 2000 - cap;
        List<ItemStack> filters = new ArrayList<>(Collections.nCopies(DiskPartitionData.SLOTS, ItemStack.EMPTY));
        filters.set(0, new ItemStack(Items.COBBLESTONE));
        DiskStorage.setPartition(targetDisk, new DiskPartitionData(filters, 1L, false));

        ReelRewinderBlockEntity rew = helper.getBlockEntity(rewPos, ReelRewinderBlockEntity.class);
        rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rew.setDirectionMode(ReelRewinderBlockEntity.NETWORK_TO_REEL);
        rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_DONE);
        rew.getInput().setItem(0, targetDisk);

        helper.runAfterDelay(20, () -> {
            GolemNetwork live = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
            ItemStack outDisk = rew.getOutput().getItem(0);
            helper.assertTrue(!outDisk.isEmpty(), "filled partitioned cassette must eject to output");

            ItemKey cobbleKey = ItemKey.of(new ItemStack(Items.COBBLESTONE));
            ItemKey diamondKey = ItemKey.of(new ItemStack(Items.DIAMOND));

            helper.assertTrue(DiskStorage.itemCount(outDisk, cobbleKey) == cap,
                    "partitioned 1k cassette must receive exactly " + cap + " cobblestone, got "
                            + DiskStorage.itemCount(outDisk, cobbleKey));
            helper.assertTrue(DiskStorage.itemCount(outDisk, diamondKey) == 0,
                    "partitioned cassette must strictly reject non-whitelisted diamonds");
            helper.assertTrue(live.itemCountOf(cobbleKey) == expectedLeft,
                    "rewinder must NEVER void overflow cobblestone; expected " + expectedLeft + " left in network, got "
                            + live.itemCountOf(cobbleKey));
            helper.assertTrue(live.itemCountOf(diamondKey) == 500,
                    "all 500 diamonds must remain untouched in network");

            // Re-insert the already-full partitioned cassette (with voidMask=1) into Rewinder with WHEN_DONE:
            // verify a full cassette in the Rewinder still NEVER voids any of the remaining cobblestone.
            rew.getOutput().clearContent();
            rew.getActive().setItem(0, outDisk.copy());
            helper.runAfterDelay(15, () -> {
                GolemNetwork afterHold = GolemNetwork.get(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
                helper.assertTrue(afterHold.itemCountOf(cobbleKey) == expectedLeft,
                        "full void-marked cassette inside rewinder must still never void network stock");

                // Now mount that exact full cassette in the Copper Drive Bay and attach a Cryo-Void Relief Valve
                // to the cabinet's outer east side (BAY occupies (7..8, 1..2, 4)) -> verify overflow IS voided only there!
                bay.getContainer().setItem(0, outDisk.copy());
                BlockPos valvePos = GolemGameTests.BAY.east(2);
                BlockState valveState = ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                        .setValue(CryoVoidValveBlock.FACING, Direction.EAST)
                        .setValue(CryoVoidValveBlock.ATTACHED, true);
                helper.setBlock(valvePos, valveState);

                GolemNetwork withValve = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(GolemGameTests.CORE));
                ItemStack excess = withValve.insertItem(new ItemStack(Items.COBBLESTONE, 64), false);
                helper.assertTrue(excess.isEmpty(),
                        "same full void-marked cassette inside Drive Bay with attached Relief Valve must void 64 excess cobblestone");
                helper.assertTrue(DiskStorage.itemCount(bay.getContainer().getItem(0), cobbleKey) == cap,
                        "disk stays capped at " + cap + " cobblestone after voiding overflow");
                helper.succeed();
            });
        });
    }

    /**
     * Brass Setting Caliper Survival copy -> paste across two Copper Reel Rewinders (preserving direction,
     * completion policy, non-default RedstoneMode, 28 Compressed Cryo-Accelerators, and Redstone Module
     * pulled from Survival player inventory) and across two Stamping Gateways (PatternProviderBlock) with
     * non-default ProviderOutput (UP and EAST) + RedstoneMode.
     */
    public static void caliperRewinderAndProviderSynergy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack caliper = new ItemStack(ModItems.BRASS_SETTING_CALIPER.get());

        // 1. Copy -> Paste across two Copper Reel Rewinders (with different cosmetic facings: NORTH -> EAST)
        BlockPos rewSrcPos = new BlockPos(2, 1, 2);
        BlockPos rewDstPos = new BlockPos(4, 1, 2);
        helper.setBlock(rewSrcPos, ModBlocks.COPPER_REEL_REWINDER.get().defaultBlockState()
                .setValue(ReelRewinderBlock.FACING, Direction.NORTH));
        helper.setBlock(rewDstPos, ModBlocks.COPPER_REEL_REWINDER.get().defaultBlockState()
                .setValue(ReelRewinderBlock.FACING, Direction.EAST));

        ReelRewinderBlockEntity rewSrc = helper.getBlockEntity(rewSrcPos, ReelRewinderBlockEntity.class);
        rewSrc.setDirectionMode(ReelRewinderBlockEntity.NETWORK_TO_REEL);
        rewSrc.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_IDLE);
        rewSrc.redstone().setMode(RedstoneMode.HIGH);
        rewSrc.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
        rewSrc.getUpgrades().setItem(1, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));

        player.getInventory().add(new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 32));
        player.getInventory().add(new ItemStack(ModItems.REDSTONE_MODULE.get(), 2));

        useCaliperOn(helper, player, caliper, rewSrcPos, true);
        useCaliperOn(helper, player, caliper, rewDstPos, false);

        ReelRewinderBlockEntity rewDst = helper.getBlockEntity(rewDstPos, ReelRewinderBlockEntity.class);
        helper.assertTrue(helper.getBlockState(rewDstPos).getValue(ReelRewinderBlock.FACING) == Direction.EAST,
                "Rewinder cosmetic block FACING must NOT be spun when pasting settings");
        helper.assertTrue(rewDst.directionMode() == ReelRewinderBlockEntity.NETWORK_TO_REEL,
                "Rewinder direction NETWORK_TO_REEL must be preserved");
        helper.assertTrue(rewDst.completionPolicy() == ReelRewinderBlockEntity.WHEN_IDLE,
                "Rewinder completion policy WHEN_IDLE must be preserved");
        helper.assertTrue(rewDst.redstone().mode() == RedstoneMode.HIGH,
                "Rewinder non-default RedstoneMode.HIGH must be preserved");
        helper.assertTrue(rewDst.getUpgrades().count(UpgradeType.SPEED) == 28,
                "Rewinder must receive 28 Compressed Cryo-Accelerators from Survival inventory");
        helper.assertTrue(rewDst.getUpgrades().count(UpgradeType.REDSTONE) == 1,
                "Rewinder must receive 1 Redstone Module from Survival inventory");
        helper.assertTrue(countItem(player, ModItems.COMPRESSED_COPROCESSOR.get()) == 4,
                "Survival player should have 4 accelerators remaining (32 - 28)");
        helper.assertTrue(countItem(player, ModItems.REDSTONE_MODULE.get()) == 1,
                "Survival player should have 1 Redstone Module remaining (2 - 1)");

        // 2. Copy -> Paste across two PatternProviderBlock (Stamping Gateway) with ProviderOutput.UP + RedstoneMode.LOW
        BlockPos provSrcPos = new BlockPos(2, 1, 5);
        BlockPos provDstPos = new BlockPos(4, 1, 5);
        helper.setBlock(provSrcPos, ModBlocks.PATTERN_PROVIDER.get());
        helper.setBlock(provDstPos, ModBlocks.PATTERN_PROVIDER.get());

        PatternProviderBlockEntity provSrc = helper.getBlockEntity(provSrcPos, PatternProviderBlockEntity.class);
        provSrc.setOutput(ProviderOutput.UP);
        provSrc.setBlocking(true);
        provSrc.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
        provSrc.menuData().set(1, RedstoneMode.LOW.ordinal());

        useCaliperOn(helper, player, caliper, provSrcPos, true);
        useCaliperOn(helper, player, caliper, provDstPos, false);

        PatternProviderBlockEntity provDst = helper.getBlockEntity(provDstPos, PatternProviderBlockEntity.class);
        helper.assertTrue(provDst.output() == ProviderOutput.UP,
                "Stamping Gateway ProviderOutput.UP must be preserved");
        helper.assertTrue(provDst.isBlocking(),
                "Stamping Gateway blocking mode must be preserved");
        helper.assertTrue(provDst.menuData().get(1) == RedstoneMode.LOW.ordinal(),
                "Stamping Gateway RedstoneMode.LOW must be preserved");
        helper.assertTrue(provDst.getUpgrades().count(UpgradeType.REDSTONE) == 1,
                "Stamping Gateway Redstone Module must be pulled from Survival inventory");
        helper.assertTrue(countItem(player, ModItems.REDSTONE_MODULE.get()) == 0,
                "Survival player should have 0 Redstone Modules remaining");

        // 3. Copy -> Paste across two wall-mounted Stock Manometers (keeps wall facing, copies threshold/mode/filter)
        BlockPos manoSrcPos = new BlockPos(2, 1, 7);
        BlockPos manoDstPos = new BlockPos(4, 1, 7);
        helper.setBlock(manoSrcPos, ModBlocks.STOCK_MANOMETER.get().defaultBlockState()
                .setValue(StockManometerBlock.FACING, Direction.NORTH));
        helper.setBlock(manoDstPos, ModBlocks.STOCK_MANOMETER.get().defaultBlockState()
                .setValue(StockManometerBlock.FACING, Direction.EAST));
        StockManometerBlockEntity manoSrc = helper.getBlockEntity(manoSrcPos, StockManometerBlockEntity.class);
        manoSrc.getFilter().setItem(0, new ItemStack(Items.IRON_INGOT));
        manoSrc.setMode(StockManometerBlockEntity.MODE_BELOW);
        manoSrc.setThreshold(256);
        manoSrc.setHysteresis(16);

        useCaliperOn(helper, player, caliper, manoSrcPos, true);
        useCaliperOn(helper, player, caliper, manoDstPos, false);

        StockManometerBlockEntity manoDst = helper.getBlockEntity(manoDstPos, StockManometerBlockEntity.class);
        helper.assertTrue(helper.getBlockState(manoDstPos).getValue(StockManometerBlock.FACING) == Direction.EAST,
                "Stock Manometer wall FACING must stay EAST on paste");
        helper.assertTrue(manoDst.getFilter().getItem(0).is(Items.IRON_INGOT),
                "Stock Manometer filter copied");
        helper.assertTrue(manoDst.getMode() == StockManometerBlockEntity.MODE_BELOW && manoDst.getThreshold() == 256
                && manoDst.getHysteresis() == 16, "Stock Manometer mode/threshold/hysteresis copied");

        helper.succeed();
    }
}
