package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.menu.CryoPumpMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

/**
 * Cryo-Pump window: vertical water tank bar on the left, snow/ice catalyst input slot in the center, live status and
 * Source/s output rate readout, and a horizontal frost catalyst charge bar underneath.
 */
public class CryoPumpScreen extends GolemScreen<CryoPumpMenu> {
    private static final int WATER_COLOR = 0xFF2A62B4, WATER_LIGHT = 0xFF62A0E6;
    private static final int FROST_COLOR = 0xFF34A8C8, FROST_LIGHT = 0xFF9CF2FF;

    private static final int TANK_X = 12, TANK_Y = 19, TANK_W = 14, TANK_H = 48;
    private static final int STATUS_X = 34, STATUS_Y = 17, STATUS_W = 134, STATUS_H = 13;
    private static final int RATE_X = 102, RATE_Y = 33, RATE_W = 66, RATE_H = 18;
    private static final int FROST_X = 34, FROST_Y = 55, FROST_W = 134, FROST_H = 14;

    private static final Supplier<ItemStack> HINT_SNOWBALL = Suppliers.memoize(() -> new ItemStack(Items.SNOWBALL));

    public CryoPumpScreen(CryoPumpMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, CryoPumpMenu.IMAGE_WIDTH, CryoPumpMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void renderExtraBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // Vertical water tank bar on the left (matching CryoMixerScreen flask chrome)
        int tx = leftPos + TANK_X, ty = topPos + TANK_Y;
        GolemGui.inset(g, tx - 2, ty - 2, TANK_W + 4, TANK_H + 4);
        int waterFilled = (int) Math.round(TANK_H * Math.min(1.0, menu.water() / (double) menu.waterCapacity()));
        if (waterFilled > 0) {
            g.fill(tx, ty + TANK_H - waterFilled, tx + TANK_W, ty + TANK_H, WATER_COLOR);
            g.fill(tx, ty + TANK_H - waterFilled, tx + TANK_W, ty + TANK_H - waterFilled + 1, WATER_LIGHT);
            g.fill(tx + 2, ty + TANK_H - waterFilled + 1, tx + 4, ty + TANK_H, 0x30FFFFFF);
        }
        for (int k = 1; k < 4; k++) {
            g.fill(tx + TANK_W - 4, ty + TANK_H * k / 4, tx + TANK_W, ty + TANK_H * k / 4 + 1, GolemGui.BRASS);
        }

        // Top status readout inset
        GolemGui.inset(g, leftPos + STATUS_X, topPos + STATUS_Y, STATUS_W, STATUS_H);

        // Copper/brass flow conduit from water tank -> catalyst slot -> output rate readout
        int pipeY = topPos + CryoPumpMenu.CATALYST_Y + 7;
        boolean hasWater = menu.water() > 0;
        boolean working = menu.isWorking();
        g.fill(leftPos + TANK_X + TANK_W + 2, pipeY, leftPos + CryoPumpMenu.CATALYST_X - 2, pipeY + 3, GolemGui.BRASS_DARK);
        g.fill(leftPos + TANK_X + TANK_W + 2, pipeY + 1, leftPos + CryoPumpMenu.CATALYST_X - 2, pipeY + 2,
                hasWater ? WATER_LIGHT : GolemGui.BRASS);
        // Small brass valve collar midway along intake conduit
        g.fill(leftPos + 50, pipeY - 2, leftPos + 56, pipeY + 5, GolemGui.BRASS_DARK);
        g.fill(leftPos + 51, pipeY - 1, leftPos + 55, pipeY + 4, GolemGui.BRASS);
        // Output arrow connector from catalyst slot to live rate box
        g.fill(leftPos + CryoPumpMenu.CATALYST_X + 17, pipeY, leftPos + RATE_X, pipeY + 3, GolemGui.BRASS_DARK);
        g.fill(leftPos + CryoPumpMenu.CATALYST_X + 17, pipeY + 1, leftPos + RATE_X, pipeY + 2,
                working ? GolemGui.CYAN : GolemGui.BRASS);

        // Live output rate inset
        GolemGui.inset(g, leftPos + RATE_X, topPos + RATE_Y, RATE_W, RATE_H);

        // Catalyst frost charge bar
        int fx = leftPos + FROST_X, fy = topPos + FROST_Y;
        GolemGui.inset(g, fx, fy, FROST_W, FROST_H);
        int innerW = FROST_W - 2;
        int chargeMax = menu.catalystMax();
        double frac = chargeMax > 0 ? Math.clamp(menu.catalystCharge() / (double) chargeMax, 0.0, 1.0) : 0.0;
        int fillW = (int) Math.round(innerW * frac);
        if (fillW > 0) {
            g.fill(fx + 1, fy + 1, fx + 1 + fillW, fy + FROST_H - 1, FROST_COLOR);
            g.fill(fx + 1, fy + 1, fx + 1 + fillW, fy + 3, FROST_LIGHT);
        }
        for (int k = 1; k < 4; k++) {
            int mk = fx + 1 + innerW * k / 4;
            g.fill(mk, fy + FROST_H - 4, mk + 1, fy + FROST_H - 1, GolemGui.BRASS_DARK);
        }
    }

