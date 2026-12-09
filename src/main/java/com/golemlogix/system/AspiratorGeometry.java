package com.golemlogix.system;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shared deterministic world-space positioning for the Phantom Vacuum Copper Golem companion and its
 * wide brass intake scoop's focal cluster point, delegating scalar math to {@link AspiratorMath}.
 */
public final class AspiratorGeometry {
    private static final Direction[] BLOCK_SIDES = {Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST};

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

    private static boolean isOpenForBlockGolem(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof GolemNode) {
            return false;
        }
        return !state.isCollisionShapeFullBlock(level, pos);
    }

    /**
     * Stationary Phantom Vacuum Golem world anchor for a Golem Interface in Magnet-Collector Mode:
     * hovers centered above at {@code (x+0.5, y+1.06, z+0.5)} when {@code pos.above()} is open and not a
     * {@link GolemNode}; otherwise picks the first open horizontal side ({@code SOUTH, NORTH, EAST, WEST}) at
     * {@code 0.92} horizontal offset and {@code y+0.18}, falling back to {@code y+1.06}.
     */
    public static Vec3 blockGolemPosition(BlockGetter level, BlockPos pos) {
        if (isOpenForBlockGolem(level, pos.above())) {
            return new Vec3(pos.getX() + 0.5, pos.getY() + 1.06, pos.getZ() + 0.5);
        }
        for (Direction side : BLOCK_SIDES) {
            if (isOpenForBlockGolem(level, pos.relative(side))) {
                return new Vec3(
                        pos.getX() + 0.5 + side.getStepX() * 0.92,
                        pos.getY() + 0.18,
                        pos.getZ() + 0.5 + side.getStepZ() * 0.92);
            }
        }
        return new Vec3(pos.getX() + 0.5, pos.getY() + 1.06, pos.getZ() + 0.5);
    }

    /** Default idle horizontal facing yaw (degrees) for a stationary block Phantom Vacuum Golem. */
    public static float blockDefaultYaw(BlockGetter level, BlockPos pos) {
        if (isOpenForBlockGolem(level, pos.above())) {
            return 0.0f;
        }
        for (Direction side : BLOCK_SIDES) {
            if (isOpenForBlockGolem(level, pos.relative(side))) {
                return side.toYRot();
            }
        }
        return 0.0f;
    }
}
