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
}