    @Override
    protected void renderOverlay(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // Subtle ghost snowball hint inside the catalyst slot when empty
        if (!menu.slots.isEmpty() && !menu.slots.get(0).hasItem()) {
            int sx = leftPos + CryoPumpMenu.CATALYST_X;
            int sy = topPos + CryoPumpMenu.CATALYST_Y;
            g.renderItem(HINT_SNOWBALL.get(), sx, sy);
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(sx, sy, sx + 16, sy + 16, 0xA8241A12);
            g.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);

        // Status line
        int status = menu.status();
        int statusColor = switch (status) {
            case CryoPumpBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case CryoPumpBlockEntity.STATUS_NO_JAR, CryoPumpBlockEntity.STATUS_REDSTONE -> GolemGui.COPPER;
            default -> GolemGui.RED;
        };
        Component statusText = Component.translatable("gui.golem_logix.cryo_pump.status." + status);
        fitted(g, statusText, STATUS_X + 4, STATUS_Y + 3, STATUS_W - 8, statusColor, false);

        // Live Source output rate
        int rate = menu.isWorking() ? menu.ratePerSecond() : 0;
        Component rateText = Component.translatable("gui.golem_logix.cryo_pump.source", rate);
        int rateColor = menu.isWorking() ? GolemGui.CYAN : 0xFF7A8888;
        int rw = font.width(rateText);
        if (rw <= RATE_W - 6) {
            g.drawString(font, rateText, RATE_X + (RATE_W - rw) / 2, RATE_Y + 5, rateColor, false);
        } else {
            fitted(g, rateText, RATE_X + 3, RATE_Y + 5, RATE_W - 6, rateColor, false);
        }

        // Frost catalyst charge readout centered over the frost bar
        Component chargeText = Component.translatable("gui.golem_logix.cryo_pump.catalyst",
                menu.catalystCharge(), menu.catalystMax());
        int cw = font.width(chargeText);
        int chargeColor = menu.catalystCharge() > 0 ? 0xFFF4FCFF : GolemGui.PARCHMENT;
        if (cw <= FROST_W - 8) {
            g.drawString(font, chargeText, FROST_X + (FROST_W - cw) / 2, FROST_Y + 3, chargeColor, true);
        } else {
            fitted(g, chargeText, FROST_X + 4, FROST_Y + 3, FROST_W - 8, chargeColor, true);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + TANK_X - 2 && mouseX < leftPos + TANK_X + TANK_W + 2
                && mouseY >= topPos + TANK_Y - 2 && mouseY < topPos + TANK_Y + TANK_H + 2) {
            g.renderTooltip(font, Component.translatable("gui.golem_logix.cryo_pump.water_tip",
                    menu.water(), menu.waterCapacity()), mouseX, mouseY);
            return;
        }
        boolean overFrostBar = mouseX >= leftPos + FROST_X && mouseX < leftPos + FROST_X + FROST_W
                && mouseY >= topPos + FROST_Y && mouseY < topPos + FROST_Y + FROST_H;
        boolean overEmptySlot = hoveredSlot != null && hoveredSlot.index == 0
                && !hoveredSlot.hasItem() && menu.getCarried().isEmpty();
        if (overFrostBar || overEmptySlot) {
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.golem_logix.cryo_pump.catalyst_tip",
                            menu.catalystCharge(), menu.catalystMax()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.cryo_pump.catalyst_values").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    private void fitted(GuiGraphics g, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        int w = font.width(text);
        if (w <= maxWidth) {
            g.drawString(font, text, x, y, color, shadow);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - s) * 4f, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, text, 0, 0, color, shadow);
        g.pose().popPose();
    }
}
