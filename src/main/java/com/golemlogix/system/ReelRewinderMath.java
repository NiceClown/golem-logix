package com.golemlogix.system;

import com.golemlogix.upgrade.UpgradeSpec;

/**
 * Pure throughput and Cryo-Source cost math for the Copper Reel Rewinder (0..28 Compressed Co-Processors).
 * Scales smoothly from 128 items / 4,000 mB every 4 ticks at 0 upgrades up to 65,536 items / 256,000 mB every tick at 28.
 */
public final class ReelRewinderMath {
    public static final int MAX_SPEED = UpgradeSpec.BUS_MAX_SPEED;
    public static final int BASE_INTERVAL = 4;
    public static final int BASE_ITEMS_PER_OP = 128;
    public static final int MAX_ITEMS_PER_OP = 65_536;
    public static final int BASE_FLUID_PER_OP = 4_000;
    public static final int MAX_FLUID_PER_OP = 256_000;
    public static final int MAX_SOURCE_COST_PER_OP = 200;

    private ReelRewinderMath() {
    }

    public static int clampSpeed(int speed) {
        return Math.max(0, Math.min(MAX_SPEED, speed));
    }

    /** Ticks between active transfer batches: 4 at 0 upgrades, stepping down to 1 tick at 6+ upgrades. */
    public static int interval(int speed) {
        int s = clampSpeed(speed);
        if (s == 0) {
            return BASE_INTERVAL;
        }
        if (s <= 2) {
            return 3;
        }
        if (s <= 5) {
            return 2;
        }
        return 1;
    }

    /** Bulk item budget per transfer operation (128 at 0 -> 65,536 at 28). */
    public static int itemsPerOperation(int speed) {
        int s = clampSpeed(speed);
        if (s == 0) {
            return BASE_ITEMS_PER_OP;
        }
        if (s >= MAX_SPEED) {
            return MAX_ITEMS_PER_OP;
        }
        // 65536 / 128 = 512 = 2^9
        return Math.max(BASE_ITEMS_PER_OP, (int) Math.round(BASE_ITEMS_PER_OP * Math.pow(2.0, 9.0 * s / MAX_SPEED)));
    }

    /** Bulk fluid budget (mB) per transfer operation (4,000 at 0 -> 256,000 at 28). */
    public static int fluidPerOperation(int speed) {
        int s = clampSpeed(speed);
        if (s == 0) {
            return BASE_FLUID_PER_OP;
        }
        if (s >= MAX_SPEED) {
            return MAX_FLUID_PER_OP;
        }
        // 256000 / 4000 = 64 = 2^6
        return Math.max(BASE_FLUID_PER_OP, (int) Math.round(BASE_FLUID_PER_OP * Math.pow(2.0, 6.0 * s / MAX_SPEED)));
    }

    /** Small proportional Cryo-Source cost charged only when data actually moves (0 when idle). */
    public static int sourceCost(long movedItems, long movedFluidsMb) {
        if (movedItems <= 0 && movedFluidsMb <= 0) {
            return 0;
        }
        long units = Math.max(0L, movedItems) + (Math.max(0L, movedFluidsMb) + 63L) / 64L;
        if (units <= 0) {
            return 0;
        }
        return (int) Math.max(1L, Math.min(MAX_SOURCE_COST_PER_OP, (units + 1023L) / 1024L));
    }
}
