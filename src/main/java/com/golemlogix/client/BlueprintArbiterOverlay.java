package com.golemlogix.client;

import com.golemlogix.system.RecipeConflicts;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Blueprint Arbiter UI overlay: a compact 14x13 brass split-arrow button shown only when 2+ recipes share the current
 * input layout, plus a floating brass popup strip supporting mouse-wheel scrolling and single LMB click selection.
 */
public final class BlueprintArbiterOverlay {
    public static final int BTN_W = BlueprintArbiterState.BTN_W, BTN_H = BlueprintArbiterState.BTN_H;

    private static final Component TITLE = Component.translatable("gui.golem_logix.arbiter.title");
    private static final Component SELECTED_LINE = Component.translatable("gui.golem_logix.arbiter.selected")
            .withStyle(ChatFormatting.AQUA);
    private static final Component PICK_LINE = Component.translatable("gui.golem_logix.arbiter.click_to_pick")
            .withStyle(ChatFormatting.GRAY);
    private static final Component BTN_HINT = Component.translatable("gui.golem_logix.arbiter.btn_hint")
            .withStyle(ChatFormatting.GRAY);
    private static final Component SHIFT_HINT = Component.translatable("gui.golem_logix.arbiter.shift_hint")
            .withStyle(ChatFormatting.GRAY);
    private static final Component PIN_HINT = Component.translatable("gui.golem_logix.arbiter.pin_hint")
            .withStyle(ChatFormatting.DARK_GRAY);

    private final Supplier<List<ItemStack>> optionsSupplier;
    private final Supplier<ItemStack> selectedSupplier;
    private final IntConsumer onSelect;
    private final IntConsumer onCycle;
    private final BlueprintArbiterState state;

    public BlueprintArbiterOverlay(Supplier<List<ItemStack>> optionsSupplier,
                                   Supplier<ItemStack> selectedSupplier,
                                   IntConsumer onSelect,
                                   IntConsumer onCycle,
                                   boolean popupAbove) {
        this.optionsSupplier = optionsSupplier;
        this.selectedSupplier = selectedSupplier;
        this.onSelect = onSelect;
        this.onCycle = onCycle;
        this.state = new BlueprintArbiterState(popupAbove);
    }

    public void place(int btnX, int btnY, int panelRight) {
        state.place(btnX, btnY, panelRight);
    }

    public List<ItemStack> activeOptions() {
        List<ItemStack> raw = optionsSupplier.get();
        int total = state.normalizeTotal(raw == null ? 0 : raw.size());
        return total >= 2 ? raw : List.of();
    }

    public boolean isVisible() {
        return !activeOptions().isEmpty();
    }

    public boolean isPopupOpen() {
        return isVisible() && state.isOpen();
    }

    public boolean overButton(double mx, double my) {
        return isVisible() && state.overButton(mx, my);
    }

    @Nullable
    public Rect2i popupBounds() {
        List<ItemStack> opts = activeOptions();
        if (opts.isEmpty() || !state.isOpen()) {
            return null;
        }
        int total = opts.size();
        return new Rect2i(state.popupX(total), state.popupY(total),
                BlueprintArbiterState.popupWidth(total), BlueprintArbiterState.popupHeight(total));
    }

    public boolean blocksMouse(double mx, double my) {
        List<ItemStack> raw = optionsSupplier.get();
        return state.blocksMouse(raw == null ? 0 : raw.size(), mx, my);
    }

    public static Component slotConflictHint(int selectedIndex, int count) {
        int humanIdx = selectedIndex >= 0 ? (selectedIndex + 1) : 1;
        return Component.translatable("gui.golem_logix.arbiter.slot_hint", humanIdx, count)
                .withStyle(ChatFormatting.AQUA);
    }

