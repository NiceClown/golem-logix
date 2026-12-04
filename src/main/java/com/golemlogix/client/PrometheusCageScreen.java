package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.PrometheusCageBlockEntity;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.SpiritGemItem;
import com.golemlogix.items.SpiritGemItem.SpiritTier;
import com.golemlogix.menu.PrometheusCageMenu;
import com.golemlogix.upgrade.UpgradeSpec;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Prometheus Cage window: active and queued Spirit Gem slots, tier badge, durability & Source-remaining gauge,
 * live Source/s output scaled by Compressed Co-Processors, and disabled-by-config / status banner.
 */
public class PrometheusCageScreen extends GolemScreen<PrometheusCageMenu> {
    private static final int BADGE_X = 8, BADGE_Y = 16, BADGE_W = 48, BADGE_H = 36;
    private static final int STATUS_X = 60, STATUS_Y = 16, STATUS_W = 108, STATUS_H = 14;
    private static final int RATE_X = 120, RATE_Y = 33, RATE_W = 48, RATE_H = 19;
    private static final int BAR_X = 8, BAR_Y = 55, BAR_W = 160, BAR_H = 14;

    private static final Supplier<ItemStack> HINT_GEM = Suppliers.memoize(() -> new ItemStack(ModItems.FOLIOT_SPIRIT_GEM.get()));
    private static final Supplier<ItemStack> COPROCESSOR = Suppliers.memoize(() -> new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));

    public PrometheusCageScreen(PrometheusCageMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, PrometheusCageMenu.IMAGE_WIDTH, PrometheusCageMenu.IMAGE_HEIGHT);
    }

    private static int tierColor(SpiritTier tier) {
        if (tier == null) {
            return 0xFF6A6058;
        }
        return switch (tier) {
            case FOLIOT -> 0xFF5CE07A;
            case DJINNI -> 0xFF38D9D6;
            case AFRIT -> 0xFFE87830;
            case MARID -> 0xFFC06BFF;
        };
    }

    private static int tierBarColor(SpiritTier tier) {
        if (tier == null) {
            return 0xFF5A5048;
        }
        return switch (tier) {
            case FOLIOT -> 0xFF288E46;
            case DJINNI -> 0xFF1E8E90;
            case AFRIT -> 0xFFB8541C;
            case MARID -> 0xFF8238B8;
        };
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        SpiritTier tier = menu.activeTier();
        int tierCol = tierColor(tier);
        int barCol = tierBarColor(tier);
        boolean disabled = menu.isDisabledByConfig();

        // Left tier badge inset
        GolemGui.inset(g, leftPos + BADGE_X, topPos + BADGE_Y, BADGE_W, BADGE_H);
        if (tier != null) {
            g.fill(leftPos + BADGE_X + 1, topPos + BADGE_Y + 1, leftPos + BADGE_X + BADGE_W - 1, topPos + BADGE_Y + 3, tierCol);
        }

        // Top status banner inset (highlighted red rim when disabled in config or Occultism missing)
        GolemGui.inset(g, leftPos + STATUS_X, topPos + STATUS_Y, STATUS_W, STATUS_H);
        if (disabled) {
            int sx = leftPos + STATUS_X, sy = topPos + STATUS_Y;
            g.fill(sx + 1, sy + 1, sx + STATUS_W - 1, sy + 2, GolemGui.RED);
            g.fill(sx + 1, sy + STATUS_H - 2, sx + STATUS_W - 1, sy + STATUS_H - 1, GolemGui.RED);
        }

        // Queue -> Active promotion arrow between (98,34) and (62,34)
        int ay = topPos + PrometheusCageMenu.ACTIVE_Y + 7;
        int ax0 = leftPos + PrometheusCageMenu.ACTIVE_X + 18;
        int ax1 = leftPos + PrometheusCageMenu.QUEUE_X - 3;
        int arrowCol = menu.slots.size() > 1 && menu.slots.get(1).hasItem() ? GolemGui.CYAN : GolemGui.BRASS_DARK;
        g.fill(ax0 + 2, ay, ax1, ay + 2, arrowCol);
        g.fill(ax0 + 1, ay - 1, ax0 + 3, ay + 3, arrowCol);
        g.fill(ax0 + 3, ay - 2, ax0 + 4, ay + 4, arrowCol);

        // Live Source/s output inset
        GolemGui.inset(g, leftPos + RATE_X, topPos + RATE_Y, RATE_W, RATE_H);

        // Active Spirit Gem durability & Source remaining bar
        int bx = leftPos + BAR_X, by = topPos + BAR_Y;
        GolemGui.inset(g, bx, by, BAR_W, BAR_H);
        int dur = menu.activeDurability();
        int maxDur = menu.activeMaxDurability();
        double frac = maxDur > 0 ? Math.clamp(dur / (double) maxDur, 0.0, 1.0) : 0.0;
        int innerW = BAR_W - 2;
        int fillW = (int) Math.round(innerW * frac);
        if (fillW > 0) {
            g.fill(bx + 1, by + 1, bx + 1 + fillW, by + BAR_H - 1, barCol);
            g.fill(bx + 1, by + 1, bx + 1 + fillW, by + 3, tierCol);
        }
        for (int k = 1; k < 4; k++) {
            int tx = bx + 1 + innerW * k / 4;
            g.fill(tx, by + BAR_H - 4, tx + 1, by + BAR_H - 1, GolemGui.BRASS_DARK);
        }
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        if (menu.slots.size() >= 2 && !menu.slots.get(0).hasItem()) {
            int sx = leftPos + PrometheusCageMenu.ACTIVE_X;
            int sy = topPos + PrometheusCageMenu.ACTIVE_Y;
            g.item(HINT_GEM.get(), sx, sy);
            g.fill(sx, sy, sx + 16, sy + 16, 0xA8241A12);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);

        SpiritTier tier = menu.activeTier();
        int tierId = tier != null ? tier.dataId() : 0;
        int tierCol = tierColor(tier);

        // Tier badge contents: name, durability %, and co-processor count
        Component tierText = Component.translatable("gui.golem_logix.prometheus_cage.tier." + tierId);
        GolemGui.drawFitted(g, font, tierText, BADGE_X + 3, BADGE_Y + 5, BADGE_W - 6, tier != null ? tierCol : GolemGui.PARCHMENT_DIM, false);

        int dur = menu.activeDurability();
        int maxDur = menu.activeMaxDurability();
        int pct = maxDur > 0 ? (int) Math.round(100.0 * dur / maxDur) : 0;
        String pctStr = tier != null && maxDur > 0 ? pct + "%" : "--%";
        g.text(font, pctStr, BADGE_X + (BADGE_W - font.width(pctStr)) / 2, BADGE_Y + 15,
                tier != null ? GolemGui.PARCHMENT : 0xFF7A7068, false);

        g.pose().pushMatrix();
        g.pose().translate(BADGE_X + 4, BADGE_Y + 25);
        g.pose().scale(0.5625f, 0.5625f);
        g.item(COPROCESSOR.get(), 0, 0);
        g.pose().popMatrix();
        String copText = menu.coprocessors() + "/" + UpgradeSpec.PROMETHEUS_CAGE.maxSpeed();
        GolemGui.drawFitted(g, font, copText, BADGE_X + 14, BADGE_Y + 26, BADGE_W - 17, GolemGui.PARCHMENT_DIM, false);

        // Status banner
        int status = menu.status();
        int statusColor = switch (status) {
            case PrometheusCageBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case PrometheusCageBlockEntity.STATUS_DISABLED_BY_CONFIG,
                 PrometheusCageBlockEntity.STATUS_NO_OCCULTISM -> GolemGui.RED;
            default -> GolemGui.COPPER;
        };
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.prometheus_cage.status." + status),
                STATUS_X + 4, STATUS_Y + 3, STATUS_W - 8, statusColor, false);

        // Output rate: compact "%s/s" in the 48px plate so it stays legible at ~1.0x (full Source/s in tooltip)
        double rate = menu.ratePerSecond();
        String rateNum = String.format(Locale.ROOT, rate == Math.rint(rate) ? "%.0f" : "%.1f", rate);
        Component rateComp = Component.translatable("gui.golem_logix.prometheus_cage.source_short", rateNum);
        int rateColor = menu.isWorking() ? GolemGui.CYAN : GolemGui.PARCHMENT_DIM;
        GolemGui.drawFittedCentered(g, font, rateComp, RATE_X + RATE_W / 2, RATE_Y + 6, RATE_W - 6, rateColor, false);

        // Durability & Source remaining readout centered on the bottom bar
        long remSource = (long) dur * SpiritGemItem.sourcePerDurability();
        Component barText = Component.translatable("gui.golem_logix.prometheus_cage.charge",
                dur, maxDur, GolemGui.formatCount(remSource));
        int textColor = dur > 0 ? 0xFFF4FCFF : GolemGui.PARCHMENT;
        GolemGui.drawFittedCentered(g, font, barText, BAR_X + BAR_W / 2, BAR_Y + 3, BAR_W - 8, textColor, true);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            if (hoveredSlot.index == PrometheusCageBlockEntity.SLOT_ACTIVE) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.prometheus_cage.active_slot"), mouseX, mouseY);
                return;
            }
            if (hoveredSlot.index == PrometheusCageBlockEntity.SLOT_QUEUE) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.prometheus_cage.queue_slot"), mouseX, mouseY);
                return;
            }
        }
        if (mouseX >= leftPos + STATUS_X && mouseX < leftPos + STATUS_X + STATUS_W
                && mouseY >= topPos + STATUS_Y && mouseY < topPos + STATUS_Y + STATUS_H) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.prometheus_cage.status." + menu.status()), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + RATE_X && mouseX < leftPos + RATE_X + RATE_W
                && mouseY >= topPos + RATE_Y && mouseY < topPos + RATE_Y + RATE_H) {
            double rate = menu.ratePerSecond();
            String rateNum = String.format(Locale.ROOT, rate == Math.rint(rate) ? "%.0f" : "%.1f", rate);
            g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.prometheus_cage.source", rateNum)
                    .withStyle(ChatFormatting.AQUA), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            int dur = menu.activeDurability();
            int maxDur = menu.activeMaxDurability();
            long remSource = (long) dur * SpiritGemItem.sourcePerDurability();
            int pct = maxDur > 0 ? (int) Math.round(100.0 * dur / maxDur) : 0;
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.prometheus_cage.charge", dur, maxDur, remSource)
                            .withStyle(ChatFormatting.AQUA),
                    Component.literal(pct + "%").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + BADGE_X && mouseX < leftPos + BADGE_X + BADGE_W
                && mouseY >= topPos + BADGE_Y && mouseY < topPos + BADGE_Y + BADGE_H) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.tower.coprocessors",
                    menu.coprocessors(), UpgradeSpec.PROMETHEUS_CAGE.maxSpeed()), mouseX, mouseY);
        }
    }
}
