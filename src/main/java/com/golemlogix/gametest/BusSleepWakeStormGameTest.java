package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.BusBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.FormationBusBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.GolemNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
 * per bus over 200 ticks at MAX_IDLE_TARGET_FULL_TICKS=40), and offline/no-cap buses back off to MAX_IDLE_TICKS.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BusSleepWakeStormGameTest {
    private BusSleepWakeStormGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void busSleepWakeStorm(GameTestHelper helper) {
        // 8 Quantum Channel Expanders provide ample channels for 100+ active buses
        buildArray(helper, 0, 8);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = (CopperDriveBayBlockEntity) helper.getBlockEntity(BAY);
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
                    BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getBlockEntity(barrelPos);
                    for (int s = 0; s < barrel.getContainerSize(); s++) {
                        barrel.setItem(s, new ItemStack(Items.STONE, 64));
                    }
                    BusBlockEntity bus = (BusBlockEntity) helper.getBlockEntity(busPos);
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
        BusBlockEntity noCapBus = (BusBlockEntity) helper.getBlockEntity(noCapPos);
        noCapBus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Extra disconnected offline bus (SLEEP_OFFLINE) at (5, 14, 5)
        BlockPos offlinePos = new BlockPos(5, 14, 5);
        helper.setBlock(offlinePos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.UP));
        BusBlockEntity offlineBus = (BusBlockEntity) helper.getBlockEntity(offlinePos);
        offlineBus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));

        // Active feeder Import/Export pair cycling cobblestone every ~5t through a chest at (5, 1, 2)
        BlockPos feederChestPos = new BlockPos(5, 1, 2);
        BlockPos feederExpPos = new BlockPos(5, 1, 3);
        BlockPos feederImpPos = new BlockPos(4, 1, 2);
        put(helper, new BlockPos(3, 1, 2), ModBlocks.DENSE_FROST_PIPE.get());
        helper.setBlock(feederChestPos, Blocks.CHEST.defaultBlockState());
        helper.setBlock(feederExpPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH));
        helper.setBlock(feederImpPos, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.EAST));
        BusBlockEntity feederExp = (BusBlockEntity) helper.getBlockEntity(feederExpPos);
        feederExp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        BusBlockEntity feederImp = (BusBlockEntity) helper.getBlockEntity(feederImpPos);
        feederImp.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        ChestBlockEntity feederChest = (ChestBlockEntity) helper.getBlockEntity(feederChestPos);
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
     * Verifies upper sleep caps (<= 200 ticks) and that an Export Bus sleeping on SLEEP_TARGET_FULL recovers across:
     * (a) external vanilla Hopper pulling items out of the full barrel (<= 50 ticks),
     * (b) target block replaced by a fresh empty chest (<= 20 ticks via nudge/TargetCaps), and
     * (c) simulated BE/chunk reload (immediate export without neighbor nudge).
     */
    @GameTest(template = "empty", timeoutTicks = 420)
    public static void busWakeRecovery(GameTestHelper helper) {
        helper.assertTrue(BusBlockEntity.MAX_IDLE_TICKS <= 200,
                "BusBlockEntity upper sleep cap must be <= 200 ticks");
        helper.assertTrue(InterfaceBlockEntity.SATISFIED_TICKS <= 200 && InterfaceBlockEntity.MAX_IDLE_TICKS <= 200,
                "InterfaceBlockEntity upper sleep caps must be <= 200 ticks");
        helper.assertTrue(FormationBusBlockEntity.MAX_IDLE_TICKS <= 200,
                "FormationBusBlockEntity upper sleep cap must be <= 200 ticks");

        buildArray(helper, 0, 2);
        powered(helper);
        putBay(helper, BAY);
        CopperDriveBayBlockEntity bay = (CopperDriveBayBlockEntity) helper.getBlockEntity(BAY);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_256K.get()));

        // Wire SW corner bushing (4,1,6) -> (3,1..3,6) -> (3,3,6..8) so barrels sit at y=3 with room below for a hopper
        denseLine(helper, 3, 1, 6, 3, 3, 6);
        denseLine(helper, 3, 3, 7, 3, 3, 8);

        BlockPos busAPos = new BlockPos(2, 3, 6);
        BlockPos barrelAPos = new BlockPos(1, 3, 6);
        BlockPos hopperAPos = new BlockPos(1, 2, 6);

        BlockPos busBPos = new BlockPos(2, 3, 7);
        BlockPos barrelBPos = new BlockPos(1, 3, 7);

        BlockPos busCPos = new BlockPos(2, 3, 8);
        BlockPos barrelCPos = new BlockPos(1, 3, 8);

        BusBlockEntity busA = placeExportFacingWest(helper, busAPos, barrelAPos, 1);
        BusBlockEntity busB = placeExportFacingWest(helper, busBPos, barrelBPos, 64);
        BusBlockEntity busC = placeExportFacingWest(helper, busCPos, barrelCPos, 64);

        helper.runAfterDelay(2, () -> {
            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), helper.absolutePos(BAY));
            net.insertItem(new ItemStack(Items.COBBLESTONE, 512), false);
        });

        // Warm up 140t so all 3 buses enter deep SLEEP_TARGET_FULL backoff
        helper.runAfterDelay(140, () -> {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(busA.idle() && busB.idle() && busC.idle(),
                    "all 3 export buses must be sleeping on SLEEP_TARGET_FULL before recovery triggers");

            // (a) Place external vanilla Hopper underneath Barrel A (diagonal to Bus A -> pulls 1 stone to open slot 0)
            helper.setBlock(hopperAPos, Blocks.HOPPER.defaultBlockState());

            // (b) Replace Barrel B with a fresh empty Chest
            helper.setBlock(barrelBPos, Blocks.CHEST.defaultBlockState());

            // (c) Clear slot 0 of Barrel C, then simulate BE/chunk reload of Bus C (fresh BE never receives prior nudge)
            BarrelBlockEntity barrelC = (BarrelBlockEntity) helper.getBlockEntity(barrelCPos);
            barrelC.setItem(0, ItemStack.EMPTY);
            CompoundTag savedC = busC.saveWithoutMetadata(level.registryAccess());
            BlockPos absBusC = helper.absolutePos(busCPos);
            BusBlockEntity reloadedC = new BusBlockEntity(absBusC, level.getBlockState(absBusC));
            reloadedC.loadWithComponents(savedC, level.registryAccess());
            level.setBlockEntity(reloadedC);
            helper.assertTrue(!reloadedC.idle(), "reloaded bus BE must start awake (transient sleep state not persisted)");
        });

        // Verify triggers (b) and (c) recover promptly within <= 20 ticks
        helper.runAfterDelay(160, () -> {
            ChestBlockEntity chestB = (ChestBlockEntity) helper.getBlockEntity(barrelBPos);
            int exportedB = countCobble(chestB);
            helper.assertTrue(exportedB > 0,
                    "trigger (b): target replaced by empty chest must wake bus within <= 20 ticks (exported=" + exportedB + ")");

            BarrelBlockEntity barrelC = (BarrelBlockEntity) helper.getBlockEntity(barrelCPos);
            int exportedC = countCobble(barrelC);
            helper.assertTrue(exportedC > 0,
                    "trigger (c): simulated BE/chunk reload must export immediately (exported=" + exportedC + ")");
        });

        // Verify trigger (a) recovers within <= 50 ticks after hopper frees space in Barrel A
        helper.runAfterDelay(190, () -> {
            BarrelBlockEntity barrelA = (BarrelBlockEntity) helper.getBlockEntity(barrelAPos);
            HopperBlockEntity hopperA = (HopperBlockEntity) helper.getBlockEntity(hopperAPos);
            int exportedA = countCobble(barrelA) + countCobble(hopperA);
            helper.assertTrue(exportedA > 0,
                    "trigger (a): external vanilla hopper pulling from full barrel must wake bus within <= 50 ticks (exported=" + exportedA + ")");
            helper.succeed();
        });
    }

    private static BusBlockEntity placeExportFacingWest(GameTestHelper helper, BlockPos busPos, BlockPos barrelPos, int slot0StoneCount) {
        helper.setBlock(busPos, ModBlocks.INJECTOR_EXPORT_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST));
        helper.setBlock(barrelPos, Blocks.BARREL.defaultBlockState());
        BarrelBlockEntity barrel = (BarrelBlockEntity) helper.getBlockEntity(barrelPos);
        barrel.setItem(0, new ItemStack(Items.STONE, slot0StoneCount));
        for (int s = 1; s < barrel.getContainerSize(); s++) {
            barrel.setItem(s, new ItemStack(Items.STONE, 64));
        }
        BusBlockEntity bus = (BusBlockEntity) helper.getBlockEntity(busPos);
        bus.getFilters().setItem(0, new ItemStack(Items.COBBLESTONE));
        return bus;
    }

    private static int countCobble(Container c) {
        if (c == null) {
            return 0;
        }
        int total = 0;
        for (int s = 0; s < c.getContainerSize(); s++) {
            ItemStack st = c.getItem(s);
            if (st.is(Items.COBBLESTONE)) {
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
