package com.golemlogix.client;

import com.golemlogix.menu.ConcentratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Cryo Schematic Concentrator window: the network's providers by category (the header is the machine's icon and name, the rows are the
 * provider's icon, its nine slots, and a brass Ping reticle button), a scroll bar and search by punch card results, gateway names, or machine categories.
 */
public class ConcentratorScreen extends ScrollSearchScreen<ConcentratorMenu> {
    private static final int PING_SIZE = 12;
    private static final Component LABEL_EMPTY = Component.translatable("gui.golem_logix.concentrator.empty");
    private static final Component LABEL_NOT_FOUND = Component.translatable("gui.golem_logix.catalog.not_found");
    private static final Component TIP_PING_CLICK = Component.translatable("gui.golem_logix.ping.tip_click").withStyle(ChatFormatting.DARK_GRAY);
    private static final Component TIP_PING_SHIFT = Component.translatable("gui.golem_logix.ping.tip_shift").withStyle(ChatFormatting.DARK_GRAY);

    public ConcentratorScreen(ConcentratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, ConcentratorMenu.IMAGE_WIDTH, ConcentratorMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        initSearchBox(ConcentratorMenu.GRID_X + 2, ConcentratorMenu.INFO_Y + 2, 158, "gui.golem_logix.concentrator.search");
    }

    @Override
    protected int visibleRows() {
        return ConcentratorMenu.ROWS;
    }

    @Override
    protected int maxRow() {
        return menu.maxRow();
    }

    @Override
    protected int totalRows() {
        return menu.totalRows();
    }

    @Override
    protected int scrollBarX() {
        return ConcentratorMenu.SCROLL_X;
    }

    @Override
    protected int gridY() {
        return ConcentratorMenu.GRID_Y;
    }

    @Override
    protected boolean isOverScrollArea(double mx, double my) {
        int gy = topPos + ConcentratorMenu.GRID_Y;
        return mx >= leftPos && mx < leftPos + imageWidth && my >= gy - 3 && my < gy + ConcentratorMenu.ROWS * 18 + 3;
    }

    private boolean isOverPing(int rowIdxOnScreen, double mx, double my) {
        int px = leftPos + ConcentratorMenu.PING_X;
        int py = topPos + ConcentratorMenu.GRID_Y + rowIdxOnScreen * 18 + 3;
        return mx >= px && mx < px + PING_SIZE && my >= py && my < py + PING_SIZE;
    }

