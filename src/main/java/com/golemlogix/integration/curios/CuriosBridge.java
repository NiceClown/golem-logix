package com.golemlogix.integration.curios;

import com.golemlogix.items.Chronometers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/** Direct Curios API bridge. Loaded ONLY when {@link CuriosCompat#isLoaded()} is {@code true}. */
final class CuriosBridge {
    private CuriosBridge() {
    }

    static ItemStack chronometer(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(h -> h.findFirstCurio(Chronometers::is))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    static boolean wear(Player player, ItemStack stack) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(h -> h.getStacksHandler("chronometer"))
                .map(slots -> {
                    slots.getStacks().setStackInSlot(0, stack);
                    return true;
                })
                .orElse(false);
    }
}
