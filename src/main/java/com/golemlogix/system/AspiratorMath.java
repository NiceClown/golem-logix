package com.golemlogix.system;

/**
 * Pure-JVM configuration, filtering-rule, and companion-geometry math for the {@code Aetherial Aspirator}
 * and its Phantom Vacuum Copper Golem (zero Minecraft class dependencies so unit tests run directly on the JVM).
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
    /** Forward offset from the golem's scoop nozzle to the hovering gather-cluster focal point. */
    public static final double FOCAL_FORWARD = 0.85;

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

    /** Focal cluster point offset {@code [dx, dy, dz]} relative to golem position along unit {@code aim}. */
    public static double[] focalOffset(double[] aim) {
        return new double[]{
                aim[0] * FOCAL_FORWARD,
                0.36 + aim[1] * FOCAL_FORWARD * 0.45,
                aim[2] * FOCAL_FORWARD
        };
    }

    /** Stage 1 magnetic pull speed (blocks/tick) scaled smoothly by distance and capped at 0.95. */
    public static double pullSpeed(double distance) {
        return Math.min(0.95, 0.30 + Math.max(0.0, distance) * 0.14);
    }
}
