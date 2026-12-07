package com.golemlogix.integration.botania;

import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Safe soft-dependency entry point for Botania. Contains ZERO references to Botania classes so Golem Logix
 * boots and runs cleanly with {@code -PnoBotania} or an incompatible fork sharing {@code modId = "botania"}.
 */
public final class BotaniaCompat {
    public static final String MOD_ID = "botania";

    // Common/server-safe classes only (never probe client-only WandHUD / BotaniaAPIClient here).
    private static final ModCompatGuard GUARD = ModCompatGuard.of(MOD_ID,
            "org.violetmoon.botania.api.mana.ManaReceiver",
            "org.violetmoon.botania.api.mana.capability.ManaSparkAttachable",
            "org.violetmoon.botania.api.mana.spark.ManaSpark",
            "org.violetmoon.botania.api.mana.spark.ManaSparkHelper",
            "org.violetmoon.botania.api.neoforge.BotaniaNeoForgeCapabilities",
            "org.violetmoon.botania.common.item.ManaSparkItem",
            "org.violetmoon.botania.common.item.WandOfTheForestItem");

    private static final ModCompatGuard CLIENT_GUARD = ModCompatGuard.dependent(MOD_ID,
            BotaniaCompat::isLoaded,
            "org.violetmoon.botania.api.BotaniaAPIClient",
            "org.violetmoon.botania.api.client.capability.WandHUD");

    private BotaniaCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /** Registers common Botania capabilities ({@code ManaReceiver}, {@code ManaSparkAttachable}) when Botania is loaded. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        GUARD.run(() -> BotaniaCapabilities.register(event));
    }

    /** Registers client-only Botania {@code WandHUD} capability when Botania is loaded (called on Dist.CLIENT only). */
    public static void registerClientCapabilities(RegisterCapabilitiesEvent event) {
        CLIENT_GUARD.run(() -> BotaniaClientCapabilities.register(event));
    }

    static void runClient(Runnable action) {
        CLIENT_GUARD.run(action);
    }

    public static boolean isManaSpark(ItemStack stack) {
        return !stack.isEmpty() && GUARD.callBoolean(() -> BotaniaBridge.isManaSpark(stack), false);
    }

    public static boolean isWandOfTheForest(ItemStack stack) {
        return !stack.isEmpty() && GUARD.callBoolean(() -> BotaniaBridge.isWandOfTheForest(stack), false);
    }

    /** Attaches a Mana Spark to the canonical {@code LOWER} half of a Logical Mana Receiver. */
    public static boolean tryAttachSpark(Level level, BlockPos basePos, ItemStack sparkStack, ItemStack otherHandStack, Player player) {
        return GUARD.callBoolean(() -> BotaniaBridge.tryAttachSpark(level, basePos, sparkStack, otherHandStack, player), false);
    }

    /** Returns whether a Botania Mana Spark is currently attached to {@code basePos}. */
    public static boolean hasAttachedSpark(Level level, BlockPos basePos) {
        return GUARD.callBoolean(() -> BotaniaBridge.hasAttachedSpark(level, basePos), false);
    }

    /** Requests Mana transfers from nearby Mana Pool Sparks to the Spark attached at {@code basePos}. */
    public static void tickAttachedSpark(Level level, BlockPos basePos) {
        GUARD.run(() -> BotaniaBridge.tickAttachedSpark(level, basePos));
    }
}
