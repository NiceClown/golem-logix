package com.golemlogix.client;

import com.golemlogix.blockentity.PipeBlockEntity.ClientCacheMath;
import com.golemlogix.client.InterfaceRenderer.MetronomeMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientRenderCacheTest {

    // Direction.ordinal() constants: DOWN=0, UP=1, NORTH=2, SOUTH=3, WEST=4, EAST=5
    private static final int NORTH = 1 << 2;
    private static final int SOUTH = 1 << 3;
    private static final int WEST = 1 << 4;
    private static final int EAST = 1 << 5;

    @Test
    void interfaceMetronomeDirsMatchPivotFaceAndYRotation() {
        // Matches InterfaceRenderer.METRONOME_DIRS = {NORTH, SOUTH, WEST, EAST}
        int[][] expectedSteps = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        assertEquals(expectedSteps.length, MetronomeMath.SPECS.length);
        for (int i = 0; i < expectedSteps.length; i++) {
            float yaw = MetronomeMath.SPECS[i][2];
            assertArrayEquals(expectedSteps[i], MetronomeMath.rotatedNormalXZ(yaw),
                    "Rotation normal mismatch for metronome " + i);
            assertTrue(MetronomeMath.pivotMatchesFace(i, expectedSteps[i][0], expectedSteps[i][1]),
                    "Pivot placement mismatch for metronome " + i);
        }
    }

    @Test
    void pipeTopologyEpochIsStrictlyMonotonic() {
        int e0 = ClientCacheMath.clientTopologyEpoch();
        ClientCacheMath.bumpClientTopology();
        int e1 = ClientCacheMath.clientTopologyEpoch();
        ClientCacheMath.bumpClientTopology();
        int e2 = ClientCacheMath.clientTopologyEpoch();

        assertEquals(e0 + 1, e1);
        assertEquals(e1 + 1, e2);
    }

    @Test
    void pipeRenderCacheHitRequiresSameStateReferenceAndPlugMask() {
        Object stateA = new Object();
        Object stateB = new Object();

        assertFalse(ClientCacheMath.isCacheHit(null, stateA, -1, 0),
                "Initial null state must miss");
        assertTrue(ClientCacheMath.isCacheHit(stateA, stateA, 0, 0),
                "Same state ref and plugs must hit");
        assertFalse(ClientCacheMath.isCacheHit(stateA, stateB, 0, 0),
                "Different state ref must invalidate cache");
        assertFalse(ClientCacheMath.isCacheHit(stateA, stateA, 0, 4),
                "Changed plug mask must invalidate cache");
    }

    @Test
    void pipeTerminalMaskComputesDeadEndsAndPlugsAccurately() {
        // Straight N-S pipe with no plugs has no terminals
        assertEquals(0, ClientCacheMath.computeTerminalMask(NORTH | SOUTH, NORTH | SOUTH, 0));

        // Dead-end pipe linked north only gets south terminal bit
        assertEquals(SOUTH, ClientCacheMath.computeTerminalMask(NORTH, NORTH, 0));

        // Pipe linked north to a pipe and south to a device is not a dead end
        assertEquals(0, ClientCacheMath.computeTerminalMask(NORTH, NORTH | SOUTH, 0));

        // Lone pipe linked only to a device on east gets west blind-end terminal
        assertEquals(WEST, ClientCacheMath.computeTerminalMask(0, EAST, 0));

        // Lone pipe bridging two devices on east and west has no blind end
        assertEquals(0, ClientCacheMath.computeTerminalMask(0, EAST | WEST, 0));

        // Explicit plugs are always preserved in the terminal mask
        assertEquals(EAST | WEST,
                ClientCacheMath.computeTerminalMask(NORTH | SOUTH, NORTH | SOUTH, EAST | WEST));
    }
}
