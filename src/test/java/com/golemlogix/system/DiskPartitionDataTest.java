package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit tests for 54-slot cassette partition voidMask invariants, Equal quota math,
 * Blacklist safety invariants, and epoch counters.
 * Full ItemStack/FluidStack/NetworkStorage/Valve integration runs in CryoVoidValveGameTests.
 */
class DiskPartitionDataTest {

    @Test
    void fiftyFourSlotConstantsAndMaskBounds() {
        assertEquals(54, DiskStorage.PARTITION_SLOTS);
        assertEquals(54, Long.bitCount(DiskStorage.PARTITION_MASK));
        assertEquals(0L, DiskStorage.PARTITION_MASK & ~((1L << 54) - 1L));
    }

    @Test
    void cleanVoidMaskStripsEmptyAndOutOfRangeBits() {
        long filled = (1L << 0) | (1L << 53);
        long dirty = ~0L; // all 64 bits set including empty slots and bits 54..63
        assertEquals(filled, DiskStorage.cleanVoidMask(dirty, filled));
        assertEquals(0L, DiskStorage.cleanVoidMask(dirty, 0L));
        // Blacklist mode always forces voidMask to 0L
        assertEquals(0L, DiskStorage.cleanVoidMask(dirty, filled, true));
        assertEquals(filled, DiskStorage.cleanVoidMask(dirty, filled, false));
    }

    @Test
    void toggleVoidAllMarksAllFilledOrClearsWhenAllAlreadyMarked() {
        long filled = (1L << 0) | (1L << 7) | (1L << 53);
        assertFalse(DiskStorage.allFilledVoid(0L, filled));
        assertFalse(DiskStorage.allFilledVoid(0L, 0L));

        // Partial -> all filled become marked
        long afterFirst = DiskStorage.toggleVoidAll(1L << 0, filled);
        assertEquals(filled, afterFirst);
        assertTrue(DiskStorage.allFilledVoid(afterFirst, filled));

        // All marked -> clears all
        long afterSecond = DiskStorage.toggleVoidAll(afterFirst, filled);
        assertEquals(0L, afterSecond);
        assertFalse(DiskStorage.allFilledVoid(afterSecond, filled));

        // No filled slots -> stays 0
        assertEquals(0L, DiskStorage.toggleVoidAll(0L, 0L));
    }

    @Test
    void equalSlotQuotaDividesCapacityAndCapsAtDiskCapacity() {
        // 1k disk, 2 slots -> 500 each
        assertEquals(500L, DiskStorage.equalSlotQuota(1000, 2, 1));
        assertEquals(1000L, DiskStorage.equalSlotQuota(1000, 2, 2));
        // 4k disk, 2 slots -> 2000 each
        assertEquals(2000L, DiskStorage.equalSlotQuota(4000, 2, 1));
        // 1k disk, 3 slots -> baseShare=333; 1 slot=333, 2 slots=666, 3 slots=999
        assertEquals(333L, DiskStorage.equalSlotQuota(1000, 3, 1));
        assertEquals(666L, DiskStorage.equalSlotQuota(1000, 3, 2));
        assertEquals(999L, DiskStorage.equalSlotQuota(1000, 3, 3));
        // 1k disk, 54 slots -> baseShare=18
        assertEquals(18L, DiskStorage.equalSlotQuota(1000, 54, 1));
        // Tiny cap < filterCount: baseShare floors to 1 and caps at disk capacity
        assertEquals(1L, DiskStorage.equalSlotQuota(2, 5, 1));
        assertEquals(2L, DiskStorage.equalSlotQuota(2, 5, 3));
        // Degenerate zero/negative inputs -> 0
        assertEquals(0L, DiskStorage.equalSlotQuota(0, 2, 1));
        assertEquals(0L, DiskStorage.equalSlotQuota(1000, 0, 1));
        assertEquals(0L, DiskStorage.equalSlotQuota(1000, 2, 0));
    }

    @Test
    void cleanEqualFlagEnforcesBlacklistAndNonEmptySafetyInvariants() {
        long filled = (1L << 0) | (1L << 53);
        assertTrue(DiskStorage.cleanEqualFlag(true, filled, false));
        assertFalse(DiskStorage.cleanEqualFlag(false, filled, false));
        // Blacklist always forces equal=false
        assertFalse(DiskStorage.cleanEqualFlag(true, filled, true));
        // Empty filters (or only out-of-range bits 54..63) always force equal=false
        assertFalse(DiskStorage.cleanEqualFlag(true, 0L, false));
        assertFalse(DiskStorage.cleanEqualFlag(true, ~DiskStorage.PARTITION_MASK, false));
    }

    @Test
    void partitionMutationEpochIsNonNegative() {
        assertTrue(DiskStorage.partitionMutationEpoch() >= 0L);
    }
}
