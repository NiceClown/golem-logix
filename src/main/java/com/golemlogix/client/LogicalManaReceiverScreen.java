package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.LogicalManaReceiverMenu;
import com.golemlogix.upgrade.UpgradeSpec;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/**
 * Logical Mana Receiver window: left Mana buffer column, telemetry plate (Mana / cap, Source/s pace, ratio,
 * Compressed Co-Processor count, Spark badge, live status), right upgrade column (4 Speed + 1 Redstone), and
 * left Redstone Mode button when a Redstone Module is installed.
 */
public class LogicalManaReceiverScreen extends GolemScreen<LogicalManaReceiverMenu> {
    private static final int MANA_DARK = 0xFF1478A8;
    private static final int MANA_BRIGHT = 0xFF56F0FF;
    private static final int TANK_X = 10, TANK_Y = 18, TANK_W = 18, TANK_H = 58;
    private static final int PANEL_X = 34, PANEL_Y = 16, PANEL_W = 135, PANEL_H = 62;
    private static final Supplier<ItemStack> COPROCESSOR = Suppliers.memoize(() -> new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));

    public LogicalManaReceiverScreen(LogicalManaReceiverMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, LogicalManaReceiverMenu.IMAGE_WIDTH, LogicalManaReceiverMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRedstoneButton(menu::redstoneMode);
    }

    @Override
    protected void renderExtraBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos + TANK_X;
        int y = topPos + TANK_Y;
        GolemGui.inset(g, x - 2, y - 2, TANK_W + 4, TANK_H + 4);
        int filled = (int) Math.round(TANK_H * Math.min(1.0, menu.mana() / (double) menu.maxMana()));
        if (filled > 0) {
            g.fill(x, y + TANK_H - filled, x + TANK_W, y + TANK_H, MANA_DARK);
            g.fill(x, y + TANK_H - filled, x + TANK_W, y + TANK_H - filled + 2, MANA_BRIGHT);
            g.fill(x + 2, y + TANK_H - filled + 2, x + 4, y + TANK_H, 0x38FFFFFF);
        }
        for (int k = 1; k < 4; k++) {
            g.fill(x + TANK_W - 5, y + TANK_H * k / 4, x + TANK_W, y + TANK_H * k / 4 + 1, GolemGui.BRASS);
        }

        int px = leftPos + PANEL_X;
        int py = topPos + PANEL_Y;
        GolemGui.inset(g, px, py, PANEL_W, PANEL_H);
        int status = menu.status();
        if (status == LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA
                || status == LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG) {
            g.fill(px + 1, py + 1, px + PANEL_W - 1, py + 2, GolemGui.RED);
            g.fill(px + 1, py + PANEL_H - 2, px + PANEL_W - 1, py + PANEL_H - 1, GolemGui.RED);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        int x = PANEL_X + 4;
        int y = PANEL_Y + 4;
        int maxW = PANEL_W - 8;

        GolemGui.drawFitted(g, font,
                Component.translatable("gui.golem_logix.mana_receiver.mana", menu.mana(), menu.maxMana()),
                x, y, maxW, GolemGui.PARCHMENT, false);

        GolemGui.drawFitted(g, font,
                Component.translatable("gui.golem_logix.mana_receiver.source", menu.ratePerSecond()),
                x, y + 11, maxW, GolemGui.CYAN, false);

        g.pose().pushPose();
        g.pose().translate(x, y + 22, 0);
        g.pose().scale(0.625f, 0.625f, 1f);
        g.renderItem(COPROCESSOR.get(), 0, 0);
        g.pose().popPose();
        GolemGui.drawFitted(g, font,
                Component.translatable("gui.golem_logix.mana_receiver.coprocessors",
                        menu.coprocessors(), UpgradeSpec.LOGICAL_MANA_RECEIVER.maxSpeed()),
                x + 12, y + 23, maxW - 12, GolemGui.PARCHMENT_DIM, false);

        boolean spark = menu.sparkAttached();
        GolemGui.drawFitted(g, font,
                Component.translatable(spark
                        ? "gui.golem_logix.mana_receiver.spark_attached"
                        : "gui.golem_logix.mana_receiver.spark_none"),
                x, y + 34, maxW, spark ? 0xFFF2D058 : GolemGui.PARCHMENT_DIM, false);

        int status = menu.status();
        int statusColor = switch (status) {
            case LogicalManaReceiverBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA,
                 LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG -> GolemGui.RED;
            default -> GolemGui.COPPER;
        };
        GolemGui.drawFitted(g, font,
                Component.translatable("gui.golem_logix.mana_receiver.status." + status),
                x, y + 46, maxW, statusColor, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + TANK_X - 2 && mouseX < leftPos + TANK_X + TANK_W + 2
                && mouseY >= topPos + TANK_Y - 2 && mouseY < topPos + TANK_Y + TANK_H + 2) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.golem_logix.mana_receiver.mana", menu.mana(), menu.maxMana())
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.mana_receiver.ratio_tip", menu.manaPerSource())
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }
}
