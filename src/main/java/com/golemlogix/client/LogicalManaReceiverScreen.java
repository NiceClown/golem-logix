package com.golemlogix.client;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.menu.LogicalManaReceiverMenu;
import com.golemlogix.system.LogicalManaReceiverMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * Logical Mana Receiver window in Golem Logix's walnut-and-brass {@link GolemGui} chrome:
 * status banner, horizontal Botania Mana buffer gauge, live Cryo-Source throughput & Spark attachment readouts,
 * plus the right-hand upgrade column (4 Compressed Co-Processors + Redstone Module) and left redstone toggle.
 */
public class LogicalManaReceiverScreen extends GolemScreen<LogicalManaReceiverMenu> {
    private static final int MANA_DARK = 0xFF1476B8;
    private static final int MANA_BRIGHT = 0xFF2CC8F8;
    private static final int MANA_HIGHLIGHT = 0xFFA4F8FF;

    private static final int STATUS_X = 8, STATUS_Y = 18, STATUS_W = 160, STATUS_H = 13;
    private static final int BAR_X = 8, BAR_Y = 35, BAR_W = 160, BAR_H = 14;
    private static final int RATE_X = 8, RATE_Y = 53, RATE_W = 78, RATE_H = 15;
    private static final int SPARK_X = 90, SPARK_Y = 53, SPARK_W = 78, SPARK_H = 15;

    public LogicalManaReceiverScreen(LogicalManaReceiverMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, LogicalManaReceiverMenu.IMAGE_WIDTH, LogicalManaReceiverMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRedstoneButton(menu::redstoneMode);
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Status banner inset
        GolemGui.inset(g, leftPos + STATUS_X, topPos + STATUS_Y, STATUS_W, STATUS_H);

        // Mana buffer bar inset
        int bx = leftPos + BAR_X, by = topPos + BAR_Y;
        GolemGui.inset(g, bx, by, BAR_W, BAR_H);
        int innerW = BAR_W - 2;
        double frac = Math.clamp(menu.mana() / (double) menu.maxMana(), 0.0, 1.0);
        int fillW = (int) Math.round(innerW * frac);
        if (fillW > 0) {
            g.fill(bx + 1, by + 1, bx + 1 + fillW, by + BAR_H - 1, MANA_DARK);
            g.fill(bx + 1, by + 2, bx + 1 + fillW, by + BAR_H - 2, MANA_BRIGHT);
            g.fill(bx + 1, by + 1, bx + 1 + fillW, by + 3, MANA_HIGHLIGHT);
        }
        for (int k = 1; k < 4; k++) {
            int mk = bx + 1 + innerW * k / 4;
            g.fill(mk, by + BAR_H - 4, mk + 1, by + BAR_H - 1, GolemGui.BRASS_DARK);
        }

        // Throughput & Spark telemetry insets
        GolemGui.inset(g, leftPos + RATE_X, topPos + RATE_Y, RATE_W, RATE_H);
        GolemGui.inset(g, leftPos + SPARK_X, topPos + SPARK_Y, SPARK_W, SPARK_H);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);

        int status = menu.status();
        int statusColor = switch (status) {
            case LogicalManaReceiverBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case LogicalManaReceiverBlockEntity.STATUS_WAITING_MANA,
                 LogicalManaReceiverBlockEntity.STATUS_NO_JAR,
                 LogicalManaReceiverBlockEntity.STATUS_REDSTONE -> GolemGui.COPPER;
            default -> GolemGui.RED;
        };
        Component statusText = Component.translatable("gui.golem_logix.mana_receiver.status." + status);
        GolemGui.drawFitted(g, font, statusText, STATUS_X + 4, STATUS_Y + 3, STATUS_W - 8, statusColor, false);

        Component manaText = Component.translatable("gui.golem_logix.mana_receiver.mana",
                menu.mana(), menu.maxMana());
        int manaColor = menu.mana() > 0 ? 0xFFF4FCFF : GolemGui.PARCHMENT;
        GolemGui.drawFittedCentered(g, font, manaText, BAR_X + BAR_W / 2, BAR_Y + 3, BAR_W - 8, manaColor, true);

        Component rateText = Component.translatable("gui.golem_logix.mana_receiver.source", menu.ratePerSecond());
        int rateColor = menu.isWorking() ? GolemGui.CYAN : GolemGui.PARCHMENT_DIM;
        GolemGui.drawFittedCentered(g, font, rateText, RATE_X + RATE_W / 2, RATE_Y + 4, RATE_W - 6, rateColor, false);

        Component sparkText = Component.translatable(menu.hasSpark()
                ? "gui.golem_logix.mana_receiver.spark_attached"
                : "gui.golem_logix.mana_receiver.spark_none");
        int sparkColor = menu.hasSpark() ? GolemGui.GREEN : GolemGui.PARCHMENT_DIM;
        GolemGui.drawFittedCentered(g, font, sparkText, SPARK_X + SPARK_W / 2, SPARK_Y + 4, SPARK_W - 6, sparkColor, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + BAR_X && mouseX < leftPos + BAR_X + BAR_W
                && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H) {
            int ratio = GolemConfig.SPEC.isLoaded()
                    ? GolemConfig.BOTANIA_MANA_PER_SOURCE.get()
                    : LogicalManaReceiverMath.DEFAULT_MANA_PER_SOURCE;
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.mana_receiver.mana_tip", menu.mana(), menu.maxMana())
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.mana_receiver.ratio_tip", ratio)
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + RATE_X && mouseX < leftPos + RATE_X + RATE_W
                && mouseY >= topPos + RATE_Y && mouseY < topPos + RATE_Y + RATE_H) {
            int bonus = GolemConfig.SPEC.isLoaded()
                    ? GolemConfig.BOTANIA_RECEIVER_COPROCESSOR_BONUS_PER_SECOND.get()
                    : LogicalManaReceiverMath.DEFAULT_COPROCESSOR_BONUS_PER_SECOND;
            int base = GolemConfig.SPEC.isLoaded()
                    ? GolemConfig.BOTANIA_RECEIVER_BASE_SOURCE_PER_SECOND.get()
                    : LogicalManaReceiverMath.DEFAULT_BASE_SOURCE_PER_SECOND;
            int maxRate = LogicalManaReceiverMath.ratePerSecond(base, bonus, LogicalManaReceiverMath.MAX_COPROCESSORS);
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.mana_receiver.coprocessors",
                                    menu.coprocessors(), LogicalManaReceiverMath.MAX_COPROCESSORS)
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.mana_receiver.coprocessors_tip",
                                    bonus, LogicalManaReceiverMath.MAX_COPROCESSORS, maxRate)
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + SPARK_X && mouseX < leftPos + SPARK_X + SPARK_W
                && mouseY >= topPos + SPARK_Y && mouseY < topPos + SPARK_Y + SPARK_H) {
            g.setTooltipForNextFrame(font, Component.translatable(menu.hasSpark()
                            ? "gui.golem_logix.mana_receiver.spark_attached"
                            : "gui.golem_logix.mana_receiver.spark_none")
                    .withStyle(menu.hasSpark() ? ChatFormatting.GREEN : ChatFormatting.GRAY), mouseX, mouseY);
        }
    }
}
