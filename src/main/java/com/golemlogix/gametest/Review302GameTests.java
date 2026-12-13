package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.CryoMainframeBlockEntity;
import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.CryoMainframeBlock;
import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.curios.CuriosCompat;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.menu.AetherialAspiratorMenu;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.DiskStore;
import com.golemlogix.system.FluidRefundStore;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.MainframeStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.golemlogix.gametest.GolemGameTests.*;

/**
 * Regression tests for the six external review findings in v3.0.2:
 * 1. DiskStore preserves undecodable items/fluids verbatim across saves (both mixed and unknown-only disks).
 * 2. CryoMainframeBlockEntity refunds overflow jobs when coresPerCalculator is reduced across chunk load/save.
 * 3. CraftingJob.load preserves and refunds surviving ingredients when the target or active step mod was removed.
 * 4. AetherialAspiratorMenu never falls back or switches to a second Chronometer when unequipped or replaced.
 * 5. FluidRefundStore resolves and compresses Atlas Core replacement chains well past 16 replacements.
 * 6. CryoPumpMath + CryoPumpBlockEntity produce exact odd rates (1 Source/s and 21 Source/s) without status flicker.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class Review302GameTests {
    private static final String T = "empty";

    private Review302GameTests() {
    }

    private static <E extends BlockEntity> E be(GameTestHelper h, BlockPos pos, Class<E> cls) {
        BlockEntity raw = h.getBlockEntity(pos);
        h.assertTrue(cls.isInstance(raw), "expected " + cls.getSimpleName() + " at " + pos + ", got " + raw);
        return cls.cast(raw);
    }

    /** #1: Undecodable items and fluids on magnetic disks survive load -> mutation -> save -> mod re-installation. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 40)
    public static void review302diskstorepreservesunknownentries(GameTestHelper h) {
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        UUID mixedId = UUID.randomUUID();
        UUID unknownOnlyId = UUID.randomUUID();

        CompoundTag raw = new CompoundTag();
        ListTag disks = new ListTag();

        CompoundTag diskA = new CompoundTag();
        diskA.put("Id", NbtUtils.createUUID(mixedId));
        ListTag itemsA = new ListTag();
        CompoundTag knownEntry = new CompoundTag();
        knownEntry.put("Item", new ItemStack(Items.DIAMOND).save(registries));
        knownEntry.putInt("Count", 128);
        itemsA.add(knownEntry);
        itemsA.add(rawItemEntry("removed_mod:arcane_ingot", 64));
        diskA.put("Items", itemsA);

        ListTag fluidsA = new ListTag();
        fluidsA.add(new FluidStack(Fluids.WATER, 500).save(registries));
        fluidsA.add(rawFluidEntry("removed_mod:molten_ether", 2500));
        diskA.put("Fluids", fluidsA);
        disks.add(diskA);

        CompoundTag diskB = new CompoundTag();
        diskB.put("Id", NbtUtils.createUUID(unknownOnlyId));
        ListTag itemsB = new ListTag();
        itemsB.add(rawItemEntry("removed_mod:relic_ingot", 19));
        diskB.put("Items", itemsB);
        ListTag fluidsB = new ListTag();
        fluidsB.add(rawFluidEntry("removed_mod:liquid_starlight", 1000));
        diskB.put("Fluids", fluidsB);
        disks.add(diskB);

        raw.put("Disks", disks);

        DiskStore loaded = DiskStore.load(raw, registries);
        DiskStore.Disk loadedA = loaded.getOrNull(mixedId);
        DiskStore.Disk loadedB = loaded.getOrNull(unknownOnlyId);
        h.assertTrue(loadedA != null, "mixed disk must load");
        h.assertTrue(loadedB != null, "unknown-only disk must not be dropped by isEmpty()");

        loadedA.items.put(ItemKey.of(new ItemStack(Items.EMERALD)), 10);
        loadedA.storedItems += 10;
        loadedA.itemEpoch++;

        CompoundTag saved = loaded.save(new CompoundTag(), registries);
        CompoundTag savedA = findSavedDisk(saved, mixedId);
        CompoundTag savedB = findSavedDisk(saved, unknownOnlyId);
        h.assertTrue(savedA != null && savedB != null, "both disks must be written back on save");
        h.assertTrue(hasItemWithIdAndCount(savedA.getList("Items", Tag.TAG_COMPOUND), "removed_mod:arcane_ingot", 64),
                "mixed disk must preserve unknown item verbatim across save");
        h.assertTrue(hasFluidWithIdAndAmount(savedA.getList("Fluids", Tag.TAG_COMPOUND), "removed_mod:molten_ether", 2500),
                "mixed disk must preserve unknown fluid verbatim across save");
        h.assertTrue(hasItemWithIdAndCount(savedB.getList("Items", Tag.TAG_COMPOUND), "removed_mod:relic_ingot", 19),
                "unknown-only disk must preserve unknown item verbatim across save");
        h.assertTrue(hasFluidWithIdAndAmount(savedB.getList("Fluids", Tag.TAG_COMPOUND), "removed_mod:liquid_starlight", 1000),
                "unknown-only disk must preserve unknown fluid verbatim across save");

        savedB.getList("Items", Tag.TAG_COMPOUND).getCompound(0).getCompound("Item").putString("id", "minecraft:gold_ingot");
        savedB.getList("Fluids", Tag.TAG_COMPOUND).getCompound(0).putString("id", "minecraft:lava");
        DiskStore restored = DiskStore.load(saved, registries);
        DiskStore.Disk restoredB = restored.getOrNull(unknownOnlyId);
        h.assertTrue(restoredB != null
                        && restoredB.items.getOrDefault(ItemKey.of(new ItemStack(Items.GOLD_INGOT)), 0) == 19
                        && restoredB.storedFluids == 1000L,
                "re-installed mod entries must decode back into live items and fluids");
        h.succeed();
    }

    /** #2: Lowering mainframe coresPerCalculator from 2 to 1 across chunk load/save refunds trimmed core jobs. */
    @GameTest(template = T, batch = "review302_mainframe_cfg", timeoutTicks = 80)
    public static void review302mainframecorelimitdroprefunds(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        be(h, bay, CopperDriveBayBlockEntity.class).getContainer()
                .setItem(1, new ItemStack(ModItems.FLUID_DISK_4K.get()));

        BlockPos mfCtl = new BlockPos(5, 1, 9);
        h.setBlock(mfCtl, ModBlocks.CRYO_MAINFRAME.get().defaultBlockState()
                .setValue(CryoMainframeBlock.FACING, Direction.SOUTH));
        BlockPos mfAbs = h.absolutePos(mfCtl);
        for (int i = 0; i < MainframeStructure.CELLS.length; i++) {
            BlockPos p = MainframeStructure.cellPos(mfAbs, Direction.SOUTH, i);
            h.getLevel().setBlock(p, MainframeStructure.originalState(i, Direction.EAST), 3);
        }
        put(h, new BlockPos(4, 1, 7), ModBlocks.BASIC_SNOW_PIPE.get());

        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity gateway = be(h, PROV, PatternProviderBlockEntity.class);
        gateway.getContainer().setItem(0, card(new PatternData(false,
                List.of(new ItemStack(Items.DIAMOND, 32)),
                List.of(new ItemStack(Items.NETHER_STAR)))));
        gateway.getContainer().setItem(1, card(new PatternData(false,
                List.of(new ItemStack(Items.IRON_INGOT, 48), FluidGhostItem.of(new FluidStack(Fluids.WATER, 1500))),
                List.of(new ItemStack(Items.BEACON)))));

        ItemKey diamondKey = ItemKey.of(new ItemStack(Items.DIAMOND));
        ItemKey ironKey = ItemKey.of(new ItemStack(Items.IRON_INGOT));

        h.runAfterDelay(25, () -> {
            var registries = h.getLevel().registryAccess();
            CryoMainframeBlockEntity mf = be(h, mfCtl, CryoMainframeBlockEntity.class);
            h.assertTrue(mf.formed(), "mainframe formed");
            mf.getCalculators().setItem(0, new ItemStack(ModBlocks.CRYO_CALCULATOR.get()));
            h.assertTrue(mf.cores().size() == 2, "1 calculator = 2 cores at default config");

            GolemNetwork n = GolemNetwork.refresh(h.getLevel(), h.absolutePos(bay));
            h.assertTrue(n.insertItem(new ItemStack(Items.DIAMOND, 32), false).isEmpty(), "seed 32 diamonds");
            h.assertTrue(n.insertItem(new ItemStack(Items.IRON_INGOT, 48), false).isEmpty(), "seed 48 iron");
            h.assertTrue(n.insertFluid(new FluidStack(Fluids.WATER, 1500), false) == 1500, "seed 1500 mB water");

            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.NETHER_STAR)), 1).type() == GolemNetwork.StartType.STARTED,
                    "job 0 started on core 0");
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.BEACON)), 1).type() == GolemNetwork.StartType.STARTED,
                    "job 1 started on core 1");
            h.assertTrue(mf.busyCores() == 2, "both cores busy");
            h.assertTrue(n.itemCountOf(diamondKey) == 0 && n.itemCountOf(ironKey) == 0 && n.fluidCountOf(Fluids.WATER) == 0,
                    "all ingredients reserved into mainframe jobs");

            CompoundTag savedTwoCores = mf.saveWithoutMetadata(registries);
            int oldLimit = GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.get();
            try {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(1);
                mf.loadWithComponents(savedTwoCores, registries);
                CompoundTag untickedSave = mf.saveWithoutMetadata(registries);
                mf.loadWithComponents(untickedSave, registries);
            } finally {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(oldLimit);
            }
            h.assertTrue(mf.cores().size() == 1 && mf.cores().get(0).getJob() != null,
                    "core 0 must remain active with 1 core loaded");
        });

        h.runAfterDelay(45, () -> {
            GolemNetwork n = net(h, bay);
            CryoMainframeBlockEntity mf = be(h, mfCtl, CryoMainframeBlockEntity.class);
            h.assertTrue(mf.cores().size() == 1 && mf.cores().get(0).getJob() != null,
                    "core 0 still holds its Nether Star job");
            h.assertTrue(n.itemCountOf(ironKey) == 48L && n.fluidCountOf(Fluids.WATER) == 1500L,
                    "trimmed core 1 job must refund all 48 iron and 1500 mB water, got iron="
                            + n.itemCountOf(ironKey) + " water=" + n.fluidCountOf(Fluids.WATER));
            h.succeed();
        });
    }

    /** #3: Unrecognized target or active step after removing a mod still loads and refunds all surviving resources. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 80)
    public static void review302craftingjobunknowntargetrefundsvanilla(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        be(h, bay, CopperDriveBayBlockEntity.class).getContainer()
                .setItem(1, new ItemStack(ModItems.FLUID_DISK_4K.get()));
        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        h.setBlock(CPU, ModBlocks.CRYO_CALCULATOR.get());

        PatternProviderBlockEntity gateway = be(h, PROV, PatternProviderBlockEntity.class);
        gateway.getContainer().setItem(0, card(new PatternData(false,
                List.of(new ItemStack(Items.DIAMOND, 64), new ItemStack(Items.GOLD_INGOT, 32),
                        FluidGhostItem.of(new FluidStack(Fluids.WATER, 2000))),
                List.of(new ItemStack(Items.EMERALD_BLOCK)))));

        ItemKey diamondKey = ItemKey.of(new ItemStack(Items.DIAMOND));
        ItemKey goldKey = ItemKey.of(new ItemStack(Items.GOLD_INGOT));

        h.runAfterDelay(15, () -> {
            var level = h.getLevel();
            var registries = level.registryAccess();
            GolemNetwork n = net(h, bay);
            h.assertTrue(n.insertItem(new ItemStack(Items.DIAMOND, 64), false).isEmpty(), "seed 64 diamonds");
            h.assertTrue(n.insertItem(new ItemStack(Items.GOLD_INGOT, 32), false).isEmpty(), "seed 32 gold");
            h.assertTrue(n.insertFluid(new FluidStack(Fluids.WATER, 2000), false) == 2000, "seed 2000 mB water");

            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.EMERALD_BLOCK)), 1).type() == GolemNetwork.StartType.STARTED,
                    "craft started");
            CryoCalculatorBlockEntity calc = be(h, CPU, CryoCalculatorBlockEntity.class);
            h.assertTrue(calc.getJob() != null, "calculator holds job");
            h.assertTrue(n.itemCountOf(diamondKey) == 0 && n.itemCountOf(goldKey) == 0 && n.fluidCountOf(Fluids.WATER) == 0,
                    "all vanilla resources reserved");

            CompoundTag cpuSaved = calc.saveWithoutMetadata(registries);
            CompoundTag jobTag = cpuSaved.getCompound("Job");
            jobTag.getCompound("Target").putString("id", "removed_mod:deleted_machine");
            ListTag targets = jobTag.getList("Targets", Tag.TAG_COMPOUND);
            for (int i = 0; i < targets.size(); i++) {
                targets.getCompound(i).getCompound("Item").putString("id", "removed_mod:deleted_machine");
            }

            CraftingJob directLoaded = CraftingJob.load(jobTag, registries, level.dimension());
            h.assertTrue(directLoaded != null,
                    "CraftingJob.load must not drop surviving vanilla reserves when target item mod was removed");
            h.assertTrue(!directLoaded.target().stack().isEmpty(), "loaded broken job must still expose a valid non-empty target()");

            calc.loadWithComponents(cpuSaved, registries);
            CompoundTag reSaved = calc.saveWithoutMetadata(registries);
            calc.loadWithComponents(reSaved, registries);
        });

        h.runAfterDelay(35, () -> {
            var level = h.getLevel();
            var registries = level.registryAccess();
            GolemNetwork n = net(h, bay);
            CryoCalculatorBlockEntity calc = be(h, CPU, CryoCalculatorBlockEntity.class);
            h.assertTrue(calc.isIdle(), "calculator must finish refunding broken-target job and return to idle");
            h.assertTrue(n.itemCountOf(diamondKey) == 64L
                            && n.itemCountOf(goldKey) == 32L
                            && n.fluidCountOf(Fluids.WATER) == 2000L,
                    "all vanilla items and fluids must be refunded, got diamonds=" + n.itemCountOf(diamondKey)
                            + " gold=" + n.itemCountOf(goldKey) + " water=" + n.fluidCountOf(Fluids.WATER));

            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.EMERALD_BLOCK)), 1).type() == GolemNetwork.StartType.STARTED,
                    "second craft started");
            CompoundTag cpuSaved2 = calc.saveWithoutMetadata(registries);
            CompoundTag badStep = new CompoundTag();
            badStep.put("Pattern", new CompoundTag());
            badStep.putLong("Remaining", 2L);
            ListTag badSteps = new ListTag();
            badSteps.add(badStep);
            cpuSaved2.getCompound("Job").put("Steps", badSteps);
            calc.loadWithComponents(cpuSaved2, registries);
        });

        h.runAfterDelay(55, () -> {
            GolemNetwork n = net(h, bay);
            CryoCalculatorBlockEntity calc = be(h, CPU, CryoCalculatorBlockEntity.class);
            h.assertTrue(calc.isIdle(), "calculator must also refund job whose active step failed to decode");
            h.assertTrue(n.itemCountOf(diamondKey) == 64L
                            && n.itemCountOf(goldKey) == 32L
                            && n.fluidCountOf(Fluids.WATER) == 2000L,
                    "all reserves must be refunded after broken active step");
            h.succeed();
        });
    }

    /** #4: Open AetherialAspiratorMenu never switches to or mutates a second Chronometer on unequip or slot swap. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 40)
    public static void review302aspiratormenunocrosscurioswitch(GameTestHelper h) {
        baseNetwork(h);
        BlockPos core = h.absolutePos(CORE);

        h.runAfterDelay(8, () -> {
            ServerPlayer player = testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 4.5, 0f, 0f);
            Inventory inv = player.getInventory();
            inv.clearContent();

            ItemStack spareChrono = makeChronoWithAspirator(h, 9, true, new ItemStack(Items.EMERALD));
            inv.setItem(12, spareChrono);

            ItemStack curioChrono = makeChronoWithAspirator(h, 4, false, new ItemStack(Items.COBBLESTONE));
            if (CuriosCompat.isLoaded()) {
                h.assertTrue(CuriosCompat.wear(player, curioChrono), "equip Curios Chronometer");
                AetherialAspiratorMenu curioMenu = new AetherialAspiratorMenu(940, inv, Chronometers.CURIO, true);
                h.assertTrue(curioMenu.stillValid(player), "Curio Aspirator menu valid while worn");
                CuriosCompat.wear(player, ItemStack.EMPTY);

                h.assertFalse(curioMenu.stillValid(player),
                        "unequipping Curios Chronometer must invalidate menu, not switch to spare Chronometer");
                curioMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_MIN);
                curioMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_TOGGLE_MODE);
                curioMenu.setGhost(player, 0, new ItemStack(Items.DIRT));
            } else {
                AetherialAspiratorMenu curioMenu = new AetherialAspiratorMenu(940, inv, Chronometers.CURIO, true);
                h.assertFalse(curioMenu.stillValid(player),
                        "CURIO menu without worn Chronometer must never bind to inventory spare");
                curioMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_MIN);
            }

            AspiratorConfigData spareAfterCurio = AetherialAspiratorItem.getConfig(PortableChronometerItem.getAspirator(inv.getItem(12)));
            h.assertTrue(spareAfterCurio.radius() == 9 && spareAfterCurio.blacklist()
                            && spareAfterCurio.filterAt(0).is(Items.EMERALD),
                    "spare Chronometer settings must remain untouched after Curios unequip");

            ItemStack offhandChrono = makeChronoWithAspirator(h, 5, false, new ItemStack(Items.OAK_LOG));
            ItemStack replacementChrono = makeChronoWithAspirator(h, 10, true, new ItemStack(Items.DIAMOND));
            inv.setItem(Inventory.SLOT_OFFHAND, offhandChrono);
            AetherialAspiratorMenu offMenu = new AetherialAspiratorMenu(941, inv, Inventory.SLOT_OFFHAND, true);
            h.assertTrue(offMenu.stillValid(player), "offhand Aspirator menu valid initially");

            inv.setItem(Inventory.SLOT_OFFHAND, replacementChrono);
            h.assertFalse(offMenu.stillValid(player),
                    "replacing offhand Chronometer with another Chronometer must invalidate open Aspirator menu");
            offMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_MIN);
            AspiratorConfigData repCfg = AetherialAspiratorItem.getConfig(PortableChronometerItem.getAspirator(replacementChrono));
            h.assertTrue(repCfg.radius() == 10 && repCfg.blacklist() && repCfg.filterAt(0).is(Items.DIAMOND),
                    "replacement Chronometer must not be mutated by stale Aspirator menu");
            h.succeed();
        });
    }

    /** #5: After 20 consecutive Atlas Core replacements, an unloaded/disconnected CPU's old job still authorizes and refunds. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 80)
    public static void review302corelineageexceeds16replacements(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        be(h, bay, CopperDriveBayBlockEntity.class).getContainer()
                .setItem(1, new ItemStack(ModItems.FLUID_DISK_4K.get()));
        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity gateway = be(h, PROV, PatternProviderBlockEntity.class);
        gateway.getContainer().setItem(0, card(new PatternData(false,
                List.of(new ItemStack(Items.DIAMOND, 24), FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000))),
                List.of(new ItemStack(Items.BLUE_ICE)))));

        BlockPos remote = new BlockPos(1, 1, 6);
        put(h, remote.east(1), ModBlocks.BASIC_SNOW_PIPE.get());
        put(h, remote.east(2), ModBlocks.BASIC_SNOW_PIPE.get());
        put(h, remote, ModBlocks.CRYO_CALCULATOR.get());

        ItemKey diamondKey = ItemKey.of(new ItemStack(Items.DIAMOND));
        UUID[] initialCoreId = new UUID[1];

        h.runAfterDelay(15, () -> {
            var level = h.getLevel();
            var registries = level.registryAccess();
            GolemNetwork n = GolemNetwork.refresh(level, h.absolutePos(bay));
            initialCoreId[0] = n.core().id();

            h.assertTrue(n.insertItem(new ItemStack(Items.DIAMOND, 24), false).isEmpty(), "seed 24 diamonds");
            h.assertTrue(n.insertFluid(new FluidStack(Fluids.WATER, 1000), false) == 1000, "seed 1000 mB water");
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.BLUE_ICE)), 1).type() == GolemNetwork.StartType.STARTED,
                    "remote craft started");

            CryoCalculatorBlockEntity remoteCpu = be(h, remote, CryoCalculatorBlockEntity.class);
            h.assertTrue(remoteCpu.getJob() != null && initialCoreId[0].equals(remoteCpu.getJob().coreId()),
                    "remote job stamped with initial core C0");

            h.setBlock(remote.east(), Blocks.AIR);
            GolemNetwork.refresh(level, h.absolutePos(remote));

            for (int step = 0; step < 20; step++) {
                h.setBlock(CORE, Blocks.AIR);
                h.setBlock(CORE, ModBlocks.ATLAS_CORE.get());
                AtlasCoreBlockEntity nextCore = be(h, CORE, AtlasCoreBlockEntity.class);
                GolemNetwork liveNet = GolemNetwork.refresh(level, h.absolutePos(bay));
                FluidRefundStore.claimFor(nextCore, liveNet);
            }

            FluidRefundStore store = FluidRefundStore.get(level.getServer());
            store.reloadFrom(store.save(new CompoundTag(), registries), registries);

            AtlasCoreBlockEntity core20 = be(h, CORE, AtlasCoreBlockEntity.class);
            h.assertTrue(FluidRefundStore.isAuthorizedOwner(level, initialCoreId[0], core20),
                    "core20 must remain authorized for C0 after 20 replacements (exceeding old 16-hop limit)");

            put(h, remote.east(), ModBlocks.BASIC_SNOW_PIPE.get());
            GolemNetwork.refresh(level, h.absolutePos(bay));
            GolemNetwork.refresh(level, h.absolutePos(remote));
            remoteCpu.cancelJob();
        });

        h.runAfterDelay(35, () -> {
            GolemNetwork n = net(h, bay);
            CryoCalculatorBlockEntity remoteCpu = be(h, remote, CryoCalculatorBlockEntity.class);
            h.assertTrue(remoteCpu.isIdle(), "remote CPU must authorize and finish refunding after 20 core replacements");
            h.assertTrue(n.itemCountOf(diamondKey) == 24L && n.fluidCountOf(Fluids.WATER) == 1000L,
                    "all 24 diamonds and 1000 mB water must return to core20's network, got diamonds="
                            + n.itemCountOf(diamondKey) + " water=" + n.fluidCountOf(Fluids.WATER));
            h.succeed();
        });
    }

    /** #6: Cryo-Pump produces exact odd configured rates (1 Source/s and 21 Source/s) without status flicker. */
    @GameTest(template = T, batch = "review302_pump_cfg", timeoutTicks = 120)
    public static void review302cryopumpoddratesexactpersecond(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pumpPos = new BlockPos(3, 2, 3);
        BlockPos jarPos = new BlockPos(3, 2, 4);
        h.setBlock(pumpPos, ModBlocks.CRYO_PUMP.get().defaultBlockState().setValue(CryoPumpBlock.FACING, Direction.SOUTH));
        CryoJarBlock.place(level, h.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(pumpPos), Direction.UP);
        h.assertTrue(tank != null && tank.fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE) == 4000,
                "filled 4000 mB water");
        CryoPumpBlockEntity pump = be(h, pumpPos, CryoPumpBlockEntity.class);
        pump.getCatalyst().setItem(0, new ItemStack(Items.PACKED_ICE, 1));

        int origRate = GolemConfig.CRYO_PUMP_RATE.get();
        boolean origForce = GolemConfig.CRYO_PUMP_FORCE_ON.get();
        GolemConfig.CRYO_PUMP_FORCE_ON.set(true);
        GolemConfig.CRYO_PUMP_RATE.set(1);

        int[] baseAt10 = new int[1];
        int[] after2sRate1 = new int[1];
        boolean[] statusFlickered = new boolean[1];
        int[] baseRate21 = new int[1];

        h.runAfterDelay(10, () -> baseAt10[0] = be(h, jarPos, CryoJarBlockEntity.class).available());
        for (int checkTick : new int[]{20, 30, 40, 50}) {
            h.runAfterDelay(checkTick, () -> {
                if (be(h, pumpPos, CryoPumpBlockEntity.class).status() != CryoPumpBlockEntity.STATUS_WORKING) {
                    statusFlickered[0] = true;
                }
            });
        }
        h.runAfterDelay(50, () -> {
            after2sRate1[0] = be(h, jarPos, CryoJarBlockEntity.class).available() - baseAt10[0];
            GolemConfig.CRYO_PUMP_RATE.set(21);
            baseRate21[0] = be(h, jarPos, CryoJarBlockEntity.class).available();
        });
        h.runAfterDelay(90, () -> {
            int after2sRate21 = be(h, jarPos, CryoJarBlockEntity.class).available() - baseRate21[0];
            GolemConfig.CRYO_PUMP_RATE.set(origRate);
            GolemConfig.CRYO_PUMP_FORCE_ON.set(origForce);

            h.assertTrue(!statusFlickered[0],
                    "Cryo-Pump at rate=1 must remain STATUS_WORKING across both half-second batches without NO_WATER flicker");
            h.assertTrue(after2sRate1[0] == 2,
                    "Cryo-Pump at rate=1 must produce exact 2 Source over 2.0s (1/s), got " + after2sRate1[0]);
            h.assertTrue(after2sRate21 == 42,
                    "Cryo-Pump at rate=21 must produce exact 42 Source over 2.0s (21/s), got " + after2sRate21);
            h.succeed();
        });
    }

    /** Follow-up #1: Cassettes carrying unknown mod entries allow reading known stock, but block writes and rewinding. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 60)
    public static void review302followupdiskunknownlocks(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        var level = h.getLevel();
        var registries = level.registryAccess();

        ItemStack itemDisk = new ItemStack(ModItems.COPPER_DISK_4K.get());
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_4K.get());
        ItemStack rewinderDisk = new ItemStack(ModItems.COPPER_DISK_4K.get());
        UUID itemId = UUID.randomUUID();
        UUID fluidId = UUID.randomUUID();
        UUID rewinderId = UUID.randomUUID();
        itemDisk.set(ModDataComponents.DISK_ID.get(), itemId);
        fluidDisk.set(ModDataComponents.DISK_ID.get(), fluidId);
        rewinderDisk.set(ModDataComponents.DISK_ID.get(), rewinderId);

        CompoundTag raw = new CompoundTag();
        ListTag disks = new ListTag();

        CompoundTag dItem = new CompoundTag();
        dItem.put("Id", NbtUtils.createUUID(itemId));
        ListTag itList = new ListTag();
        CompoundTag knownDiamond = new CompoundTag();
        knownDiamond.put("Item", new ItemStack(Items.DIAMOND).save(registries));
        knownDiamond.putInt("Count", 10);
        itList.add(knownDiamond);
        itList.add(rawItemEntry("removed_mod:heavy_gear", 60));
        dItem.put("Items", itList);
        disks.add(dItem);

        CompoundTag dFluid = new CompoundTag();
        dFluid.put("Id", NbtUtils.createUUID(fluidId));
        ListTag flList = new ListTag();
        flList.add(rawFluidEntry("removed_mod:arcane_brine", 3000));
        dFluid.put("Fluids", flList);
        disks.add(dFluid);

        CompoundTag dRew = new CompoundTag();
        dRew.put("Id", NbtUtils.createUUID(rewinderId));
        ListTag rewItems = new ListTag();
        rewItems.add(rawItemEntry("removed_mod:hidden_artifact", 12));
        dRew.put("Items", rewItems);
        disks.add(dRew);

        raw.put("Disks", disks);
        DiskStore loaded = DiskStore.load(raw, registries);
        DiskStore liveStore = DiskStore.get(level.getServer());
        liveStore.getOrCreate(itemId).items.putAll(loaded.getOrNull(itemId).items);
        liveStore.getOrCreate(itemId).storedItems = loaded.getOrNull(itemId).storedItems;
        liveStore.getOrCreate(itemId).unknownItems.addAll(loaded.getOrNull(itemId).unknownItems);
        liveStore.getOrCreate(fluidId).unknownFluids.addAll(loaded.getOrNull(fluidId).unknownFluids);
        liveStore.getOrCreate(rewinderId).unknownItems.addAll(loaded.getOrNull(rewinderId).unknownItems);

        CopperDriveBayBlockEntity bayBe = be(h, bay, CopperDriveBayBlockEntity.class);
        bayBe.getContainer().setItem(0, itemDisk);
        bayBe.getContainer().setItem(1, fluidDisk);

        BlockPos rewPos = new BlockPos(4, 1, 3);
        h.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get());
        ReelRewinderBlockEntity rew = be(h, rewPos, ReelRewinderBlockEntity.class);
        rew.setDirectionMode(ReelRewinderBlockEntity.REEL_TO_NETWORK);
        rew.setCompletionPolicy(ReelRewinderBlockEntity.WHEN_IDLE);
        rew.getActive().setItem(0, rewinderDisk);

        h.runAfterDelay(20, () -> {
            GolemNetwork n = net(h, bay);
            ItemStack extracted = n.extractItem(new ItemStack(Items.DIAMOND), 4, false);
            h.assertTrue(extracted.getCount() == 4, "known items on unknown-carrying disk must remain extractable");

            h.assertTrue(DiskStorage.insertItem(itemDisk, new ItemStack(Items.COBBLESTONE, 16), true) == 0
                            && DiskStorage.insertItem(itemDisk, new ItemStack(Items.COBBLESTONE, 16), false) == 0,
                    "direct item writes must be blocked on disk with unknown entries");
            h.assertTrue(n.insertItem(new ItemStack(Items.COBBLESTONE, 16), true).getCount() == 16
                            && n.insertItem(new ItemStack(Items.COBBLESTONE, 16), false).getCount() == 16,
                    "network item writes (simulate and execute) must be blocked on disk with unknown entries");
            h.assertTrue(n.insertFluid(new FluidStack(Fluids.WATER, 500), true) == 0
                            && n.insertFluid(new FluidStack(Fluids.WATER, 500), false) == 0,
                    "network fluid writes (simulate and execute) must be blocked on disk with unknown entries");

            ReelRewinderBlockEntity rewNow = be(h, rewPos, ReelRewinderBlockEntity.class);
            h.assertTrue(!rewNow.getActive().getItem(0).isEmpty() && rewNow.getOutput().getItem(0).isEmpty(),
                    "Reel Rewinder must hold and refuse to rewind/auto-eject a cassette with unknown entries");
            h.succeed();
        });
    }

    /** Follow-up #2: Offline/full mainframe orphan refund spawns zero world drops (no despawn risk) and recovers via FluidRefundStore. */
    @GameTest(template = T, batch = "review302_mainframe_cfg", timeoutTicks = 80)
    public static void review302followupmainframeorphanzerodrops(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        be(h, bay, CopperDriveBayBlockEntity.class).getContainer()
                .setItem(1, new ItemStack(ModItems.FLUID_DISK_4K.get()));

        BlockPos mfCtl = new BlockPos(5, 1, 9);
        h.setBlock(mfCtl, ModBlocks.CRYO_MAINFRAME.get().defaultBlockState()
                .setValue(CryoMainframeBlock.FACING, Direction.SOUTH));
        BlockPos mfAbs = h.absolutePos(mfCtl);
        for (int i = 0; i < MainframeStructure.CELLS.length; i++) {
            BlockPos p = MainframeStructure.cellPos(mfAbs, Direction.SOUTH, i);
            h.getLevel().setBlock(p, MainframeStructure.originalState(i, Direction.EAST), 3);
        }
        BlockPos mfPipe = new BlockPos(4, 1, 7);
        put(h, mfPipe, ModBlocks.BASIC_SNOW_PIPE.get());

        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity gateway = be(h, PROV, PatternProviderBlockEntity.class);
        gateway.getContainer().setItem(0, card(new PatternData(false,
                List.of(new ItemStack(Items.DIAMOND, 16)),
                List.of(new ItemStack(Items.NETHER_STAR)))));
        gateway.getContainer().setItem(1, card(new PatternData(false,
                List.of(new ItemStack(Items.IRON_INGOT, 40), FluidGhostItem.of(new FluidStack(Fluids.WATER, 300))),
                List.of(new ItemStack(Items.BEACON)))));

        ItemKey ironKey = ItemKey.of(new ItemStack(Items.IRON_INGOT));

        h.runAfterDelay(25, () -> {
            var registries = h.getLevel().registryAccess();
            CryoMainframeBlockEntity mf = be(h, mfCtl, CryoMainframeBlockEntity.class);
            mf.getCalculators().setItem(0, new ItemStack(ModBlocks.CRYO_CALCULATOR.get()));

            GolemNetwork n = GolemNetwork.refresh(h.getLevel(), h.absolutePos(bay));
            n.insertItem(new ItemStack(Items.DIAMOND, 16), false);
            n.insertItem(new ItemStack(Items.IRON_INGOT, 200), false);
            n.insertFluid(new FluidStack(Fluids.WATER, 1500), false);
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.NETHER_STAR)), 1).type() == GolemNetwork.StartType.STARTED,
                    "job 0 started");
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.BEACON)), 5).type() == GolemNetwork.StartType.STARTED,
                    "job 1 started");

            CompoundTag savedTwoCores = mf.saveWithoutMetadata(registries);
            h.setBlock(mfPipe, Blocks.AIR);
            GolemNetwork.refresh(h.getLevel(), mfAbs);

            int oldLimit = GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.get();
            try {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(1);
                mf.loadWithComponents(savedTwoCores, registries);
            } finally {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(oldLimit);
            }
        });

        h.runAfterDelay(45, () -> {
            AABB box = new AABB(mfAbs).inflate(6.0);
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, box);
            h.assertTrue(drops.isEmpty(),
                    "offline mainframe orphan refund must spawn 0 world item drops (avoiding 5-min despawn), found " + drops.size());

            GolemNetwork n = net(h, bay);
            h.assertTrue(n.itemCountOf(ironKey) == 200L && n.fluidCountOf(Fluids.WATER) == 1500L,
                    "owning Atlas Core must recover all 200 iron and 1500 mB water without world drops, got iron="
                            + n.itemCountOf(ironKey) + " water=" + n.fluidCountOf(Fluids.WATER));
            h.succeed();
        });
    }

    /** Follow-up #3: Unloaded CPU job retains Atlas Core authorization even after 600 (>512) consecutive core replacements. */
    @GameTest(template = T, batch = "review302", timeoutTicks = 60)
    public static void review302followupcorelineage600(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        BlockPos absCore = h.absolutePos(CORE);

        h.runAfterDelay(10, () -> {
            var level = h.getLevel();
            var registries = level.registryAccess();
            AtlasCoreBlockEntity initialCore = be(h, CORE, AtlasCoreBlockEntity.class);
            UUID core0 = initialCore.id();

            h.setBlock(CORE, Blocks.AIR);
            h.setBlock(CORE, ModBlocks.ATLAS_CORE.get());
            AtlasCoreBlockEntity liveCore = be(h, CORE, AtlasCoreBlockEntity.class);
            GolemNetwork liveNet = GolemNetwork.refresh(level, h.absolutePos(bay));
            FluidRefundStore.claimFor(liveCore, liveNet);

            for (int step = 0; step < 600; step++) {
                FluidRefundStore.recordRetiredCore(level, UUID.randomUUID(), absCore);
                FluidRefundStore.claimFor(liveCore, liveNet);
            }

            FluidRefundStore store = FluidRefundStore.get(level.getServer());
            store.reloadFrom(store.save(new CompoundTag(), registries), registries);

            h.assertTrue(FluidRefundStore.isAuthorizedOwner(level, core0, liveCore),
                    "liveCore must remain authorized for unloaded CPU's oldest core0 even after >512 core promotions");
            h.succeed();
        });
    }

    /**
     * Follow-up #4: In a full Void-Valve network, giveBack must never destroy refunded reserves, and demolishing a
     * Mainframe with orphanJobs BEFORE its first serverTick must spawn zero world drops for those orphan jobs.
     */
    @GameTest(template = T, batch = "review302_mainframe_cfg", timeoutTicks = 100)
    public static void review302followupvoidvalverefundandpretickbreak(GameTestHelper h) {
        BlockPos bay = baseNetwork(h);
        CopperDriveBayBlockEntity bayBe = be(h, bay, CopperDriveBayBlockEntity.class);

        ItemStack itemDisk = new ItemStack(ModItems.COPPER_DISK_1K.get());
        DiskStorage.setPartition(itemDisk, new DiskPartitionData(
                List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.DIAMOND)),
                0b11L, false));
        ItemStack fluidDisk = new ItemStack(ModItems.FLUID_DISK_1K.get());
        DiskStorage.setPartition(fluidDisk, new DiskPartitionData(
                List.of(FluidGhostItem.of(new FluidStack(Fluids.WATER, 1000))),
                0b1L, false));
        bayBe.getContainer().setItem(0, itemDisk);
        bayBe.getContainer().setItem(1, fluidDisk);

        BlockPos valvePos = bay.east(2);
        h.setBlock(valvePos, ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                .setValue(CryoVoidValveBlock.FACING, Direction.EAST)
                .setValue(CryoVoidValveBlock.ATTACHED, true));

        BlockPos mfCtl = new BlockPos(5, 1, 9);
        h.setBlock(mfCtl, ModBlocks.CRYO_MAINFRAME.get().defaultBlockState()
                .setValue(CryoMainframeBlock.FACING, Direction.SOUTH));
        BlockPos mfAbs = h.absolutePos(mfCtl);
        for (int i = 0; i < MainframeStructure.CELLS.length; i++) {
            BlockPos p = MainframeStructure.cellPos(mfAbs, Direction.SOUTH, i);
            h.getLevel().setBlock(p, MainframeStructure.originalState(i, Direction.EAST), 3);
        }
        BlockPos mfPipe = new BlockPos(4, 1, 7);
        put(h, mfPipe, ModBlocks.BASIC_SNOW_PIPE.get());

        h.setBlock(PROV, ModBlocks.PATTERN_PROVIDER.get());
        PatternProviderBlockEntity gateway = be(h, PROV, PatternProviderBlockEntity.class);
        gateway.getContainer().setItem(0, card(new PatternData(false,
                List.of(new ItemStack(Items.DIAMOND, 16)),
                List.of(new ItemStack(Items.NETHER_STAR)))));
        gateway.getContainer().setItem(1, card(new PatternData(false,
                List.of(new ItemStack(Items.IRON_INGOT, 40), FluidGhostItem.of(new FluidStack(Fluids.WATER, 300))),
                List.of(new ItemStack(Items.BEACON)))));

        ItemKey ironKey = ItemKey.of(new ItemStack(Items.IRON_INGOT));

        h.runAfterDelay(25, () -> {
            h.assertTrue(bayBe.attachedVoidValve() != null, "bay must discover its attached Cryo-Void Relief Valve");
            var registries = h.getLevel().registryAccess();
            CryoMainframeBlockEntity mf = be(h, mfCtl, CryoMainframeBlockEntity.class);
            mf.getCalculators().setItem(0, new ItemStack(ModBlocks.CRYO_CALCULATOR.get()));

            GolemNetwork n = GolemNetwork.refresh(h.getLevel(), h.absolutePos(bay));
            n.insertItem(new ItemStack(Items.DIAMOND, 16), false);
            n.insertItem(new ItemStack(Items.IRON_INGOT, 120), false);
            n.insertFluid(new FluidStack(Fluids.WATER, 900), false);
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.NETHER_STAR)), 1).type() == GolemNetwork.StartType.STARTED,
                    "core 0 job started");
            h.assertTrue(n.startCrafting(ItemKey.of(new ItemStack(Items.BEACON)), 3).type() == GolemNetwork.StartType.STARTED,
                    "core 1 job started (120 iron + 900 mB water)");

            CompoundTag savedTwoCores = mf.saveWithoutMetadata(registries);

            n.insertItem(new ItemStack(Items.IRON_INGOT, 1000), false);
            n.insertFluid(new FluidStack(Fluids.WATER, 1000), false);
            h.assertTrue(n.itemCountOf(ironKey) == 1000L && n.fluidCountOf(Fluids.WATER) == 1000L,
                    "both 1k whitelist disks must be 100% full");
            h.assertTrue(n.insertItem(new ItemStack(Items.IRON_INGOT, 10), false).isEmpty(),
                    "passive overflow insert must be voided by active Relief Valve");

            int oldLimit = GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.get();
            try {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(1);
                mf.loadWithComponents(savedTwoCores, registries);
            } finally {
                GolemConfig.MAINFRAME_CORES_PER_CALCULATOR.set(oldLimit);
            }
            h.setBlock(mfCtl, Blocks.AIR);

            AABB box = new AABB(mfAbs).inflate(6.0);
            List<ItemEntity> ironDrops = h.getLevel().getEntitiesOfClass(ItemEntity.class, box,
                    e -> e.getItem().is(Items.IRON_INGOT));
            h.assertTrue(ironDrops.isEmpty(),
                    "demolishing Mainframe before first tick must spawn 0 world drops for orphanJob iron, found " + ironDrops.size());
        });

        h.runAfterDelay(50, () -> {
            GolemNetwork n = net(h, bay);
            n.extractItem(new ItemStack(Items.IRON_INGOT), 500, false);
            n.extractFluid(new FluidStack(Fluids.WATER, 1), 1000, false);
            h.assertTrue(n.itemCountOf(ironKey) == 500L && n.fluidCountOf(Fluids.WATER) == 0L,
                    "freed 500 iron and 1000 mB water capacity on whitelist disks");
        });

        h.runAfterDelay(75, () -> {
            GolemNetwork n = net(h, bay);
            h.assertTrue(n.itemCountOf(ironKey) == 620L && n.fluidCountOf(Fluids.WATER) == 900L,
                    "Void Valve must not destroy refunded reserves; expected 620 iron and 900 mB water, got iron="
                            + n.itemCountOf(ironKey) + " water=" + n.fluidCountOf(Fluids.WATER));
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ helpers

    private static ItemStack makeChronoWithAspirator(GameTestHelper h, int radius, boolean blacklist, ItemStack filter0) {
        ItemStack chrono = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
        BlockPos absCore = h.absolutePos(CORE);
        chrono.set(ModDataComponents.BOUND_CORE.get(), GlobalPos.of(h.getLevel().dimension(), absCore));
        if (h.getBlockEntity(CORE) instanceof AtlasCoreBlockEntity core) {
            chrono.set(ModDataComponents.BOUND_CORE_ID.get(), core.id());
        }
        PortableChronometerItem.setCharge(chrono, 100);

        ItemStack asp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
        List<ItemStack> filters = new ArrayList<>(AspiratorConfigData.SLOTS);
        for (int i = 0; i < AspiratorConfigData.SLOTS; i++) {
            filters.add(i == 0 ? filter0.copyWithCount(1) : ItemStack.EMPTY);
        }
        AetherialAspiratorItem.setConfig(asp, new AspiratorConfigData(filters, blacklist, false, true, radius, true));
        PortableChronometerItem.setAspirator(chrono, asp);
        return chrono;
    }

    private static CompoundTag rawItemEntry(String itemId, int count) {
        CompoundTag item = new CompoundTag();
        item.putString("id", itemId);
        item.putInt("count", 1);
        CompoundTag entry = new CompoundTag();
        entry.put("Item", item);
        entry.putInt("Count", count);
        return entry;
    }

    private static CompoundTag rawFluidEntry(String fluidId, int amount) {
        CompoundTag fl = new CompoundTag();
        fl.putString("id", fluidId);
        fl.putInt("amount", amount);
        return fl;
    }

    private static CompoundTag findSavedDisk(CompoundTag root, UUID targetId) {
        ListTag list = root.getList("Disks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            if (t.hasUUID("Id") && targetId.equals(t.getUUID("Id"))) {
                return t;
            }
        }
        return null;
    }

    private static boolean hasItemWithIdAndCount(ListTag items, String id, int count) {
        for (int i = 0; i < items.size(); i++) {
            CompoundTag e = items.getCompound(i);
            if (e.getInt("Count") == count && id.equals(e.getCompound("Item").getString("id"))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasFluidWithIdAndAmount(ListTag fluids, String id, int amount) {
        for (int i = 0; i < fluids.size(); i++) {
            CompoundTag f = fluids.getCompound(i);
            if (f.getInt("amount") == amount && id.equals(f.getString("id"))) {
                return true;
            }
        }
        return false;
    }
}