    public void renderButton(GuiGraphics g, int mouseX, int mouseY) {
        List<ItemStack> opts = activeOptions();
        if (opts.isEmpty()) {
            return;
        }
        int btnX = state.btnX(), btnY = state.btnY();
        int selIdx = RecipeConflicts.indexOfChoice(opts, selectedSupplier.get());
        boolean hover = state.overButton(mouseX, mouseY);
        boolean lit = state.isOpen() || selIdx > 0;
        int edge = (hover || lit) ? GolemGui.CYAN : GolemGui.BRASS;
        int fill = state.isOpen() ? 0xFF1B4A48 : hover ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;

        g.fill(btnX, btnY, btnX + BTN_W, btnY + BTN_H, GolemGui.WOOD_DARK);
        g.fill(btnX + 1, btnY + 1, btnX + BTN_W - 1, btnY + BTN_H - 1, edge);
        g.fill(btnX + 2, btnY + 2, btnX + BTN_W - 2, btnY + BTN_H - 2, fill);

        int ic = (hover || lit) ? GolemGui.CYAN : GolemGui.BRASS_L;
        int ox = btnX + 3, oy = btnY + 3;
        g.fill(ox, oy + 3, ox + 3, oy + 4, ic);
        g.fill(ox + 3, oy + 1, ox + 4, oy + 6, ic);
        g.fill(ox + 4, oy + 1, ox + 7, oy + 2, ic);
        g.fill(ox + 4, oy + 5, ox + 7, oy + 6, ic);
        g.fill(ox + 6, oy, ox + 7, oy + 3, ic);
        g.fill(ox + 7, oy + 1, ox + 8, oy + 2, ic);
        g.fill(ox + 6, oy + 4, ox + 7, oy + 7, ic);
        g.fill(ox + 7, oy + 5, ox + 8, oy + 6, ic);

        if (state.isPinned()) {
            g.fill(btnX + BTN_W - 3, btnY + 2, btnX + BTN_W - 2, btnY + 3, GolemGui.CYAN_CORE);
        }
    }

