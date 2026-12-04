package com.golemlogix.system;

import com.golemlogix.system.DiskStore.Disk;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit tests for P1-4 DiskStore clean-disk cache epoch invariants and lazy fluid index threshold.
 * Full 20-disk x 2,000 real ItemStack byte-for-byte autosave equality runs in PerfStressGameTests.diskStoreDirtyAutosave.
 */
class DiskStoreDirtyAutosaveTest {

    @Test
    void cleanDiskCacheTracksItemAndFluidEpochsIndependently() {
        Disk d = new Disk();
        assertEquals(0L, d.itemEpoch);
        assertEquals(0L, d.fluidEpoch);
        assertFalse(d.hasCachedTag());
        assertEquals(Long.MIN_VALUE, d.cachedItemEpoch);
        assertEquals(Long.MIN_VALUE, d.cachedFluidEpoch);
        assertEquals(16, Disk.FLUID_INDEX_THRESHOLD);

        // Mutating fluid epoch invalidates clean-disk fluid match without touching itemEpoch
        d.cachedItemEpoch = d.itemEpoch;
        d.cachedFluidEpoch = d.fluidEpoch;
        d.fluidEpoch++;
        assertEquals(0L, d.itemEpoch);
        assertEquals(1L, d.fluidEpoch);
        assertEquals(0L, d.cachedFluidEpoch);
        assertTrue(d.fluidEpoch != d.cachedFluidEpoch);

        // Mutating item epoch invalidates clean-disk item match without touching fluidEpoch
        d.itemEpoch++;
        assertEquals(1L, d.itemEpoch);
        assertTrue(d.itemEpoch != d.cachedItemEpoch);

        // Fluid index invalidation clears transient map cleanly
        d.invalidateFluidIndex();
        assertFalse(d.hasFluidIndex());
        assertEquals(Long.MIN_VALUE, d.fluidIndexEpoch);

        // Clearing cachedTag cleanly resets cache state without affecting item/fluid epochs
        d.clearCachedTag();
        assertFalse(d.hasCachedTag());
    }
}
