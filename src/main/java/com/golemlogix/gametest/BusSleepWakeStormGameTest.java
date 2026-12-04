package com.golemlogix.gametest;

import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.GolemNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.List;

import static com.golemlogix.gametest.GolemGameTests.BAY;
import static com.golemlogix.gametest.GolemGameTests.buildArray;
import static com.golemlogix.gametest.GolemGameTests.powered;
import static com.golemlogix.gametest.GolemGameTests.put;
import static com.golemlogix.gametest.GolemGameTests.putBay;

/**
 * Wave 2 P0-1 soak test: 1 Atlas Core + Drive Bay + 100 Export Buses facing full barrels +
 * 1 active feeder Import/Export pair moving cobble every 5 ticks.
 * Verifies full-target export buses stay asleep across unrelated storage traffic (<= 6 work attempts
 * per bus over 200 ticks at 40t cap), and offline/no-cap buses back off to MAX_IDLE_TICKS.
 */
public final class BusSleepWakeStormGameTest {
    private BusSleepWakeStormGameTest() {
    }

    public static void busSleepWakeStorm(GameTestHelper helper) {
        // 8 Quantum Channel Expanders provide ample channels for 100+ active buses
        buildArray(helper, 0, 8);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_256K.get()));

        // Wire 4 disjoint dense pipe trunks (25 buses per trunk << 64 dense channel limit) strictly inside X/Z [0..11]
        // Trunk 0: SW corner bushing (4,1,6) -> (2,1,9) riser
        denseLine(helper, 3, 1, 6, 2, 1, 6);
        denseLine(helper, 2, 1, 7, 2, 1, 9);
        denseLine(helper, 2, 2, 9, 2, 12, 9);
        // Trunk 1: SE corner bushing (6,1,6) -> (9,1,9) riser
        denseLine(helper, 7, 1, 6, 9, 1, 6);
        denseLine(helper, 9, 1, 7, 9, 1, 9);
        denseLine(helper, 9, 2, 9, 9, 12, 9);
        // Trunk 2: NW corner bushing (4,1,4) -> (2,1,2) riser
        denseLine(helper, 3, 1, 4, 2, 1, 4);
        denseLine(helper, 2, 1, 3, 2, 1, 2);
        denseLine(helper, 2, 2, 2, 2, 12, 2);
        // Trunk 3: NE corner bushing (6,1,4) -> north (6,1,2) -> (9,1,2) riser (avoids Drive Bay at 7..8,1..2,4)
        denseLine(helper, 6, 1, 3, 6, 1, 2);
        denseLine(helper, 7, 1, 2, 9, 1, 2);
        denseLine(helper, 9, 2, 2, 9, 12, 2);

        int[][] risers = {{2, 9}, {9, 9}, {2, 2}, {9, 2}};
        Direction[] dirs = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
        List<BusBlockEntity> fullTargetBuses = new ArrayList<>(100);

        for (int[] riser : risers) {
            int cx = riser[0], cz = riser[1];
            int placedOnRiser = 0;
            for (int y = 6; y <= 12 && placedOnRiser < 25; y++) {
                for (Direction d : dirs) {
                    if (placedOnRiser >= 25) {
                        break;
                    }
                    BlockPos busPos = new BlockPos(cx + d.getStepX(), y, cz + d.getStepZ());
                    BlockPos barrelPos = busPos.relative(d);
                    helper.setBlock(busPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                            .setValue(DirectionalBlock.FACING, d));
                    helper.setBlock(barrelPos, Blocks.BARREL.defaultBlockState());
                    BarrelBlockEntity barrel = helper.getBlockEntity(barrelPos, BarrelBlockEntity.class);
                    for (int s = 0; s < barrel.getContainerSize(); s++) {
                        barrel.setItem(s, new ItemStack(Items.STONE, 64));
                    }
                    BusBlockEntity bus = helper.getBlockEntity(busPos, BusBlockEntity.class);
                    bus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
                    fullTargetBuses.add(bus);
                    placedOnRiser++;
                }
            }
        }

        // Extra bus facing AIR (SLEEP_NO_CAP) connected to riser 0 at y=13
        put(helper, new BlockPos(2, 13, 9), ModBlocks.DENSE_FROST_PIPE.get());
        BlockPos noCapPos = new BlockPos(2, 14, 9);
        helper.setBlock(noCapPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.UP));
        BusBlockEntity noCapBus = helper.getBlockEntity(noCapPos, BusBlockEntity.class);
        noCapBus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Extra disconnected offline bus (SLEEP_OFFLINE) at (5, 14, 5)
        BlockPos offlinePos = new BlockPos(5, 14, 5);
        helper.setBlock(offlinePos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.UP));
        BusBlockEntity offlineBus = helper.getBlockEntity(offlinePos, BusBlockEntity.class);
        offlineBus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Active feeder Import/Export pair cycling cobblestone every ~5t through a chest at (5, 1, 2)
        BlockPos feederChestPos = new BlockPos(5, 1, 2);
        BlockPos feederExpPos = new BlockPos(5, 1, 3); // touches north expander/conduit via (6,1,3)
        BlockPos feederImpPos = new BlockPos(4, 1, 2); // touches (6,1,2) -> wait: connect to (2,1,2) via (3,1,2)
        put(helper, new BlockPos(3, 1, 2), ModBlocks.DENSE_FROST_PIPE.get());
        helper.setBlock(feederChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(feederExpPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(feederImpPos, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.EAST));
        BusBlockEntity feederExp = helper.getBlockEntity(feederExpPos, BusBlockEntity.class);
        feederExp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        BusBlockEntity feederImp = helper.getBlockEntity(feederImpPos, BusBlockEntity.class);
        feederImp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        ChestBlockEntity feederChest = helper.getBlockEntity(feederChestPos, ChestBlockEntity.class);
        feederChest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));

        // Seed network stock with cobblestone after 2 ticks
        helper.runAfterDelay(2, () -> {
            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.COBBLESTONE, 512), false);
            helper.assertTrue(fullTargetBuses.size() == 100, "expected 100 full-target buses, got " + fullTargetBuses.size());
        });

        // Warm up into steady-state sleep (150t, past 8->16->32->64->128t backoff), then soak 200t under active cobble traffic
        int[] opsBefore = new int[100];
        long[] epochBefore = new long[1];
        helper.runAfterDelay(150, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(BAY));
            helper.assertTrue(net.isOnline(), "network must be online");
            for (int i = 0; i < fullTargetBuses.size(); i++) {
                helper.assertTrue(net.isDeviceActive(fullTargetBuses.get(i).getBlockPos()),
                        "bus #" + i + " must have an active channel");
                opsBefore[i] = fullTargetBuses.get(i).operations;
            }
            epochBefore[0] = net.networkEpoch();
        });

        helper.runAfterDelay(350, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(BAY));
            long epochAfter = net.networkEpoch();
            helper.assertTrue(epochAfter > epochBefore[0] + 10,
                    "feeder pair must actively churn storage during 200t soak (epoch delta=" + (epochAfter - epochBefore[0]) + ")");

            int maxDelta = 0;
            int totalDelta = 0;
            for (int i = 0; i < fullTargetBuses.size(); i++) {
                int delta = fullTargetBuses.get(i).operations - opsBefore[i];
                totalDelta += delta;
                if (delta > maxDelta) {
                    maxDelta = delta;
                }
            }
            helper.assertTrue(maxDelta <= 6,
                    "full-target export buses must not wake on unrelated storage traffic: maxDelta=" + maxDelta
                            + ", totalDelta=" + totalDelta);
            helper.assertTrue(noCapBus.currentPeriod() >= 160,
                    "no-cap bus must back off toward MAX_IDLE_TICKS=200 (period=" + noCapBus.currentPeriod() + ")");
            helper.assertTrue(offlineBus.currentPeriod() >= 160,
                    "offline bus must back off toward MAX_IDLE_TICKS=200 (period=" + offlineBus.currentPeriod() + ")");
            helper.succeed();
        });
    }

    /**
     * Verifies an Export Bus sleeping on SLEEP_TARGET_FULL recovers cleanly across all 3 real triggers:
     * (a) vanilla Hopper pulls from the full barrel (no neighbor block change to the bus) -> exports within <= 50t;
     * (b) full barrel replaced by a fresh empty chest -> wakes promptly (<= 20t via nudge/TargetCaps) and exports;
     * (c) simulated BE/chunk reload (save + fresh BE load) -> exports immediately without getting stuck asleep.
     */
    public static void busWakeRecovery(GameTestHelper helper) {
        buildArray(helper, 0, 0);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = helper.getBlockEntity(BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));

        // Trigger (a): busA -> barrelA (slot 0 has 1 stone, rest full) above a locked vanilla Hopper
        BlockPos busAPos = new BlockPos(3, 2, 4);
        BlockPos barrelAPos = new BlockPos(2, 2, 4);
        BlockPos hopperPos = new BlockPos(2, 1, 4);
        BlockPos lockPos = new BlockPos(1, 1, 4);
        put(helper, new BlockPos(3, 1, 4), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(busAPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(barrelAPos, Blocks.BARREL.defaultBlockState());
        helper.setBlock(hopperPos, Blocks.HOPPER.defaultBlockState());
        helper.setBlock(lockPos, Blocks.REDSTONE_BLOCK.defaultBlockState());
        fillBarrel(helper.getBlockEntity(barrelAPos, BarrelBlockEntity.class), 1);
        BusBlockEntity busA = helper.getBlockEntity(busAPos, BusBlockEntity.class);
        busA.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Trigger (b): busB -> full barrelB, later replaced by an empty chest
        BlockPos busBPos = new BlockPos(3, 2, 6);
        BlockPos barrelBPos = new BlockPos(2, 2, 6);
        put(helper, new BlockPos(3, 1, 6), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(busBPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(barrelBPos, Blocks.BARREL.defaultBlockState());
        fillBarrel(helper.getBlockEntity(barrelBPos, BarrelBlockEntity.class), 64);
        BusBlockEntity busB = helper.getBlockEntity(busBPos, BusBlockEntity.class);
        busB.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Trigger (c): busC -> full barrelC, later simulated BE/chunk reload with empty barrel
        BlockPos busCPos = new BlockPos(6, 2, 3);
        BlockPos barrelCPos = new BlockPos(6, 2, 2);
        put(helper, new BlockPos(6, 1, 3), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(busCPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(barrelCPos, Blocks.BARREL.defaultBlockState());
        fillBarrel(helper.getBlockEntity(barrelCPos, BarrelBlockEntity.class), 64);
        BusBlockEntity busC = helper.getBlockEntity(busCPos, BusBlockEntity.class);
        busC.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        helper.runAfterDelay(2, () -> {
            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.COBBLESTONE, 512), false);
        });

        // After 100t all 3 buses have entered SLEEP_TARGET_FULL; fire all 3 recovery triggers
        helper.runAfterDelay(100, () -> {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(busA.idle() && busB.idle() && busC.idle(),
                    "all 3 full-target export buses must be sleeping before recovery triggers");
            helper.assertTrue(countItem(helper.getBlockEntity(barrelAPos, BarrelBlockEntity.class), Items.COBBLESTONE) == 0
                            && countItem(helper.getBlockEntity(barrelBPos, BarrelBlockEntity.class), Items.COBBLESTONE) == 0
                            && countItem(helper.getBlockEntity(barrelCPos, BarrelBlockEntity.class), Items.COBBLESTONE) == 0,
                    "no cobblestone may be exported while barrels are full");

            // (a) Unlock hopper beneath barrelA (zero neighbor block change on busA)
            helper.setBlock(lockPos, Blocks.AIR.defaultBlockState());

            // (b) Replace barrelB with a fresh empty chest
            helper.setBlock(barrelBPos, Blocks.CHEST.defaultBlockState());

            // (c) Simulate BE/chunk reload: save sleeping busC, replace target with empty barrel, reload fresh busC
            CompoundTag savedC = busC.saveWithFullMetadata(level.registryAccess());
            helper.setBlock(busCPos, Blocks.AIR.defaultBlockState());
            helper.setBlock(barrelCPos, Blocks.AIR.defaultBlockState());
            helper.setBlock(barrelCPos, Blocks.BARREL.defaultBlockState());
            helper.setBlock(busCPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.NORTH));
            BusBlockEntity reloadedC = helper.getBlockEntity(busCPos, BusBlockEntity.class);
            reloadedC.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), savedC));
            helper.assertTrue(!reloadedC.idle(), "reloaded busC must not be stuck asleep");
        });

        // (b) and (c) must recover promptly within <= 20 ticks
        helper.runAfterDelay(120, () -> {
            int inChestB = countItem(helper.getBlockEntity(barrelBPos, ChestBlockEntity.class), Items.COBBLESTONE);
            helper.assertTrue(inChestB > 0, "(b) busB must wake promptly (<=20t) and export into replacement chest, got " + inChestB);
            int inBarrelC = countItem(helper.getBlockEntity(barrelCPos, BarrelBlockEntity.class), Items.COBBLESTONE);
            helper.assertTrue(inBarrelC > 0, "(c) reloaded busC must export immediately (<=20t) into barrelC, got " + inBarrelC);
        });

        // (a) must recover within <= 50 ticks (2.5s) after the hopper pulls space out of barrelA
        helper.runAfterDelay(150, () -> {
            int inBarrelA = countItem(helper.getBlockEntity(barrelAPos, BarrelBlockEntity.class), Items.COBBLESTONE);
            int inHopperA = countItem(helper.getBlockEntity(hopperPos, HopperBlockEntity.class), Items.COBBLESTONE);
            helper.assertTrue(inBarrelA + inHopperA > 0,
                    "(a) busA must wake within <=50t after vanilla hopper drains full barrel (barrel="
                            + inBarrelA + ", hopper=" + inHopperA + ")");
            helper.succeed();
        });
    }

    private static void fillBarrel(BarrelBlockEntity barrel, int slot0Count) {
        barrel.setItem(0, new ItemStack(Items.STONE, slot0Count));
        for (int s = 1; s < barrel.getContainerSize(); s++) {
            barrel.setItem(s, new ItemStack(Items.STONE, 64));
        }
    }

    private static int countItem(Container container, Item item) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack st = container.getItem(i);
            if (st.is(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    private static void denseLine(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1) {
        int minX = Math.min(x0, x1), maxX = Math.max(x0, x1);
        int minY = Math.min(y0, y1), maxY = Math.max(y0, y1);
        int minZ = Math.min(z0, z1), maxZ = Math.max(z0, z1);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    put(helper, new BlockPos(x, y, z), ModBlocks.DENSE_FROST_PIPE.get());
                }
            }
        }
    }
}
