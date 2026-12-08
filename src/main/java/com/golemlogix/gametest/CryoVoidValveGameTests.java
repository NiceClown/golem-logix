package com.golemlogix.gametest;

import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.CryoVoidValveMenu;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * GameTests for Feature 1: Cryo-Void Relief Valve, 54-slot cassette partitioning,
 * strict whitelist-only overflow voiding, valve detach safety, and workbench menu actions.
 */
public final class CryoVoidValveGameTests {
    private CryoVoidValveGameTests() {
    }

    /** Builds an online starter tower (Atlas Core + 2 conduits + Cable Bushing + Creative Source Jar) at (4,2..5,4). */
    private static BlockPos buildCoreAndBushing(GameTestHelper helper) {
        BlockPos bushing = new BlockPos(4, 2, 4);
        helper.setBlock(bushing, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(bushing.above(1), ModBlocks.ATLAS_CONDUIT.get());
        helper.setBlock(bushing.above(2), ModBlocks.ATLAS_CONDUIT.get());
        helper.setBlock(bushing.above(3), ModBlocks.ATLAS_CORE.get());
        helper.setBlock(bushing.above(3).north(), ModBlocks.CREATIVE_SOURCE_JAR.get());
        return bushing;
    }

    private static List<ItemStack> emptyFilters54() {
        return new ArrayList<>(Collections.nCopies(DiskPartitionData.SLOTS, ItemStack.EMPTY));
    }

    private static void placeAttachedValve(GameTestHelper helper, BlockPos valveRelPos, Direction facingOutward) {
        BlockState state = ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                .setValue(CryoVoidValveBlock.FACING, facingOutward)
                .setValue(CryoVoidValveBlock.ATTACHED, true);
        helper.setBlock(valveRelPos, state);
    }

    /** 54-slot item & fluid disk partitioning: whitelisted accepted, non-whitelisted rejected, fuzzy & tag respected. */
    public static void itemAndFluidPartition54Slots(GameTestHelper helper) {
        // 1. Item disk with slot 0 = Cobblestone and slot 53 (last slot of 9x6!) = Oak Planks (#minecraft:planks)
        ItemStack itemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        List<ItemStack> filters = emptyFilters54();
        filters.set(0, new ItemStack(Items.COBBLESTONE));
        filters.set(53, Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS));
        DiskStorage.setPartition(itemDisk, new DiskPartitionData(filters, 0L, false));

        helper.assertTrue(DiskStorage.allowsItem(itemDisk, ItemKey.of(new ItemStack(Items.COBBLESTONE))),
                "slot 0 cobblestone must be allowed");
        helper.assertTrue(DiskStorage.allowsItem(itemDisk, ItemKey.of(new ItemStack(Items.OAK_PLANKS))),
                "slot 53 oak planks must be allowed");
        helper.assertTrue(!DiskStorage.allowsItem(itemDisk, ItemKey.of(new ItemStack(Items.DIRT))),
                "non-whitelisted dirt must be rejected");
        helper.assertTrue(!DiskStorage.allowsItem(itemDisk, ItemKey.of(new ItemStack(Items.BIRCH_PLANKS))),
                "fuzzy=false must reject birch planks even with FUZZY_TAG on slot 53");
        helper.assertTrue(!DiskStorage.allowsItem(itemDisk, ItemKey.of(FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000)))),
                "item disk must reject fluid ghosts");

        helper.assertTrue(DiskStorage.insertItem(itemDisk, new ItemStack(Items.COBBLESTONE, 32), false) == 32,
                "insert whitelisted cobblestone must succeed");
        helper.assertTrue(DiskStorage.insertItem(itemDisk, new ItemStack(Items.DIRT, 16), false) == 0,
                "insert non-whitelisted dirt must be rejected");
        helper.assertTrue(DiskStorage.insertItem(itemDisk, new ItemStack(Items.DIRT, 16), true) == 0,
                "simulated insert of non-whitelisted dirt must return 0");

        // Enable fuzzy mode: birch planks match #minecraft:planks and renamed cobblestone matches cobblestone
        DiskStorage.setPartition(itemDisk, new DiskPartitionData(filters, 0L, true));
        helper.assertTrue(DiskStorage.allowsItem(itemDisk, ItemKey.of(new ItemStack(Items.BIRCH_PLANKS))),
                "fuzzy=true must allow birch planks via #minecraft:planks");
        ItemStack renamedCobble = new ItemStack(Items.COBBLESTONE, 4);
        renamedCobble.set(DataComponents.CUSTOM_NAME, Component.literal("Special Cobble"));
        helper.assertTrue(DiskStorage.insertItem(itemDisk, renamedCobble, false) == 4,
                "fuzzy=true must accept renamed cobblestone");

        // 2. Fluid disk with slot 0 = Water, slot 53 = Lava
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        List<ItemStack> fluidFilters = emptyFilters54();
        fluidFilters.set(0, FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000)));
        fluidFilters.set(53, FluidGhostItem.of(new FluidStack(Fluids.LAVA, 1000)));
        DiskStorage.setPartition(fluidDisk, new DiskPartitionData(fluidFilters, 0L, false));

        helper.assertTrue(DiskStorage.allowsFluid(fluidDisk, new FluidStack(Fluids.WATER, 500)),
                "slot 0 water must be allowed");
        helper.assertTrue(DiskStorage.allowsFluid(fluidDisk, new FluidStack(Fluids.LAVA, 500)),
                "slot 53 lava must be allowed");
        helper.assertTrue(DiskStorage.insertFluid(fluidDisk, new FluidStack(Fluids.WATER, 1000), false) == 1000,
                "whitelisted water insert must succeed");
        helper.assertTrue(DiskStorage.insertFluid(fluidDisk, new FluidStack(Fluids.LAVA, 1500), false) == 1500,
                "whitelisted lava insert must succeed");

        // Single-fluid partition rejects other fluids
        ItemStack waterOnly = new ItemStack(ModItems.FLUID_DISK_1K.get());
        DiskStorage.setPartition(waterOnly, new DiskPartitionData(
                List.of(FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000))), 0L, false));
        helper.assertTrue(!DiskStorage.allowsFluid(waterOnly, new FluidStack(Fluids.LAVA, 100)),
                "water-only fluid disk must reject lava");
        helper.assertTrue(DiskStorage.insertFluid(waterOnly, new FluidStack(Fluids.LAVA, 100), false) == 0,
                "insert lava into water-only fluid disk must return 0");

        helper.succeed();
    }

    /**
     * High-priority partitioned disk with void mark + side-attached CryoVoidValveBlock absorbs up to capacity
     * and voids excess WITHOUT spilling onto lower-priority or same-cabinet unpartitioned disks (items & fluids).
     */
    public static void strictVoidOverflowNoSpill(GameTestHelper helper) {
        BlockPos bushing = buildCoreAndBushing(helper);
        // Cabinet A (priority +10) on east side of bushing, facing SOUTH -> parts at (5,2,4), (6,2,4), (5,3,4), (6,3,4)
        BlockPos bayAPos = new BlockPos(5, 2, 4);
        CopperDriveBayBlock.place(helper.getLevel(), helper.absolutePos(bayAPos), Direction.SOUTH);
        // Cabinet B (priority 0) on west side of bushing -> parts at (2,2,4), (3,2,4), (2,3,4), (3,3,4)
        BlockPos bayBPos = new BlockPos(2, 2, 4);
        CopperDriveBayBlock.place(helper.getLevel(), helper.absolutePos(bayBPos), Direction.SOUTH);

        // Attach Cryo-Void Relief Valve to the east side face of Cabinet A's BOTTOM_RIGHT part (6,2,4) -> valve at (7,2,4) facing EAST
        BlockPos valvePos = new BlockPos(7, 2, 4);
        placeAttachedValve(helper, valvePos, Direction.EAST);

        CopperDriveBayBlockEntity bayA = helper.getBlockEntity(bayAPos, CopperDriveBayBlockEntity.class);
        CopperDriveBayBlockEntity bayB = helper.getBlockEntity(bayBPos, CopperDriveBayBlockEntity.class);
        bayA.setPriority(10);
        bayB.setPriority(0);

        // Slot 0 of Cabinet A: 1k Cobblestone disk (Void = ON)
        ItemStack cobbleDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(cobbleDisk, new DiskPartitionData(List.of(new ItemStack(Items.COBBLESTONE)), 1L, false));
        // Slot 1 of Cabinet A: 1k unpartitioned general disk (must NOT receive cobble overflow!)
        ItemStack generalA = new ItemStack(ModItems.COPPER_DISK_1K.get());
        // Slot 2 of Cabinet A: 1k Water fluid disk (Void = ON)
        ItemStack waterDisk = new ItemStack(ModItems.FLUID_DISK_1K.get());
        DiskStorage.setPartition(waterDisk, new DiskPartitionData(
                List.of(FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000))), 1L, false));

        bayA.getContainer().setItem(0, cobbleDisk);
        bayA.getContainer().setItem(1, generalA);
        bayA.getContainer().setItem(2, waterDisk);

        // Cabinet B: unpartitioned item & fluid disks (must NOT receive overflow!)
        ItemStack generalB = new ItemStack(ModItems.COPPER_DISK_1K.get());
        ItemStack fluidB = new ItemStack(ModItems.FLUID_DISK_1K.get());
        bayB.getContainer().setItem(0, generalB);
        bayB.getContainer().setItem(1, fluidB);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(bushing));
            // Verify valve consumes 0 network channels (only 2 cabinets = 2 channels used)
            helper.assertTrue(net.channelsUsed() == 2,
                    "valve must consume 0 channels; expected 2 (two cabinets), got " + net.channelsUsed());
            helper.assertTrue(bayA.attachedVoidValve() != null, "bayA must discover its side-attached valve");
            helper.assertTrue(bayB.attachedVoidValve() == null, "bayB must have no valve");

            // Insert 1,500 Cobblestone -> 1,000 stored on cobbleDisk, 500 voided, 0 on generalA, 0 on generalB
            ItemKey cobbleKey = ItemKey.of(new ItemStack(Items.COBBLESTONE));
            ItemStack simRest = net.insertItem(new ItemStack(Items.COBBLESTONE, 1500), true);
            helper.assertTrue(simRest.isEmpty(), "simulated cobble insert with void valve must accept all");

            ItemStack rest = net.insertItem(new ItemStack(Items.COBBLESTONE, 1500), false);
            helper.assertTrue(rest.isEmpty(), "live cobble insert must absorb 1000 and void 500, leftover: " + rest);
            helper.assertTrue(DiskStorage.itemCount(cobbleDisk, cobbleKey) == 1000,
                    "cobbleDisk must be full at 1000, got " + DiskStorage.itemCount(cobbleDisk, cobbleKey));
            helper.assertTrue(DiskStorage.storedItems(generalA) == 0,
                    "same-cabinet unpartitioned disk must stay empty, got " + DiskStorage.storedItems(generalA));
            helper.assertTrue(DiskStorage.storedItems(generalB) == 0,
                    "lower-priority unpartitioned disk must stay empty, got " + DiskStorage.storedItems(generalB));
            helper.assertTrue(helper.getBlockState(valvePos).getValue(GolemProperties.ACTIVE),
                    "valve must glow ACTIVE after voiding");

            // Non-whitelisted Diamonds must route cleanly to unpartitioned generalA (never voided!)
            ItemKey diamondKey = ItemKey.of(new ItemStack(Items.DIAMOND));
            ItemStack dRest = net.insertItem(new ItemStack(Items.DIAMOND, 25), false);
            helper.assertTrue(dRest.isEmpty(), "diamonds must be accepted");
            helper.assertTrue(DiskStorage.itemCount(generalA, diamondKey) == 25,
                    "diamonds must go to generalA, got " + DiskStorage.itemCount(generalA, diamondKey));

            // Fluid void overflow: insert 2,500 mB Water -> 1,000 stored on waterDisk, 1,500 voided, 0 on fluidB
            int simWater = net.insertFluid(new FluidStack(Fluids.WATER, 2500), true);
            helper.assertTrue(simWater == 2500, "simulated water insert with void valve must accept all 2500 mB, got " + simWater);
            int movedWater = net.insertFluid(new FluidStack(Fluids.WATER, 2500), false);
            helper.assertTrue(movedWater == 2500, "live water insert must accept 1000 + void 1500, got " + movedWater);
            helper.assertTrue(DiskStorage.fluidCount(waterDisk, new FluidStack(Fluids.WATER, 1)) == 1000L,
                    "waterDisk must hold 1000 mB");
            helper.assertTrue(DiskStorage.storedItems(fluidB) == 0L,
                    "lower-priority fluidB must stay at 0 mB, got " + DiskStorage.storedItems(fluidB));

            helper.succeed();
        });
    }

    /**
     * Removing the CryoVoidValveBlock immediately stops voiding (zero silent data loss), and
     * unconfigured disks or non-void whitelist slots NEVER void overflow even with a valve attached.
     */
    public static void detachStopsVoidingAndUnmarkedNeverVoids(GameTestHelper helper) {
        BlockPos bushing = buildCoreAndBushing(helper);
        BlockPos bayPos = new BlockPos(5, 2, 4);
        CopperDriveBayBlock.place(helper.getLevel(), helper.absolutePos(bayPos), Direction.SOUTH);
        BlockPos valvePos = new BlockPos(7, 2, 4);
        placeAttachedValve(helper, valvePos, Direction.EAST);

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(bayPos, CopperDriveBayBlockEntity.class);
        // Slot 0: 1k disk partitioned with Cobble (Void = ON) and Iron (Void = OFF)
        ItemStack partDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(partDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT)),
                1L, // ONLY bit 0 (Cobblestone) has void ON; bit 1 (Iron) has void OFF!
                false));
        bay.getContainer().setItem(0, partDisk);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(bushing));

            // Fill disk to 1000 with Iron (Void = OFF) -> excess 50 Iron must NOT be voided even while valve is attached!
            ItemStack ironRest = net.insertItem(new ItemStack(Items.IRON_INGOT, 1050), false);
            helper.assertTrue(ironRest.getCount() == 50,
                    "whitelisted Iron with Void=OFF must NEVER void; expected 50 leftover, got " + ironRest.getCount());

            // Now Cobblestone (Void = ON) while valve IS attached -> excess 40 Cobblestone IS voided!
            ItemStack cobbleVoided = net.insertItem(new ItemStack(Items.COBBLESTONE, 40), false);
            helper.assertTrue(cobbleVoided.isEmpty(), "whitelisted Cobble with Void=ON + valve must void overflow");

            // Non-whitelisted Gold while valve IS attached -> rejected, NEVER voided!
            ItemStack goldRest = net.insertItem(new ItemStack(Items.GOLD_INGOT, 10), false);
            helper.assertTrue(goldRest.getCount() == 10,
                    "non-whitelisted Gold must NEVER void; expected 10 leftover, got " + goldRest.getCount());

            // Remove the valve block from the cabinet side -> voiding MUST stop immediately!
            helper.setBlock(valvePos, Blocks.AIR);
            helper.assertTrue(bay.attachedVoidValve() == null, "removing valve must clear bay.attachedVoidValve()");

            ItemStack cobbleNoValveSim = net.insertItem(new ItemStack(Items.COBBLESTONE, 40), true);
            helper.assertTrue(cobbleNoValveSim.getCount() == 40,
                    "without valve, simulated cobble overflow must NOT report accepted, got " + cobbleNoValveSim.getCount());

            ItemStack cobbleNoValve = net.insertItem(new ItemStack(Items.COBBLESTONE, 40), false);
            helper.assertTrue(cobbleNoValve.getCount() == 40,
                    "without valve, excess cobble must NOT be voided; expected 40 leftover, got " + cobbleNoValve.getCount());

            // Also verify an unpartitioned full disk with a valve attached NEVER voids anything
            placeAttachedValve(helper, valvePos, Direction.EAST);
            ItemStack unpartDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
            bay.getContainer().setItem(0, unpartDisk);
            ItemStack unpartRest = net.insertItem(new ItemStack(Items.STONE, 1020), false);
            helper.assertTrue(unpartRest.getCount() == 20,
                    "unpartitioned disk must NEVER void overflow even with valve attached; expected 20 leftover, got "
                            + unpartRest.getCount());

            helper.succeed();
        });
    }

    /** Standalone vs attached workbench menu: From Disk, Void Toggle, Toggle Void All, Fuzzy, JEI setGhost, Clear. */
    public static void valveMenuActionsAndStandaloneBench(GameTestHelper helper) {
        BlockPos valvePos = new BlockPos(3, 2, 3);
        helper.setBlock(valvePos, ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                .setValue(CryoVoidValveBlock.FACING, Direction.NORTH)
                .setValue(CryoVoidValveBlock.ATTACHED, false));

        CryoVoidValveBlockEntity valveBe = helper.getBlockEntity(valvePos, CryoVoidValveBlockEntity.class);
        helper.assertTrue(!valveBe.isAttachedToCabinet(), "standalone valve must report not attached");

        // Pre-fill a 1k item disk with Iron, Gold, Emerald
        ItemStack itemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.insertItem(itemDisk, new ItemStack(Items.IRON_INGOT, 10), false);
        DiskStorage.insertItem(itemDisk, new ItemStack(Items.GOLD_INGOT, 5), false);
        DiskStorage.insertItem(itemDisk, new ItemStack(Items.EMERALD, 3), false);
        valveBe.getDiskSlot().setItem(0, itemDisk);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CryoVoidValveMenu menu = new CryoVoidValveMenu(1, player.getInventory(), valveBe);
        helper.assertTrue(!menu.isAttached(), "standalone menu must report attached=false");
        helper.assertTrue(menu.isItemDisk(), "menu must detect item disk");

        // 1. From Disk populates slots 0..2
        helper.assertTrue(menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_FROM_DISK), "From Disk must succeed");
        helper.assertTrue(menu.filledCount() == 3, "From Disk must load 3 item types, got " + menu.filledCount());
        DiskPartitionData part = DiskStorage.partition(valveBe.getDiskSlot().getItem(0));
        helper.assertTrue(part != null && part.filterCount() == 3 && part.voidCount() == 0,
                "disk component must immediately persist 3 filters and 0 voids");

        // 2. Empty-hand right-click on first ghost slot toggles Void Overflow ON
        menu.clicked(CryoVoidValveMenu.FILTER_START, 1, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.isVoidSlot(0), "right-click on slot 0 must turn void ON");
        helper.assertTrue(DiskStorage.partition(valveBe.getDiskSlot().getItem(0)).voidCount() == 1,
                "disk component must persist void bit 0");

        // 3. Toggle Void All marks all 3 filled slots, second press clears all 3
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_TOGGLE_VOID_ALL);
        helper.assertTrue(menu.allFilledVoid() && menu.voidCount() == 3, "Toggle Void All must mark all 3 slots");
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_TOGGLE_VOID_ALL);
        helper.assertTrue(!menu.allFilledVoid() && menu.voidCount() == 0, "second Toggle Void All must clear all void bits");

        // 4. Fuzzy toggle + JEI setGhost into slot 53 (last slot)
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_FUZZY);
        helper.assertTrue(menu.isFuzzy(), "Fuzzy toggle must enable fuzzy mode");
        menu.setGhost(player, CryoVoidValveMenu.FILTER_START + 53, new ItemStack(Items.DIAMOND));
        helper.assertTrue(menu.filledCount() == 4, "JEI setGhost in slot 53 must make 4 filled slots");
        helper.assertTrue(DiskStorage.allowsItem(valveBe.getDiskSlot().getItem(0), ItemKey.of(new ItemStack(Items.DIAMOND))),
                "slot 53 JEI item must be saved onto disk partition");

        // 5. Empty-hand left-click clears slot 53
        menu.clicked(CryoVoidValveMenu.FILTER_START + 53, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.filledCount() == 3, "empty-hand left-click must clear slot 53");

        // 6. Clear button resets everything and removes DISK_PARTITION component
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_CLEAR);
        helper.assertTrue(menu.filledCount() == 0 && !menu.isFuzzy() && menu.voidCount() == 0,
                "Clear must reset filters, voidMask, and fuzzy");
        helper.assertTrue(valveBe.getDiskSlot().getItem(0).get(ModDataComponents.DISK_PARTITION.get()) == null,
                "Clear must remove DISK_PARTITION component cleanly");

        // 7. Swap to a pre-filled Fluid Disk and test From Disk + Toggle Void All + Clear
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        DiskStorage.insertFluid(fluidDisk, new FluidStack(Fluids.WATER, 1000), false);
        DiskStorage.insertFluid(fluidDisk, new FluidStack(Fluids.LAVA, 1000), false);
        valveBe.getDiskSlot().setItem(0, fluidDisk);
        helper.assertTrue(menu.isFluidDisk(), "menu must switch to fluid disk mode");

        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_FROM_DISK);
        helper.assertTrue(menu.filledCount() == 2, "From Disk on fluid disk must populate 2 fluid ghosts");
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_TOGGLE_VOID_ALL);
        helper.assertTrue(DiskStorage.voidsOverflowFluid(valveBe.getDiskSlot().getItem(0), new FluidStack(Fluids.WATER, 1)),
                "water must be marked for void overflow");
        helper.assertTrue(DiskStorage.voidsOverflowFluid(valveBe.getDiskSlot().getItem(0), new FluidStack(Fluids.LAVA, 1)),
                "lava must be marked for void overflow");
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_CLEAR);
        helper.assertTrue(valveBe.getDiskSlot().getItem(0).get(ModDataComponents.DISK_PARTITION.get()) == null,
                "Clear on fluid disk must remove DISK_PARTITION component");

        menu.removed(player);
        helper.succeed();
    }

    /**
     * Equal Distribution quotas on 1k item disk & 4k fluid disk (2 items/fluids, both Void ON):
     * flooding resource 1 caps at 50% capacity, vents excess via valve (zero spill), and leaves full 50% quota for resource 2.
     */
    public static void equalQuotasItemAndFluid(GameTestHelper helper) {
        BlockPos bushing = buildCoreAndBushing(helper);
        BlockPos bayPos = new BlockPos(5, 2, 4);
        CopperDriveBayBlock.place(helper.getLevel(), helper.absolutePos(bayPos), Direction.SOUTH);
        BlockPos valvePos = new BlockPos(7, 2, 4);
        placeAttachedValve(helper, valvePos, Direction.EAST);

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(bayPos, CopperDriveBayBlockEntity.class);
        // Slot 0: 1k item disk, Cobble + Iron, Void ON on both (mask 0b11 = 3L), Equal ON
        ItemStack eqItemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(eqItemDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT)),
                0b11L, false, true, false));
        // Slot 1: 1k unpartitioned general item disk (must receive ZERO overflow from Cobble/Iron!)
        ItemStack generalItemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        // Slot 2: 4k fluid disk, Water + Lava, Void ON on both, Equal ON
        ItemStack eqFluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        DiskStorage.setPartition(eqFluidDisk, new DiskPartitionData(
                List.of(FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000)),
                        FluidGhostItem.of(new FluidStack(Fluids.LAVA, 1000))),
                0b11L, false, true, false));
        // Slot 3: 4k unpartitioned general fluid disk (must receive ZERO overflow from Water/Lava!)
        ItemStack generalFluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());

        bay.getContainer().setItem(0, eqItemDisk);
        bay.getContainer().setItem(1, generalItemDisk);
        bay.getContainer().setItem(2, eqFluidDisk);
        bay.getContainer().setItem(3, generalFluidDisk);

        // Standalone direct DiskStorage simulate vs live test without void valve (Void OFF)
        ItemStack directEqDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(directEqDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT)),
                0L, false, true, false));
        helper.assertTrue(DiskStorage.insertItem(directEqDisk, new ItemStack(Items.COBBLESTONE, 800), true) == 500,
                "direct simulate insert must cap Cobblestone at 500 (50% of 1k)");
        helper.assertTrue(DiskStorage.insertItem(directEqDisk, new ItemStack(Items.COBBLESTONE, 800), false) == 500,
                "direct live insert must cap Cobblestone at 500");
        helper.assertTrue(DiskStorage.insertItem(directEqDisk, new ItemStack(Items.COBBLESTONE, 64), true) == 0,
                "direct simulate after hitting 50% quota must return 0");
        helper.assertTrue(DiskStorage.insertItem(directEqDisk, new ItemStack(Items.IRON_INGOT, 600), true) == 500,
                "direct simulate for Iron must still offer full 500 quota");
        helper.assertTrue(DiskStorage.insertItem(directEqDisk, new ItemStack(Items.IRON_INGOT, 600), false) == 500,
                "direct live insert for Iron must accept full 500 quota");

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(bushing));
            ItemKey cobbleKey = ItemKey.of(new ItemStack(Items.COBBLESTONE));
            ItemKey ironKey = ItemKey.of(new ItemStack(Items.IRON_INGOT));

            // Flood 900 Cobblestone -> 500 stored on eqItemDisk, 400 vented through valve, 0 on generalItemDisk
            helper.assertTrue(net.insertItem(new ItemStack(Items.COBBLESTONE, 900), true).isEmpty(),
                    "simulated Cobble flood with Equal+Void+Valve must accept all");
            ItemStack cobbleRest = net.insertItem(new ItemStack(Items.COBBLESTONE, 900), false);
            helper.assertTrue(cobbleRest.isEmpty(), "live Cobble flood must store 500 and vent 400");
            helper.assertTrue(DiskStorage.itemCount(eqItemDisk, cobbleKey) == 500,
                    "Cobble must be capped at 500 (50%), got " + DiskStorage.itemCount(eqItemDisk, cobbleKey));
            helper.assertTrue(DiskStorage.storedItems(generalItemDisk) == 0,
                    "generalItemDisk must receive 0 Cobble overflow, got " + DiskStorage.storedItems(generalItemDisk));
            helper.assertTrue(helper.getBlockState(valvePos).getValue(GolemProperties.ACTIVE),
                    "valve must glow ACTIVE after venting Cobble quota overflow");

            // Insert 700 Iron Ingot -> 500 stored on eqItemDisk (full 50% quota!), 200 vented, 0 on generalItemDisk
            ItemStack ironRest = net.insertItem(new ItemStack(Items.IRON_INGOT, 700), false);
            helper.assertTrue(ironRest.isEmpty(), "live Iron flood must store 500 and vent 200");
            helper.assertTrue(DiskStorage.itemCount(eqItemDisk, ironKey) == 500,
                    "Iron must receive its full 500 quota, got " + DiskStorage.itemCount(eqItemDisk, ironKey));
            helper.assertTrue(DiskStorage.storedItems(generalItemDisk) == 0,
                    "generalItemDisk must receive 0 Iron overflow");

            // Fluid Equal quotas on 4k disk: 2000 mB Water + 2000 mB Lava
            helper.assertTrue(net.insertFluid(new FluidStack(Fluids.WATER, 3200), true) == 3200,
                    "simulated Water flood with Equal+Void+Valve must accept all 3200 mB");
            int movedWater = net.insertFluid(new FluidStack(Fluids.WATER, 3200), false);
            helper.assertTrue(movedWater == 3200, "live Water flood must store 2000 mB and vent 1200 mB, got " + movedWater);
            helper.assertTrue(DiskStorage.fluidCount(eqFluidDisk, new FluidStack(Fluids.WATER, 1)) == 2000L,
                    "Water must be capped at 2000 mB (50% of 4k)");
            helper.assertTrue(DiskStorage.storedItems(generalFluidDisk) == 0L,
                    "generalFluidDisk must receive 0 mB Water overflow");

            int movedLava = net.insertFluid(new FluidStack(Fluids.LAVA, 2500), false);
            helper.assertTrue(movedLava == 2500, "live Lava flood must store 2000 mB and vent 500 mB, got " + movedLava);
            helper.assertTrue(DiskStorage.fluidCount(eqFluidDisk, new FluidStack(Fluids.LAVA, 1)) == 2000L,
                    "Lava must receive its full 2000 mB quota");
            helper.assertTrue(DiskStorage.storedItems(generalFluidDisk) == 0L,
                    "generalFluidDisk must receive 0 mB Lava overflow");

            helper.succeed();
        });
    }

    /**
     * Equal + Fuzzy / #tag slot quota accounting: variants matching the same fuzzy/tag slot share that single
     * 1/k quota rather than starving other slots.
     */
    public static void equalFuzzyTagQuotas(GameTestHelper helper) {
        ItemStack disk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        // Slot 0 = #minecraft:planks (fuzzy tag), Slot 1 = Cobblestone (fuzzy component match) -> 500 quota each
        ItemStack planksFilter = Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS);
        DiskStorage.setPartition(disk, new DiskPartitionData(
                List.of(planksFilter, new ItemStack(Items.COBBLESTONE)),
                0L, true, true, false));

        // Oak Planks + Birch Planks + Spruce Planks all match slot 0 and share its 500 quota
        helper.assertTrue(DiskStorage.insertItem(disk, new ItemStack(Items.OAK_PLANKS, 300), false) == 300,
                "300 Oak Planks must fit in slot 0 quota");
        helper.assertTrue(DiskStorage.insertItem(disk, new ItemStack(Items.BIRCH_PLANKS, 300), true) == 200,
                "simulate Birch Planks must see only 200 remaining in shared #planks slot quota");
        helper.assertTrue(DiskStorage.insertItem(disk, new ItemStack(Items.BIRCH_PLANKS, 300), false) == 200,
                "live Birch Planks must cap at 200 (300 Oak + 200 Birch = 500)");
        helper.assertTrue(DiskStorage.insertItem(disk, new ItemStack(Items.SPRUCE_PLANKS, 100), false) == 0,
                "Spruce Planks must be blocked once #planks slot reaches 500");

        // Cobblestone + Renamed Cobblestone both match slot 1 (fuzzy=true) and share its 500 quota
        helper.assertTrue(DiskStorage.insertItem(disk, new ItemStack(Items.COBBLESTONE, 350), false) == 350,
                "350 plain Cobblestone must fit in slot 1 quota");
        ItemStack renamedCobble = new ItemStack(Items.COBBLESTONE, 250);
        renamedCobble.set(DataComponents.CUSTOM_NAME, Component.literal("Tagged Cobble"));
        helper.assertTrue(DiskStorage.insertItem(disk, renamedCobble, true) == 150,
                "simulate renamed Cobblestone must see 150 remaining in slot 1 quota");
        helper.assertTrue(DiskStorage.insertItem(disk, renamedCobble, false) == 150,
                "live renamed Cobblestone must cap at 150 (350 + 150 = 500)");
        helper.assertTrue(DiskStorage.storedItems(disk) == 1000L,
                "disk must be completely full at 1000 (500 planks + 500 cobble)");

        helper.succeed();
    }

    /**
     * Blacklist mode: data-level safety invariant, rejects blacklisted items/fluids (including fuzzy+tag),
     * accepts unlisted resources, NEVER voids overflow even with attached valve, same-cabinet Whitelist+Void
     * + Blacklist synergy, and workbench menu Blacklist lock behavior.
     */
    public static void blacklistNoVoidAndSynergy(GameTestHelper helper) {
        // 1. Data-level safety invariant: attempting to construct Blacklist or empty filters with voidMask & equal forces both off
        DiskPartitionData forcedSafe = new DiskPartitionData(
                List.of(new ItemStack(Items.DIRT)), 1L, false, true, true);
        helper.assertTrue(forcedSafe.blacklist(), "blacklist flag must be true");
        helper.assertTrue(forcedSafe.voidMask() == 0L, "blacklist MUST force voidMask=0L");
        helper.assertTrue(!forcedSafe.equal(), "blacklist MUST force equal=false");
        helper.assertTrue(!forcedSafe.voidsItem(new ItemStack(Items.DIRT)), "voidsItem must return false in blacklist mode");
        helper.assertTrue(!forcedSafe.voidsFluid(new FluidStack(Fluids.WATER, 1000)), "voidsFluid must return false in blacklist mode");
        DiskPartitionData emptyForced = new DiskPartitionData(List.of(), ~0L, false, true, false);
        helper.assertTrue(emptyForced.isEmpty() && emptyForced.voidMask() == 0L && !emptyForced.equal() && emptyForced.isDefault(),
                "empty filters MUST force voidMask=0L and equal=false");
        DiskPartitionData emptyBl = new DiskPartitionData(List.of(), ~0L, false, true, true);
        helper.assertTrue(emptyBl.isEmpty() && emptyBl.voidMask() == 0L && !emptyBl.equal() && emptyBl.blacklist() && !emptyBl.isDefault(),
                "empty blacklist MUST preserve blacklist=true while forcing voidMask=0L and equal=false");

        // 2. Same-cabinet Whitelist+Void + Blacklist synergy & Blacklist no-void guarantee
        BlockPos bushing = buildCoreAndBushing(helper);
        BlockPos bayPos = new BlockPos(5, 2, 4);
        CopperDriveBayBlock.place(helper.getLevel(), helper.absolutePos(bayPos), Direction.SOUTH);
        BlockPos valvePos = new BlockPos(7, 2, 4);
        placeAttachedValve(helper, valvePos, Direction.EAST);

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(bayPos, CopperDriveBayBlockEntity.class);
        // Slot 0: 1k Whitelist+Void disk for Cobblestone
        ItemStack wlCobbleDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(wlCobbleDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.COBBLESTONE)), 1L, false, false, false));
        // Slot 1: 1k Blacklist item disk denying Dirt & #minecraft:planks (fuzzy=true)
        ItemStack blItemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(blItemDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.DIRT), Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS)),
                0b11L, true, true, true)); // intentionally pass dirty voidMask & equal to confirm stripped!
        // Slot 2: 1k Blacklist fluid disk denying Lava
        ItemStack blFluidDisk = new ItemStack(ModItems.FLUID_DISK_1K.get());
        DiskStorage.setPartition(blFluidDisk, new DiskPartitionData(
                List.of(FluidGhostItem.of(new FluidStack(Fluids.LAVA, 1000))),
                1L, false, true, true));

        bay.getContainer().setItem(0, wlCobbleDisk);
        bay.getContainer().setItem(1, blItemDisk);
        bay.getContainer().setItem(2, blFluidDisk);

        // 3. Menu Blacklist safety & Equal toggles on the valve bench
        CryoVoidValveBlockEntity valveBe = helper.getBlockEntity(valvePos, CryoVoidValveBlockEntity.class);
        ItemStack benchDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(benchDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT)),
                0b11L, false, true, false));
        valveBe.getDiskSlot().setItem(0, benchDisk);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        CryoVoidValveMenu menu = new CryoVoidValveMenu(2, player.getInventory(), valveBe);
        helper.assertTrue(menu.isEqual() && menu.voidCount() == 2 && !menu.isBlacklist(),
                "bench menu must load equal=true, voidCount=2, blacklist=false");

        // Switch to Blacklist -> immediately clears voidMask & equal on menu AND disk component
        helper.assertTrue(menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_MODE), "Mode toggle must succeed");
        helper.assertTrue(menu.isBlacklist() && !menu.isEqual() && menu.voidCount() == 0,
                "switching to Blacklist must immediately clear equal and voidMask in menu");
        DiskPartitionData savedBl = DiskStorage.partition(valveBe.getDiskSlot().getItem(0));
        helper.assertTrue(savedBl != null && savedBl.blacklist() && !savedBl.equal() && savedBl.voidMask() == 0L,
                "switching to Blacklist must persist blacklist=true, equal=false, voidMask=0L");

        // Void All, Equal, and right-click void toggle must all be blocked in Blacklist mode
        helper.assertTrue(!menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_TOGGLE_VOID_ALL),
                "Void All must be blocked in Blacklist mode");
        helper.assertTrue(!menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_EQUAL),
                "Equal toggle must be blocked in Blacklist mode");
        menu.clicked(CryoVoidValveMenu.FILTER_START, 1, ContainerInput.PICKUP, player);
        helper.assertTrue(!menu.isVoidSlot(0) && menu.voidCount() == 0,
                "right-click void toggle must be blocked in Blacklist mode");

        // Clear resets blacklist too and removes component
        menu.clickMenuButton(player, CryoVoidValveMenu.BUTTON_CLEAR);
        helper.assertTrue(!menu.isBlacklist() && !menu.isEqual() && menu.filledCount() == 0,
                "Clear must reset blacklist, equal, and filters");
        helper.assertTrue(valveBe.getDiskSlot().getItem(0).get(ModDataComponents.DISK_PARTITION.get()) == null,
                "Clear must remove DISK_PARTITION component");
        menu.removed(player);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), helper.absolutePos(bushing));

            // Synergy: Whitelist+Void Cobblestone disk vents overflow BEFORE spilling onto same-cabinet Blacklist disk!
            ItemStack cobbleRest = net.insertItem(new ItemStack(Items.COBBLESTONE, 1400), false);
            helper.assertTrue(cobbleRest.isEmpty(), "Whitelist+Void Cobble must store 1000 and vent 400");
            helper.assertTrue(DiskStorage.itemCount(wlCobbleDisk, ItemKey.of(new ItemStack(Items.COBBLESTONE))) == 1000,
                    "wlCobbleDisk must hold 1000 Cobble");
            helper.assertTrue(DiskStorage.storedItems(blItemDisk) == 0L,
                    "same-cabinet Blacklist disk must receive 0 Cobble overflow, got " + DiskStorage.storedItems(blItemDisk));

            // Blacklist rejects Dirt and Birch Planks (#minecraft:planks with fuzzy=true) in BOTH simulate and live!
            helper.assertTrue(net.insertItem(new ItemStack(Items.DIRT, 32), true).getCount() == 32,
                    "simulate Dirt on Blacklist disk must reject all 32");
            helper.assertTrue(net.insertItem(new ItemStack(Items.DIRT, 32), false).getCount() == 32,
                    "live Dirt on Blacklist disk must reject all 32 (never voided!)");
            helper.assertTrue(net.insertItem(new ItemStack(Items.BIRCH_PLANKS, 16), true).getCount() == 16,
                    "simulate Birch Planks must be rejected via fuzzy #planks blacklist");
            helper.assertTrue(net.insertItem(new ItemStack(Items.BIRCH_PLANKS, 16), false).getCount() == 16,
                    "live Birch Planks must be rejected via fuzzy #planks blacklist");

            // Blacklist accepts unlisted Diamonds up to 1000 and NEVER voids excess even with valve attached!
            helper.assertTrue(net.insertItem(new ItemStack(Items.DIAMOND, 1050), true).getCount() == 50,
                    "simulate 1050 Diamonds on 1k Blacklist disk must report 50 leftover (never voided)");
            ItemStack diamondRest = net.insertItem(new ItemStack(Items.DIAMOND, 1050), false);
            helper.assertTrue(diamondRest.getCount() == 50,
                    "live 1050 Diamonds on 1k Blacklist disk must store 1000 and return 50 (never voided), got " + diamondRest.getCount());
            helper.assertTrue(DiskStorage.itemCount(blItemDisk, ItemKey.of(new ItemStack(Items.DIAMOND))) == 1000,
                    "blItemDisk must hold 1000 Diamonds");

            // Fluid Blacklist rejects Lava (simulate & live), accepts Water up to 1000 mB, NEVER voids excess Water!
            helper.assertTrue(net.insertFluid(new FluidStack(Fluids.LAVA, 500), true) == 0,
                    "simulate Lava on Lava-blacklisted fluid disk must return 0");
            helper.assertTrue(net.insertFluid(new FluidStack(Fluids.LAVA, 500), false) == 0,
                    "live Lava on Lava-blacklisted fluid disk must return 0 (never voided)");
            helper.assertTrue(net.insertFluid(new FluidStack(Fluids.WATER, 1300), true) == 1000,
                    "simulate 1300 mB Water on 1k Blacklist fluid disk must accept only 1000 mB (never void)");
            int movedWater = net.insertFluid(new FluidStack(Fluids.WATER, 1300), false);
            helper.assertTrue(movedWater == 1000,
                    "live 1300 mB Water on 1k Blacklist fluid disk must accept 1000 mB and never void 300 mB, got " + movedWater);
            helper.assertTrue(DiskStorage.fluidCount(blFluidDisk, new FluidStack(Fluids.WATER, 1)) == 1000L,
                    "blFluidDisk must hold 1000 mB Water");

            helper.succeed();
        });
    }
}
