package com.golemlogix.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure 3D geometry verification for the Cryo-Mainframe embedded Atlants ({@link MainframeAtlantGeometry}):
 * verifies that across the entire clamped {@code (effYaw, effPitch)} tracking grid and breathing cycle,
 * every corner of the scaled head ({@code [5..11, 6..13, 3..9]}) and nose ({@code [7.25..8.75, 7..9.5, 1.5..3]})
 * stays strictly clear of the torso, collar, outer shoulder, cabinet wall ({@code X = -16.06 / 32.06}),
 * upper copper pier ({@code X = -16.5 / 32.5}), roof cornice ({@code Y = 36.8}), outer arm, raised inner arm,
 * and cornice palm bracket, while the stone neck boss stays strictly enclosed horizontally inside the head
 * footprint and closes any daylight gap between collar and skull from every camera angle.
 */
class MainframeAtlantClearanceTest {
    private static final double MIN_WIDE_CLEARANCE_PX = 0.8;

    private record Pt(double x, double y, double z) {
    }

    private record Box(double x0, double y0, double z0, double x1, double y1, double z1) {
    }

    private static Box mbox(boolean right, double x0, double y0, double z0, double x1, double y1, double z1) {
        double a = right ? 16.0 - x1 : x0;
        double b = right ? 16.0 - x0 : x1;
        return new Box(a, y0, z0, b, y1, z1);
    }

    private static List<Pt> boxCorners(double x0, double y0, double z0, double x1, double y1, double z1) {
        List<Pt> pts = new ArrayList<>(8);
        for (double x : new double[]{x0, x1}) {
            for (double y : new double[]{y0, y1}) {
                for (double z : new double[]{z0, z1}) {
                    pts.add(new Pt(x, y, z));
                }
            }
        }
        return pts;
    }

    private static Pt transformHeadPoint(Pt modelPt, double px, double py, double pz, double yawDeg, double pitchDeg, double scale) {
        double x = (modelPt.x() - MainframeAtlantGeometry.HEAD_CENTER_X) * scale;
        double y = (modelPt.y() - MainframeAtlantGeometry.HEAD_CENTER_Y) * scale;
        double z = (modelPt.z() - MainframeAtlantGeometry.HEAD_CENTER_Z) * scale;

        // PoseStack applies YP(effYaw) then XP(effPitch), so point undergoes XP first, then YP
        double pr = Math.toRadians(pitchDeg);
        double cp = Math.cos(pr), sp = Math.sin(pr);
        double y1 = y * cp - z * sp;
        double z1 = y * sp + z * cp;

        double yr = Math.toRadians(yawDeg);
        double cy = Math.cos(yr), sy = Math.sin(yr);
        double x2 = x * cy + z1 * sy;
        double z2 = -x * sy + z1 * cy;

        return new Pt(x2 + px, y1 + py, z2 + pz);
    }

