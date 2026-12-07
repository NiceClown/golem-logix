package com.golemlogix.integration.botania;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.SourceHelper;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.violetmoon.botania.api.BotaniaAPIClient;
import org.violetmoon.botania.api.client.capability.WandHUD;
import org.violetmoon.botania.api.neoforge.BotaniaNeoForgeCapabilities;

/**
 * Client-only Botania {@link WandHUD} registration for the Logical Mana Receiver (works when looking at either half
 * while holding a Wand of the Forest). Only loaded on client when Botania is present.
 */
final class BotaniaClientCapabilities {
    private BotaniaClientCapabilities() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        BlockCapability<WandHUD, Void> hudCap =
                BotaniaNeoForgeCapabilities.getBlockApiLookupById(WandHUD.BLOCK_LOOKUP);
        if (hudCap == null) {
            return;
        }
        event.registerBlock(hudCap, (level, pos, state, be, ctx) -> {
            if (!SourceHelper.botaniaSourceEnabled()) {
                return null;
            }
            LogicalManaReceiverBlockEntity receiver = LogicalManaReceiverBlock.entityOf(level, pos, state);
            return receiver == null ? null : new ReceiverWandHud(receiver);
        }, ModBlocks.LOGICAL_MANA_RECEIVER.get());
    }

    private static final class ReceiverWandHud implements WandHUD {
        private final LogicalManaReceiverBlockEntity be;

        private ReceiverWandHud(LogicalManaReceiverBlockEntity be) {
            this.be = be;
        }

        @Override
        public void renderHUD(GuiGraphics gui, Window window, Font font, float partialTick) {
            BotaniaCompat.runClient(() -> {
                String title = be.getBlockState().getBlock().getName().getString();
                BotaniaAPIClient.instance().drawSimpleManaHUD(
                        gui, window, font, 0x00C8FF, be.currentMana(), be.maxMana(), title);
            });
        }
    }
}
