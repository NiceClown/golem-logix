package com.golemlogix.system;

/**
 * Pure-JVM configuration, filtering-rule, companion-geometry, smooth spiral gather velocity, and tornado-envelope
 * math for the {@code Aetherial Aspirator} and its Phantom Vacuum Copper Golem (zero Minecraft class dependencies
 * so unit tests run directly on the JVM).
 */
public final class AspiratorMath {
    public static final int COLS = 9;
    public static final int ROWS = 6;
    public static final int SLOTS = COLS * ROWS;
    public static final int MIN_RADIUS = 1;
    public static final int MAX_RADIUS = 11;
    public static final int DEFAULT_RADIUS = 7;

    /** Horizontal distance from player center to floating companion golem. */
    public static final double COMPANION_DISTANCE = 1.35;
    /** Right-forward angle offset (degrees clockwise from player facing) so the companion floats beside the right shoulder. */
    public static final double COMPANION_ANGLE_DEG = 46.0;
    /** Vertical offset above player feet. */
    public static final double COMPANION_HEIGHT = 0.58;
    /** Forward offset from the golem anchor to the handheld brass intake scoop mouth (~14.4 golem-pixels). */
    public static final double FOCAL_FORWARD = 0.56;

    /** Tight intake mouth radius (blocks) when the 3D Phantom Golem is shown so items fly all the way to the scoop. */
    public static final double ARRIVAL_RADIUS = 0.44;
    public static final double ARRIVAL_RADIUS_SQ = ARRIVAL_RADIUS * ARRIVAL_RADIUS;
    /** Slightly wider arrival radius when the 3D golem is hidden and items pull straight into the block/player center. */
    public static final double HIDDEN_GOLEM_ARRIVAL_RADIUS_SQ = 0.55 * 0.55;
    /** Very tight inner throat radius where already-adjacent drops may enter immediately. */
    private static final double INNER_THROAT_RADIUS_SQ = 0.24 * 0.24;

    /** Minimum visible flight ticks before scoop ingestion so nearby drops lift and glide smoothly instead of vanishing. */
    public static final int MIN_FLIGHT_TICKS = 3;
    /** Stalled-motion fallback ticks so items trapped behind walls/fences (or non-physics test loops) still collect cleanly. */
    public static final int STALL_INGEST_TICKS = 9;
    /** Outer safety flight cap for max-radius (11m) trajectories. */
    public static final int MAX_FLIGHT_TICKS = 38;

    private static final double SIDE_COS = Math.cos(Math.toRadians(COMPANION_ANGLE_DEG));
    private static final double SIDE_SIN = Math.sin(Math.toRadians(COMPANION_ANGLE_DEG));

    private AspiratorMath() {
    }