    private static double distPointToBox(Pt p, Box b) {
        double dx = Math.max(Math.max(b.x0() - p.x(), 0.0), p.x() - b.x1());
        double dy = Math.max(Math.max(b.y0() - p.y(), 0.0), p.y() - b.y1());
        double dz = Math.max(Math.max(b.z0() - p.z(), 0.0), p.z() - b.z1());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Conservative distance from a point to a {@code PixelMesh.limb} box of thickness {@code t} (with end-cap overshoot {@code t/4}). */
    private static double distPointToLimb(Pt p, double fx, double fy, double fz, double tx, double ty, double tz, double t) {
        double vx = tx - fx, vy = ty - fy, vz = tz - fz;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double ux = vx / len, uy = vy / len, uz = vz / len;
        double wx = p.x() - fx, wy = p.y() - fy, wz = p.z() - fz;
        double proj = wx * ux + wy * uy + wz * uz;

        double da;
        if (proj < -t / 4.0) {
            da = -t / 4.0 - proj;
        } else if (proj > len + t / 4.0) {
            da = proj - (len + t / 4.0);
        } else {
            da = 0.0;
        }

        double rx = wx - proj * ux;
        double ry = wy - proj * uy;
        double rz = wz - proj * uz;
        double rad = Math.sqrt(rx * rx + ry * ry + rz * rz);
        // Circumscribed cylinder radius of square cross-section [-t/2..t/2]^2 is t * sqrt(2) / 2
        double dr = Math.max(0.0, rad - t * Math.sqrt(2.0) / 2.0);
        return Math.sqrt(da * da + dr * dr);
    }

    @Test
    void embeddedAtlantHeadAndNoseStayStrictlyClearAcrossFullTrackingGrid() {
        List<Pt> headAndNoseCorners = new ArrayList<>(16);
        headAndNoseCorners.addAll(boxCorners(5.0, 6.0, 3.0, 11.0, 13.0, 9.0));
        headAndNoseCorners.addAll(boxCorners(7.25, 7.0, 1.5, 8.75, 9.5, 3.0));

        double[] breathes = {-MainframeAtlantGeometry.BREATHE_AMP, 0.0, MainframeAtlantGeometry.BREATHE_AMP};
        double headHalfWidth = 3.0 * MainframeAtlantGeometry.HEAD_SCALE;

        for (boolean right : new boolean[]{false, true}) {
            double px = MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.HEAD_PIVOT_X);
            double pz = MainframeAtlantGeometry.HEAD_PIVOT_Z;
            double scale = MainframeAtlantGeometry.HEAD_SCALE;

            double minWall = Double.POSITIVE_INFINITY;
            double minPier = Double.POSITIVE_INFINITY;
            double minCornice = Double.POSITIVE_INFINITY;
            double minTorso = Double.POSITIVE_INFINITY;
            double minCollar = Double.POSITIVE_INFINITY;
            double minShoulder = Double.POSITIVE_INFINITY;
            double minOuterArm = Double.POSITIVE_INFINITY;
            double minInnerArm = Double.POSITIVE_INFINITY;
            double minPalm = Double.POSITIVE_INFINITY;
            double minNeckRadialInset = Double.POSITIVE_INFINITY;

            Box neck = mbox(right, MainframeAtlantGeometry.NECK_X0, MainframeAtlantGeometry.NECK_Y0, MainframeAtlantGeometry.NECK_Z0,
                    MainframeAtlantGeometry.NECK_X1, MainframeAtlantGeometry.NECK_Y1, MainframeAtlantGeometry.NECK_Z1);
            double[][] neckCornersXZ = {
                    {neck.x0(), neck.z0()}, {neck.x0(), neck.z1()},
                    {neck.x1(), neck.z0()}, {neck.x1(), neck.z1()}
            };

            for (double br : breathes) {
                double py = MainframeAtlantGeometry.HEAD_PIVOT_Y + br;
                Box torso = mbox(right, MainframeAtlantGeometry.TORSO_X0, MainframeAtlantGeometry.TORSO_Y0, MainframeAtlantGeometry.TORSO_Z0,
                        MainframeAtlantGeometry.TORSO_X1, MainframeAtlantGeometry.TORSO_Y1 + br, MainframeAtlantGeometry.TORSO_Z1);
                Box collar = mbox(right, MainframeAtlantGeometry.COLLAR_X0, MainframeAtlantGeometry.COLLAR_Y0 + br, MainframeAtlantGeometry.COLLAR_Z0,
                        MainframeAtlantGeometry.COLLAR_X1, MainframeAtlantGeometry.COLLAR_Y1 + br, MainframeAtlantGeometry.COLLAR_Z1);
                Box shoulder = mbox(right, MainframeAtlantGeometry.SHOULDER_X0, MainframeAtlantGeometry.SHOULDER_Y0 + br, MainframeAtlantGeometry.SHOULDER_Z0,
                        MainframeAtlantGeometry.SHOULDER_X1, MainframeAtlantGeometry.SHOULDER_Y1 + br, MainframeAtlantGeometry.SHOULDER_Z1);
                Box palm = mbox(right, MainframeAtlantGeometry.PALM_X0, MainframeAtlantGeometry.PALM_Y0, MainframeAtlantGeometry.PALM_Z0,
                        MainframeAtlantGeometry.PALM_X1, MainframeAtlantGeometry.PALM_Y1, MainframeAtlantGeometry.PALM_Z1);

                for (int rawYaw = -90; rawYaw <= 90; rawYaw += 2) {
                    float effYaw = MainframeAtlantGeometry.clampYaw(right, rawYaw);
                    // Verify stone neck boss stays strictly enclosed inside the rotated head footprint
                    double invYawRad = Math.toRadians(-effYaw);
                    double cy = Math.cos(invYawRad), sy = Math.sin(invYawRad);
                    for (double[] nc : neckCornersXZ) {
                        double dx = nc[0] - px;
                        double dz = nc[1] - pz;
                        double hx = dx * cy + dz * sy;
                        double hz = -dx * sy + dz * cy;
                        minNeckRadialInset = Math.min(minNeckRadialInset, headHalfWidth - Math.max(Math.abs(hx), Math.abs(hz)));
                    }

                    for (int rawPitch = -45; rawPitch <= 45; rawPitch += 2) {
                        float effPitch = MainframeAtlantGeometry.clampPitch(rawPitch);
                        for (Pt corner : headAndNoseCorners) {
                            Pt w = transformHeadPoint(corner, px, py, pz, effYaw, effPitch, scale);
                            double wallGap = right ? (w.x() - 32.06) : (-16.06 - w.x());
                            double pierGap = right ? (w.x() - 32.5) : (-16.5 - w.x());
                            minWall = Math.min(minWall, wallGap);
                            if (w.y() >= 33.6) {
                                minPier = Math.min(minPier, pierGap);
                            }
                            minCornice = Math.min(minCornice, 36.8 - w.y());
                            minTorso = Math.min(minTorso, distPointToBox(w, torso));
                            minCollar = Math.min(minCollar, distPointToBox(w, collar));
                            minShoulder = Math.min(minShoulder, distPointToBox(w, shoulder));
                            minPalm = Math.min(minPalm, distPointToBox(w, palm));

                            double outerUpper = distPointToLimb(w,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.OUTER_SX),
                                    MainframeAtlantGeometry.OUTER_SY + br, MainframeAtlantGeometry.OUTER_SZ,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.OUTER_EX),
                                    MainframeAtlantGeometry.OUTER_EY, MainframeAtlantGeometry.OUTER_EZ,
                                    MainframeAtlantGeometry.OUTER_UPPER_T);
                            double outerLower = distPointToLimb(w,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.OUTER_EX),
                                    MainframeAtlantGeometry.OUTER_EY, MainframeAtlantGeometry.OUTER_EZ,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.OUTER_HX),
                                    MainframeAtlantGeometry.OUTER_HY, MainframeAtlantGeometry.OUTER_HZ,
                                    MainframeAtlantGeometry.OUTER_LOWER_T);
                            minOuterArm = Math.min(minOuterArm, Math.min(outerUpper, outerLower));

                            double innerUpper = distPointToLimb(w,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.INNER_SX),
                                    MainframeAtlantGeometry.INNER_SY + br, MainframeAtlantGeometry.INNER_SZ,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.INNER_EX),
                                    MainframeAtlantGeometry.INNER_EY, MainframeAtlantGeometry.INNER_EZ,
                                    MainframeAtlantGeometry.INNER_UPPER_T);
                            double innerLower = distPointToLimb(w,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.INNER_EX),
                                    MainframeAtlantGeometry.INNER_EY, MainframeAtlantGeometry.INNER_EZ,
                                    MainframeAtlantGeometry.mirrorX(right, MainframeAtlantGeometry.INNER_HX),
                                    MainframeAtlantGeometry.INNER_HY, MainframeAtlantGeometry.INNER_HZ,
                                    MainframeAtlantGeometry.INNER_LOWER_T);
                            minInnerArm = Math.min(minInnerArm, Math.min(innerUpper, innerLower));
                        }
                    }
                }
            }

            String side = right ? "right" : "left";
            assertTrue(minWall > MIN_WIDE_CLEARANCE_PX, side + " wall clearance=" + minWall);
            assertTrue(minPier > MIN_WIDE_CLEARANCE_PX, side + " upper pier clearance=" + minPier);
            assertTrue(minCornice > MIN_WIDE_CLEARANCE_PX, side + " cornice clearance=" + minCornice);
            assertTrue(minTorso > MIN_WIDE_CLEARANCE_PX, side + " torso clearance=" + minTorso);
            assertTrue(minCollar > 0.0, side + " collar clearance=" + minCollar);
            assertTrue(minShoulder > 0.0, side + " outer shoulder clearance=" + minShoulder);
            assertTrue(minOuterArm > MIN_WIDE_CLEARANCE_PX, side + " outer arm clearance=" + minOuterArm);
            assertTrue(minInnerArm > MIN_WIDE_CLEARANCE_PX, side + " raised inner arm clearance=" + minInnerArm);
            assertTrue(minPalm > MIN_WIDE_CLEARANCE_PX, side + " cornice palm bracket clearance=" + minPalm);
            assertTrue(minNeckRadialInset > 0.25, side + " neck boss stays strictly inside head footprint, inset=" + minNeckRadialInset);
        }
    }

    @Test
    void embeddedAtlantHeadSeatsFlushOnStoneNeckBossWithZeroGap() {
        // Strict vertical separation of belt < torso < collar < neck bottom
        assertTrue(MainframeAtlantGeometry.BELT_Y1 < MainframeAtlantGeometry.TORSO_Y0);
        assertTrue(MainframeAtlantGeometry.TORSO_Y1 < MainframeAtlantGeometry.COLLAR_Y0);
        assertTrue(MainframeAtlantGeometry.COLLAR_Y1 < MainframeAtlantGeometry.NECK_Y0);
        // Stone neck boss extends upward into the head bottom face past max pitch lift so zero daylight gap ever opens
        double maxBottomEdgeLift = 3.0 * MainframeAtlantGeometry.HEAD_SCALE * Math.sin(Math.toRadians(MainframeAtlantGeometry.PITCH_MAX));
        assertTrue(MainframeAtlantGeometry.NECK_Y1 > MainframeAtlantGeometry.HEAD_PIVOT_Y + maxBottomEdgeLift,
                "neck top must exceed pitched head underside so no air gap opens");
        // Head sits low and heavy directly above collar (< 0.5 px)
        assertTrue(MainframeAtlantGeometry.HEAD_PIVOT_Y - MainframeAtlantGeometry.COLLAR_Y1 < 0.5f);
        // Horizontal strict separation: outer shoulder < collar
        assertTrue(MainframeAtlantGeometry.SHOULDER_X1 < MainframeAtlantGeometry.COLLAR_X0);

        // Asymmetric yaw clamps and pitch clamps
        assertEquals(-MainframeAtlantGeometry.YAW_INWARD_LIMIT, MainframeAtlantGeometry.clampYaw(false, 90f));
        assertEquals(MainframeAtlantGeometry.YAW_OUTWARD_LIMIT, MainframeAtlantGeometry.clampYaw(false, -90f));
        assertEquals(-MainframeAtlantGeometry.YAW_OUTWARD_LIMIT, MainframeAtlantGeometry.clampYaw(true, 90f));
        assertEquals(MainframeAtlantGeometry.YAW_INWARD_LIMIT, MainframeAtlantGeometry.clampYaw(true, -90f));
        assertEquals(MainframeAtlantGeometry.PITCH_MIN, MainframeAtlantGeometry.clampPitch(-35f));
        assertEquals(MainframeAtlantGeometry.PITCH_MAX, MainframeAtlantGeometry.clampPitch(35f));
    }
}
