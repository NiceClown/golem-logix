package com.golemlogix.system;

import com.golemlogix.system.DiskStore.Disk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiskEpochIsolationTest {

    @Test
    void twoDisksIsolateItemEpochAndRecountAdvancesCleanly() {
        Disk diskA = new Disk();
        Disk diskB = new Disk();
        Disk untouched = new Disk();

        assertEquals(0L, diskA.itemEpoch);
        assertEquals(0L, diskB.itemEpoch);
        assertEquals(0L, untouched.itemEpoch);

        // Mutating diskA's epoch does not change diskB's epoch
        diskA.itemEpoch++;
        assertEquals(1L, diskA.itemEpoch);
        assertEquals(0L, diskB.itemEpoch);

        long globalBefore = DiskStorage.itemMutationEpoch();
        Disk.recountAll(List.of(diskA, diskB));

        assertEquals(2L, diskA.itemEpoch);
        assertEquals(1L, diskB.itemEpoch);
        assertEquals(0L, untouched.itemEpoch);
        assertEquals(globalBefore + 1L, DiskStorage.itemMutationEpoch());
    }
}