    public static int clampRadius(int radius) {
        return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radius));
    }

    /**
     * Evaluates Allow/Deny filter rule: an empty filter list always allows pickup so a freshly crafted Aspirator
     * gathers everything immediately; a populated list allows matches in Allow mode and non-matches in Deny mode.
     */
    public static boolean allowsByRule(boolean filterListEmpty, boolean blacklist, boolean matched) {
        if (filterListEmpty) {
            return true;
        }
        return blacklist ? !matched : matched;
    }

    public static boolean isDefaultState(boolean filterListEmpty, boolean blacklist, boolean fuzzy,
                                         boolean enabled, int radius, boolean showGolem) {
        return filterListEmpty && !blacklist && !fuzzy && enabled && clampRadius(radius) == DEFAULT_RADIUS && showGolem;
    }

    /** Companion world-space offset {@code [dx, dy, dz]} relative to player position for yaw {@code yRotDeg}. */
    public static double[] golemOffset(float yRotDeg) {
        double rad = Math.toRadians(yRotDeg);
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double rightX = -Math.cos(rad);
        double rightZ = -Math.sin(rad);
        double ox = (fwdX * SIDE_COS + rightX * SIDE_SIN) * COMPANION_DISTANCE;
        double oz = (fwdZ * SIDE_COS + rightZ * SIDE_SIN) * COMPANION_DISTANCE;
        return new double[]{ox, COMPANION_HEIGHT, oz};
    }

    /** Normalized default aim vector {@code [x, y, z]} when no items are actively pulled. */
    public static double[] defaultAim(float yRotDeg) {
        double rad = Math.toRadians(yRotDeg);
        double ax = -Math.sin(rad);
        double ay = -0.06;
        double az = Math.cos(rad);
        double len = Math.sqrt(ax * ax + ay * ay + az * az);
        return new double[]{ax / len, ay / len, az / len};
    }

    /** Handheld brass scoop mouth offset {@code [dx, dy, dz]} relative to golem position along unit {@code aim}. */
    public static double[] focalOffset(double[] aim) {
        return new double[]{
                aim[0] * FOCAL_FORWARD,
                0.28 + aim[1] * FOCAL_FORWARD * 0.45,
                aim[2] * FOCAL_FORWARD
        };
    }

    /** Steady-state Stage 1 cruise pull speed (blocks/tick). */
    public static double pullSpeed(double distance) {
        return pullSpeed(distance, 6);
    }

    /**
     * Stage 1 magnetic pull speed (blocks/tick) with a soft 5-tick launch ramp and a readable 0.46 blocks/tick
     * cruise ceiling so items visibly glide through the air instead of snapping or teleporting.
     */
    public static double pullSpeed(double distance, int pullTicks) {
        double cruise = Math.min(0.48, 0.22 + Math.max(0.0, distance) * 0.062);
        double ramp = Math.min(1.0, (Math.max(1, pullTicks) + 1.7) / 6.0);
        return cruise * ramp;
    }

    /**
     * Computes damped, C1-smooth Stage 1 velocity {@code [vx, vy, vz]} steering an item along {@code (dx, dy, dz)}
     * toward the intake mouth with gravity compensation (lifting off floor friction without mutating {@code noGravity})
     * and a subtle unified cyclonic whirlpool curl around the intake axis.
     */
    public static double[] computePullVelocity(double dx, double dy, double dz,
                                               double curVx, double curVy, double curVz,
                                               int pullTicks) {
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1.0e-4) {
            return new double[]{curVx * 0.5, curVy * 0.5, curVz * 0.5};
        }
        double speed = pullSpeed(dist, pullTicks);
        double desVx = (dx / dist) * speed;
        double desVy = (dy / dist) * speed + 0.042;
        double desVz = (dz / dist) * speed;

        if (pullTicks <= 3) {
            desVy += 0.028 * (4 - Math.max(1, pullTicks)) / 3.0;
        }

        double horiz = Math.hypot(dx, dz);
        if (horiz > 0.08) {
            double swirl = speed * 0.28 * Math.min(1.0, dist / 1.1);
            desVx += (dz / horiz) * swirl;
            desVz += (-dx / horiz) * swirl;
        }

        double alpha = 0.68;
        return new double[]{
                curVx + (desVx - curVx) * alpha,
                curVy + (desVy - curVy) * alpha,
                curVz + (desVz - curVz) * alpha
        };
    }

    /**
     * Determines when a pulled {@code ItemEntity} has reached the brass intake scoop mouth (or hit the obstructed
     * stall/max-tick fallback) and should transition into Stage 2 network ingestion + 3D scoop whirlpool.
     */
    public static boolean shouldIngestNow(double distSq, int pullTicks, int stallTicks, boolean showGolem) {
        if (pullTicks >= MAX_FLIGHT_TICKS || stallTicks >= STALL_INGEST_TICKS) {
            return true;
        }
        if (!showGolem) {
            return distSq <= HIDDEN_GOLEM_ARRIVAL_RADIUS_SQ;
        }
        if (distSq <= INNER_THROAT_RADIUS_SQ) {
            return true;
        }
        return pullTicks >= MIN_FLIGHT_TICKS && distSq <= ARRIVAL_RADIUS_SQ;
    }

    /**
     * Smooth asymmetric client suction envelope: softly spins up (+0.14/tick), sustains full 1.0 tornado intensity
     * throughout {@code holdTicks} / active whirlpool items, and gently winds down (-0.032/tick) afterward.
     */
    public static float stepSuctionEnvelope(float currentSuction, int holdTicks, boolean hasTarget, boolean hasVortexItems) {
        float target = (holdTicks > 0 || hasVortexItems) ? 1.0f : (hasTarget ? 0.50f : 0.0f);
        if (target > currentSuction) {
            return Math.min(target, currentSuction + 0.14f);
        }
        return Math.max(target, currentSuction - 0.032f);
    }
}
