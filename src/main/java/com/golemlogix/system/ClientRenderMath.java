package com.golemlogix.system;

/**
 * Pure-Java client render cache math and topology epoch state (shared by block entities and renderers, testable on pure JVM).
 */
public final class ClientRenderMath {
    private static int pipeTopologyEpoch;

    private ClientRenderMath() {
    }

    public static int pipeTopologyEpoch() {
        return pipeTopologyEpoch;
    }

    public static void bumpPipeTopology() {
        pipeTopologyEpoch++;
    }

    /** Staggered runner tour expiry (in ticks) bounded strictly below {@code 2 * lifetime}. */
    public static long staggeredRunnerExpiry(long now, int lifetime, int posHash) {
        return now + lifetime + (Math.abs(posHash) & 127);
    }

    public static byte driveBayTier(int capacity) {
        return (byte) (capacity >= 256000 ? 4 : capacity >= 64000 ? 3 : capacity >= 16000 ? 2 : capacity >= 4000 ? 1 : 0);
    }

    public static byte driveBayLit(long stored, long capacity) {
        long cap = Math.max(1L, capacity);
        return stored <= 0L ? 0 : (byte) Math.min(4L, 1L + stored * 4L / (cap + 1L));
    }

    public static float driveBayFill(long stored, long capacity) {
        long cap = Math.max(1L, capacity);
        return Math.clamp((float) stored / cap, 0f, 1f);
    }

    /** Pure scalar camera-facing dot check (used by {@code MachineParts.isFaceVisible} and unit tests). */
    public static boolean isScalarFaceVisible(float vx, float vy, float vz, float nx, float ny, float nz, double minFront) {
        return -((double) vx * nx + (double) vy * ny + (double) vz * nz) > minFront;
    }
}
