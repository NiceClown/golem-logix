package com.golemlogix.event;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Grants each player one Occult Logistics Grimoire on their first login to a world when enabled in config.
 * Persists a flag inside {@link Player#PERSISTED_NBT_TAG} so it never duplicates across relogs or deaths.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class StarterBookEvents {
    private StarterBookEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag persistentData = player.getPersistentData();
        CompoundTag persisted = persistentData.getCompound(Player.PERSISTED_NBT_TAG);
        boolean alreadyFlagged = persisted.getBoolean(StarterBookPolicy.GIVEN_GUIDE_BOOK_KEY);
        boolean alreadyHasBook = player.getInventory().contains(stack -> stack.is(ModItems.GUIDE_BOOK.get()))
                || player.getOffhandItem().is(ModItems.GUIDE_BOOK.get());

        StarterBookPolicy.Decision decision = StarterBookPolicy.evaluate(
                GolemConfig.GIVE_GUIDE_BOOK_ON_FIRST_JOIN.get(),
                alreadyFlagged,
                alreadyHasBook);

        if (decision.markPersistedFlag()) {
            persisted.putBoolean(StarterBookPolicy.GIVEN_GUIDE_BOOK_KEY, true);
            persistentData.put(Player.PERSISTED_NBT_TAG, persisted);
        }
        if (decision.grantBook()) {
            ItemStack book = new ItemStack(ModItems.GUIDE_BOOK.get());
            if (!player.getInventory().add(book)) {
                ItemEntity drop = new ItemEntity(
                        player.level(), player.getX(), player.getY() + 0.5, player.getZ(), book, 0.0, 0.0, 0.0);
                drop.setNoPickUpDelay();
                drop.setTarget(player.getUUID());
                player.level().addFreshEntity(drop);
            }
        }
    }
}
