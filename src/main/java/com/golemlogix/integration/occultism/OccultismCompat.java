package com.golemlogix.integration.occultism;

import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Safe soft-dependency entry point for Occultism. Contains ZERO references to Occultism classes so Golem Logix
 * boots and runs cleanly with {@code -PnoOccultism} or an incompatible fork sharing {@code modId = "occultism"}.
 */
public final class OccultismCompat {
    public static final String MOD_ID = "occultism";

    private static final ModCompatGuard GUARD = ModCompatGuard.of(MOD_ID,
            "com.klikli_dev.occultism.api.common.blockentity.IStorageController",
            "com.klikli_dev.occultism.api.common.blockentity.IStorageControllerProxy",
            "com.klikli_dev.occultism.api.common.data.GlobalBlockPos",
            "com.klikli_dev.occultism.crafting.recipe.SpiritFireRecipe",
            "com.klikli_dev.occultism.registry.OccultismRecipes");

    /** One Occultism Spirit Fire recipe: input ingredient and single-craft output template. */
    public record SpiritFireEntry(Ingredient input, ItemStack output) {
    }

    private OccultismCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /**
     * Resolves an Occultism {@code IStorageControllerProxy} (such as a Stable Wormhole) to the {@link GlobalPos}
     * of its linked Storage Controller, or {@code null} when Occultism is absent, the position is unloaded/unlinked,
     * or the proxy points to itself.
     */
    @Nullable
    public static GlobalPos canonicalStorageTarget(Level level, BlockPos pos) {
        return GUARD.call(() -> OccultismBridge.canonicalStorageTarget(level, pos), null);
    }

    /**
     * Returns {@code true} if the block at {@code pos} is a remote Occultism storage proxy (such as a Stable Wormhole)
     * whose item capability depends on a remote Storage Controller that can be broken or unloaded independently.
     */
    public static boolean isStorageProxy(Level level, BlockPos pos) {
        return GUARD.callBoolean(() -> OccultismBridge.isStorageProxy(level, pos), false);
    }

    /**
     * Returns {@code true} if the block at {@code pos} is an Occultism storage controller or proxy backed by a map
     * handler where {@code insertItem(0, stack, simulate)} inserts into the whole storage regardless of slot index.
     */
    public static boolean isStorageTarget(Level level, BlockPos pos) {
        return GUARD.callBoolean(() -> OccultismBridge.isStorageTarget(level, pos), false);
    }

    /**
     * Finds the Occultism Spirit Fire result template for {@code stack} (1 output item template, or
     * {@link ItemStack#EMPTY} if Occultism is absent or no Spirit Fire recipe matches).
     */
    public static ItemStack findSpiritFireResult(ServerLevel level, ItemStack stack) {
        return GUARD.call(() -> OccultismBridge.findSpiritFireResult(level, stack), ItemStack.EMPTY);
    }

    /** Returns all registered Occultism Spirit Fire recipes, or an empty list if Occultism is absent. */
    public static List<SpiritFireEntry> allSpiritFireRecipes(ServerLevel level) {
        return allSpiritFireRecipes((Level) level);
    }

    /** Returns all registered Occultism Spirit Fire recipes for either client or server levels. */
    public static List<SpiritFireEntry> allSpiritFireRecipes(@Nullable Level level) {
        return GUARD.call(() -> OccultismBridge.allSpiritFireRecipes(level), List.of());
    }
}
