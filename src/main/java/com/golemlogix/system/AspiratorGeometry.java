package com.golemlogix.system;

import net.minecraft.world.phys.Vec3;

/**
 * Shared deterministic world-space positioning for the Phantom Vacuum Copper Golem companion and its
 * wide brass intake scoop's focal cluster point, delegating scalar math to {@link AspiratorMath}.
 */
public final class AspiratorGeometry {
    private AspiratorGeometry() {
    }

    /** Companion world anchor beside a player at {@code playerPos} facing horizontal yaw {@code yRotDeg}. */
    public static Vec3 golemPosition(Vec3 playerPos, float yRotDeg) {
        double[] off = AspiratorMath.golemOffset(yRotDeg);
        return new Vec3(playerPos.x + off[0], playerPos.y + off[1], playerPos.z + off[2]);
    }

    /** Default unit aim vector when no items are actively being pulled. */
    public static Vec3 defaultAimDirection(float yRotDeg) {
        double[] aim = AspiratorMath.defaultAim(yRotDeg);
        return new Vec3(aim[0], aim[1], aim[2]);
    }

    /** Unit aim vector from {@code golemPos} toward {@code targetPos}, or {@code fallback} if degenerate. */
    public static Vec3 aimDirection(Vec3 golemPos, Vec3 targetPos, Vec3 fallback) {
        Vec3 delta = targetPos.subtract(golemPos.x, golemPos.y + 0.38, golemPos.z);
        double lenSq = delta.lengthSqr();
        if (lenSq < 1.0e-4) {
            return fallback;
        }
        return delta.scale(1.0 / Math.sqrt(lenSq));
    }

    /** Nozzle focal cluster position in front of the golem where Stage 1 gathered items hover before Stage 2 suction. */
    public static Vec3 focalPoint(Vec3 golemPos, Vec3 aimDir) {
        double[] off = AspiratorMath.focalOffset(new double[]{aimDir.x, aimDir.y, aimDir.z});
        return new Vec3(golemPos.x + off[0], golemPos.y + off[1], golemPos.z + off[2]);
    }
}
