package com.golemlogix.system;

import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;

/**
 * Pure policy and math helpers for Spirit Gems, the Prometheus Cage, and the Spirit-Fire Ouija Crucible.
 * Contains zero Minecraft/NeoForge imports so headless JUnit tests run without bootstrap.
 */
public final class OccultismMachineMath {
    public static final String ENCHANTMENT_UNBREAKING = "minecraft:unbreaking";
    public static final String ENCHANTMENT_MENDING = "minecraft:mending";

    public static final int FOLIOT_DEFAULT_RATE = 20;
    public static final int FOLIOT_DEFAULT_DURABILITY = 150;
    public static final int DJINNI_DEFAULT_RATE = 50;
    public static final int DJINNI_DEFAULT_DURABILITY = 500;
    public static final int AFRIT_DEFAULT_RATE = 120;
    public static final int AFRIT_DEFAULT_DURABILITY = 1500;
    public static final int MARID_DEFAULT_RATE = 250;
    public static final int MARID_DEFAULT_DURABILITY = 5000;

    private OccultismMachineMath() {
    }

    /** Only Unbreaking is permitted on Spirit Gems; Mending and all other enchantments are blocked. */
    public static boolean isSpiritGemEnchantmentAllowed(@Nullable String enchantmentId) {
        return ENCHANTMENT_UNBREAKING.equals(enchantmentId);
    }

    /** Anvil combines are blocked when combining two Spirit Gems or applying a Mending book onto a Spirit Gem. */
    public static boolean isSpiritGemAnvilBlocked(boolean leftIsSpiritGem, boolean rightIsSpiritGem, boolean rightHasMending) {
        return leftIsSpiritGem && (rightIsSpiritGem || rightHasMending);
    }

    public static long remainingSpiritSource(int remainingDurability, int sourcePerDurability) {
        if (remainingDurability <= 0 || sourcePerDurability <= 0) {
            return 0L;
        }
        return (long) remainingDurability * sourcePerDurability;
    }

    public static double prometheusRatePerSecond(int baseRate, int speedCount, double coprocessorMultiplier) {
        if (baseRate <= 0) {
            return 0.0;
        }
        double factor = 1.0 + Math.max(0, speedCount) * Math.max(0.0, coprocessorMultiplier);
        return baseRate * factor;
    }

    /** Rolls vanilla Unbreaking durability damage for {@code drainUnits} attempts (chance 1 / (level + 1) each). */
    public static int rollUnbreakingDamage(int drainUnits, int unbreakingLevel, DoubleSupplier nextUnitDouble) {
        if (drainUnits <= 0) {
            return 0;
        }
        if (unbreakingLevel <= 0) {
            return drainUnits;
        }
        double chance = 1.0 / (unbreakingLevel + 1);
        int damage = 0;
        for (int i = 0; i < drainUnits; i++) {
            if (nextUnitDouble.getAsDouble() < chance) {
                damage++;
            }
        }
        return damage;
    }

    public static int ouijaTicksForCraft(int baseTicks, int speedCount) {
        return Math.max(1, Math.max(1, baseTicks) / (1 + Math.max(0, speedCount)));
    }
}
