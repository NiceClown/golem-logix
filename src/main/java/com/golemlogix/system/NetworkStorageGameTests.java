package com.golemlogix.system;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import javax.annotation.Nullable;

/**
 * GameTests verifying {@link NetworkStorage.ResourceSlotSeen} against live NeoForge {@link FluidStacksResourceHandler}s
 * and {@link ItemStacksResourceHandler}s: independent sided handlers stay distinct in O(N) even with 4,096 identical
 * slots, while identical, reversed-order, or insert-only aliased wrappers collapse without mutating backing state.
 */
public final class NetworkStorageGameTests {
    private NetworkStorageGameTests() {
    }

    public static void auditSidedFluidTankDedup(GameTestHelper helper) {
        FluidResource water = FluidResource.of(Fluids.WATER);
        GlobalPos sharedPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(10, 64, 10));

        // 1. Two independent sided tanks on the same BlockPos, both at local index 0 with 1000 mB water -> 2000 mB
        FluidStacksResourceHandler tankNorth = new FluidStacksResourceHandler(1, 4000);
        FluidStacksResourceHandler tankSouth = new FluidStacksResourceHandler(1, 4000);
        tankNorth.set(0, water, 1000);
        tankSouth.set(0, water, 1000);

        int totalIndependent = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = tankNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, tankNorth, 0, water, a)) {
                totalIndependent += a;
            }
            int b = tankSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, tankSouth, 0, water, b)) {
                totalIndependent += b;
            }
        }
        helper.assertTrue(totalIndependent == 2000,
                "two independent sided tanks at index 0 must sum to 2000 mB, got " + totalIndependent);
        helper.assertTrue(tankNorth.getAmountAsInt(0) == 1000 && tankSouth.getAmountAsInt(0) == 1000,
                "rollback must leave both independent tanks untouched at 1000 mB");

        // 2. Same handler instance on two faces -> O(1) dedup -> 1000 mB
        int totalSame = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = tankNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, tankNorth, 0, water, a, null, 0, false)) {
                totalSame += a;
            }
            int b = tankNorth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, tankNorth, 0, water, b, null, 0, false)) {
                totalSame += b;
            }
        }
        helper.assertTrue(totalSame == 1000, "same handler on two faces must collapse to 1000 mB, got " + totalSame);

        // 3. Two distinct wrapper instances over ONE shared backing tank -> 1000 mB
        FluidStacksResourceHandler backing = new FluidStacksResourceHandler(1, 4000);
        backing.set(0, water, 1000);
        ResourceHandler<FluidResource> wrapNorth = wrap(backing);
        ResourceHandler<FluidResource> wrapSouth = wrap(backing);

        int totalAliased = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = wrapNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, wrapNorth, 0, water, a)) {
                totalAliased += a;
            }
            int b = wrapSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, wrapSouth, 0, water, b)) {
                totalAliased += b;
            }
        }
        helper.assertTrue(totalAliased == 1000,
                "distinct wrappers over one backing tank must collapse to 1000 mB, got " + totalAliased);
        helper.assertTrue(backing.getAmountAsInt(0) == 1000,
                "rollback must leave aliased backing tank untouched at 1000 mB");

        // 4. Verify live Transaction drain across both independent tanks yields 2000 mB matching counted total
        int drained;
        try (Transaction tx = Transaction.openRoot()) {
            drained = tankNorth.extract(water, 2000, tx) + tankSouth.extract(water, 2000, tx);
        }
        helper.assertTrue(drained == 2000 && drained == totalIndependent,
                "counted fluid (" + totalIndependent + ") must match extractable fluid (" + drained + ")");
        helper.succeed();
    }

    public static void auditSidedItemAndInsertOnlyFluidDedup(GameTestHelper helper) {
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        FluidResource water = FluidResource.of(Fluids.WATER);
        GlobalPos sharedPos = GlobalPos.of(Level.OVERWORLD, new BlockPos(20, 64, 20));

        // 1. Bug 2 (items): two independent sided ItemStacksResourceHandlers at local slot 0 with 8 iron each -> 16
        ItemStacksResourceHandler invNorth = new ItemStacksResourceHandler(1);
        ItemStacksResourceHandler invSouth = new ItemStacksResourceHandler(1);
        invNorth.set(0, iron, 8);
        invSouth.set(0, iron, 8);

        int totalItems = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = invNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, invNorth, 0, iron, a)) {
                totalItems += a;
            }
            int b = invSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, invSouth, 0, iron, b)) {
                totalItems += b;
            }
        }
        helper.assertTrue(totalItems == 16,
                "two independent sided item handlers at slot 0 must sum to 16, got " + totalItems);
        helper.assertTrue(invNorth.getAmountAsInt(0) == 8 && invSouth.getAmountAsInt(0) == 8,
                "item dedup must leave both independent inventories untouched at 8");

        int extractedItems;
        try (Transaction tx = Transaction.openRoot()) {
            extractedItems = invNorth.extract(0, iron, 16, tx) + invSouth.extract(0, iron, 16, tx);
        }
        helper.assertTrue(extractedItems == 16 && invNorth.getAmountAsInt(0) == 8 && invSouth.getAmountAsInt(0) == 8,
                "rolled-back Transaction extract across independent item handlers must yield 16 and restore 8/8, got " + extractedItems);

        // 2. Bug 2 (aliased item wrappers): two distinct wrappers over ONE backing item handler -> 8
        ItemStacksResourceHandler sharedInv = new ItemStacksResourceHandler(1);
        sharedInv.set(0, iron, 8);
        ResourceHandler<ItemResource> itemWrapA = wrap(sharedInv);
        ResourceHandler<ItemResource> itemWrapB = wrap(sharedInv);
        int aliasedItems = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = itemWrapA.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, itemWrapA, 0, iron, a)) {
                aliasedItems += a;
            }
            int b = itemWrapB.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, itemWrapB, 0, iron, b)) {
                aliasedItems += b;
            }
        }
        helper.assertTrue(aliasedItems == 8 && sharedInv.getAmountAsInt(0) == 8,
                "distinct wrappers over one item handler must collapse to 8 and stay untouched, got " + aliasedItems);

        // 3. Bug 3 (insert-only partial fluid tank): two insertOnly wrappers over ONE 1000/4000 mB tank -> 1000 mB
        FluidStacksResourceHandler partialTank = new FluidStacksResourceHandler(1, 4000);
        partialTank.set(0, water, 1000);
        ResourceHandler<FluidResource> partialNorth = Transfers.insertOnly(partialTank);
        ResourceHandler<FluidResource> partialSouth = Transfers.insertOnly(partialTank);
        int partialTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = partialNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, partialNorth, 0, water, a)) {
                partialTotal += a;
            }
            int b = partialSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, partialSouth, 0, water, b)) {
                partialTotal += b;
            }
        }
        helper.assertTrue(partialTotal == 1000 && partialTank.getAmountAsInt(0) == 1000,
                "two insertOnly wrappers over one 1000/4000 mB tank must count 1000 mB and stay untouched, got " + partialTotal);

        // 4. Bug 3 (insert-only 100%-full fluid tank): two insertOnly wrappers over ONE 1000/1000 mB tank -> 1000 mB
        FluidStacksResourceHandler fullTank = new FluidStacksResourceHandler(1, 1000);
        fullTank.set(0, water, 1000);
        ResourceHandler<FluidResource> fullNorth = Transfers.insertOnly(fullTank);
        ResourceHandler<FluidResource> fullSouth = Transfers.insertOnly(fullTank);
        int fullTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = fullNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, fullNorth, 0, water, a)) {
                fullTotal += a;
            }
            int b = fullSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, fullSouth, 0, water, b)) {
                fullTotal += b;
            }
        }
        helper.assertTrue(fullTotal == 1000 && fullTank.getAmountAsInt(0) == 1000,
                "two insertOnly wrappers over one full 1000/1000 mB tank must count 1000 mB and stay untouched, got " + fullTotal);

        // 5. Bug 3 (independent insert-only fluid tanks): two independent 1000/4000 mB insertOnly tanks -> 2000 mB
        FluidStacksResourceHandler indTankA = new FluidStacksResourceHandler(1, 4000);
        FluidStacksResourceHandler indTankB = new FluidStacksResourceHandler(1, 4000);
        indTankA.set(0, water, 1000);
        indTankB.set(0, water, 1000);
        ResourceHandler<FluidResource> indInsertA = Transfers.insertOnly(indTankA);
        ResourceHandler<FluidResource> indInsertB = Transfers.insertOnly(indTankB);
        int indInsertTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = indInsertA.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, indInsertA, 0, water, a)) {
                indInsertTotal += a;
            }
            int b = indInsertB.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, indInsertB, 0, water, b)) {
                indInsertTotal += b;
            }
        }
        helper.assertTrue(indInsertTotal == 2000
                        && indTankA.getAmountAsInt(0) == 1000 && indTankB.getAmountAsInt(0) == 1000,
                "two independent insertOnly 1000/4000 mB tanks must sum to 2000 mB and stay untouched, got " + indInsertTotal);

        // 6. Mixed normal + full insertOnly (both orders!) over ONE 1000/1000 mB tank -> 1000 mB
        ResourceHandler<FluidResource> fullNormal = wrap(fullTank);
        ResourceHandler<FluidResource> fullInsertOnly = Transfers.insertOnly(fullTank);
        int mixedNormalFirst = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = fullNormal.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, fullNormal, 0, water, a)) {
                mixedNormalFirst += a;
            }
            int b = fullInsertOnly.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, fullInsertOnly, 0, water, b)) {
                mixedNormalFirst += b;
            }
        }
        int mixedInsertFirst = 0;
        try (NetworkStorage.ResourceSlotSeen<FluidResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = fullInsertOnly.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, fullInsertOnly, 0, water, a)) {
                mixedInsertFirst += a;
            }
            int b = fullNormal.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, fullNormal, 0, water, b)) {
                mixedInsertFirst += b;
            }
        }
        helper.assertTrue(mixedNormalFirst == 1000 && mixedInsertFirst == 1000 && fullTank.getAmountAsInt(0) == 1000,
                "mixed normal + full insertOnly over one 1000/1000 mB tank must count 1000 mB in both orders, got "
                        + mixedNormalFirst + " / " + mixedInsertFirst);

        // 7. Vanilla Brewing Stand UP (local 0 -> phys 3) + DOWN (local 3 -> phys 3) with full 64/64 Nether Wart -> 64
        ItemResource wart = ItemResource.of(Items.NETHER_WART);
        BrewingStandBlockEntity brew = new BrewingStandBlockEntity(BlockPos.ZERO, Blocks.BREWING_STAND.defaultBlockState());
        brew.setItem(3, new ItemStack(Items.NETHER_WART, 64));
        WorldlyContainerWrapper brewUp = new WorldlyContainerWrapper(brew, Direction.UP);
        WorldlyContainerWrapper brewDown = new WorldlyContainerWrapper(brew, Direction.DOWN);
        int[] upSlots = brew.getSlotsForFace(Direction.UP);
        int[] downSlots = brew.getSlotsForFace(Direction.DOWN);
        int brewTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < brewUp.size(); i++) {
                int amt = brewUp.getAmountAsInt(i);
                if (amt > 0 && brewUp.getResource(i).equals(wart)
                        && seen.markNew(sharedPos, brewUp, i, wart, amt, brew, upSlots[i], false)) {
                    brewTotal += amt;
                }
            }
            for (int i = 0; i < brewDown.size(); i++) {
                int amt = brewDown.getAmountAsInt(i);
                if (amt > 0 && brewDown.getResource(i).equals(wart)
                        && seen.markNew(sharedPos, brewDown, i, wart, amt, brew, downSlots[i], false)) {
                    brewTotal += amt;
                }
            }
        }
        helper.assertTrue(brewTotal == 64 && brew.getItem(3).getCount() == 64,
                "Brewing Stand UP+DOWN with 64/64 Nether Wart must collapse to 64, got " + brewTotal);

        // 8. Unextractable WorldlyContainer with distinct physical slots {0} vs {1} at local index 0 holding 64/64 -> 128
        WorldlyContainer lockedSided = unextractableTwoSlotWorldly(
                new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 64));
        WorldlyContainerWrapper lockedNorth = new WorldlyContainerWrapper(lockedSided, Direction.NORTH);
        WorldlyContainerWrapper lockedSouth = new WorldlyContainerWrapper(lockedSided, Direction.SOUTH);
        int lockedTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = lockedNorth.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, lockedNorth, 0, iron, a,
                    lockedSided, lockedSided.getSlotsForFace(Direction.NORTH)[0], false)) {
                lockedTotal += a;
            }
            int b = lockedSouth.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, lockedSouth, 0, iron, b,
                    lockedSided, lockedSided.getSlotsForFace(Direction.SOUTH)[0], false)) {
                lockedTotal += b;
            }
        }
        helper.assertTrue(lockedTotal == 128
                        && lockedSided.getItem(0).getCount() == 64 && lockedSided.getItem(1).getCount() == 64,
                "unextractable WorldlyContainer with distinct physical slots {0} and {1} at 64/64 must sum to 128, got " + lockedTotal);

        // 9. Large 4,096-slot storages: strictly O(N) with ZERO cross-handler candidate reads across all layouts!
        final int largeSlots = 4096;
        ItemStacksResourceHandler largeDistinct = new ItemStacksResourceHandler(largeSlots);
        ItemStacksResourceHandler largeRepeatedA = new ItemStacksResourceHandler(largeSlots);
        ItemStacksResourceHandler largeRepeatedB = new ItemStacksResourceHandler(largeSlots);
        for (int i = 0; i < largeSlots; i++) {
            ItemStack unique = new ItemStack(Items.IRON_INGOT);
            unique.set(DataComponents.CUSTOM_NAME, Component.literal("s" + i));
            largeDistinct.set(i, ItemResource.of(unique), 3);
            largeRepeatedA.set(i, iron, 8);
            largeRepeatedB.set(i, iron, 8);
        }

        // 9a. Same-handler across 2 Periscopes (4,096 distinct items) -> 12,288, zero probe reads
        int[] sameReads = new int[1];
        ResourceHandler<ItemResource> sameHandler = wrap(largeDistinct, sameReads);
        long largeSameTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < largeSlots; i++) {
                    ItemResource r = largeDistinct.getResource(i);
                    int amt = largeDistinct.getAmountAsInt(i);
                    if (amt > 0 && seen.markNew(sharedPos, sameHandler, i, r, amt, null, i, false)) {
                        largeSameTotal += amt;
                    }
                }
            }
        }
        helper.assertTrue(largeSameTotal == largeSlots * 3L && sameReads[0] == 0,
                "4,096-slot same-handler must count " + (largeSlots * 3L) + " with 0 reads, got "
                        + largeSameTotal + " / " + sameReads[0]);

        // 9b. Reviewer Case 1: TWO INDEPENDENT 4,096-slot inventories filled with identical iron ingots -> 65,536,
        //     ZERO cross-handler reads on handler A during handler B (eliminating 16,777,216 O(N^2) reads!)
        int[] indRepReadsA = new int[1];
        ResourceHandler<ItemResource> indRepWrapA = wrap(largeRepeatedA, indRepReadsA);
        ResourceHandler<ItemResource> indRepWrapB = wrap(largeRepeatedB);
        long indRepTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < largeSlots; i++) {
                int amt = indRepWrapA.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, indRepWrapA, i, iron, amt)) {
                    indRepTotal += amt;
                }
            }
            int readsAfterA = indRepReadsA[0];
            for (int i = 0; i < largeSlots; i++) {
                int amt = indRepWrapB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, indRepWrapB, i, iron, amt)) {
                    indRepTotal += amt;
                }
            }
            helper.assertTrue(indRepReadsA[0] == readsAfterA,
                    "independent 4,096-slot identical-item pass B must do 0 reads on handler A, did "
                            + (indRepReadsA[0] - readsAfterA));
        }
        helper.assertTrue(indRepTotal == largeSlots * 16L
                        && largeRepeatedA.getAmountAsInt(largeSlots - 1) == 8
                        && largeRepeatedB.getAmountAsInt(largeSlots - 1) == 8,
                "two independent 4,096-slot iron inventories must sum to " + (largeSlots * 16L)
                        + " and stay untouched, got " + indRepTotal);

        // 9c. Reviewer Case 2: TWO ALIASED wrappers over ONE 4,096-slot iron inventory in REVERSE slot order -> 32,768,
        //     ZERO cross-handler reads on handler A during handler B!
        int[] revReadsA = new int[1];
        ResourceHandler<ItemResource> revWrapA = wrap(largeRepeatedA, revReadsA);
        ResourceHandler<ItemResource> revWrapB = reversedWrap(largeRepeatedA);
        long revTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < largeSlots; i++) {
                int amt = revWrapA.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, revWrapA, i, iron, amt)) {
                    revTotal += amt;
                }
            }
            int readsAfterA = revReadsA[0];
            for (int i = 0; i < largeSlots; i++) {
                int amt = revWrapB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, revWrapB, i, iron, amt)) {
                    revTotal += amt;
                }
            }
            helper.assertTrue(revReadsA[0] == readsAfterA,
                    "reversed-order aliased 4,096-slot pass B must do 0 reads on handler A, did "
                            + (revReadsA[0] - readsAfterA));
        }
        helper.assertTrue(revTotal == largeSlots * 8L && largeRepeatedA.getAmountAsInt(0) == 8
                        && largeRepeatedA.getAmountAsInt(largeSlots - 1) == 8,
                "reversed-order aliased 4,096-slot wrappers must count " + (largeSlots * 8L)
                        + " and stay untouched, got " + revTotal);

        // 9d. Capped-extract aliased wrappers (extract capped to 1 < amt 8) -> falls back to probe -> 8, untouched
        ItemStacksResourceHandler cappedBacking = new ItemStacksResourceHandler(1);
        cappedBacking.set(0, iron, 8);
        ResourceHandler<ItemResource> cappedA = cappedExtractWrap(cappedBacking, 1);
        ResourceHandler<ItemResource> cappedB = cappedExtractWrap(cappedBacking, 1);
        int cappedTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = cappedA.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, cappedA, 0, iron, a)) {
                cappedTotal += a;
            }
            int b = cappedB.getAmountAsInt(0);
            if (b > 0 && seen.markNew(sharedPos, cappedB, 0, iron, b)) {
                cappedTotal += b;
            }
        }
        helper.assertTrue(cappedTotal == 8 && cappedBacking.getAmountAsInt(0) == 8,
                "capped-extract aliased wrappers must collapse to 8 and restore 8, got " + cappedTotal);

        // 9e. Same-physicalOwner two faces + 3rd non-worldly wrapper aliasing both slots -> 8 total
        ItemStacksResourceHandler physBacking = new ItemStacksResourceHandler(2);
        physBacking.set(0, iron, 4);
        physBacking.set(1, iron, 4);
        Object physOwner = new Object();
        ResourceHandler<ItemResource> physFaceA = wrap(physBacking);
        ResourceHandler<ItemResource> physFaceB = wrap(physBacking);
        ResourceHandler<ItemResource> nonWorldlyWrap = wrap(physBacking);
        int physTotal = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            int a = physFaceA.getAmountAsInt(0);
            if (a > 0 && seen.markNew(sharedPos, physFaceA, 0, iron, a, physOwner, 0, true)) {
                physTotal += a;
            }
            int b = physFaceB.getAmountAsInt(1);
            if (b > 0 && seen.markNew(sharedPos, physFaceB, 1, iron, b, physOwner, 1, true)) {
                physTotal += b;
            }
            for (int i = 0; i < 2; i++) {
                int c = nonWorldlyWrap.getAmountAsInt(i);
                if (c > 0 && seen.markNew(sharedPos, nonWorldlyWrap, i, iron, c)) {
                    physTotal += c;
                }
            }
        }
        helper.assertTrue(physTotal == 8 && physBacking.getAmountAsInt(0) == 4 && physBacking.getAmountAsInt(1) == 4,
                "same-physicalOwner faces + 3rd non-worldly alias must count 8 and stay untouched, got " + physTotal);

        verifyCappedExtractControls(helper, sharedPos, largeRepeatedA, largeRepeatedB);
        verifyFullInsertOnlyMixedDirectionControls(helper, sharedPos);

        helper.succeed();
    }

    private static void verifyCappedExtractControls(GameTestHelper helper, GlobalPos sharedPos,
                                                    ItemStacksResourceHandler largeRepeatedA,
                                                    ItemStacksResourceHandler largeRepeatedB) {
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);
        ItemResource gold = ItemResource.of(Items.GOLD_INGOT);
        int largeSlots = largeRepeatedA.size();

        // 10a. Two independent 4,096-slot cap=1 ports -> 65,536, linear cross-reads (<= 4,096 vs 16,777,216)
        int[] capIndReadsA = new int[1];
        ResourceHandler<ItemResource> capIndA = cappedExtractWrap(wrap(largeRepeatedA, capIndReadsA), 1);
        ResourceHandler<ItemResource> capIndB = cappedExtractWrap(largeRepeatedB, 1);
        long capIndTotal = 0;
        long capIndStart = System.nanoTime();
        int capIndCrossReads;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < largeSlots; i++) {
                int amt = capIndA.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, capIndA, i, iron, amt)) {
                    capIndTotal += amt;
                }
            }
            int readsAfterA = capIndReadsA[0];
            for (int i = 0; i < largeSlots; i++) {
                int amt = capIndB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, capIndB, i, iron, amt)) {
                    capIndTotal += amt;
                }
            }
            capIndCrossReads = capIndReadsA[0] - readsAfterA;
        }
        double capIndMs = (System.nanoTime() - capIndStart) / 1e6;
        helper.assertTrue(capIndTotal == largeSlots * 16L,
                "independent 4,096-slot cap=1 ports must sum to " + (largeSlots * 16L) + ", got " + capIndTotal);
        helper.assertTrue(capIndCrossReads <= largeSlots,
                "independent 4,096-slot cap=1 pass B must stay linear (<= " + largeSlots
                        + " cross-reads on A), did " + capIndCrossReads + " in " + capIndMs + " ms");
        assertUniformSlots(helper, largeRepeatedA, iron, 8, "independent cap=1 A");
        assertUniformSlots(helper, largeRepeatedB, iron, 8, "independent cap=1 B");

        // 10b. Shared/aliased cap=1 slots in reverse order (slot i <-> N-1-i) -> exact dedup (8 * N)
        int[] capRevReadsA = new int[1];
        ResourceHandler<ItemResource> capRevA = cappedExtractWrap(wrap(largeRepeatedA, capRevReadsA), 1);
        ResourceHandler<ItemResource> capRevB = cappedExtractWrap(reversedWrap(largeRepeatedA), 1);
        long capRevTotal = 0;
        int capRevCrossReads;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < largeSlots; i++) {
                int amt = capRevA.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, capRevA, i, iron, amt)) {
                    capRevTotal += amt;
                }
            }
            int readsAfterA = capRevReadsA[0];
            for (int i = 0; i < largeSlots; i++) {
                int amt = capRevB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, capRevB, i, iron, amt)) {
                    capRevTotal += amt;
                }
            }
            capRevCrossReads = capRevReadsA[0] - readsAfterA;
        }
        helper.assertTrue(capRevTotal == largeSlots * 8L,
                "reversed-order aliased 4,096-slot cap=1 wrappers must dedup to " + (largeSlots * 8L)
                        + ", got " + capRevTotal);
        helper.assertTrue(capRevCrossReads <= largeSlots,
                "reversed-order aliased 4,096-slot cap=1 pass B must stay linear (<= " + largeSlots
                        + " cross-reads on A), did " + capRevCrossReads);
        assertUniformSlots(helper, largeRepeatedA, iron, 8, "reversed cap=1 backing");

        // 10c. Filtered, insert-only, and extract-only wrappers with cap=1
        // 10c-i. Filtered wrapper (blocks gold extract/insert, caps iron extract at 1) + full cap=1 view in both orders
        int filterSlots = 16;
        ItemStacksResourceHandler filterBacking = new ItemStacksResourceHandler(filterSlots);
        ItemResource[] filterRes = new ItemResource[filterSlots];
        int[] filterAmt = new int[filterSlots];
        long expectedFilterTotal = 0;
        for (int i = 0; i < filterSlots; i++) {
            filterRes[i] = (i & 1) == 0 ? iron : gold;
            filterAmt[i] = (i & 1) == 0 ? (i / 2 + 2) : (i / 2 + 3);
            filterBacking.set(i, filterRes[i], filterAmt[i]);
            expectedFilterTotal += filterAmt[i];
        }
        ResourceHandler<ItemResource> filteredCapA = filteredWrap(cappedExtractWrap(filterBacking, 1), iron);
        ResourceHandler<ItemResource> fullCapB = cappedExtractWrap(filterBacking, 1);
        long filterOrderAB = countTwoHandlers(sharedPos, filteredCapA, fullCapB);
        long filterOrderBA = countTwoHandlers(sharedPos, fullCapB, filteredCapA);
        helper.assertTrue(filterOrderAB == expectedFilterTotal && filterOrderBA == expectedFilterTotal,
                "filtered + full cap=1 wrappers over shared backing must equal " + expectedFilterTotal
                        + " in both orders, got " + filterOrderAB + " / " + filterOrderBA);
        assertExactSlots(helper, filterBacking, filterRes, filterAmt, "filtered cap=1 backing");

        // 10c-ii. Insert-only + extract-only (cap=1) over ONE shared backing (partial 8/64 AND full 64/64) in both orders
        ItemStacksResourceHandler ioPartial = new ItemStacksResourceHandler(16);
        ItemResource[] ioPartialRes = new ItemResource[16];
        int[] ioPartialAmt = new int[16];
        long expectedIoPartial = 0;
        for (int i = 0; i < 16; i++) {
            ioPartialRes[i] = iron;
            ioPartialAmt[i] = (i % 7) + 2;
            ioPartial.set(i, iron, ioPartialAmt[i]);
            expectedIoPartial += ioPartialAmt[i];
        }
        ResourceHandler<ItemResource> ioInsertPartial = Transfers.insertOnly(ioPartial);
        ResourceHandler<ItemResource> ioExtractPartial = Transfers.extractOnly(cappedExtractWrap(reversedWrap(ioPartial), 1));
        long ioPartialIE = countTwoHandlers(sharedPos, ioInsertPartial, ioExtractPartial);
        long ioPartialEI = countTwoHandlers(sharedPos, ioExtractPartial, ioInsertPartial);
        helper.assertTrue(ioPartialIE == expectedIoPartial && ioPartialEI == expectedIoPartial,
                "shared insert-only + reversed extract-only cap=1 (partial) must equal " + expectedIoPartial
                        + " in both orders, got " + ioPartialIE + " / " + ioPartialEI);
        assertExactSlots(helper, ioPartial, ioPartialRes, ioPartialAmt, "shared insert/extract partial backing");

        ItemStacksResourceHandler ioFull = new ItemStacksResourceHandler(4);
        for (int i = 0; i < 4; i++) {
            ioFull.set(i, iron, 64);
        }
        ResourceHandler<ItemResource> ioInsertFull = Transfers.insertOnly(ioFull);
        ResourceHandler<ItemResource> ioExtractFull = Transfers.extractOnly(cappedExtractWrap(reversedWrap(ioFull), 1));
        long ioFullIE = countTwoHandlers(sharedPos, ioInsertFull, ioExtractFull);
        long ioFullEI = countTwoHandlers(sharedPos, ioExtractFull, ioInsertFull);
        helper.assertTrue(ioFullIE == 256 && ioFullEI == 256,
                "shared insert-only + reversed extract-only cap=1 (full 64/64) must equal 256 in both orders, got "
                        + ioFullIE + " / " + ioFullEI);
        assertUniformSlots(helper, ioFull, iron, 64, "shared insert/extract full backing");

        // 10c-iii. Independent insert-only + independent extract-only (cap=1) -> sums both
        ItemStacksResourceHandler indIoA = new ItemStacksResourceHandler(8);
        ItemStacksResourceHandler indIoB = new ItemStacksResourceHandler(8);
        for (int i = 0; i < 8; i++) {
            indIoA.set(i, iron, 8);
            indIoB.set(i, iron, 8);
        }
        long indIoTotal = countTwoHandlers(sharedPos, Transfers.insertOnly(indIoA),
                Transfers.extractOnly(cappedExtractWrap(indIoB, 1)));
        helper.assertTrue(indIoTotal == 128,
                "independent insert-only + extract-only cap=1 must sum to 128, got " + indIoTotal);
        assertUniformSlots(helper, indIoA, iron, 8, "independent insert-only backing");
        assertUniformSlots(helper, indIoB, iron, 8, "independent extract-only cap=1 backing");

        // 10c-iv. Capped-extract (cap=1) followed by normal full-extract over 4,096 slots (independent & reversed aliased)
        int[] capFullIndReads = new int[1];
        ResourceHandler<ItemResource> capFirstInd = cappedExtractWrap(wrap(largeRepeatedA, capFullIndReads), 1);
        ResourceHandler<ItemResource> fullSecondInd = wrap(largeRepeatedB);
        long capFullIndTotal = 0;
        int capFullIndCrossReads;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < largeSlots; i++) {
                int amt = capFirstInd.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, capFirstInd, i, iron, amt)) {
                    capFullIndTotal += amt;
                }
            }
            int afterA = capFullIndReads[0];
            for (int i = 0; i < largeSlots; i++) {
                int amt = fullSecondInd.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, fullSecondInd, i, iron, amt)) {
                    capFullIndTotal += amt;
                }
            }
            capFullIndCrossReads = capFullIndReads[0] - afterA;
        }
        helper.assertTrue(capFullIndTotal == largeSlots * 16L && capFullIndCrossReads <= largeSlots,
                "cap=1 then full-extract independent 4,096 slots must equal " + (largeSlots * 16L)
                        + " with <= " + largeSlots + " cross-reads, got " + capFullIndTotal + " / " + capFullIndCrossReads);
        long capFullAliasedTotal = countTwoHandlers(sharedPos,
                cappedExtractWrap(largeRepeatedA, 1), reversedWrap(largeRepeatedA));
        helper.assertTrue(capFullAliasedTotal == largeSlots * 8L,
                "cap=1 then reversed full-extract aliased 4,096 slots must dedup to " + (largeSlots * 8L)
                        + ", got " + capFullAliasedTotal);
        assertUniformSlots(helper, largeRepeatedA, iron, 8, "cap=1 + full-extract A");
        assertUniformSlots(helper, largeRepeatedB, iron, 8, "cap=1 + full-extract B");

        // 10d. Partial slot overlap (half shared in reverse order, half independent) with cap=1
        int half = 256;
        ItemStacksResourceHandler sharedHalf = new ItemStacksResourceHandler(half);
        ItemStacksResourceHandler indHalfA = new ItemStacksResourceHandler(half);
        ItemStacksResourceHandler indHalfB = new ItemStacksResourceHandler(half);
        ItemResource[] sharedRes = new ItemResource[half];
        ItemResource[] indARes = new ItemResource[half];
        ItemResource[] indBRes = new ItemResource[half];
        int[] sharedAmt = new int[half];
        int[] indAAmt = new int[half];
        int[] indBAmt = new int[half];
        long expectedPartialTotal = 0;
        for (int i = 0; i < half; i++) {
            sharedRes[i] = iron;
            indARes[i] = iron;
            indBRes[i] = iron;
            sharedAmt[i] = (i % 7) + 2;
            indAAmt[i] = (i % 5) + 3;
            indBAmt[i] = (i % 6) + 2;
            sharedHalf.set(i, iron, sharedAmt[i]);
            indHalfA.set(i, iron, indAAmt[i]);
            indHalfB.set(i, iron, indBAmt[i]);
            expectedPartialTotal += sharedAmt[i] + indAAmt[i] + indBAmt[i];
        }
        int[] partialReadsA = new int[1];
        ResourceHandler<ItemResource> partialPortA = cappedExtractWrap(
                wrap(new CombinedResourceHandler<>(sharedHalf, indHalfA), partialReadsA), 1);
        ResourceHandler<ItemResource> partialPortB = cappedExtractWrap(
                new CombinedResourceHandler<>(indHalfB, reversedWrap(sharedHalf)), 1);
        long partialOverlapTotal = 0;
        int partialCrossReads;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < partialPortA.size(); i++) {
                ItemResource r = partialPortA.getResource(i);
                int amt = partialPortA.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, partialPortA, i, r, amt)) {
                    partialOverlapTotal += amt;
                }
            }
            int afterA = partialReadsA[0];
            for (int i = 0; i < partialPortB.size(); i++) {
                ItemResource r = partialPortB.getResource(i);
                int amt = partialPortB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, partialPortB, i, r, amt)) {
                    partialOverlapTotal += amt;
                }
            }
            partialCrossReads = partialReadsA[0] - afterA;
        }
        helper.assertTrue(partialOverlapTotal == expectedPartialTotal,
                "partial-overlap cap=1 ports must equal " + expectedPartialTotal + ", got " + partialOverlapTotal);
        helper.assertTrue(partialCrossReads <= half * 2,
                "partial-overlap cap=1 pass B must stay linear (<= " + (half * 2)
                        + " cross-reads on A), did " + partialCrossReads);
        assertExactSlots(helper, sharedHalf, sharedRes, sharedAmt, "partial overlap shared");
        assertExactSlots(helper, indHalfA, indARes, indAAmt, "partial overlap indA");
        assertExactSlots(helper, indHalfB, indBRes, indBAmt, "partial overlap indB");
    }

    private static void verifyFullInsertOnlyMixedDirectionControls(GameTestHelper helper, GlobalPos sharedPos) {
        ItemResource iron = ItemResource.of(Items.IRON_INGOT);

        // 11a. AUDIT_FULL independent 1024/2048/4096-slot insertOnly(64/64) + extractOnly(cap=1) in BOTH orders
        for (int n : new int[]{1024, 2048, 4096}) {
            ItemStacksResourceHandler a = new ItemStacksResourceHandler(n);
            ItemStacksResourceHandler b = new ItemStacksResourceHandler(n);
            for (int i = 0; i < n; i++) {
                a.set(i, iron, 64);
                b.set(i, iron, 64);
            }
            int[] reads = new int[1];
            ResourceHandler<ItemResource> left = Transfers.insertOnly(wrap(a, reads));
            ResourceHandler<ItemResource> right = Transfers.extractOnly(cappedExtractWrap(b, 1));

            long t1 = System.nanoTime();
            long countIE = countTwoHandlers(sharedPos, left, right);
            double msIE = (System.nanoTime() - t1) / 1e6;
            int readsIE = reads[0];
            helper.assertTrue(countIE == n * 128L,
                    "independent full insertOnly->extractOnly(cap=1) n=" + n + " must sum to " + (n * 128L)
                            + ", got " + countIE);
            helper.assertTrue(readsIE <= 8 * n,
                    "AUDIT_FULL insertOnly->extractOnly n=" + n + " exceeded read budget <= " + (8 * n)
                            + ": got " + readsIE + " reads in " + msIE + " ms");

            reads[0] = 0;
            long t2 = System.nanoTime();
            long countEI = countTwoHandlers(sharedPos, right, left);
            double msEI = (System.nanoTime() - t2) / 1e6;
            int readsEI = reads[0];
            helper.assertTrue(countEI == n * 128L,
                    "independent full extractOnly(cap=1)->insertOnly n=" + n + " must sum to " + (n * 128L)
                            + ", got " + countEI);
            helper.assertTrue(readsEI <= 8 * n,
                    "AUDIT_FULL extractOnly->insertOnly n=" + n + " exceeded read budget <= " + (8 * n)
                            + ": got " + readsEI + " reads in " + msEI + " ms");

            assertUniformSlots(helper, a, iron, 64, "AUDIT_FULL independent a n=" + n);
            assertUniformSlots(helper, b, iron, 64, "AUDIT_FULL independent b n=" + n);
        }

        // 11b. Shared/aliased 4,096-slot insertOnly(64/64) + extractOnly(cap=1) in REVERSE slot order, BOTH directions
        final int largeN = 4096;
        ItemStacksResourceHandler sharedFull = new ItemStacksResourceHandler(largeN);
        for (int i = 0; i < largeN; i++) {
            sharedFull.set(i, iron, 64);
        }
        int[] sharedReads = new int[1];
        ResourceHandler<ItemResource> sharedInsert = Transfers.insertOnly(wrap(sharedFull, sharedReads));
        ResourceHandler<ItemResource> sharedExtractRev = Transfers.extractOnly(cappedExtractWrap(reversedWrap(sharedFull), 1));
        long sharedTotalIE = countTwoHandlers(sharedPos, sharedInsert, sharedExtractRev);
        int sharedReadsIE = sharedReads[0];
        helper.assertTrue(sharedTotalIE == largeN * 64L,
                "shared reversed 4,096-slot insertOnly->extractOnly must dedup to " + (largeN * 64L)
                        + ", got " + sharedTotalIE);
        helper.assertTrue(sharedReadsIE <= 100_000,
                "shared reversed 4,096-slot insertOnly->extractOnly must stay <= 100000 reads, got " + sharedReadsIE);

        sharedReads[0] = 0;
        long sharedTotalEI = countTwoHandlers(sharedPos, sharedExtractRev, sharedInsert);
        int sharedReadsEI = sharedReads[0];
        helper.assertTrue(sharedTotalEI == largeN * 64L,
                "shared reversed 4,096-slot extractOnly->insertOnly must dedup to " + (largeN * 64L)
                        + ", got " + sharedTotalEI);
        helper.assertTrue(sharedReadsEI <= 100_000,
                "shared reversed 4,096-slot extractOnly->insertOnly must stay <= 100000 reads, got " + sharedReadsEI);
        assertUniformSlots(helper, sharedFull, iron, 64, "shared reversed 4,096-slot full backing");

        // 11c. Partial overlap (1 shared slot + 4,095 independent slots) with insertOnly(64/64) + extractOnly(cap=1),
        //      BOTH orders AND shared slot at both tail (4095, leftHit==null) and head (0, leftHit!=null) of extractOnly
        ItemStacksResourceHandler oneShared = new ItemStacksResourceHandler(1);
        oneShared.set(0, iron, 64);
        ItemStacksResourceHandler ind4095A = new ItemStacksResourceHandler(4095);
        ItemStacksResourceHandler ind4095B = new ItemStacksResourceHandler(4095);
        for (int i = 0; i < 4095; i++) {
            ind4095A.set(i, iron, 64);
            ind4095B.set(i, iron, 64);
        }
        int[] oneSharedReads = new int[1];
        ResourceHandler<ItemResource> oneSharedInsert = Transfers.insertOnly(
                wrap(new CombinedResourceHandler<>(oneShared, ind4095A), oneSharedReads));
        ResourceHandler<ItemResource> oneSharedExtractTail = Transfers.extractOnly(
                cappedExtractWrap(new CombinedResourceHandler<>(ind4095B, oneShared), 1));
        ResourceHandler<ItemResource> oneSharedExtractHead = Transfers.extractOnly(
                cappedExtractWrap(new CombinedResourceHandler<>(oneShared, ind4095B), 1));
        long expectedOneShared = 8191L * 64L;
        for (int variant = 0; variant < 2; variant++) {
            ResourceHandler<ItemResource> ext = variant == 0 ? oneSharedExtractTail : oneSharedExtractHead;
            String posLabel = variant == 0 ? "tail" : "head";
            oneSharedReads[0] = 0;
            long oneSharedIE = countTwoHandlers(sharedPos, oneSharedInsert, ext);
            int oneSharedReadsIE = oneSharedReads[0];
            helper.assertTrue(oneSharedIE == expectedOneShared,
                    "1-shared(" + posLabel + ") + 4095-ind insertOnly->extractOnly must equal " + expectedOneShared
                            + ", got " + oneSharedIE);
            helper.assertTrue(oneSharedReadsIE <= 8 * largeN,
                    "1-shared(" + posLabel + ") + 4095-ind insertOnly->extractOnly must stay <= " + (8 * largeN)
                            + " reads, got " + oneSharedReadsIE);

            oneSharedReads[0] = 0;
            long oneSharedEI = countTwoHandlers(sharedPos, ext, oneSharedInsert);
            int oneSharedReadsEI = oneSharedReads[0];
            helper.assertTrue(oneSharedEI == expectedOneShared,
                    "1-shared(" + posLabel + ") + 4095-ind extractOnly->insertOnly must equal " + expectedOneShared
                            + ", got " + oneSharedEI);
            helper.assertTrue(oneSharedReadsEI <= 8 * largeN,
                    "1-shared(" + posLabel + ") + 4095-ind extractOnly->insertOnly must stay <= " + (8 * largeN)
                            + " reads, got " + oneSharedReadsEI);
        }
        assertUniformSlots(helper, oneShared, iron, 64, "1-shared full backing");
        assertUniformSlots(helper, ind4095A, iron, 64, "4095-ind A full backing");
        assertUniformSlots(helper, ind4095B, iron, 64, "4095-ind B full backing");

        // 11d. Partial overlap (256 shared reversed + 256 independent) with insertOnly(64/64) + extractOnly(cap=1), BOTH orders
        final int halfN = 256;
        ItemStacksResourceHandler shared256 = new ItemStacksResourceHandler(halfN);
        ItemStacksResourceHandler ind256A = new ItemStacksResourceHandler(halfN);
        ItemStacksResourceHandler ind256B = new ItemStacksResourceHandler(halfN);
        for (int i = 0; i < halfN; i++) {
            shared256.set(i, iron, 64);
            ind256A.set(i, iron, 64);
            ind256B.set(i, iron, 64);
        }
        int[] halfReads = new int[1];
        ResourceHandler<ItemResource> halfInsert = Transfers.insertOnly(
                wrap(new CombinedResourceHandler<>(shared256, ind256A), halfReads));
        ResourceHandler<ItemResource> halfExtract = Transfers.extractOnly(
                cappedExtractWrap(new CombinedResourceHandler<>(ind256B, reversedWrap(shared256)), 1));
        long expectedHalf = 768L * 64L;
        long halfIE = countTwoHandlers(sharedPos, halfInsert, halfExtract);
        int halfReadsIE = halfReads[0];
        helper.assertTrue(halfIE == expectedHalf,
                "256-shared-rev + 256-ind insertOnly->extractOnly must equal " + expectedHalf + ", got " + halfIE);
        helper.assertTrue(halfReadsIE <= 16_000,
                "256-shared-rev + 256-ind insertOnly->extractOnly must stay <= 16000 reads, got " + halfReadsIE);

        halfReads[0] = 0;
        long halfEI = countTwoHandlers(sharedPos, halfExtract, halfInsert);
        int halfReadsEI = halfReads[0];
        helper.assertTrue(halfEI == expectedHalf,
                "256-shared-rev + 256-ind extractOnly->insertOnly must equal " + expectedHalf + ", got " + halfEI);
        helper.assertTrue(halfReadsEI <= 16_000,
                "256-shared-rev + 256-ind extractOnly->insertOnly must stay <= 16000 reads, got " + halfReadsEI);
        assertUniformSlots(helper, shared256, iron, 64, "256-shared full backing");
        assertUniformSlots(helper, ind256A, iron, 64, "256-ind A full backing");
        assertUniformSlots(helper, ind256B, iron, 64, "256-ind B full backing");

        // 11e. Symmetric reverse-insert group probe + bisect: locked(8/64) + insertOnly(8/64) partial overlap & independent
        final int insN = 512;
        ItemStacksResourceHandler insIndA = new ItemStacksResourceHandler(insN);
        ItemStacksResourceHandler insIndB = new ItemStacksResourceHandler(insN);
        for (int i = 0; i < insN; i++) {
            insIndA.set(i, iron, 64);
            insIndB.set(i, iron, 8);
        }
        int[] insReads = new int[1];
        ResourceHandler<ItemResource> insFullA = Transfers.insertOnly(wrap(insIndA, insReads));
        ResourceHandler<ItemResource> insPartB = Transfers.insertOnly(insIndB);
        long insIndTotal = countTwoHandlers(sharedPos, insFullA, insPartB);
        helper.assertTrue(insIndTotal == insN * 72L,
                "independent insertOnly(64/64)->insertOnly(8/64) must equal " + (insN * 72L) + ", got " + insIndTotal);
        helper.assertTrue(insReads[0] <= 8 * insN,
                "independent insertOnly(64/64)->insertOnly(8/64) must stay <= " + (8 * insN) + " reads, got " + insReads[0]);
        assertUniformSlots(helper, insIndA, iron, 64, "reverse-insert independent A");
        assertUniformSlots(helper, insIndB, iron, 8, "reverse-insert independent B");

        ItemStacksResourceHandler insShared = new ItemStacksResourceHandler(16);
        ItemStacksResourceHandler insOnlyA = new ItemStacksResourceHandler(16);
        ItemStacksResourceHandler insOnlyB = new ItemStacksResourceHandler(16);
        for (int i = 0; i < 16; i++) {
            insShared.set(i, iron, 8);
            insOnlyA.set(i, iron, 8);
            insOnlyB.set(i, iron, 8);
        }
        ResourceHandler<ItemResource> lockedViewA = lockedWrap(new CombinedResourceHandler<>(insShared, insOnlyA));
        ResourceHandler<ItemResource> insertViewB = Transfers.insertOnly(
                new CombinedResourceHandler<>(insOnlyB, reversedWrap(insShared)));
        long insOverlapAB = countTwoHandlers(sharedPos, lockedViewA, insertViewB);
        long insOverlapBA = countTwoHandlers(sharedPos, insertViewB, lockedViewA);
        helper.assertTrue(insOverlapAB == 48L * 8L && insOverlapBA == 48L * 8L,
                "partial-overlap locked + insertOnly(8/64) must equal 384 in both orders, got "
                        + insOverlapAB + " / " + insOverlapBA);
        assertUniformSlots(helper, insShared, iron, 8, "reverse-insert overlap shared");
        assertUniformSlots(helper, insOnlyA, iron, 8, "reverse-insert overlap A");
        assertUniformSlots(helper, insOnlyB, iron, 8, "reverse-insert overlap B");

        // 11f. Prior committed drain on an internally aliased handler must not poison reverseGroupProbe on independent handler B
        ItemStacksResourceHandler selfAliasBacking = new ItemStacksResourceHandler(1);
        selfAliasBacking.set(0, iron, 64);
        ItemStacksResourceHandler independentAfterDrain = new ItemStacksResourceHandler(4);
        for (int i = 0; i < 4; i++) {
            independentAfterDrain.set(i, iron, 64);
        }
        ResourceHandler<ItemResource> selfAliasedA = new CombinedResourceHandler<>(
                Transfers.extractOnly(cappedExtractWrap(selfAliasBacking, 1)),
                selfAliasBacking);
        ResourceHandler<ItemResource> independentB = Transfers.extractOnly(cappedExtractWrap(independentAfterDrain, 1));
        long totalB = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < selfAliasedA.size(); i++) {
                int amt = selfAliasedA.getAmountAsInt(i);
                if (amt > 0) {
                    seen.markNew(sharedPos, selfAliasedA, i, iron, amt);
                }
            }
            for (int i = 0; i < independentB.size(); i++) {
                int amt = independentB.getAmountAsInt(i);
                if (amt > 0 && seen.markNew(sharedPos, independentB, i, iron, amt)) {
                    totalB += amt;
                }
            }
        }
        helper.assertTrue(totalB == 256L,
                "independent handler B (256) must be 100% conserved after self-aliased handler A commits drain, got "
                        + totalB);
        assertUniformSlots(helper, selfAliasBacking, iron, 64, "self-aliased A backing");
        assertUniformSlots(helper, independentAfterDrain, iron, 64, "independent B after drain backing");
    }

    private static long countTwoHandlers(GlobalPos sharedPos, ResourceHandler<ItemResource> a, ResourceHandler<ItemResource> b) {
        long total = 0;
        try (NetworkStorage.ResourceSlotSeen<ItemResource> seen = new NetworkStorage.ResourceSlotSeen<>()) {
            for (int i = 0; i < a.size(); i++) {
                ItemResource r = a.getResource(i);
                int amt = a.getAmountAsInt(i);
                if (!r.isEmpty() && amt > 0 && seen.markNew(sharedPos, a, i, r, amt)) {
                    total += amt;
                }
            }
            for (int i = 0; i < b.size(); i++) {
                ItemResource r = b.getResource(i);
                int amt = b.getAmountAsInt(i);
                if (!r.isEmpty() && amt > 0 && seen.markNew(sharedPos, b, i, r, amt)) {
                    total += amt;
                }
            }
        }
        return total;
    }

    private static void assertUniformSlots(GameTestHelper helper, ResourceHandler<ItemResource> handler,
                                           ItemResource expectedRes, int expectedAmt, String label) {
        for (int i = 0; i < handler.size(); i++) {
            ItemResource actualRes = handler.getResource(i);
            int actualAmt = handler.getAmountAsInt(i);
            if (!actualRes.equals(expectedRes) || actualAmt != expectedAmt) {
                helper.fail(label + " slot " + i + " mutated after rollback: expected "
                        + expectedAmt + "x " + expectedRes + ", got " + actualAmt + "x " + actualRes);
            }
        }
    }

    private static void assertExactSlots(GameTestHelper helper, ResourceHandler<ItemResource> handler,
                                         ItemResource[] expectedRes, int[] expectedAmt, String label) {
        for (int i = 0; i < handler.size(); i++) {
            ItemResource actualRes = handler.getResource(i);
            int actualAmt = handler.getAmountAsInt(i);
            if (!actualRes.equals(expectedRes[i]) || actualAmt != expectedAmt[i]) {
                helper.fail(label + " slot " + i + " mutated after rollback: expected "
                        + expectedAmt[i] + "x " + expectedRes[i] + ", got " + actualAmt + "x " + actualRes);
            }
        }
    }

    private static WorldlyContainer unextractableTwoSlotWorldly(ItemStack slot0, ItemStack slot1) {
        ItemStack[] stacks = new ItemStack[]{slot0, slot1};
        int[] north = new int[]{0};
        int[] south = new int[]{1};
        int[] none = new int[0];
        return new WorldlyContainer() {
            @Override
            public int[] getSlotsForFace(Direction side) {
                return side == Direction.NORTH ? north : side == Direction.SOUTH ? south : none;
            }

            @Override
            public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
                return false;
            }

            @Override
            public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
                return false;
            }

            @Override
            public int getContainerSize() {
                return stacks.length;
            }

            @Override
            public boolean isEmpty() {
                return stacks[0].isEmpty() && stacks[1].isEmpty();
            }

            @Override
            public ItemStack getItem(int index) {
                return stacks[index];
            }

            @Override
            public ItemStack removeItem(int index, int count) {
                return stacks[index].split(count);
            }

            @Override
            public ItemStack removeItemNoUpdate(int index) {
                ItemStack prev = stacks[index];
                stacks[index] = ItemStack.EMPTY;
                return prev;
            }

            @Override
            public void setItem(int index, ItemStack stack) {
                stacks[index] = stack;
            }

            @Override
            public void setChanged() {
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }

            @Override
            public void clearContent() {
                stacks[0] = ItemStack.EMPTY;
                stacks[1] = ItemStack.EMPTY;
            }
        };
    }

    private static <R extends Resource> ResourceHandler<R> wrap(ResourceHandler<R> delegate) {
        return wrap(delegate, null);
    }

    private static <R extends Resource> ResourceHandler<R> wrap(ResourceHandler<R> delegate, @Nullable int[] amountReads) {
        return new ResourceHandler<>() {
            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public R getResource(int index) {
                return delegate.getResource(index);
            }

            @Override
            public long getAmountAsLong(int index) {
                if (amountReads != null) {
                    amountReads[0]++;
                }
                return delegate.getAmountAsLong(index);
            }

            @Override
            public long getCapacityAsLong(int index, R resource) {
                return delegate.getCapacityAsLong(index, resource);
            }

            @Override
            public boolean isValid(int index, R resource) {
                return delegate.isValid(index, resource);
            }

            @Override
            public int insert(int index, R resource, int amount, TransactionContext tx) {
                return delegate.insert(index, resource, amount, tx);
            }

            @Override
            public int extract(int index, R resource, int amount, TransactionContext tx) {
                return delegate.extract(index, resource, amount, tx);
            }
        };
    }

    private static <R extends Resource> ResourceHandler<R> reversedWrap(ResourceHandler<R> delegate) {
        return new ResourceHandler<>() {
            private int map(int index) {
                return delegate.size() - 1 - index;
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public R getResource(int index) {
                return delegate.getResource(map(index));
            }

            @Override
            public long getAmountAsLong(int index) {
                return delegate.getAmountAsLong(map(index));
            }

            @Override
            public long getCapacityAsLong(int index, R resource) {
                return delegate.getCapacityAsLong(map(index), resource);
            }

            @Override
            public boolean isValid(int index, R resource) {
                return delegate.isValid(map(index), resource);
            }

            @Override
            public int insert(int index, R resource, int amount, TransactionContext tx) {
                return delegate.insert(map(index), resource, amount, tx);
            }

            @Override
            public int extract(int index, R resource, int amount, TransactionContext tx) {
                return delegate.extract(map(index), resource, amount, tx);
            }
        };
    }

    private static <R extends Resource> ResourceHandler<R> cappedExtractWrap(ResourceHandler<R> delegate, int maxPerCall) {
        return new ResourceHandler<>() {
            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public R getResource(int index) {
                return delegate.getResource(index);
            }

            @Override
            public long getAmountAsLong(int index) {
                return delegate.getAmountAsLong(index);
            }

            @Override
            public long getCapacityAsLong(int index, R resource) {
                return delegate.getCapacityAsLong(index, resource);
            }

            @Override
            public boolean isValid(int index, R resource) {
                return delegate.isValid(index, resource);
            }

            @Override
            public int insert(int index, R resource, int amount, TransactionContext tx) {
                return delegate.insert(index, resource, amount, tx);
            }

            @Override
            public int extract(int index, R resource, int amount, TransactionContext tx) {
                return delegate.extract(index, resource, Math.min(amount, maxPerCall), tx);
            }
        };
    }

    private static <R extends Resource> ResourceHandler<R> filteredWrap(ResourceHandler<R> delegate, R allowed) {
        return new DelegatingResourceHandler<>(delegate) {
            @Override
            public boolean isValid(int index, R resource) {
                return resource.equals(allowed) && super.isValid(index, resource);
            }

            @Override
            public int insert(int index, R resource, int amount, TransactionContext tx) {
                return resource.equals(allowed) ? super.insert(index, resource, amount, tx) : 0;
            }

            @Override
            public int extract(int index, R resource, int amount, TransactionContext tx) {
                return resource.equals(allowed) ? super.extract(index, resource, amount, tx) : 0;
            }
        };
    }

    private static <R extends Resource> ResourceHandler<R> lockedWrap(ResourceHandler<R> delegate) {
        return new DelegatingResourceHandler<>(delegate) {
            @Override
            public int insert(int index, R resource, int amount, TransactionContext tx) {
                return 0;
            }

            @Override
            public int extract(int index, R resource, int amount, TransactionContext tx) {
                return 0;
            }
        };
    }
}
