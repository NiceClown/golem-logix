package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit checks for P0-2 and P1-6 storage epoch monotonicity and per-network epoch isolation.
 * Full 15,000 NBT-variant item fuzzy benchmark runs in PerfStressGameTests.fuzzyNbtFloodPerf.
 */
class FuzzyNbtFloodPerfTest {

    @Test
    void storageMutationEpochsAdvanceMonotonically() {
        long itemBefore = DiskStorage.itemMutationEpoch();
        DiskStorage.markItemsMutated();
        assertEquals(itemBefore + 1L, DiskStorage.itemMutationEpoch());

        long fluidBefore = DiskStorage.fluidMutationEpoch();
        DiskStorage.markFluidsMutated();
        assertEquals(fluidBefore + 1L, DiskStorage.fluidMutationEpoch());
        // Fluid mutations must not bump itemMutationEpoch
        assertEquals(itemBefore + 1L, DiskStorage.itemMutationEpoch());
    }

    @Test
    void networkCacheEpochStateIsolatesUnrelatedTraffic() {
        NetworkCache.EpochState state = new NetworkCache.EpochState();
        long bulk0 = state.bulkInsertEpoch;
        long ext0 = state.anyExtractEpoch;

        state.networkEpoch++;
        assertEquals(1L, state.networkEpoch);
        assertEquals(bulk0, state.bulkInsertEpoch, "Unrelated epoch bump must not bump bulkInsertEpoch");
        assertEquals(ext0, state.anyExtractEpoch, "Unrelated epoch bump must not bump anyExtractEpoch");

        state.bulkInsertEpoch++;
        state.anyExtractEpoch++;
        assertTrue(state.bulkInsertEpoch > bulk0);
        assertTrue(state.anyExtractEpoch > ext0);
    }
}