    public void renderPopupAndTooltips(GuiGraphics g, Font font, int mouseX, int mouseY, boolean carriedEmpty) {
        List<ItemStack> opts = activeOptions();
        if (opts.isEmpty()) {
            return;
        }
        int total = opts.size();
        int selIdx = RecipeConflicts.indexOfChoice(opts, selectedSupplier.get());

        if (!state.isOpen()) {
            if (carriedEmpty && state.overButton(mouseX, mouseY)) {
                GolemGui.tooltip(g, font, List.of(
                        TITLE.copy().withStyle(ChatFormatting.GOLD),
                        Component.translatable("gui.golem_logix.arbiter.count", total).withStyle(ChatFormatting.AQUA),
                        BTN_HINT,
                        SHIFT_HINT,
                        PIN_HINT
                ), mouseX, mouseY);
            }
            return;
        }

        int px = state.popupX(total);
        int py = state.popupY(total);
        int pw = BlueprintArbiterState.popupWidth(total);
        int ph = BlueprintArbiterState.popupHeight(total);
        int pad = BlueprintArbiterState.PAD;
        int cell = BlueprintArbiterState.CELL;
        int navW = BlueprintArbiterState.NAV_W;
        int visible = BlueprintArbiterState.VISIBLE;
        int scroll = state.scroll();

        int hoveredOpt = -1;
        // Draw popup chrome at z=310 (above underlying z=150..300 container items & slot badges, below z=400+ tooltips)
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        try {
            g.fill(px + 2, py + 2, px + pw + 2, py + ph + 2, 0xA0080503);
            GolemGui.panel(g, px, py, pw, ph);

            String counter = (selIdx >= 0 ? (selIdx + 1) : 1) + "/" + total;
            int counterW = font.width(counter);
            GolemGui.drawFitted(g, font, TITLE, px + 9, py + 4, pw - 18 - counterW - 4, GolemGui.PARCHMENT, false);
            g.drawString(font, counter, px + pw - 9 - counterW, py + 4, GolemGui.CYAN, false);

            boolean scrollable = total > visible;
            int vis = Math.min(visible, total);
            int stripY = state.stripY(total);
            int cellsX = state.cellsX(total);

            if (scrollable) {
                drawNavButton(g, font, px + pad, stripY, navW, cell, "<", scroll > 0, mouseX, mouseY);
                drawNavButton(g, font, cellsX + vis * cell + 2, stripY, navW, cell, ">", scroll + visible < total, mouseX, mouseY);
            } else if (cellsX - (px + pad) >= 8) {
                int midY = stripY + cell / 2;
                int leftEnd = cellsX - 3;
                int rightStart = cellsX + vis * cell + 3;
                g.fill(px + pad + 2, midY - 1, leftEnd, midY, GolemGui.BRASS_DARK);
                g.fill(px + pad + 2, midY, leftEnd, midY + 1, GolemGui.WOOD_DARK);
                g.fill(leftEnd - 2, midY - 1, leftEnd, midY + 1, GolemGui.CYAN_DARK);
                g.fill(rightStart, midY - 1, px + pw - pad - 2, midY, GolemGui.BRASS_DARK);
                g.fill(rightStart, midY, px + pw - pad - 2, midY + 1, GolemGui.WOOD_DARK);
                g.fill(rightStart, midY - 1, rightStart + 2, midY + 1, GolemGui.CYAN_DARK);
            }

            for (int i = 0; i < vis; i++) {
                int optIdx = scroll + i;
                if (optIdx >= total) {
                    break;
                }
                int cx = cellsX + i * cell;
                GolemGui.slot(g, cx, stripY);
                boolean isSel = optIdx == selIdx;
                boolean cellHover = mouseX >= cx && mouseX < cx + cell && mouseY >= stripY && mouseY < stripY + cell;
                if (cellHover) {
                    hoveredOpt = optIdx;
                }
                if (isSel) {
                    g.fill(cx, stripY, cx + cell, stripY + cell, GolemGui.CYAN);
                    g.fill(cx + 1, stripY + 1, cx + cell - 1, stripY + cell - 1, 0xFF1B4A48);
                } else if (cellHover) {
                    g.fill(cx + 1, stripY + 1, cx + cell - 1, stripY + cell - 1, 0x44F2D070);
                }
                ItemStack opt = opts.get(optIdx);
                // Pose z = 310 - 145 = 165 -> renderItem at 315, renderItemDecorations at 365 (strictly < 400 tooltip Z)
                g.pose().pushPose();
                g.pose().translate(0, 0, -145);
                g.renderItem(opt, cx + 1, stripY + 1);
                if (opt.getCount() > 1) {
                    g.renderItemDecorations(font, opt, cx + 1, stripY + 1);
                }
                g.pose().popPose();
            }

            if (scrollable) {
                int barX = cellsX;
                int barY = stripY + cell + 2;
                int barW = vis * cell;
                int barH = 5;
                GolemGui.inset(g, barX, barY, barW, barH);
                int innerW = barW - 2;
                int thumbW = Math.max(12, innerW * visible / total);
                int thumbX = barX + 1 + (innerW - thumbW) * scroll / (total - visible);
                g.fill(thumbX, barY + 1, thumbX + thumbW, barY + barH - 1, GolemGui.BRASS);
                g.fill(thumbX, barY + 1, thumbX + thumbW, barY + 2, GolemGui.BRASS_L);
            }
        } finally {
            g.pose().popPose();
        }

        if (carriedEmpty && hoveredOpt >= 0) {
            Minecraft mc = Minecraft.getInstance();
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(mc, opts.get(hoveredOpt)));
            lines.add(hoveredOpt == selIdx ? SELECTED_LINE : PICK_LINE);
            List<FormattedCharSequence> wrapped = GolemGui.wrapTooltipLines(font, lines);
            int maxW = 0;
            for (FormattedCharSequence seq : wrapped) {
                maxW = Math.max(maxW, font.width(seq));
            }
            int guiW = mc.getWindow().getGuiScaledWidth();
            int tipX, tipY;
            if (px + pw - 6 + 16 + maxW <= guiW) {
                tipX = px + pw - 6;
                tipY = py + 14;
            } else if (px - 10 - maxW >= 4) {
                tipX = px - 18 - maxW;
                tipY = py + 14;
            } else {
                int boxH = wrapped.size() * 10 + 8;
                tipX = Math.max(4, px - 8);
                tipY = py - boxH - 4 >= 4 ? (py - boxH + 6) : (py + ph + 16);
            }
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            try {
                g.renderTooltip(font, wrapped, tipX, tipY);
            } finally {
                g.pose().popPose();
            }
        }
    }

    private static void drawNavButton(GuiGraphics g, Font font, int x, int y, int w, int h,
                                      String label, boolean enabled, int mouseX, int mouseY) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int edge = !enabled ? GolemGui.BRASS_DARK : hover ? GolemGui.CYAN : GolemGui.BRASS;
        int fill = !enabled ? GolemGui.WOOD_DISABLED : hover ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;
        g.fill(x, y, x + w, y + h, GolemGui.WOOD_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, edge);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
        g.drawCenteredString(font, label, x + w / 2, y + 5, !enabled ? 0xFF6B5C4A : hover ? GolemGui.CYAN : GolemGui.PARCHMENT);
    }

    public boolean mouseClicked(double mx, double my, int button) {
        List<ItemStack> opts = optionsSupplier.get();
        int count = opts == null ? 0 : opts.size();
        return state.mouseClicked(count,
                () -> opts == null ? -1 : RecipeConflicts.indexOfChoice(opts, selectedSupplier.get()),
                mx, my, button, onSelect, BlueprintArbiterOverlay::playClick);
    }

    public boolean mouseDragged(double mx) {
        List<ItemStack> opts = optionsSupplier.get();
        return state.mouseDragged(opts == null ? 0 : opts.size(), mx);
    }

    public void mouseReleased() {
        state.mouseReleased();
    }

    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        double delta = scrollY != 0 ? scrollY : scrollX;
        if (delta == 0) {
            return false;
        }
        List<ItemStack> opts = optionsSupplier.get();
        return state.mouseScrolled(opts == null ? 0 : opts.size(), mx, my, delta, dir -> {
            onCycle.accept(dir);
            playCycleTick();
        });
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public static void playCycleTick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.25F, 0.25F));
    }
}
