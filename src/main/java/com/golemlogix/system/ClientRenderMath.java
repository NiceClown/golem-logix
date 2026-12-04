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

    /** Pure-Java culling check for {@code CryoJarRenderer.shouldRender} (rejects upper half, non-controller slaves, and beyond viewDistance). */
    public static boolean shouldRenderCryoJar(boolean validState, boolean isLower, boolean isSingle, boolean isController,
                                              double dx, double dy, double dz, int viewDistance) {
        if (!validState || !isLower) {
            return false;
        }
        if (!isSingle && !isController) {
            return false;
        }
        return dx * dx + dy * dy + dz * dz < (double) viewDistance * viewDistance;
    }

    /** Pure-Java 1-AABB bounds for 3x2x2 multiblock cabinets ({@code CryoMainframeRenderer}, {@code CardCatalogRenderer}). */
    public static double[] computeCabinetBounds(int x, int y, int z, int cwX, int cwZ, int backX, int backZ, double inflate) {
        int dxA = Math.abs(cwX) * 2;
        int dzA = Math.abs(cwZ) * 2;
        return new double[]{
                x - dxA + Math.min(0, backX) - inflate,
                y - inflate,
                z - dzA + Math.min(0, backZ) - inflate,
                x + 1 + dxA + Math.max(0, backX) + inflate,
                y + 2.0 + inflate,
                z + 1 + dzA + Math.max(0, backZ) + inflate
        };
    }

    /** Pure-Java 1-AABB bounds for the 2x2x3 {@code TelegraphRenderer}. */
    public static double[] computeTelegraphBounds(int x, int y, int z, int rightX, int rightZ, int backX, int backZ) {
        return new double[]{
                x + Math.min(0, rightX) + Math.min(0, backX) - 0.55,
                y - 0.55,
                z + Math.min(0, rightZ) + Math.min(0, backZ) - 0.55,
                x + 1 + Math.max(0, rightX) + Math.max(0, backX) + 0.55,
                y + 3.0 + 0.55 + 0.85,
                z + 1 + Math.max(0, rightZ) + Math.max(0, backZ) + 0.55
        };
    }
}
