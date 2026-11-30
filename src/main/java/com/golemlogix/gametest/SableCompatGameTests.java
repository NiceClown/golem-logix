package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.ManaSaturatorBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.CraftingTerminalBlock;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.JarForm;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.network.TerminalActionPayload;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.DiskStore;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.SaturatorStructure;
import com.golemlogix.system.TelegraphLinks;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Live end-to-end integration GameTests running Golem Logix machines, storage disks, multiblocks,
 * Cryo-Source Telegraphs, and Portable Chronometers on real physical Sable / Create Aeronautics ships.
 *
 * <p>Uses zero compile-time dependencies on Sable (pure reflection inside {@link SableApi}) and only
 * registers tests via {@link RegisterGameTestsEvent} when {@code ModList.get().isLoaded("sable")} is
 * true, leaving standard {@code runGameTestServer} runs without {@code -Paeronautics} untouched.
 */
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public final class SableCompatGameTests {
    private static final String T = "empty";
    private static final String BATCH = "sable_compat";
    private static final int PLOTGRID_MIN_COORD = 20_480_000;

    private SableCompatGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("sable")) {
            event.register(SableCompatGameTests.class);
        }
    }

    // =========================================================================
    // Test 1: Full ship network, no dupe, Giga Jar, Mana Saturator + coolers,
    //         Drive Bay disks, Crafting Terminal stillValid, 0° & 90° disassembly
    // =========================================================================

    @GameTest(templateNamespace = GolemLogixMod.MOD_ID, template = T, batch = BATCH, timeoutTicks = 260)
    public static void sableShipNetworkNoDupeAndWorks(GameTestHelper helper) {
        if (!SableApi.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();

        // Compact ship layout inside empty.nbt (12x6x12), centered at anchor (5, 1, 5) with |dx|,|dz| <= 3
        // so both 0° and 90° disassembly stay cleanly inside the template bounds.
        BlockPos relAnchor = new BlockPos(5, 1, 5);
        BlockPos relCore = new BlockPos(5, 2, 5);
        BlockPos relBay = new BlockPos(3, 1, 6);
        BlockPos relTerm = new BlockPos(2, 1, 5);
        BlockPos relGiga = new BlockPos(6, 1, 6);
        BlockPos relSatCtrl = new BlockPos(5, 3, 3);
        BlockPos relCalc = new BlockPos(8, 1, 5);
        BlockPos relProv = new BlockPos(7, 1, 4);

        BlockPos absAnchor = helper.absolutePos(relAnchor);
        BlockPos absCore = helper.absolutePos(relCore);
        BlockPos absBay = helper.absolutePos(relBay);
        BlockPos absTerm = helper.absolutePos(relTerm);
        BlockPos absGiga = helper.absolutePos(relGiga);
        BlockPos absSatCtrl = helper.absolutePos(relSatCtrl);
        BlockPos absCalc = helper.absolutePos(relCalc);
        BlockPos absProv = helper.absolutePos(relProv);
        BlockPos absMin = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos absMax = helper.absolutePos(new BlockPos(8, 3, 7));

        // Core + Bushing + Frost Pipes (Basic & Dense)
        helper.setBlock(relAnchor, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(relCore, ModBlocks.ATLAS_CORE.get());
        helper.setBlock(new BlockPos(4, 1, 5), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(new BlockPos(3, 1, 5), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(new BlockPos(6, 1, 5), ModBlocks.DENSE_FROST_PIPE.get());
        helper.setBlock(new BlockPos(7, 1, 5), ModBlocks.DENSE_FROST_PIPE.get());
        helper.setBlock(new BlockPos(5, 1, 4), ModBlocks.BASIC_SNOW_PIPE.get());
        helper.setBlock(new BlockPos(5, 1, 6), ModBlocks.BASIC_SNOW_PIPE.get());

        // Crafting Terminal, Cryo-Calculator, Pattern Provider
        helper.setBlock(relTerm, ModBlocks.CRAFTING_TERMINAL.get().defaultBlockState()
                .setValue(CraftingTerminalBlock.FACING, Direction.WEST));
        helper.setBlock(relCalc, ModBlocks.CRYO_CALCULATOR.get());
        helper.setBlock(relProv, ModBlocks.PATTERN_PROVIDER.get());

        // Copper Drive Bay (2x2x1 facing SOUTH -> (3..4, 1..2, 6)) stocked with Item Disk & Fluid Disk
        CopperDriveBayBlock.place(level, absBay, Direction.SOUTH);
        CopperDriveBayBlockEntity bayBe = (CopperDriveBayBlockEntity) level.getBlockEntity(absBay);
        helper.assertTrue(bayBe != null, "Drive Bay BE must exist before assembly");
        bayBe.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_16K.get()));
        bayBe.getContainer().setItem(1, new ItemStack(ModItems.FLUID_DISK_16K.get()));

        // Cryo-Source Giga Jar (2x2x2 at x=6..7, y=1..2, z=6..7) powering the ship (merges on tick 1 via scheduleTick)
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                CryoJarBlock.place(level, absGiga.offset(dx, 0, dz), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
            }
        }

        // Mana Saturator (3x3x2 facing SOUTH, controller at (5,3,3), port at (5,1,3) touching pipe (5,1,4))
        buildFormedSaturatorWithCoolers(level, absSatCtrl, Direction.SOUTH, 2);
        helper.assertTrue(SaturatorStructure.coolers(level, absSatCtrl, Direction.SOUTH) == 2,
                "Mana Saturator must have 2 roof Cooling Co-Processors before assembly");

        // Pre-clear any stray items and stock the ship network
        clearDroppedItems(level, absMin, absMax);
        GolemNetwork preNet = GolemNetwork.refresh(level, absCore);
        helper.assertTrue(preNet.insertItem(new ItemStack(Items.IRON_INGOT, 64), false).isEmpty(), "stock 64 iron");
        helper.assertTrue(preNet.insertItem(new ItemStack(Items.OAK_PLANKS, 32), false).isEmpty(), "stock 32 planks");
        helper.assertTrue(preNet.insertFluid(new FluidStack(Fluids.WATER, 4000), false) == 4000, "stock 4000 mB water");

        UUID itemDiskId = DiskStorage.diskId(bayBe.getContainer().getItem(0));
        UUID fluidDiskId = DiskStorage.diskId(bayBe.getContainer().getItem(1));
        helper.assertTrue(itemDiskId != null && fluidDiskId != null, "both disks must have persistent DiskStore UUIDs");

        boolean wasPaused = SableApi.isPhysicsPaused(level);
        AtomicReference<Object> activeSub = new AtomicReference<>();
        Runnable cleanup = () -> {
            Object sub = activeSub.getAndSet(null);
            if (sub != null && !SableApi.isRemoved(sub)) {
                SableApi.removeSubLevel(level, sub);
            }
            SableApi.setPhysicsPaused(level, wasPaused);
        };

        AtomicReference<BlockPos> plotAnchorRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotCoreRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotBayRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotTermRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotGigaRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotSatRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotCalcRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotProvRef = new AtomicReference<>();

        // Step A (tick 5): Verify Giga Jar merged, charge it, assemble physical Sable ship, teleport + rotate 45° Y
        guardedDelay(helper, 5, cleanup, () -> {
            CryoJarBlockEntity gigaBe = (CryoJarBlockEntity) level.getBlockEntity(absGiga);
            helper.assertTrue(gigaBe != null && gigaBe.form() == JarForm.GIGA,
                    "2x2 Cryo-Source Giga Jar must form before assembly, got " + (gigaBe == null ? "null" : gigaBe.form()));
            gigaBe.fill(100_000, false);
            if (level.getBlockEntity(absCore) instanceof AtlasCoreBlockEntity coreBe) {
                coreBe.refresh(level, absCore);
            }

            List<BlockPos> shipBlocks = collectNonAir(level, absMin, absMax);
            helper.assertTrue(shipBlocks.size() >= 35, "expected full ship block set, got " + shipBlocks.size());

            SableApi.setPhysicsPaused(level, true);
            Object sub = SableApi.assemble(level, absAnchor, shipBlocks);
            activeSub.set(sub);

            BlockPos plotCenter = SableApi.plotCenter(sub);
            plotAnchorRef.set(plotCenter);
            plotCoreRef.set(plotCenter.offset(absCore.subtract(absAnchor)));
            plotBayRef.set(plotCenter.offset(absBay.subtract(absAnchor)));
            plotTermRef.set(plotCenter.offset(absTerm.subtract(absAnchor)));
            plotGigaRef.set(plotCenter.offset(absGiga.subtract(absAnchor)));
            plotSatRef.set(plotCenter.offset(absSatCtrl.subtract(absAnchor)));
            plotCalcRef.set(plotCenter.offset(absCalc.subtract(absAnchor)));
            plotProvRef.set(plotCenter.offset(absProv.subtract(absAnchor)));

            // Move & rotate physical ship by 45° around Y
            Vector3d movedPos = new Vector3d(absAnchor.getX() + 2.5, absAnchor.getY() + 2.5, absAnchor.getZ() + 1.5);
            Quaterniond rot45 = new Quaterniond().rotateY(Math.toRadians(45.0));
            SableApi.teleport(level, sub, movedPos, rot45);
        });

        // Step B (tick 35): Verify ship on plotgrid works completely, zero dupes, stillValid passes
        guardedDelay(helper, 35, cleanup, () -> {
            Object sub = activeSub.get();
            BlockPos plotCore = plotCoreRef.get();
            BlockPos plotBay = plotBayRef.get();
            BlockPos plotTerm = plotTermRef.get();
            BlockPos plotGiga = plotGigaRef.get();
            BlockPos plotSat = plotSatRef.get();
            BlockPos plotCalc = plotCalcRef.get();
            BlockPos plotProv = plotProvRef.get();

            // 1. Verify genuine Sable plotgrid coordinates
            helper.assertTrue(plotCore.getX() >= PLOTGRID_MIN_COORD && plotCore.getZ() >= PLOTGRID_MIN_COORD,
                    "ship AtlasCore must live on Sable plotgrid (>= 20,480,000), got " + plotCore);

            // 2. Zero dropped items on world ground OR on plotgrid (no Cooling Co-Processor or disk dupe!)
            int worldDrops = countDroppedItems(level, absMin, absMax);
            int plotDrops = countDroppedItems(level, plotCore.offset(-10, -5, -10), plotCore.offset(10, 5, 10));
            helper.assertTrue(worldDrops == 0 && plotDrops == 0,
                    "assembly must drop ZERO items (no cooler/disk dupe): worldDrops=" + worldDrops + ", plotDrops=" + plotDrops);

            // 3. AtlasCore + network online on plotgrid
            AtlasCoreBlockEntity shipCore = (AtlasCoreBlockEntity) level.getBlockEntity(plotCore);
            helper.assertTrue(shipCore != null, "ship AtlasCore BE must exist on plotgrid");
            GolemNetwork shipNet = GolemNetwork.refresh(level, plotCore);
            helper.assertTrue(shipNet.isOnline() && shipCore.isPowered(),
                    "ship network and AtlasCore must be online on plotgrid: netOnline=" + shipNet.isOnline()
                            + ", corePowered=" + shipCore.isPowered());

            // 4. Drive Bay disks & DiskStore intact + exact counts + live extract/insert on ship
            CopperDriveBayBlockEntity shipBay = (CopperDriveBayBlockEntity) level.getBlockEntity(plotBay);
            helper.assertTrue(shipBay != null, "ship Drive Bay BE must exist on plotgrid");
            helper.assertTrue(itemDiskId.equals(DiskStorage.diskId(shipBay.getContainer().getItem(0))),
                    "item disk UUID preserved on ship");
            helper.assertTrue(fluidDiskId.equals(DiskStorage.diskId(shipBay.getContainer().getItem(1))),
                    "fluid disk UUID preserved on ship");
            DiskStore store = DiskStore.get(level.getServer());
            DiskStore.Disk itemData = store.getOrNull(itemDiskId);
            DiskStore.Disk fluidData = store.getOrNull(fluidDiskId);
            helper.assertTrue(itemData != null && itemData.storedItems == 96,
                    "DiskStore item count intact on ship (expected 96), got " + (itemData == null ? "null" : itemData.storedItems));
            helper.assertTrue(fluidData != null && fluidData.storedFluids == 4000,
                    "DiskStore fluid count intact on ship (expected 4000), got " + (fluidData == null ? "null" : fluidData.storedFluids));

            helper.assertTrue(shipNet.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 64,
                    "ship network sees 64 iron");
            helper.assertTrue(shipNet.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_PLANKS))) == 32,
                    "ship network sees 32 planks");
            helper.assertTrue(shipNet.fluidCountOf(Fluids.WATER) == 4000,
                    "ship network sees 4000 mB water");

            ItemStack taken = shipNet.extractItem(new ItemStack(Items.IRON_INGOT), 10, false);
            helper.assertTrue(taken.getCount() == 10 && shipNet.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 54,
                    "network extract works on moving ship");
            helper.assertTrue(shipNet.insertItem(new ItemStack(Items.GOLD_INGOT, 12), false).isEmpty()
                            && shipNet.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 12,
                    "network insert works on moving ship");
            FluidStack drained = shipNet.extractFluid(new FluidStack(Fluids.WATER, 1000), 1000, false);
            helper.assertTrue(drained.getAmount() == 1000 && shipNet.fluidCountOf(Fluids.WATER) == 3000,
                    "network fluid extract works on moving ship");
            helper.assertTrue(shipNet.insertFluid(new FluidStack(Fluids.LAVA, 500), false) == 500
                            && shipNet.fluidCountOf(Fluids.LAVA) == 500,
                    "network fluid insert works on moving ship");

            // 5. Cryo-Calculator & Pattern Provider present on ship network
            helper.assertTrue(level.getBlockEntity(plotCalc) instanceof CryoCalculatorBlockEntity
                            && level.getBlockEntity(plotProv) instanceof PatternProviderBlockEntity,
                    "Cryo-Calculator and Pattern Provider BEs intact on ship");

            // 6. Giga Jar & Mana Saturator stay formed on ship
            CryoJarBlockEntity shipGiga = (CryoJarBlockEntity) level.getBlockEntity(plotGiga);
            helper.assertTrue(shipGiga != null && shipGiga.form() == JarForm.GIGA && shipGiga.available() > 0,
                    "Giga Jar stays formed and charged on ship: form=" + (shipGiga == null ? "null" : shipGiga.form())
                            + " avail=" + (shipGiga == null ? 0 : shipGiga.available()));

            BlockState shipSatState = level.getBlockState(plotSat);
            helper.assertTrue(shipSatState.is(ModBlocks.MANA_SATURATOR.get())
                            && shipSatState.getValue(ManaSaturatorBlock.FORMED)
                            && level.getBlockEntity(plotSat) instanceof ManaSaturatorBlockEntity,
                    "Mana Saturator stays formed on ship: " + shipSatState);
            helper.assertTrue(SaturatorStructure.coolers(level, plotSat, shipSatState.getValue(ManaSaturatorBlock.FACING)) == 2,
                    "Mana Saturator keeps both roof Cooling Co-Processors on ship");

            // 7. TerminalMenu.stillValid passes for a player standing next to the rotated ship's terminal!
            CapturingPlayer player = fakePlayer(helper, "sable-ship-user");
            Vec3 termWorld = SableApi.plotToWorld(sub, plotTerm);
            player.moveTo(termWorld.x, termWorld.y, termWorld.z, 0f, 0f);
            TerminalMenu menu = new TerminalMenu(1, player.getInventory(), level, plotTerm, plotTerm,
                    ModBlocks.CRAFTING_TERMINAL.get(), true, false, 0);
            helper.assertTrue(menu.stillValid(player),
                    "wired TerminalMenu.stillValid must pass next to rotated physical ship terminal (world=" + termWorld + ")");
            player.moveTo(termWorld.x + 25.0, termWorld.y, termWorld.z + 25.0, 0f, 0f);
            helper.assertTrue(!menu.stillValid(player),
                    "wired TerminalMenu.stillValid must reject player 25+ blocks away from ship terminal");

            // 8. Disassemble Phase 1: 0° back to world
            SableApi.disassemble(level, sub, plotAnchorRef.get(), absAnchor, Rotation.NONE);
            activeSub.set(null);
        });

        // Step C (tick 90, 55 ticks after 0° disassembly — past both 20t Jar and 40t Saturator checks):
        // Verify 0° disassembly intact, then re-assemble and disassemble at 90° CW!
        int[] gigaBefore90 = {0};
        guardedDelay(helper, 90, cleanup, () -> {
            int worldDrops = countDroppedItems(level, absMin, absMax);
            helper.assertTrue(worldDrops == 0, "0° disassembly must drop ZERO items, got " + worldDrops);

            GolemNetwork worldNet = GolemNetwork.refresh(level, absCore);
            helper.assertTrue(worldNet.isOnline(), "network online after 0° disassembly");
            helper.assertTrue(worldNet.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 54
                            && worldNet.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 12
                            && worldNet.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_PLANKS))) == 32
                            && worldNet.fluidCountOf(Fluids.WATER) == 3000
                            && worldNet.fluidCountOf(Fluids.LAVA) == 500,
                    "all item & fluid counts preserved after 0° disassembly");

            CryoJarBlockEntity gigaAfter0 = (CryoJarBlockEntity) level.getBlockEntity(absGiga);
            int singleCap = com.golemlogix.system.JarMerge.capacity(JarForm.SINGLE);
            helper.assertTrue(gigaAfter0 != null && gigaAfter0.form() == JarForm.GIGA && gigaAfter0.available() > singleCap * 2,
                    "Giga Jar stays formed well above SINGLE cap after 0° disassembly, got form="
                            + (gigaAfter0 == null ? "null" : gigaAfter0.form()) + " avail=" + (gigaAfter0 == null ? 0 : gigaAfter0.available()));
            gigaBefore90[0] = gigaAfter0.available();

            BlockState satAfter0 = level.getBlockState(absSatCtrl);
            helper.assertTrue(satAfter0.is(ModBlocks.MANA_SATURATOR.get()) && satAfter0.getValue(ManaSaturatorBlock.FORMED),
                    "Mana Saturator stays formed after 0° disassembly");
            helper.assertTrue(SaturatorStructure.coolers(level, absSatCtrl, Direction.SOUTH) == 2,
                    "Mana Saturator keeps both roof coolers after 0° disassembly");

            // Re-assemble and immediately disassemble rotated 90° CW!
            List<BlockPos> reBlocks = collectNonAir(level, absMin, absMax);
            Object sub2 = SableApi.assemble(level, absAnchor, reBlocks);
            activeSub.set(sub2);
            BlockPos plotCenter2 = SableApi.plotCenter(sub2);
            SableApi.disassemble(level, sub2, plotCenter2, absAnchor, Rotation.CLOCKWISE_90);
            activeSub.set(null);
        });

        // Step D (tick 150, 60 ticks after 90° disassembly — past 40-tick SaturatorPart & 20-tick Jar checks):
        guardedDelay(helper, 150, cleanup, () -> {
            // Compute rotated world positions via the exact same AssemblyTransform math
            Object xform90 = SableApi.createTransform(absAnchor, absAnchor, Rotation.CLOCKWISE_90, level);
            BlockPos rotCore = SableApi.applyTransform(xform90, absCore);
            BlockPos rotBay = SableApi.applyTransform(xform90, absBay);
            BlockPos rotSatCtrl = SableApi.applyTransform(xform90, absSatCtrl);
            BlockPos rotGigaCell = SableApi.applyTransform(xform90, absGiga);
            int minGigaX = Integer.MAX_VALUE;
            int minGigaZ = Integer.MAX_VALUE;
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    BlockPos rc = SableApi.applyTransform(xform90, absGiga.offset(dx, 0, dz));
                    minGigaX = Math.min(minGigaX, rc.getX());
                    minGigaZ = Math.min(minGigaZ, rc.getZ());
                }
            }
            BlockPos rotGigaMinCorner = new BlockPos(minGigaX, rotGigaCell.getY(), minGigaZ);

            BlockPos checkMin = helper.absolutePos(new BlockPos(0, 0, 0));
            BlockPos checkMax = helper.absolutePos(new BlockPos(11, 5, 11));
            int worldDrops = countDroppedItems(level, checkMin, checkMax);
            helper.assertTrue(worldDrops == 0, "90° disassembly must drop ZERO items (no cooler/disk dupe), got " + worldDrops);

            // Network + disks intact after 90° disassembly
            GolemNetwork rotNet = GolemNetwork.refresh(level, rotCore);
            helper.assertTrue(rotNet.isOnline(), "rotated network online after 90° disassembly at " + rotCore);
            helper.assertTrue(rotNet.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 54
                            && rotNet.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 12
                            && rotNet.fluidCountOf(Fluids.WATER) == 3000,
                    "disk item & fluid counts intact after 90° disassembly");

            // Copper Drive Bay rotated cleanly to WEST
            BlockState rotBayState = level.getBlockState(rotBay);
            helper.assertTrue(rotBayState.is(ModBlocks.COPPER_DRIVE_BAY.get())
                            && rotBayState.getValue(CopperDriveBayBlock.FACING) == Direction.WEST,
                    "Drive Bay rotated to WEST on 90° disassembly, got " + rotBayState);

            // Mana Saturator rotated cleanly to WEST and stayed FORMED past 40-tick part validation!
            BlockState rotSatState = level.getBlockState(rotSatCtrl);
            helper.assertTrue(rotSatState.is(ModBlocks.MANA_SATURATOR.get())
                            && rotSatState.getValue(ManaSaturatorBlock.FORMED)
                            && rotSatState.getValue(ManaSaturatorBlock.FACING) == Direction.WEST,
                    "Mana Saturator must stay FORMED facing WEST after 90° disassembly, got " + rotSatState);
            helper.assertTrue(SaturatorStructure.coolers(level, rotSatCtrl, Direction.WEST) == 2,
                    "Mana Saturator must keep both roof Cooling Co-Processors after 90° disassembly");

            // Giga Jar must re-elect its new (minX, minZ) controller and preserve ALL ~100,000 Source (zero loss!)
            CryoJarBlockEntity rotGiga = (CryoJarBlockEntity) level.getBlockEntity(rotGigaCell);
            CryoJarBlockEntity newCtrl = rotGiga == null ? null : rotGiga.owner();
            GolemLogixMod.LOGGER.info("[SableCompatTest] Giga Jar after 90° disassembly at {} (new minCorner {}): form={}, avail={}, before90={}, owner={}",
                    rotGigaCell, rotGigaMinCorner,
                    rotGiga == null ? "null" : rotGiga.form(),
                    rotGiga == null ? 0 : rotGiga.available(),
                    gigaBefore90[0],
                    newCtrl == null ? "null" : newCtrl.getBlockPos());
            helper.assertTrue(rotGiga != null && rotGiga.form() == JarForm.GIGA,
                    "Giga Jar must stay JarForm.GIGA after 90° disassembly, got " + (rotGiga == null ? "null" : rotGiga.form()));
            helper.assertTrue(newCtrl != null && newCtrl.isController() && newCtrl.getBlockPos().equals(rotGigaMinCorner),
                    "Giga Jar must re-elect new (minX,minZ) controller " + rotGigaMinCorner + ", got "
                            + (newCtrl == null ? "null" : newCtrl.getBlockPos()));
            int singleCap = com.golemlogix.system.JarMerge.capacity(JarForm.SINGLE);
            helper.assertTrue(rotGiga.available() >= gigaBefore90[0] - 500 && rotGiga.available() > singleCap * 2,
                    "Giga Jar must preserve full Source (no SINGLE-cap loss) on 90° disassembly: before="
                            + gigaBefore90[0] + ", after=" + rotGiga.available() + ", singleCap=" + singleCap);

            cleanup.run();
            helper.succeed();
        });
    }

    // =========================================================================
    // Test 2: Cryo-Source Telegraph wireless Ground <-> Ship (Tier 1 & Tier 2,
    //         both Host-on-Ground and Host-on-Ship, plus disassembly survival)
    // =========================================================================

    @GameTest(templateNamespace = GolemLogixMod.MOD_ID, template = T, batch = BATCH, timeoutTicks = 220)
    public static void sableTelegraphWirelessShipAndGround(GameTestHelper helper) {
        if (!SableApi.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();

        // Ground network: x=1..4, y=0..3, z=1..3
        BlockPos relGroundBushing = new BlockPos(2, 1, 2);
        BlockPos relGroundCore = new BlockPos(2, 2, 2);
        BlockPos relGroundJar = new BlockPos(2, 0, 2);
        BlockPos relGroundBay = new BlockPos(1, 1, 3);
        BlockPos relGroundTel = new BlockPos(3, 1, 2);

        BlockPos absGroundBushing = helper.absolutePos(relGroundBushing);
        BlockPos absGroundCore = helper.absolutePos(relGroundCore);
        BlockPos absGroundBay = helper.absolutePos(relGroundBay);
        BlockPos absGroundTel = helper.absolutePos(relGroundTel);

        helper.setBlock(relGroundBushing, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(relGroundCore, ModBlocks.ATLAS_CORE.get());
        helper.setBlock(relGroundJar, ModBlocks.CREATIVE_SOURCE_JAR.get());
        CopperDriveBayBlock.place(level, absGroundBay, Direction.SOUTH);
        TelegraphBlock.place(level, absGroundTel, Direction.SOUTH);

        CopperDriveBayBlockEntity groundBayBe = (CopperDriveBayBlockEntity) level.getBlockEntity(absGroundBay);
        helper.assertTrue(groundBayBe != null, "Ground Drive Bay BE exists");
        groundBayBe.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_16K.get()));
        GolemNetwork groundNet = GolemNetwork.refresh(level, absGroundCore);
        helper.assertTrue(groundNet.insertItem(new ItemStack(Items.DIAMOND, 64), false).isEmpty(),
                "Ground Drive Bay stocked with 64 diamonds");

        // Ship network: x=7..10, y=0..3, z=7..9 (completely separated from Ground)
        BlockPos relShipBushing = new BlockPos(8, 1, 8);
        BlockPos relShipCore = new BlockPos(8, 2, 8);
        BlockPos relShipJar = new BlockPos(8, 0, 8);
        BlockPos relShipTerm = new BlockPos(7, 1, 8);
        BlockPos relShipTel = new BlockPos(9, 1, 8);

        BlockPos absShipAnchor = helper.absolutePos(relShipBushing);
        BlockPos absShipTerm = helper.absolutePos(relShipTerm);
        BlockPos absShipTel = helper.absolutePos(relShipTel);
        BlockPos absShipMin = helper.absolutePos(new BlockPos(7, 0, 7));
        BlockPos absShipMax = helper.absolutePos(new BlockPos(10, 3, 8));

        helper.setBlock(relShipBushing, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(relShipCore, ModBlocks.ATLAS_CORE.get());
        helper.setBlock(relShipJar, ModBlocks.CREATIVE_SOURCE_JAR.get());
        helper.setBlock(relShipTerm, ModBlocks.ANALOG_TERMINAL.get());
        TelegraphBlock.place(level, absShipTel, Direction.SOUTH);

        // Link Ship receiver -> Ground host (with Tier 1 Aether Resonance Core on Ground host)
        TelegraphBlockEntity groundTelBe = (TelegraphBlockEntity) level.getBlockEntity(absGroundTel);
        TelegraphBlockEntity shipTelBe = (TelegraphBlockEntity) level.getBlockEntity(absShipTel);
        helper.assertTrue(groundTelBe != null && shipTelBe != null, "both Telegraph BEs exist");

        groundTelBe.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.AETHER_RESONANCE_CORE.get()));
        groundTelBe.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
        ItemStack cardToGround = groundTelBe.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
        shipTelBe.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, cardToGround);

        boolean wasPaused = SableApi.isPhysicsPaused(level);
        AtomicReference<Object> activeSub = new AtomicReference<>();
        Runnable cleanup = () -> {
            Object sub = activeSub.getAndSet(null);
            if (sub != null && !SableApi.isRemoved(sub)) {
                SableApi.removeSubLevel(level, sub);
            }
            SableApi.setPhysicsPaused(level, wasPaused);
        };

        AtomicReference<BlockPos> plotAnchorRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotShipTelRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotShipTermRef = new AtomicReference<>();

        // Tick 5: verify pre-assembly link, then assemble + move + rotate Ship!
        guardedDelay(helper, 5, cleanup, () -> {
            helper.assertTrue(TelegraphLinks.status(shipTelBe) == TelegraphLinks.Status.LINKED,
                    "pre-assembly Telegraph status must be LINKED, got " + TelegraphLinks.status(shipTelBe));

            List<BlockPos> shipBlocks = collectNonAir(level, absShipMin, absShipMax);
            SableApi.setPhysicsPaused(level, true);
            Object sub = SableApi.assemble(level, absShipAnchor, shipBlocks);
            activeSub.set(sub);

            BlockPos plotCenter = SableApi.plotCenter(sub);
            plotAnchorRef.set(plotCenter);
            plotShipTelRef.set(plotCenter.offset(absShipTel.subtract(absShipAnchor)));
            plotShipTermRef.set(plotCenter.offset(absShipTerm.subtract(absShipAnchor)));

            SableApi.teleport(level, sub,
                    new Vector3d(absShipAnchor.getX() + 3.5, absShipAnchor.getY() + 3.0, absShipAnchor.getZ() + 2.5),
                    new Quaterniond().rotateY(Math.toRadians(60.0)));
        });

        // Tick 35: Verify Ground host -> Ship receiver (Tier 1 & Tier 2), then switch to reverse Ship host -> Ground receiver!
        guardedDelay(helper, 35, cleanup, () -> {
            Object sub = activeSub.get();
            BlockPos plotShipTel = plotShipTelRef.get();
            BlockPos plotShipTerm = plotShipTermRef.get();

            helper.assertTrue(plotShipTel.getX() >= PLOTGRID_MIN_COORD && plotShipTel.getZ() >= PLOTGRID_MIN_COORD,
                    "Ship Telegraph must live on Sable plotgrid, got " + plotShipTel);

            TelegraphBlockEntity liveShipTel = (TelegraphBlockEntity) level.getBlockEntity(plotShipTel);
            TelegraphBlockEntity liveGroundTel = (TelegraphBlockEntity) level.getBlockEntity(absGroundTel);
            helper.assertTrue(liveShipTel != null && liveGroundTel != null, "both Telegraph BEs live after assembly");

            // Tier 1 (Aether Resonance Core): Ground host -> Ship receiver
            TelegraphLinks.Status t1Status = TelegraphLinks.status(liveShipTel);
            helper.assertTrue(t1Status == TelegraphLinks.Status.LINKED,
                    "Tier 1 Ground->Ship Telegraph must be LINKED on moved ship, got " + t1Status);

            GolemNetwork shipNetT1 = GolemNetwork.refresh(level, plotShipTerm);
            ItemKey diamond = ItemKey.of(new ItemStack(Items.DIAMOND));
            helper.assertTrue(shipNetT1.itemCountOf(diamond) == 64,
                    "Ship network must see Ground's 64 diamonds across Tier 1 link, got " + shipNetT1.itemCountOf(diamond));
            ItemStack extracted1 = shipNetT1.extractItem(new ItemStack(Items.DIAMOND), 16, false);
            helper.assertTrue(extracted1.getCount() == 16
                            && GolemNetwork.refresh(level, absGroundCore).itemCountOf(diamond) == 48,
                    "Ship must extract 16 diamonds from Ground across Tier 1 link");

            // Tier 2 (Void-Glass Prism): Ground host -> Ship receiver
            liveGroundTel.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));
            TelegraphLinks.Status t2Status = TelegraphLinks.status(liveShipTel);
            helper.assertTrue(t2Status == TelegraphLinks.Status.LINKED,
                    "Tier 2 Void-Glass Prism Ground->Ship Telegraph must be LINKED, got " + t2Status);
            ItemStack extracted2 = GolemNetwork.refresh(level, plotShipTerm).extractItem(new ItemStack(Items.DIAMOND), 8, false);
            helper.assertTrue(extracted2.getCount() == 8
                            && GolemNetwork.refresh(level, absGroundCore).itemCountOf(diamond) == 40,
                    "Ship must extract 8 diamonds from Ground across Tier 2 link");

            // Reverse direction: Host Telegraph on Ship <-> Receiver on Ground (Tier 1 first)
            liveShipTel.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, ItemStack.EMPTY);
            liveGroundTel.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, ItemStack.EMPTY);
            liveShipTel.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.AETHER_RESONANCE_CORE.get()));
            liveShipTel.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
            ItemStack cardToShip = liveShipTel.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
            liveGroundTel.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, cardToShip);

            // Move & rotate Ship again after binding to Ship host
            SableApi.teleport(level, sub,
                    new Vector3d(absShipAnchor.getX() - 1.5, absShipAnchor.getY() + 4.0, absShipAnchor.getZ() + 1.0),
                    new Quaterniond().rotateY(Math.toRadians(135.0)));
        });

        // Tick 65: Verify reverse Ship host -> Ground receiver (Tier 1 & Tier 2), then disassemble back to world!
        guardedDelay(helper, 65, cleanup, () -> {
            Object sub = activeSub.get();
            BlockPos plotShipTel = plotShipTelRef.get();
            BlockPos plotShipTerm = plotShipTermRef.get();
            TelegraphBlockEntity liveShipTel = (TelegraphBlockEntity) level.getBlockEntity(plotShipTel);
            TelegraphBlockEntity liveGroundTel = (TelegraphBlockEntity) level.getBlockEntity(absGroundTel);
            helper.assertTrue(liveShipTel != null && liveGroundTel != null, "both Telegraph BEs live for reverse test");

            TelegraphLinks.Status revT1 = TelegraphLinks.status(liveGroundTel);
            helper.assertTrue(revT1 == TelegraphLinks.Status.LINKED,
                    "Reverse Tier 1 Ship-host -> Ground-receiver must be LINKED, got " + revT1);

            ItemKey diamond = ItemKey.of(new ItemStack(Items.DIAMOND));
            ItemStack extracted3 = GolemNetwork.refresh(level, plotShipTerm).extractItem(new ItemStack(Items.DIAMOND), 8, false);
            helper.assertTrue(extracted3.getCount() == 8
                            && GolemNetwork.refresh(level, absGroundCore).itemCountOf(diamond) == 32,
                    "Ship network extracts 8 diamonds across reverse Tier 1 link");

            // Switch Ship host range card to Tier 2 Void-Glass Prism
            liveShipTel.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));
            TelegraphLinks.Status revT2 = TelegraphLinks.status(liveGroundTel);
            helper.assertTrue(revT2 == TelegraphLinks.Status.LINKED,
                    "Reverse Tier 2 Void-Glass Prism Ship-host -> Ground-receiver must be LINKED, got " + revT2);

            // Disassemble Ship back to world while Ground receiver is linked to Ship host!
            SableApi.disassemble(level, sub, plotAnchorRef.get(), absShipAnchor, Rotation.NONE);
            activeSub.set(null);
        });

        // Tick 95: Verify link STILL resolves Status.LINKED after Ship host disassembled back to world!
        guardedDelay(helper, 95, cleanup, () -> {
            TelegraphBlockEntity liveGroundTel = (TelegraphBlockEntity) level.getBlockEntity(absGroundTel);
            TelegraphBlockEntity returnedShipTel = (TelegraphBlockEntity) level.getBlockEntity(absShipTel);
            helper.assertTrue(liveGroundTel != null && returnedShipTel != null,
                    "both Telegraph BEs exist after disassembly");

            TelegraphLinks.Status afterDis = TelegraphLinks.status(liveGroundTel);
            helper.assertTrue(afterDis == TelegraphLinks.Status.LINKED,
                    "Telegraph link must STILL resolve LINKED after ship disassembly back to world, got " + afterDis);

            ItemKey diamond = ItemKey.of(new ItemStack(Items.DIAMOND));
            ItemStack extracted4 = GolemNetwork.refresh(level, absShipTerm).extractItem(new ItemStack(Items.DIAMOND), 4, false);
            helper.assertTrue(extracted4.getCount() == 4
                            && GolemNetwork.refresh(level, absGroundCore).itemCountOf(diamond) == 28,
                    "wireless diamond extraction still works after ship disassembly");

            cleanup.run();
            helper.succeed();
        });
    }

    // =========================================================================
    // Test 3: Portable Chronometer wireless Ground <-> Ship (Tier 1, Tier 2,
    //         BOUND_CORE_ID tracking, TerminalMenu.stillValid, disassembly)
    // =========================================================================

    @GameTest(templateNamespace = GolemLogixMod.MOD_ID, template = T, batch = BATCH, timeoutTicks = 200)
    public static void sableChronometerWirelessShipAndGround(GameTestHelper helper) {
        if (!SableApi.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();

        // Ground network: x=1..3, y=0..2, z=1..3
        BlockPos relGroundBushing = new BlockPos(2, 1, 2);
        BlockPos relGroundCore = new BlockPos(2, 2, 2);
        BlockPos relGroundJar = new BlockPos(2, 0, 2);
        BlockPos relGroundBay = new BlockPos(1, 1, 3);

        BlockPos absGroundCore = helper.absolutePos(relGroundCore);
        BlockPos absGroundBay = helper.absolutePos(relGroundBay);

        helper.setBlock(relGroundBushing, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(relGroundCore, ModBlocks.ATLAS_CORE.get());
        helper.setBlock(relGroundJar, ModBlocks.CREATIVE_SOURCE_JAR.get());
        CopperDriveBayBlock.place(level, absGroundBay, Direction.SOUTH);
        CopperDriveBayBlockEntity groundBayBe = (CopperDriveBayBlockEntity) level.getBlockEntity(absGroundBay);
        helper.assertTrue(groundBayBe != null, "Ground bay exists");
        groundBayBe.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_16K.get()));
        helper.assertTrue(GolemNetwork.refresh(level, absGroundCore)
                .insertItem(new ItemStack(Items.LAPIS_LAZULI, 32), false).isEmpty(), "stock 32 lapis on Ground");

        // Ship network: x=6..9, y=0..2, z=6..8
        BlockPos relShipBushing = new BlockPos(7, 1, 7);
        BlockPos relShipCore = new BlockPos(7, 2, 7);
        BlockPos relShipJar = new BlockPos(7, 0, 7);
        BlockPos relShipBay = new BlockPos(6, 1, 8);

        BlockPos absShipAnchor = helper.absolutePos(relShipBushing);
        BlockPos absShipCore = helper.absolutePos(relShipCore);
        BlockPos absShipBay = helper.absolutePos(relShipBay);
        BlockPos absShipMin = helper.absolutePos(new BlockPos(6, 0, 6));
        BlockPos absShipMax = helper.absolutePos(new BlockPos(8, 2, 8));

        helper.setBlock(relShipBushing, ModBlocks.CABLE_BUSHING.get());
        helper.setBlock(relShipCore, ModBlocks.ATLAS_CORE.get());
        helper.setBlock(relShipJar, ModBlocks.CREATIVE_SOURCE_JAR.get());
        CopperDriveBayBlock.place(level, absShipBay, Direction.SOUTH);
        CopperDriveBayBlockEntity shipBayBe = (CopperDriveBayBlockEntity) level.getBlockEntity(absShipBay);
        helper.assertTrue(shipBayBe != null, "Ship bay exists");
        shipBayBe.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_16K.get()));
        helper.assertTrue(GolemNetwork.refresh(level, absShipCore)
                .insertItem(new ItemStack(Items.GOLD_INGOT, 48), false).isEmpty(), "stock 48 gold on Ship");

        // Bind Portable Chronometers via real Shift + right-click useOn BEFORE assembly!
        CapturingPlayer binder = fakePlayer(helper, "sable-chrono-binder");
        binder.setShiftKeyDown(true);

        ItemStack shipChronoT1 = bindChronometer(helper, binder, absShipCore, 1);
        ItemStack shipChronoT2 = bindChronometer(helper, binder, absShipCore, 2);
        ItemStack shipChronoT0 = bindChronometer(helper, binder, absShipCore, 0);
        ItemStack groundChronoT1 = bindChronometer(helper, binder, absGroundCore, 1);
        ItemStack groundChronoT0 = bindChronometer(helper, binder, absGroundCore, 0);

        UUID boundShipCoreId = PortableChronometerItem.getBoundId(shipChronoT1);
        AtlasCoreBlockEntity origShipCore = (AtlasCoreBlockEntity) level.getBlockEntity(absShipCore);
        helper.assertTrue(boundShipCoreId != null && origShipCore != null && boundShipCoreId.equals(origShipCore.id()),
                "Chronometer must record ship AtlasCore BOUND_CORE_ID on Shift+RMB bind");

        boolean wasPaused = SableApi.isPhysicsPaused(level);
        AtomicReference<Object> activeSub = new AtomicReference<>();
        Runnable cleanup = () -> {
            Object sub = activeSub.getAndSet(null);
            if (sub != null && !SableApi.isRemoved(sub)) {
                SableApi.removeSubLevel(level, sub);
            }
            SableApi.setPhysicsPaused(level, wasPaused);
        };

        AtomicReference<BlockPos> plotAnchorRef = new AtomicReference<>();
        AtomicReference<BlockPos> plotShipCoreRef = new AtomicReference<>();

        // Tick 5: Assemble Ship, move & rotate +45° Y
        guardedDelay(helper, 5, cleanup, () -> {
            List<BlockPos> shipBlocks = collectNonAir(level, absShipMin, absShipMax);
            SableApi.setPhysicsPaused(level, true);
            Object sub = SableApi.assemble(level, absShipAnchor, shipBlocks);
            activeSub.set(sub);

            BlockPos plotCenter = SableApi.plotCenter(sub);
            plotAnchorRef.set(plotCenter);
            plotShipCoreRef.set(plotCenter.offset(absShipCore.subtract(absShipAnchor)));

            SableApi.teleport(level, sub,
                    new Vector3d(absShipAnchor.getX() + 3.5, absShipAnchor.getY() + 3.0, absShipAnchor.getZ() + 2.5),
                    new Quaterniond().rotateY(Math.toRadians(45.0)));
        });

        // Tick 35: Verify Chronometer bound to Ship core (from Ground) AND bound to Ground core (at Ship world coords)
        guardedDelay(helper, 35, cleanup, () -> {
            Object sub = activeSub.get();
            BlockPos plotShipCore = plotShipCoreRef.get();

            // 1. Live UUID lookup resolves moved Ship AtlasCore on Sable plotgrid
            AtlasCoreBlockEntity resolvedCore = AtlasCoreBlockEntity.findLive(boundShipCoreId);
            helper.assertTrue(resolvedCore != null
                            && resolvedCore.getLevel() == level
                            && resolvedCore.getBlockPos().equals(plotShipCore)
                            && plotShipCore.getX() >= PLOTGRID_MIN_COORD && plotShipCore.getZ() >= PLOTGRID_MIN_COORD,
                    "BOUND_CORE_ID must resolve moved Ship AtlasCore on plotgrid " + plotShipCore
                            + ", got " + (resolvedCore == null ? "null" : resolvedCore.getBlockPos()));

            // 2. Player on the Ground opens Tier 1 & Tier 2 Chronometers bound to moved Ship core
            CapturingPlayer player = fakePlayer(helper, "sable-chrono-user");
            player.moveTo(absGroundCore.getX() + 0.5, absGroundCore.getY() + 1.0, absGroundCore.getZ() + 0.5, 0f, 0f);

            helper.assertTrue(PortableChronometerItem.inRange(1, player, level, plotShipCore),
                    "Tier 1 Chronometer must pass inRange from ground to ship plotgrid");
            helper.assertTrue(PortableChronometerItem.inRange(2, player, level, plotShipCore),
                    "Tier 2 Chronometer must pass inRange from ground to ship plotgrid");

            // Open Tier 1 Chronometer bound to Ship
            player.getInventory().setItem(0, shipChronoT1);
            player.resetCapture();
            boolean openedT1 = PortableChronometerItem.open(player, shipChronoT1, 0);
            helper.assertTrue(openedT1 && player.openedMenu && player.lastMenu instanceof TerminalMenu,
                    "Tier 1 Chronometer must open TerminalMenu for moved Ship core from ground");
            TerminalMenu shipMenuT1 = (TerminalMenu) player.lastMenu;
            helper.assertTrue(shipMenuT1.stillValid(player),
                    "Tier 1 Ship Chronometer TerminalMenu.stillValid must be true from ground");

            // Extract 1 gold ingot through the opened wireless TerminalMenu to prove it reads/mutates Ship storage!
            shipMenuT1.handleAction(player, new TerminalActionPayload(
                    shipMenuT1.containerId, TerminalActionPayload.Action.TAKE_ONE,
                    new ItemStack(Items.GOLD_INGOT), FluidStack.EMPTY));
            helper.assertTrue(shipMenuT1.getCarried().is(Items.GOLD_INGOT) && shipMenuT1.getCarried().getCount() == 1,
                    "Ship Chronometer TerminalMenu must extract 1 gold ingot from moved ship, carried=" + shipMenuT1.getCarried());
            helper.assertTrue(GolemNetwork.refresh(level, plotShipCore).itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 47,
                    "moved ship storage decremented to 47 gold ingots");

            // Open Tier 2 Chronometer bound to Ship
            player.getInventory().setItem(0, shipChronoT2);
            player.resetCapture();
            boolean openedT2 = PortableChronometerItem.open(player, shipChronoT2, 0);
            helper.assertTrue(openedT2 && player.lastMenu instanceof TerminalMenu t2Menu && t2Menu.stillValid(player),
                    "Tier 2 Chronometer must open valid TerminalMenu for moved Ship core from ground");

            // 3. Player standing at the moved/rotated Ship's world coordinates -> Ground core (Tier 1 & Tier 0) AND Ship core (Tier 0)!
            Vec3 shipWorld = SableApi.plotToWorld(sub, plotShipCore);
            player.moveTo(shipWorld.x, shipWorld.y, shipWorld.z, 0f, 0f);

            // Ground core from Ship world coordinates (Tier 1)
            player.getInventory().setItem(0, groundChronoT1);
            player.resetCapture();
            boolean openedGroundT1 = PortableChronometerItem.open(player, groundChronoT1, 0);
            helper.assertTrue(openedGroundT1 && player.lastMenu instanceof TerminalMenu,
                    "Tier 1 Chronometer bound to Ground core must open TerminalMenu from Ship world coords");
            TerminalMenu groundMenuT1 = (TerminalMenu) player.lastMenu;
            helper.assertTrue(groundMenuT1.stillValid(player),
                    "Tier 1 Ground Chronometer TerminalMenu.stillValid must be true from Ship world coords");
            groundMenuT1.handleAction(player, new TerminalActionPayload(
                    groundMenuT1.containerId, TerminalActionPayload.Action.TAKE_ONE,
                    new ItemStack(Items.LAPIS_LAZULI), FluidStack.EMPTY));
            helper.assertTrue(groundMenuT1.getCarried().is(Items.LAPIS_LAZULI) && groundMenuT1.getCarried().getCount() == 1
                            && GolemNetwork.refresh(level, absGroundCore).itemCountOf(ItemKey.of(new ItemStack(Items.LAPIS_LAZULI))) == 31,
                    "Ground Chronometer used from Ship world coords must see & extract Ground lapis");

            // Ground core from Ship world coordinates (Tier 0 local — within 64 blocks)
            player.getInventory().setItem(0, groundChronoT0);
            player.resetCapture();
            boolean openedGroundT0 = PortableChronometerItem.open(player, groundChronoT0, 0);
            helper.assertTrue(openedGroundT0 && player.lastMenu instanceof TerminalMenu groundMenuT0 && groundMenuT0.stillValid(player),
                    "Tier 0 Chronometer bound to Ground core must work from nearby Ship world coords");

            // Ship core from Ship world coordinates (Tier 0 local — exercises Sable Entity#distanceToSqr projection!)
            player.getInventory().setItem(0, shipChronoT0);
            player.resetCapture();
            boolean openedShipT0 = PortableChronometerItem.open(player, shipChronoT0, 0);
            helper.assertTrue(openedShipT0 && player.lastMenu instanceof TerminalMenu shipMenuT0 && shipMenuT0.stillValid(player),
                    "Tier 0 Chronometer bound to Ship core must work when player stands at Ship world coords");

            // Disassemble Ship back to world
            SableApi.disassemble(level, sub, plotAnchorRef.get(), absShipAnchor, Rotation.NONE);
            activeSub.set(null);
        });

        // Tick 65: Verify Ship Chronometer STILL resolves & opens after Ship disassembled back to world!
        guardedDelay(helper, 65, cleanup, () -> {
            AtlasCoreBlockEntity returnedCore = AtlasCoreBlockEntity.findLive(boundShipCoreId);
            helper.assertTrue(returnedCore != null && returnedCore.getBlockPos().equals(absShipCore),
                    "BOUND_CORE_ID must resolve Ship AtlasCore back at world pos after disassembly, got "
                            + (returnedCore == null ? "null" : returnedCore.getBlockPos()));

            CapturingPlayer player = fakePlayer(helper, "sable-chrono-after");
            player.moveTo(absGroundCore.getX() + 0.5, absGroundCore.getY() + 1.0, absGroundCore.getZ() + 0.5, 0f, 0f);
            player.getInventory().setItem(0, shipChronoT1);
            boolean openedAfter = PortableChronometerItem.open(player, shipChronoT1, 0);
            helper.assertTrue(openedAfter && player.lastMenu instanceof TerminalMenu m && m.stillValid(player),
                    "Ship Chronometer must still open valid TerminalMenu after ship disassembly");
            helper.assertTrue(GolemNetwork.refresh(level, absShipCore).itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 47,
                    "ship gold count preserved after disassembly");

            cleanup.run();
            helper.succeed();
        });
    }

    // =========================================================================
    // Test helpers
    // =========================================================================

    private static void guardedDelay(GameTestHelper helper, long tick, Runnable cleanup, Runnable body) {
        helper.runAfterDelay(tick, () -> {
            try {
                body.run();
            } catch (Throwable t) {
                cleanup.run();
                throw t;
            }
        });
    }

    private static void buildFormedSaturatorWithCoolers(ServerLevel level, BlockPos controller, Direction facing, int coolerCount) {
        for (int i = 0; i < SaturatorStructure.CELLS; i++) {
            BlockState s = SaturatorStructure.required(i).defaultBlockState();
            if (i == SaturatorStructure.CONTROLLER) {
                s = s.setValue(ManaSaturatorBlock.FACING, facing);
            }
            level.setBlock(SaturatorStructure.cellPos(controller, facing, i), s, 3);
        }
        SaturatorStructure.form(level, controller, facing);
        for (int k = 0; k < Math.min(coolerCount, SaturatorStructure.VENTS.length); k++) {
            BlockPos vent = SaturatorStructure.cellPos(controller, facing, SaturatorStructure.VENTS[k]);
            BlockState vs = level.getBlockState(vent);
            if (vs.getBlock() instanceof SaturatorPartBlock) {
                level.setBlock(vent, vs.setValue(SaturatorPartBlock.COOLER, true), 3);
            }
        }
    }

    private static ItemStack bindChronometer(GameTestHelper helper, CapturingPlayer binder, BlockPos absCore, int tier) {
        ItemStack stack = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
        stack.set(ModDataComponents.WIRELESS_TIER.get(), tier);
        PortableChronometerItem.setCharge(stack, PortableChronometerItem.MAX_CHARGE);
        binder.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absCore), Direction.UP, absCore, false);
        InteractionResult res = stack.getItem().useOn(new UseOnContext(binder, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(res.consumesAction(), "Shift+RMB Chronometer binding must succeed on AtlasCore at " + absCore);
        return stack.copy();
    }

    private static List<BlockPos> collectNonAir(ServerLevel level, BlockPos min, BlockPos max) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (!level.getBlockState(p).isAir()) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    private static int countDroppedItems(ServerLevel level, BlockPos min, BlockPos max) {
        AABB box = new AABB(min.getX() - 4, min.getY() - 4, min.getZ() - 4,
                max.getX() + 5, max.getY() + 5, max.getZ() + 5);
        return level.getEntitiesOfClass(ItemEntity.class, box).size();
    }

    private static void clearDroppedItems(ServerLevel level, BlockPos min, BlockPos max) {
        AABB box = new AABB(min.getX() - 4, min.getY() - 4, min.getZ() - 4,
                max.getX() + 5, max.getY() + 5, max.getZ() + 5);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    /** FakePlayer that records openMenu calls so wireless TerminalMenu opening & stillValid can be verified server-side. */
    private static final class CapturingPlayer extends FakePlayer {
        boolean openedMenu;
        @Nullable
        AbstractContainerMenu lastMenu;

        CapturingPlayer(ServerLevel level, GameProfile profile) {
            super(level, profile);
        }

        @Override
        public OptionalInt openMenu(@Nullable MenuProvider provider) {
            if (provider == null) {
                return OptionalInt.empty();
            }
            openedMenu = true;
            lastMenu = provider.createMenu(1, getInventory(), this);
            return OptionalInt.of(1);
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            openedMenu = true;
            lastMenu = provider.createMenu(1, getInventory(), this);
            return OptionalInt.of(1);
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
        }

        void resetCapture() {
            openedMenu = false;
            lastMenu = null;
        }
    }

    private static CapturingPlayer fakePlayer(GameTestHelper helper, String name) {
        CapturingPlayer p = new CapturingPlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        p.moveTo(origin.getX() + 0.5, origin.getY() + 1.0, origin.getZ() + 0.5, 0f, 0f);
        return p;
    }

    // =========================================================================
    // Reflection bridge to Sable 2.0.6+ (zero compile-time dependency)
    // =========================================================================

    private static final class SableApi {
        private static boolean initialized;
        private static Method getPlotContainer;
        private static MethodHandle removeSubLevel;
        private static MethodHandle processSubLevelRemovals;
        private static Method physicsSystem;
        private static Method getPipeline;
        private static Method getPaused;
        private static Method setPaused;
        private static Method updatePose;
        private static Method pipelineTeleport;
        private static Method pipelineResetVelocity;
        private static Method assembleBlocks;
        private static Method moveBlocks;
        private static Constructor<?> assemblyTransformCtor;
        private static Method transformApplyPos;
        private static Method boundingBoxFrom;
        private static Method subGetPlot;
        private static Method subLogicalPose;
        private static Method subForceUpdateGlobalBounds;
        private static Method subIsRemoved;
        private static Method plotGetCenterBlock;
        private static Method plotGetLoadedChunks;
        private static Method chunkHolderGetChunk;
        private static Method poseTransformPosition;
        private static Object removalReasonRemoved;

        static boolean isLoaded() {
            return ModList.get().isLoaded("sable");
        }

        private static synchronized void ensureInit() {
            if (initialized) {
                return;
            }
            try {
                // Note: never call Class.getMethod() on SubLevelContainer directly because its client-only
                // getContainer(ClientLevel) overload triggers RuntimeDistCleaner on dedicated/gametest servers.
                Class<?> holderCls = Class.forName("dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder");
                Class<?> containerCls = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                Class<?> serverContainerCls = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
                Class<?> subLevelCls = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
                Class<?> serverSubLevelCls = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel");
                Class<?> physicsSystemCls = Class.forName("dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem");
                Class<?> pipelineCls = Class.forName("dev.ryanhcode.sable.api.physics.PhysicsPipeline");
                Class<?> pipelineBodyCls = Class.forName("dev.ryanhcode.sable.api.physics.PhysicsPipelineBody");
                Class<?> assemblyHelperCls = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");
                Class<?> transformCls = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper$AssemblyTransform");
                Class<?> bboxCls = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i");
                Class<?> bboxReadCls = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
                Class<?> levelPlotCls = Class.forName("dev.ryanhcode.sable.sublevel.plot.LevelPlot");
                Class<?> plotChunkHolderCls = Class.forName("dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder");
                Class<?> poseReadCls = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc");
                @SuppressWarnings({"unchecked", "rawtypes"})
                Class<? extends Enum> removalReasonCls = (Class<? extends Enum>)
                        Class.forName("dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason");

                getPlotContainer = holderCls.getMethod("sable$getPlotContainer");
                removeSubLevel = MethodHandles.publicLookup().findVirtual(containerCls, "removeSubLevel",
                        MethodType.methodType(void.class, subLevelCls, removalReasonCls));
                processSubLevelRemovals = MethodHandles.publicLookup().findVirtual(containerCls, "processSubLevelRemovals",
                        MethodType.methodType(void.class));
                physicsSystem = serverContainerCls.getMethod("physicsSystem");
                getPipeline = physicsSystemCls.getMethod("getPipeline");
                getPaused = physicsSystemCls.getMethod("getPaused");
                setPaused = physicsSystemCls.getMethod("setPaused", boolean.class);
                updatePose = physicsSystemCls.getMethod("updatePose", serverSubLevelCls);
                pipelineTeleport = pipelineCls.getMethod("teleport", pipelineBodyCls, Vector3dc.class, Quaterniondc.class);
                pipelineResetVelocity = pipelineCls.getMethod("resetVelocity", pipelineBodyCls);
                assembleBlocks = assemblyHelperCls.getMethod("assembleBlocks",
                        ServerLevel.class, BlockPos.class, Iterable.class, bboxReadCls);
                moveBlocks = assemblyHelperCls.getMethod("moveBlocks",
                        ServerLevel.class, transformCls, Iterable.class);
                assemblyTransformCtor = transformCls.getConstructor(
                        BlockPos.class, BlockPos.class, int.class, Rotation.class, ServerLevel.class);
                transformApplyPos = transformCls.getMethod("apply", BlockPos.class);
                boundingBoxFrom = bboxCls.getMethod("from", Iterable.class);
                subGetPlot = serverSubLevelCls.getMethod("getPlot");
                subLogicalPose = subLevelCls.getMethod("logicalPose");
                subForceUpdateGlobalBounds = subLevelCls.getMethod("forceUpdateGlobalBounds");
                subIsRemoved = subLevelCls.getMethod("isRemoved");
                plotGetCenterBlock = levelPlotCls.getMethod("getCenterBlock");
                plotGetLoadedChunks = levelPlotCls.getMethod("getLoadedChunks");
                chunkHolderGetChunk = plotChunkHolderCls.getMethod("getChunk");
                poseTransformPosition = poseReadCls.getMethod("transformPosition", Vec3.class);
                @SuppressWarnings("unchecked")
                Object removedEnum = Enum.valueOf(removalReasonCls, "REMOVED");
                removalReasonRemoved = removedEnum;
                initialized = true;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Failed to initialize Sable reflection API", e);
            }
        }

        private static Object invoke(Method m, @Nullable Object target, Object... args) {
            try {
                return m.invoke(target, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Sable reflection call failed: " + m.getName(), e);
            }
        }

        private static Object containerOf(ServerLevel level) {
            return invoke(getPlotContainer, level);
        }

        static boolean isPhysicsPaused(ServerLevel level) {
            ensureInit();
            Object ps = invoke(physicsSystem, containerOf(level));
            return (Boolean) invoke(getPaused, ps);
        }

        static void setPhysicsPaused(ServerLevel level, boolean paused) {
            ensureInit();
            Object ps = invoke(physicsSystem, containerOf(level));
            invoke(setPaused, ps, paused);
        }

        static Object assemble(ServerLevel level, BlockPos anchor, List<BlockPos> worldBlocks) {
            ensureInit();
            Object bounds = invoke(boundingBoxFrom, null, worldBlocks);
            Object sub = invoke(assembleBlocks, null, level, anchor, worldBlocks, bounds);
            if (sub == null) {
                throw new IllegalStateException("SubLevelAssemblyHelper.assembleBlocks returned null");
            }
            return sub;
        }

        static BlockPos plotCenter(Object subLevel) {
            ensureInit();
            Object plot = invoke(subGetPlot, subLevel);
            return (BlockPos) invoke(plotGetCenterBlock, plot);
        }

        static void teleport(ServerLevel level, Object subLevel, Vector3d pos, Quaterniond rot) {
            ensureInit();
            Object ps = invoke(physicsSystem, containerOf(level));
            Object pipeline = invoke(getPipeline, ps);
            invoke(pipelineTeleport, pipeline, subLevel, pos, rot);
            invoke(pipelineResetVelocity, pipeline, subLevel);
            invoke(updatePose, ps, subLevel);
            invoke(subForceUpdateGlobalBounds, subLevel);
        }

        static Vec3 plotToWorld(Object subLevel, BlockPos plotPos) {
            ensureInit();
            Object pose = invoke(subLogicalPose, subLevel);
            return (Vec3) invoke(poseTransformPosition, pose, Vec3.atCenterOf(plotPos));
        }

        static Object createTransform(BlockPos anchorPos, BlockPos resultingAnchorPos, Rotation rotation, ServerLevel level) {
            ensureInit();
            int angle = rotation == Rotation.NONE ? 0 : 4 - rotation.ordinal();
            try {
                return assemblyTransformCtor.newInstance(anchorPos, resultingAnchorPos, angle, rotation, level);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Failed to construct AssemblyTransform", e);
            }
        }

        static BlockPos applyTransform(Object transform, BlockPos pos) {
            ensureInit();
            return (BlockPos) invoke(transformApplyPos, transform, pos);
        }

        static boolean isRemoved(Object subLevel) {
            ensureInit();
            return (Boolean) invoke(subIsRemoved, subLevel);
        }

        static void removeSubLevel(ServerLevel level, Object subLevel) {
            ensureInit();
            try {
                if (isRemoved(subLevel)) {
                    processSubLevelRemovals.invoke(containerOf(level));
                } else {
                    removeSubLevel.invoke(containerOf(level), subLevel, removalReasonRemoved);
                }
            } catch (Throwable t) {
                throw new IllegalStateException("Sable removeSubLevel failed", t);
            }
        }

        static List<BlockPos> collectPlotBlocks(Object subLevel) {
            ensureInit();
            Object plot = invoke(subGetPlot, subLevel);
            Collection<?> holders = (Collection<?>) invoke(plotGetLoadedChunks, plot);
            List<BlockPos> out = new ArrayList<>();
            for (Object holder : holders) {
                LevelChunk chunk = (LevelChunk) invoke(chunkHolderGetChunk, holder);
                if (chunk == null) {
                    continue;
                }
                int minX = chunk.getPos().getMinBlockX();
                int minZ = chunk.getPos().getMinBlockZ();
                int minSection = chunk.getMinSection();
                LevelChunkSection[] sections = chunk.getSections();
                for (int si = 0; si < sections.length; si++) {
                    LevelChunkSection sec = sections[si];
                    if (sec == null || sec.hasOnlyAir()) {
                        continue;
                    }
                    int baseY = (minSection + si) << 4;
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                if (!sec.getBlockState(x, y, z).isAir()) {
                                    out.add(new BlockPos(minX + x, baseY + y, minZ + z));
                                }
                            }
                        }
                    }
                }
            }
            return out;
        }

        static void disassemble(ServerLevel level, Object subLevel, BlockPos subAnchor, BlockPos worldGoal, Rotation rotation) {
            ensureInit();
            List<BlockPos> plotBlocks = collectPlotBlocks(subLevel);
            Object transform = createTransform(subAnchor, worldGoal, rotation, level);
            invoke(moveBlocks, null, level, transform, plotBlocks);
            removeSubLevel(level, subLevel);
        }
    }
}
