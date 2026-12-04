package com.golemlogix.client;

import com.golemlogix.client.render.Sprites;
import com.golemlogix.system.ClientRenderMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit tests for P1-2, P1-7, and P2-2 client BER culling, 1-AABB multiblock bounds, and atlas reload epoch monotonicity.
 * Live BlockEntity/AABB verification also runs in PerfStressGameTests.clientBerCullingAndEpoch.
 */
class ClientBerCullingAndEpochTest {

    @Test
    void cryoJarCullingRejectsUpperHalfSlavesAndFarCamera() {
        // Single lower jar within 48 blocks renders
        assertTrue(ClientRenderMath.shouldRenderCryoJar(true, true, true, false, 5.0, 1.0, 0.0, 48));
        // Upper half is always rejected
        assertFalse(ClientRenderMath.shouldRenderCryoJar(true, false, true, true, 5.0, 1.0, 0.0, 48));
        // Non-controller GIGA/SUPER slaves are rejected
        assertFalse(ClientRenderMath.shouldRenderCryoJar(true, true, false, false, 5.0, 1.0, 0.0, 48));
        // Controller GIGA/SUPER lower cells render within view distance
        assertTrue(ClientRenderMath.shouldRenderCryoJar(true, true, false, true, 10.0, 0.0, 10.0, 48));
        // Beyond view distance (49 > 48) is rejected even for controllers
        assertFalse(ClientRenderMath.shouldRenderCryoJar(true, true, true, true, 49.0, 0.0, 0.0, 48));
        assertFalse(ClientRenderMath.shouldRenderCryoJar(true, true, false, true, 0.0, 0.0, 48.1, 48));
        // Invalid block state is rejected
        assertFalse(ClientRenderMath.shouldRenderCryoJar(false, true, true, true, 1.0, 0.0, 0.0, 48));
    }

    @Test
    void mainframeAndTelegraphSingleAabbBoundsMatchExactExtents() {
        // NORTH facing: cw = EAST (+1,0), back = SOUTH (0,+1)
        double[] mfNorth = ClientRenderMath.computeCabinetBounds(10, 64, 20, 1, 0, 0, 1, 1.0);
        assertEquals(7.0, mfNorth[0], 1e-6);  // 10 - 2 - 1
        assertEquals(63.0, mfNorth[1], 1e-6); // 64 - 1
        assertEquals(19.0, mfNorth[2], 1e-6); // 20 - 1
        assertEquals(14.0, mfNorth[3], 1e-6); // 10 + 1 + 2 + 1
        assertEquals(67.0, mfNorth[4], 1e-6); // 64 + 2 + 1
        assertEquals(23.0, mfNorth[5], 1e-6); // 20 + 1 + 1 + 1

        // EAST facing: cw = SOUTH (0,+1), back = WEST (-1,0)
        double[] mfEast = ClientRenderMath.computeCabinetBounds(10, 64, 20, 0, 1, -1, 0, 1.0);
        assertEquals(8.0, mfEast[0], 1e-6);   // 10 - 1 - 1
        assertEquals(12.0, mfEast[3], 1e-6);  // 10 + 1 + 1
        assertEquals(17.0, mfEast[2], 1e-6);  // 20 - 2 - 1
        assertEquals(24.0, mfEast[5], 1e-6);  // 20 + 1 + 2 + 1

        // Telegraph NORTH facing: right = WEST (-1,0), back = SOUTH (0,+1)
        double[] teleNorth = ClientRenderMath.computeTelegraphBounds(10, 64, 20, -1, 0, 0, 1);
        assertEquals(8.45, teleNorth[0], 1e-6);  // 10 - 1 - 0.55
        assertEquals(63.45, teleNorth[1], 1e-6); // 64 - 0.55
        assertEquals(19.45, teleNorth[2], 1e-6); // 20 - 0.55
        assertEquals(11.55, teleNorth[3], 1e-6); // 10 + 1 + 0.55
        assertEquals(68.40, teleNorth[4], 1e-6); // 64 + 3 + 0.55 + 0.85
        assertEquals(22.55, teleNorth[5], 1e-6); // 20 + 1 + 1 + 0.55
    }

    @Test
    void spritesAtlasEpochIncrementsMonotonicallyOnReload() {
        int e0 = Sprites.atlasEpoch();
        assertTrue(e0 >= 1);
        Sprites.onAtlasReload();
        int e1 = Sprites.atlasEpoch();
        Sprites.onAtlasReload();
        int e2 = Sprites.atlasEpoch();
        assertEquals(e0 + 1, e1);
        assertEquals(e0 + 2, e2);
    }
}
