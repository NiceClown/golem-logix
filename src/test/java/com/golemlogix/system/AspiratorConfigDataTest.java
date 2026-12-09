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
        assertTrue(focal[2] > 0.45 && focal[2] < 0.70,
                "Focal point must sit right at the handheld brass scoop mouth (~0.56m), not 0.85m out in empty air");
    }

    @Test
    void pullSpeedAndVelocityRampSmoothlyWithLiftAndCyclonicSwirl() {
        // Tick 1 launch from 4 blocks away must ramp gently (no instant 0.95 blocks/tick snap)
        double tick1Speed = AspiratorMath.pullSpeed(4.0, 1);
        double tick6Speed = AspiratorMath.pullSpeed(4.0, 6);
        assertTrue(tick1Speed < 0.25, "Tick-1 launch speed must start gently (<0.25), got " + tick1Speed);
        assertTrue(tick6Speed > tick1Speed, "Pull speed must ramp smoothly over first ticks");
        assertTrue(AspiratorMath.pullSpeed(50.0, 10) <= 0.50,
                "Cruise speed must stay readable (<=0.50 blocks/tick) so items visibly glide instead of teleporting");

        // Ground item below focal point must receive smooth upward lift + cyclonic tangential swirl
        double[] vel1 = AspiratorMath.computePullVelocity(3.0, 0.35, 0.0, 0.0, 0.0, 0.0, 1);
        assertTrue(vel1[0] > 0.02 && vel1[0] < 0.25, "X velocity must smoothly start pulling toward +X focal point");
        assertTrue(vel1[1] > 0.03, "Y velocity must lift item off ground friction with gravity compensation");
        assertTrue(Math.abs(vel1[2]) > 0.005, "Z velocity must add subtle cyclonic whirlpool curl perpendicular to pull");

        // Subsequent ticks blend smoothly with current velocity (no violent discontinuity)
        double[] vel2 = AspiratorMath.computePullVelocity(2.85, 0.30, -0.02, vel1[0], vel1[1], vel1[2], 2);
        double stepDelta = Math.hypot(vel2[0] - vel1[0], vel2[2] - vel1[2]);
        assertTrue(stepDelta < 0.20, "Per-tick velocity change must be smooth (<0.20), got " + stepDelta);
    }

    @Test
    void ingestionGatePreventsMidairTeleportWhileAllowingStalledFallback() {
        // Nearby item (0.85m away - previously inside old 0.95m instant-delete sphere!) must NOT vanish on tick 1
        assertFalse(AspiratorMath.shouldIngestNow(0.85 * 0.85, 1, 0, true),
                "Item 0.85m from scoop must glide visibly instead of vanishing on tick 1");
        // Even at tick 10 (old MAX_PULL_TICKS=10!), an unobstructed moving item 1.6m away must keep gliding, not vanish mid-air
        assertFalse(AspiratorMath.shouldIngestNow(1.6 * 1.6, 10, 0, true),
                "Moving item 1.6m away at tick 10 must keep gliding smoothly instead of teleport-vanishing mid-air");
        // Once item reaches the tight brass scoop mouth (<= 0.44m) after minimum flight ticks, it enters the scoop tornado
        assertTrue(AspiratorMath.shouldIngestNow(0.38 * 0.38, 4, 0, true),
                "Item reaching scoop mouth (0.38m) after flight must ingest cleanly");
        // Obstructed/stalled item (e.g. behind fence or synchronous non-physics tick loop) still ingests within <=10 stall ticks
        assertTrue(AspiratorMath.shouldIngestNow(2.0 * 2.0, 10, 9, true),
                "Stalled item must fall back to clean ingestion within <=10 stall ticks");
    }

    @Test
    void suctionEnvelopeRampsSmoothlyAndSustainsLingeringTornadoWithoutPhaseJumps() {
        // Suction must ramp up smoothly over several ticks rather than snapping 0 -> 1 in a single tick
        float s = 0f;
        s = AspiratorMath.stepSuctionEnvelope(s, 36, true, false);
        assertTrue(s > 0.05f && s < 0.25f, "First tick of suction burst must ramp smoothly, not snap to 1.0 (got " + s + ")");
        for (int t = 0; t < 10; t++) {
            s = AspiratorMath.stepSuctionEnvelope(s, 30, true, false);
        }
        assertEquals(1.0f, s, 1.0e-4f, "Sustained tornado hold must reach full 1.0 intensity smoothly");

        // Even after all ground items are gone (hasTarget=false), active holdTicks keeps the tornado spinning at the nozzle
        float held = AspiratorMath.stepSuctionEnvelope(1.0f, 20, false, false);
        assertEquals(1.0f, held, 1.0e-4f, "Lingering tornado reservoir must stay active while holdTicks > 0");

        // Once holdTicks expires and vortex items finish, tornado winds down gently (no abrupt cut)
        float decay1 = AspiratorMath.stepSuctionEnvelope(1.0f, 0, false, false);
        assertTrue(decay1 > 0.94f && decay1 < 0.99f, "Spin-down must decay gently per tick, got " + decay1);
    }
}
