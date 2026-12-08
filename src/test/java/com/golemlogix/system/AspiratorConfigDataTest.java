package com.golemlogix.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-JVM unit tests for {@link AspiratorMath} (radius 1..11 clamp, 54-slot constants, empty-filter allow-all
 * rule, Allow/Deny rule, default-state check, companion geometry, and Stage 1 pull speed bounds).
 * Full ItemStack codec, 54-slot Allow/Deny/Fuzzy/#tag filtering, Chronometer slotting, and AspiratorTicker tests
 * run in {@code AetherialAspiratorGameTests}.
 */
class AspiratorConfigDataTest {

    @Test
    void radiusClampsToOneThroughEleven() {
        assertEquals(1, AspiratorMath.clampRadius(-100));
        assertEquals(1, AspiratorMath.clampRadius(0));
        assertEquals(1, AspiratorMath.clampRadius(1));
        assertEquals(7, AspiratorMath.clampRadius(7));
        assertEquals(11, AspiratorMath.clampRadius(11));
        assertEquals(11, AspiratorMath.clampRadius(12));
        assertEquals(11, AspiratorMath.clampRadius(999));
    }

    @Test
    void gridConstantsAreNineBySixFiftyFourSlots() {
        assertEquals(9, AspiratorMath.COLS);
        assertEquals(6, AspiratorMath.ROWS);
        assertEquals(54, AspiratorMath.SLOTS);
        assertEquals(1, AspiratorMath.MIN_RADIUS);
        assertEquals(11, AspiratorMath.MAX_RADIUS);
        assertEquals(7, AspiratorMath.DEFAULT_RADIUS);
    }

    @Test
    void emptyFilterAlwaysAllowsAndNonEmptyRespectsBlacklistMode() {
        // Fresh unconfigured Aspirator (empty filters) must allow all items immediately
        assertTrue(AspiratorMath.allowsByRule(true, false, false));
        assertTrue(AspiratorMath.allowsByRule(true, true, false));
        assertTrue(AspiratorMath.allowsByRule(true, false, true));

        // Populated Allow (whitelist) mode
        assertTrue(AspiratorMath.allowsByRule(false, false, true));
        assertFalse(AspiratorMath.allowsByRule(false, false, false));

        // Populated Deny (blacklist) mode
        assertFalse(AspiratorMath.allowsByRule(false, true, true));
        assertTrue(AspiratorMath.allowsByRule(false, true, false));
    }

    @Test
    void defaultStateDetectsAnyNonDefaultSetting() {
        assertTrue(AspiratorMath.isDefaultState(true, false, false, true, 7, true));
        assertFalse(AspiratorMath.isDefaultState(false, false, false, true, 7, true));
        assertFalse(AspiratorMath.isDefaultState(true, true, false, true, 7, true));
        assertFalse(AspiratorMath.isDefaultState(true, false, true, true, 7, true));
        assertFalse(AspiratorMath.isDefaultState(true, false, false, false, 7, true));
        assertFalse(AspiratorMath.isDefaultState(true, false, false, true, 5, true));
        assertFalse(AspiratorMath.isDefaultState(true, false, false, true, 7, false));
    }

    @Test
    void golemGeometryPlacesCompanionAtRightForwardOffsetAndFocalAhead() {
        // Facing South (yaw = 0 -> forward +Z, right -X)
        double[] off = AspiratorMath.golemOffset(0f);
        double horizDist = Math.hypot(off[0], off[2]);
        assertEquals(AspiratorMath.COMPANION_DISTANCE, horizDist, 1.0e-5);
        assertEquals(AspiratorMath.COMPANION_HEIGHT, off[1], 1.0e-5);
        assertTrue(off[0] < 0.0, "Companion should sit to the player's right (-X when facing +Z)");
        assertTrue(off[2] > 0.0, "Companion should sit slightly ahead (+Z when facing +Z)");

        double[] aim = AspiratorMath.defaultAim(0f);
        double len = Math.sqrt(aim[0] * aim[0] + aim[1] * aim[1] + aim[2] * aim[2]);
        assertEquals(1.0, len, 1.0e-5);
        assertTrue(aim[2] > 0.9, "Default aim should point forward (+Z)");

        double[] focal = AspiratorMath.focalOffset(aim);
        assertTrue(focal[2] > 0.7, "Focal cluster point must sit ahead of the golem's scoop");
    }

    @Test
    void pullSpeedScalesSmoothlyAndCapsSafely() {
        assertEquals(0.30, AspiratorMath.pullSpeed(0.0), 1.0e-5);
        assertTrue(AspiratorMath.pullSpeed(2.0) > AspiratorMath.pullSpeed(0.5));
        assertEquals(0.95, AspiratorMath.pullSpeed(50.0), 1.0e-5);
    }
}
