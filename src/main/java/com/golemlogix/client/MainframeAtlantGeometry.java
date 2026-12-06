package com.golemlogix.client;

/**
 * Pure-Java pixel-space geometry constants and tracking clamps for the Cryo-Mainframe embedded Atlants
 * ({@link MainframeCrew}). Kept free of Minecraft/NeoForge imports so JUnit clearance tests exercise the exact
 * coordinates and clamp functions used by the renderer.
 */
final class MainframeAtlantGeometry {
    static final float BREATHE_AMP = 0.25f;

    // Static/breathing torso, belt, outer shoulder, collar, and seated stone neck boss (left side, mirrored across x=8 for right)
    static final float TORSO_X0 = -26.0f, TORSO_Y0 = 13.52f, TORSO_Z0 = 2.5f;
    static final float TORSO_X1 = -16.06f, TORSO_Y1 = 25.2f, TORSO_Z1 = 13.5f;

    static final float BELT_X0 = -26.5f, BELT_Y0 = 11.5f, BELT_Z0 = 2.0f;
    static final float BELT_X1 = -16.06f, BELT_Y1 = 13.48f, BELT_Z1 = 14.0f;

    static final float SHOULDER_X0 = -29.0f, SHOULDER_Y0 = 21.5f, SHOULDER_Z0 = 1.6f;
    static final float SHOULDER_X1 = -26.35f, SHOULDER_Y1 = 26.45f, SHOULDER_Z1 = 14.4f;

    static final float COLLAR_X0 = -26.32f, COLLAR_Y0 = 25.24f, COLLAR_Z0 = 2.25f;
    static final float COLLAR_X1 = -16.06f, COLLAR_Y1 = 26.75f, COLLAR_Z1 = 13.75f;

    // Wide stone neck boss seated flush on the collar and tucked 0.42 px up inside the center of the head bottom face
    static final float NECK_X0 = -25.1f, NECK_Y0 = 26.76f, NECK_Z0 = 2.8f;
    static final float NECK_X1 = -21.1f, NECK_Y1 = 27.60f, NECK_Z1 = 6.8f;

    // Outer arm gripping the front cabinet post
    static final float OUTER_SX = -28.0f, OUTER_SY = 22.8f, OUTER_SZ = 6.0f;
    static final float OUTER_EX = -28.5f, OUTER_EY = 16.0f, OUTER_EZ = -1.5f;
    static final float OUTER_HX = -17.5f, OUTER_HY = 17.5f, OUTER_HZ = -1.8f;
    static final float OUTER_UPPER_T = 4.2f, OUTER_LOWER_T = 3.6f;

    // Raised inner arm routed cleanly behind the head sweep cylinder to support the roof cornice
    static final float INNER_SX = -24.8f, INNER_SY = 24.4f, INNER_SZ = 13.4f;
    static final float INNER_EX = -26.2f, INNER_EY = 32.8f, INNER_EZ = 14.8f;
    static final float INNER_HX = -17.6f, INNER_HY = 37.0f, INNER_HZ = 13.4f;
    static final float INNER_UPPER_T = 3.6f, INNER_LOWER_T = 3.2f;

    // Cornice palm bracket (strictly clear of upper copper corner pier at X = -16.5)
    static final float PALM_X0 = -18.6f, PALM_Y0 = 36.8f, PALM_Z0 = 10.6f;
    static final float PALM_X1 = -16.52f, PALM_Y1 = 38.2f, PALM_Z1 = 15.2f;

    // Head pivot seated low over collar (0.43 px above COLLAR_Y1) around true geometric center (8, 6, 6) of atlas_atlant_head.json
    static final float HEAD_PIVOT_X = -23.1f;
    static final float HEAD_PIVOT_Y = 27.18f;
    static final float HEAD_PIVOT_Z = 4.8f;
    static final float HEAD_SCALE = 1.05f;
    static final float HEAD_CENTER_X = 8.0f;
    static final float HEAD_CENTER_Y = 6.0f;
    static final float HEAD_CENTER_Z = 6.0f;

    static final float YAW_INWARD_LIMIT = 30f;
    static final float YAW_OUTWARD_LIMIT = 42f;
    static final float PITCH_MIN = -7.0f;
    static final float PITCH_MAX = 7.0f;

    private MainframeAtlantGeometry() {
    }

    static float mirrorX(boolean right, float x) {
        return right ? 16f - x : x;
    }

    static float clampYaw(boolean right, float yaw) {
        float raw = -yaw + (right ? -10f : 10f);
        float lo = right ? -YAW_OUTWARD_LIMIT : -YAW_INWARD_LIMIT;
        float hi = right ? YAW_INWARD_LIMIT : YAW_OUTWARD_LIMIT;
        return Math.max(lo, Math.min(hi, raw));
    }

    static float clampPitch(float pitch) {
        return Math.max(PITCH_MIN, Math.min(PITCH_MAX, pitch));
    }
}