    @Nullable
    private ConcentratorMenu.RowInfo hoveredRow(double mx, double my) {
        int gy = topPos + ConcentratorMenu.GRID_Y;
        int x0 = leftPos + ConcentratorMenu.ICON_X - 2;
        int x1 = leftPos + ConcentratorMenu.PING_X + PING_SIZE + 2;
        if (mx < x0 || mx >= x1 || my < gy || my >= gy + ConcentratorMenu.ROWS * 18) {
            return null;
        }
        int idx = menu.row() + (int) ((my - gy) / 18);
        List<ConcentratorMenu.RowInfo> rows = menu.clientRows();
        return idx >= 0 && idx < rows.size() ? rows.get(idx) : null;
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int gy = topPos + ConcentratorMenu.GRID_Y, h = ConcentratorMenu.ROWS * 18;
        int insetX = leftPos + ConcentratorMenu.ICON_X - 3;
        int insetW = (ConcentratorMenu.PING_X + PING_SIZE + 3) - (ConcentratorMenu.ICON_X - 3);
        GolemGui.inset(g, insetX, gy - 3, insetW, h + 4);
        drawScrollbar(g, menu.row());
        GolemGui.inset(g, leftPos + ConcentratorMenu.GRID_X - 1, topPos + ConcentratorMenu.INFO_Y, 9 * 18 + 2, 13);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        List<ConcentratorMenu.RowInfo> rows = menu.clientRows();
        int gx = leftPos + ConcentratorMenu.GRID_X, gy = topPos + ConcentratorMenu.GRID_Y;
        int rowRight = leftPos + ConcentratorMenu.PING_X + PING_SIZE + 1;
        for (int r = 0; r < ConcentratorMenu.ROWS; r++) {
            int idx = menu.row() + r;
            if (idx < 0 || idx >= rows.size()) {
                break;
            }
            ConcentratorMenu.RowInfo info = rows.get(idx);
            int y = gy + r * 18;
            if (info.header()) {
                // category header: a brass plate across the row, the machine's icon and its name
                int x0 = leftPos + ConcentratorMenu.ICON_X - 2;
                g.fill(x0, y + 1, rowRight, y + 17, GolemGui.BRASS_DARK);
                g.fill(x0, y + 1, rowRight, y + 2, GolemGui.BRASS);
                g.fill(x0, y + 16, rowRight, y + 17, GolemGui.WOOD_DARK);
                g.item(info.icon(), leftPos + ConcentratorMenu.ICON_X, y + 1);
                g.text(font, font.plainSubstrByWidth(info.title().getString(), rowRight - gx - 4), gx + 2, y + 5, GolemGui.PARCHMENT, false);
            } else {
                if (!info.icon().isEmpty()) {
                    int ix = leftPos + ConcentratorMenu.ICON_X;
                    if (!info.customName().isEmpty()) {
                        // Subtle golden brass nameplate frame + cyan corner pip around renamed gateway icon
                        g.fill(ix - 1, y + 1, ix + 17, y + 17, 0x40B8862B);
                        g.fill(ix - 1, y + 1, ix + 17, y + 2, GolemGui.BRASS_L);
                        g.fill(ix - 1, y + 1, ix + 2, y + 4, GolemGui.CYAN);
                    }
                    g.item(info.icon(), ix, y + 1);
                }
                // Subtle inline custom-name badge inside trailing empty slots (drawn under items)
                if (!info.customName().isEmpty() && info.count() > 0) {
                    int emptyTail = 0;
                    for (int c = info.count() - 1; c >= 0; c--) {
                        int slotIdx = r * ConcentratorMenu.COLS + c;
                        if (slotIdx < menu.slots.size() && !menu.slots.get(slotIdx).hasItem()) {
                            emptyTail++;
                        } else {
                            break;
                        }
                    }
                    if (emptyTail >= 2) {
                        int spanX = gx + (info.count() - emptyTail) * 18 + 3;
                        int spanW = emptyTail * 18 - 6;
                        String trimmed = font.plainSubstrByWidth(info.customName(), spanW);
                        int tw = font.width(trimmed);
                        g.text(font, trimmed, spanX + spanW - tw, y + 5, 0xA8E8D8B0, false);
                    }
                }
                if (info.targetPos() != null) {
                    int px = leftPos + ConcentratorMenu.PING_X;
                    int py = y + 3;
                    boolean over = isOverPing(r, mouseX, mouseY);
                    boolean pinged = WorldPingRenderer.isPinged(info.targetPos());
                    WorldPingRenderer.drawPingButton(g, px, py, PING_SIZE, over, pinged);
                }
            }
        }
        if (rows.isEmpty()) {
            int insetX = leftPos + ConcentratorMenu.ICON_X - 3;
            int insetW = (ConcentratorMenu.PING_X + PING_SIZE + 3) - (ConcentratorMenu.ICON_X - 3);
            int insetH = ConcentratorMenu.ROWS * 18 + 4;
            Component msg = search.getValue().isBlank() ? LABEL_EMPTY : LABEL_NOT_FOUND;
            var lines = font.split(msg, Math.max(40, insetW - 16));
            int totalH = lines.size() * 9;
            int startY = gy - 3 + (insetH - totalH) / 2;
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                g.text(font, line, insetX + (insetW - font.width(line)) / 2, startY + i * 9, GolemGui.PARCHMENT_DIM, false);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        ConcentratorMenu.RowInfo hovered = hoveredRow(mouseX, mouseY);
        if (hovered != null && !hovered.header() && !hovered.customName().isEmpty()) {
            String badge = "\u00AB" + hovered.customName() + "\u00BB";
            int maxBadgeW = 92;
            int bw = Math.min(maxBadgeW, font.width(badge));
            int bx = imageWidth - 10 - bw;
            GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, Math.max(40, bx - titleLabelX - 6), GolemGui.PARCHMENT, false);
            GolemGui.drawFitted(g, font, badge, bx, titleLabelY, bw, GolemGui.CYAN, false);
        } else {
            GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, imageWidth - titleLabelX - 8, GolemGui.PARCHMENT, false);
        }
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x(), my = event.y();
            List<ConcentratorMenu.RowInfo> rows = menu.clientRows();
            for (int r = 0; r < ConcentratorMenu.ROWS; r++) {
                int idx = menu.row() + r;
                if (idx < 0 || idx >= rows.size()) {
                    break;
                }
                ConcentratorMenu.RowInfo info = rows.get(idx);
                if (!info.header() && info.targetPos() != null && isOverPing(r, mx, my)) {
                    boolean keepOpen = Minecraft.getInstance().hasShiftDown();
                    WorldPingRenderer.pingBlock(info.targetPos(), info.pingLabel(), keepOpen);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (menu.getCarried().isEmpty()) {
            int ix = leftPos + ConcentratorMenu.ICON_X, gy = topPos + ConcentratorMenu.GRID_Y;
            List<ConcentratorMenu.RowInfo> rows = menu.clientRows();
            for (int r = 0; r < ConcentratorMenu.ROWS; r++) {
                int idx = menu.row() + r;
                if (idx < 0 || idx >= rows.size()) {
                    break;
                }
                ConcentratorMenu.RowInfo info = rows.get(idx);
                if (!info.header() && info.targetPos() != null && isOverPing(r, mouseX, mouseY)) {
                    BlockPos tp = info.targetPos();
                    g.setComponentTooltipForNextFrame(font, List.of(
                            Component.translatable("gui.golem_logix.ping.locate", info.pingLabel()).withStyle(ChatFormatting.AQUA),
                            Component.literal("[" + tp.getX() + ", " + tp.getY() + ", " + tp.getZ() + "]").withStyle(ChatFormatting.GRAY),
                            TIP_PING_CLICK,
                            TIP_PING_SHIFT
                    ), mouseX, mouseY);
                    return;
                }
            }
            if (mouseX >= ix - 1 && mouseX < ix + 17 && mouseY >= gy && mouseY < gy + ConcentratorMenu.ROWS * 18) {
                int idx = menu.row() + (mouseY - gy) / 18;
                if (idx >= 0 && idx < rows.size()) {
                    ConcentratorMenu.RowInfo info = rows.get(idx);
                    if (!info.icon().isEmpty()) {
                        if (!info.header() && !info.customName().isEmpty()) {
                            g.setComponentTooltipForNextFrame(font, List.of(
                                    Component.literal(info.customName()).withStyle(ChatFormatting.AQUA),
                                    info.title().copy().withStyle(ChatFormatting.GRAY)
                            ), mouseX, mouseY);
                        } else {
                            g.setTooltipForNextFrame(font, info.title(), mouseX, mouseY);
                        }
                        return;
                    }
                }
            }
        }
        super.extractTooltip(g, mouseX, mouseY);
    }
}
