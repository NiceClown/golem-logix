package com.golemlogix.system;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * Pure catalyst table and batch math for the standalone Cryo-Pump.
 * Catalyst yields stay strictly below Cryo-Mixer costs (Snow Block 20 < 25, Ice 80 < 100) to prevent infinite loops.
 */
public final class CryoPumpMath {
    public static final int SNOWBALL_SOURCE = 5;
    public static final int SNOW_BLOCK_SOURCE = 20;
    public static final int ICE_SOURCE = 80;
    public static final int PACKED_ICE_SOURCE = 720;
    public static final int BLUE_ICE_SOURCE = 6480;

    /** Default Cryo-Mixer Liquid Cryo-Source costs kept here for anti-exploit verification. */
    public static final int DEFAULT_MIXER_SNOW_CRYO = 25;
    public static final int DEFAULT_MIXER_ICE_CRYO = 100;

    private CryoPumpMath() {
    }

    /** Pure registry-ID catalyst lookup (safe in headless JUnit tests without Minecraft bootstrap). */
    public static int catalystSourceById(@Nullable String itemId) {
        if (itemId == null) {
            return 0;
        }
        return switch (itemId) {
            case "minecraft:snowball" -> SNOWBALL_SOURCE;
            case "minecraft:snow_block" -> SNOW_BLOCK_SOURCE;
            case "minecraft:ice" -> ICE_SOURCE;
            case "minecraft:packed_ice" -> PACKED_ICE_SOURCE;
            case "minecraft:blue_ice" -> BLUE_ICE_SOURCE;
            default -> 0;
        };
    }

    /** Source yield for a single catalyst item, or 0 if not a valid Cryo-Pump catalyst. */
    public static int catalystSource(@Nullable Item item) {
        if (item == null) {
            return 0;
        }
        if (item == Items.SNOWBALL) {
            return SNOWBALL_SOURCE;
        }
        if (item == Items.SNOW_BLOCK) {
            return SNOW_BLOCK_SOURCE;
        }
        if (item == Items.ICE) {
            return ICE_SOURCE;
        }
        if (item == Items.PACKED_ICE) {
            return PACKED_ICE_SOURCE;
        }
        if (item == Items.BLUE_ICE) {
            return BLUE_ICE_SOURCE;
        }
        return 0;
    }

    /** Source yield for a single item from {@code stack}, or 0 if empty or invalid. */
    public static int catalystSource(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return catalystSource(stack.getItem());
    }

    /** Whether {@code stack} is a valid Cryo-Pump frost catalyst. */
    public static boolean isCatalyst(@Nullable ItemStack stack) {
        return catalystSource(stack) > 0;
    }

    /** Target Source produced in one 10-tick batch (2 batches/s), alternating floor and ceil on odd rates. */
    public static int batchTarget(int ratePerSecond, boolean oddStep) {
        if (ratePerSecond <= 0) {
            return 0;
        }
        return (ratePerSecond + (oddStep ? 1 : 0)) / 2;
    }

    /** Even-step target Source produced per 10-tick batch (2 batches/s). */
    public static int batchTarget(int ratePerSecond) {
        return batchTarget(ratePerSecond, false);
    }

    /** Maximum whole Source producible in one batch given rate limit, catalyst charge, and water reserve. */
    public static int maxBatchSource(int batchMax, int catalystCharge, int waterAvailMb, int waterPerSource) {
        if (batchMax <= 0 || catalystCharge <= 0 || waterPerSource <= 0 || waterAvailMb < waterPerSource) {
            return 0;
        }
        return Math.min(batchMax, Math.min(catalystCharge, waterAvailMb / waterPerSource));
    }
}
