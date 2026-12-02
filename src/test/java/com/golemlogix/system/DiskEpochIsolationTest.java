package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiskEpochIsolationTest {

    @Test
    void twoDiskInstancesIsolateItemEpoch() {
        DiskStore.Disk diskA = new DiskStore.Disk();
        DiskStore.Disk diskB = new DiskStore.Disk();

        assertEquals(0L, diskA.itemEpoch);
        assertEquals(0L, diskB.itemEpoch);

        // Mutating Disk B and bumping global itemMutationEpoch leaves Disk A's epoch untouched
        long globalBefore = DiskStorage.itemMutationEpoch();
        diskB.itemEpoch++;
        DiskStorage.markItemsMutated();
        assertEquals(globalBefore + 1L, DiskStorage.itemMutationEpoch());
        assertEquals(0L, diskA.itemEpoch, "mutating Disk B must leave Disk A untouched");
        assertEquals(1L, diskB.itemEpoch);

        diskB.itemEpoch += 5;
        DiskStorage.markItemsMutated();
        assertEquals(0L, diskA.itemEpoch, "repeated mutations on Disk B must leave Disk A untouched");
        assertEquals(6L, diskB.itemEpoch);

        // Mutating Disk A advances its epoch cleanly without disturbing Disk B
        diskA.itemEpoch++;
        DiskStorage.markItemsMutated();
        assertEquals(1L, diskA.itemEpoch);
        assertEquals(6L, diskB.itemEpoch);

        diskA.itemEpoch++;
        assertEquals(2L, diskA.itemEpoch);
        assertEquals(6L, diskB.itemEpoch);
    }
}
