package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit tests for 54-slot cassette partition voidMask invariants and epoch counters.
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
    void partitionMutationEpochIsNonNegative() {
        assertTrue(DiskStorage.partitionMutationEpoch() >= 0L);
    }
}
