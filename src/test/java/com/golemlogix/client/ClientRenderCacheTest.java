package com.golemlogix.client;

import com.golemlogix.system.ClientRenderMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientRenderCacheTest {

    @Test
    void pipeTopologyEpochIncrementsMonotonically() {
        int before = ClientRenderMath.pipeTopologyEpoch();
        ClientRenderMath.bumpPipeTopology();
        assertEquals(before + 1, ClientRenderMath.pipeTopologyEpoch());
        ClientRenderMath.bumpPipeTopology();
        assertEquals(before + 2, ClientRenderMath.pipeTopologyEpoch());
    }

    @Test
    void runnerExpiryStaggerRemainsWithinTwiceLifetime() {
        int lifetime = 400;
        long now = 10_000L;
        for (int hash : new int[]{0, 1, -1, 127, -128, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            long exp = ClientRenderMath.staggeredRunnerExpiry(now, lifetime, hash);
            assertTrue(exp >= now + lifetime, "Expiry must be at least now + LIFETIME");
            assertTrue(exp <= now + lifetime + 127, "Stagger must stay in [0, 127]");
            assertTrue(exp - now <= lifetime * 2L, "Staggered expiry must not trigger clock-rewind eviction");
        }
    }

    @Test
    void scalarFaceVisibilityMath() {
        // Camera at (0.5, 0.5, -5.0) => vector from camera to NORTH face (0.5, 0.5, 0) is (0, 0, +5)
        assertTrue(ClientRenderMath.isScalarFaceVisible(0f, 0f, 5f, 0f, 0f, -1f, -0.05));
        // Vector from camera to SOUTH face (0.5, 0.5, 1) is (0, 0, +6), normal (0, 0, +1) => dot = +6, -dot = -6 < -0.05
        assertFalse(ClientRenderMath.isScalarFaceVisible(0f, 0f, 6f, 0f, 0f, 1f, -0.05));
        // Grazing angle within -0.15 tolerance stays visible
        assertTrue(ClientRenderMath.isScalarFaceVisible(0f, 0f, 0.1f, 0f, 0f, 1f, -0.15));
        assertFalse(ClientRenderMath.isScalarFaceVisible(0f, 0f, 0.2f, 0f, 0f, 1f, -0.15));
    }

    @Test
    void driveBaySlotCacheTierLitAndFillMath() {
        assertEquals(0, ClientRenderMath.driveBayTier(1000));
        assertEquals(1, ClientRenderMath.driveBayTier(4000));
        assertEquals(2, ClientRenderMath.driveBayTier(16000));
        assertEquals(3, ClientRenderMath.driveBayTier(64000));
        assertEquals(4, ClientRenderMath.driveBayTier(256000));

        assertEquals(0, ClientRenderMath.driveBayLit(0, 1000));
        assertEquals(1, ClientRenderMath.driveBayLit(1, 1000));
        assertEquals(4, ClientRenderMath.driveBayLit(1000, 1000));

        assertEquals(0.0f, ClientRenderMath.driveBayFill(0, 1000), 1e-6f);
        assertEquals(0.5f, ClientRenderMath.driveBayFill(500, 1000), 1e-6f);
        assertEquals(1.0f, ClientRenderMath.driveBayFill(2000, 1000), 1e-6f);
    }
}
