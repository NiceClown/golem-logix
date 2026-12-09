package com.golemlogix.integration.jei;

import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.world.item.ItemStack;

/**
 * Safe client-side soft-dependency entry point for JEI. Contains ZERO references to JEI API classes so an absent
 * or incompatible JEI fork never triggers {@link NoClassDefFoundError} from {@code ClientSecrets} or dev tools.
 */
public final class JeiCompat {
    public static final String MOD_ID = "jei";

    private static final ModCompatGuard GUARD = ModCompatGuard.of(MOD_ID,
            "mezz.jei.api.IModPlugin",
            "mezz.jei.api.runtime.IJeiRuntime");

    private JeiCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    public static void applySecrets() {
        GUARD.run(() -> GolemLogixJeiPlugin.applySecrets());
    }

    public static boolean setFilter(String text) {
        return GUARD.callBoolean(() -> GolemLogixJeiPlugin.setFilter(text), false);
    }

    public static boolean showRecipes(ItemStack stack, boolean uses) {
        return GUARD.callBoolean(() -> GolemLogixJeiPlugin.showRecipes(stack, uses), false);
    }
}
