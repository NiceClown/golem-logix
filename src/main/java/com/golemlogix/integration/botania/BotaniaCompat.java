package com.golemlogix.integration.botania;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Safe soft-dependency entry point for Botania. Contains ZERO references to Botania classes so Golem Logix
 * boots and runs with {@code -PnoBotania} without any {@link NoClassDefFoundError}.
 */
public final class BotaniaCompat {
    public static final String MOD_ID = "botania";

    private BotaniaCompat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Registers common Botania capabilities ({@code ManaReceiver}, {@code ManaSparkAttachable}) when Botania is loaded. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (isLoaded()) {
            BotaniaCapabilities.register(event);
        }
    }

    /** Registers client-only Botania {@code WandHUD} capability when Botania is loaded. */
    public static void registerClientCapabilities(RegisterCapabilitiesEvent event) {
        if (isLoaded()) {
            BotaniaClientCapabilities.register(event);
        }
    }

    public static boolean isManaSpark(ItemStack stack) {
        return !stack.isEmpty() && isLoaded() && BotaniaBridge.isManaSpark(stack);
    }

    public static boolean isWandOfTheForest(ItemStack stack) {
        return !stack.isEmpty() && isLoaded() && BotaniaBridge.isWandOfTheForest(stack);
    }

    /** Attaches a Mana Spark to the canonical {@code LOWER} half of a Logical Mana Receiver. */
    public static boolean tryAttachSpark(Level level, BlockPos basePos, ItemStack sparkStack, ItemStack otherHandStack, Player player) {
        return isLoaded() && BotaniaBridge.tryAttachSpark(level, basePos, sparkStack, otherHandStack, player);
    }

    /** Returns whether a Botania Mana Spark is currently attached to {@code basePos}. */
    public static boolean hasAttachedSpark(Level level, BlockPos basePos) {
        return isLoaded() && BotaniaBridge.hasAttachedSpark(level, basePos);
    }

    /** Requests Mana transfers from nearby Mana Pool Sparks to the Spark attached at {@code basePos}. */
    public static void tickAttachedSpark(Level level, BlockPos basePos) {
        if (isLoaded()) {
            BotaniaBridge.tickAttachedSpark(level, basePos);
        }
    }
}
