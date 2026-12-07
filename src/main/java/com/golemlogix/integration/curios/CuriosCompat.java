package com.golemlogix.integration.curios;

import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Safe soft-dependency entry point for Curios (zero direct references to Curios API classes): the Portable Chronometer
 * has its own slot "chronometer" (data/golem_logix/curios).
 */
public final class CuriosCompat {
    public static final String MOD_ID = "curios";

    private static final ModCompatGuard GUARD = ModCompatGuard.of(MOD_ID,
            "top.theillusivec4.curios.api.CuriosApi",
            "top.theillusivec4.curios.api.SlotResult",
            "top.theillusivec4.curios.api.type.capability.ICuriosItemHandler",
            "top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");

    private CuriosCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /** The Chronometer worn in a Curios slot (the live stack: charge changes go to the slot), or EMPTY. */
    public static ItemStack chronometer(Player player) {
        return GUARD.call(() -> CuriosBridge.chronometer(player), ItemStack.EMPTY);
    }

    /** Puts the stack into the player's Chronometer slot (game tests); false if the player has no such slot. */
    public static boolean wear(Player player, ItemStack stack) {
        return GUARD.callBoolean(() -> CuriosBridge.wear(player, stack), false);
    }
}
