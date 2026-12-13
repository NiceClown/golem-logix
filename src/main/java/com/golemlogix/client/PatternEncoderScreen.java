package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.data.PatternData;
import com.golemlogix.menu.PatternEncoderMenu;
import com.golemlogix.system.ItemKey;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

public class PatternEncoderScreen extends GolemScreen<PatternEncoderMenu> {
    public static final int ARROW_X = 90, ARROW_Y = 38, ARROW_W = 22, ARROW_H = 12;

    private static final int PICKER_X = 138, PICKER_Y = 17, PICKER_COLS = 2, PICKER_ROWS = 4;
    private static final int PICKER_CELL = 16, PICKER_PAGE_SIZE = PICKER_COLS * PICKER_ROWS;
    private static final int PICKER_NAV_Y = PICKER_Y + PICKER_ROWS * PICKER_CELL + 3;

    private static final Supplier<ItemStack> ICON_CRAFTING = Suppliers.memoize(() -> new ItemStack(Items.CRAFTING_TABLE));
    private static final Supplier<ItemStack> ICON_PROCESSING = Suppliers.memoize(() -> new ItemStack(Items.FURNACE));
    private static final Supplier<ItemStack> ICON_STONECUTTING = Suppliers.memoize(() -> new ItemStack(Items.STONECUTTER));
    private static final Supplier<ItemStack> ICON_SMITHING = Suppliers.memoize(() -> new ItemStack(Items.SMITHING_TABLE));
    private static final Supplier<ItemStack> HINT_TEMPLATE = Suppliers.memoize(() -> new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
    private static final Supplier<ItemStack> HINT_BASE = Suppliers.memoize(() -> new ItemStack(Items.DIAMOND_CHESTPLATE));
    private static final Supplier<ItemStack> HINT_ADDITION = Suppliers.memoize(() -> new ItemStack(Items.NETHERITE_INGOT));

    private int stonecutPage = 0;
    private GolemButton multiply2Button;
    private GolemButton divide2Button;
    private final BlueprintArbiterOverlay arbiter;

    public PatternEncoderScreen(PatternEncoderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, PatternEncoderMenu.IMAGE_HEIGHT);
        this.arbiter = new BlueprintArbiterOverlay(
                menu::conflictOptions,
                () -> menu.getContainer().getItem(PatternEncoderMenu.OUT_START),
                idx -> menuButton(PatternEncoderMenu.BUTTON_SELECT_CONFLICT_BASE + idx),
                dir -> menuButton(dir > 0 ? PatternEncoderMenu.BUTTON_CYCLE_CONFLICT_NEXT
                        : PatternEncoderMenu.BUTTON_CYCLE_CONFLICT_PREV),
                true);
    }

    @Override
    protected void init() {
        super.init();
        addModeButton(28, PatternData.Mode.CRAFTING, ICON_CRAFTING,
                "gui.golem_logix.encoder.mode_crafting", "gui.golem_logix.encoder.mode_crafting_tooltip",
                PatternEncoderMenu.BUTTON_MODE_CRAFTING);
        addModeButton(43, PatternData.Mode.PROCESSING, ICON_PROCESSING,
                "gui.golem_logix.encoder.mode_processing", "gui.golem_logix.encoder.mode_processing_tooltip",
                PatternEncoderMenu.BUTTON_MODE_PROCESSING);
        addModeButton(58, PatternData.Mode.STONECUTTING, ICON_STONECUTTING,
                "gui.golem_logix.encoder.mode_stonecutting", "gui.golem_logix.encoder.mode_stonecutting_tooltip",
                PatternEncoderMenu.BUTTON_MODE_STONECUTTING);
        addModeButton(73, PatternData.Mode.SMITHING, ICON_SMITHING,
                "gui.golem_logix.encoder.mode_smithing", "gui.golem_logix.encoder.mode_smithing_tooltip",
                PatternEncoderMenu.BUTTON_MODE_SMITHING);
        // fuzzy mode: lit while on
        addRenderableWidget(new GolemButton(leftPos + 88, topPos + 70, 26, 13,
                () -> Component.literal("≈"),
                () -> Component.translatable("gui.golem_logix.encoder.fuzzy_tooltip"), menu::isFuzzy,
                b -> menuButton(PatternEncoderMenu.BUTTON_FUZZY)));
        addRenderableWidget(new GolemButton(leftPos + 56, topPos + 84, 54, 18,
                () -> Component.translatable("gui.golem_logix.encoder.encode"),
                () -> Component.translatable("gui.golem_logix.encoder.encode_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_ENCODE)));
        addRenderableWidget(new GolemButton(leftPos + 28, topPos + 105, 52, 13,
                () -> Component.translatable("gui.golem_logix.encoder.clear"),
                () -> Component.translatable("gui.golem_logix.encoder.clear_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_CLEAR)));
        addRenderableWidget(new GolemButton(leftPos + 84, topPos + 105, 52, 13,
                () -> Component.translatable("gui.golem_logix.encoder.load"),
                () -> Component.translatable("gui.golem_logix.encoder.load_tooltip"), () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_LOAD)));
        multiply2Button = addRenderableWidget(new GolemButton(leftPos + 141, topPos + 26, 26, 15,
                () -> Component.literal("x2"),
                () -> Component.translatable(menu.canMultiply2()
                        ? "gui.golem_logix.encoder.multiply2_tooltip"
                        : "gui.golem_logix.encoder.multiply2_disabled"),
                () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_MULTIPLY_2)));
        divide2Button = addRenderableWidget(new GolemButton(leftPos + 141, topPos + 45, 26, 15,
                () -> Component.literal("/2"),
                () -> Component.translatable(menu.canDivide2()
                        ? "gui.golem_logix.encoder.divide2_tooltip"
                        : "gui.golem_logix.encoder.divide2_disabled"),
                () -> false,
                b -> menuButton(PatternEncoderMenu.BUTTON_DIVIDE_2)));
        updateBatchButtons();
        arbiter.place(leftPos + 99, topPos + 19, Math.min(width - 4, leftPos + imageWidth + 24));
    }

    private void updateBatchButtons() {
        boolean processing = menu.isProcessingMode();
        if (multiply2Button != null) {
            multiply2Button.visible = processing;
            multiply2Button.active = processing && menu.canMultiply2();
        }
        if (divide2Button != null) {
            divide2Button.visible = processing;
            divide2Button.active = processing && menu.canDivide2();
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateBatchButtons();
        arbiter.place(leftPos + 99, topPos + 19, Math.min(width - 4, leftPos + imageWidth + 24));
    }

    @Override
    public List<net.minecraft.client.renderer.Rect2i> extraAreas() {
        List<net.minecraft.client.renderer.Rect2i> base = super.extraAreas();
        net.minecraft.client.renderer.Rect2i pop = arbiter.popupBounds();
        if (pop == null) {
            return base;
        }
        List<net.minecraft.client.renderer.Rect2i> out = new java.util.ArrayList<>(base.size() + 1);
        out.addAll(base);
        out.add(pop);
        return out;
    }

    private void addModeButton(int x, PatternData.Mode target, Supplier<ItemStack> icon,
                               String nameKey, String tipKey, int buttonId) {
        addRenderableWidget(new ModeButton(leftPos + x, topPos + 70, 14, 13, icon,
                () -> Component.translatable(nameKey),
                () -> Component.translatable(nameKey).withStyle(ChatFormatting.GOLD)
                        .append("\n").append(Component.translatable(tipKey).withStyle(ChatFormatting.GRAY)),
                () -> menu.mode() == target,
                b -> menuButton(buttonId)));
    }

    private static final class ModeButton extends GolemButton {
        private final Supplier<ItemStack> icon;
        private final Supplier<Component> tip;
        private final Supplier<Boolean> selected;
        private Component lastTip;

        ModeButton(int x, int y, int w, int h, Supplier<ItemStack> icon, Supplier<Component> label,
                   Supplier<Component> tip, Supplier<Boolean> selected, OnPress onPress) {
            super(x, y, w, h, label, tip, selected, onPress);
            this.icon = icon;
            this.tip = tip;
            this.selected = selected;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            boolean hover = GolemGui.isHighlightedHover(this) && active;
            if (hover && tip != null) {
                Component t = tip.get();
                if (t != null && !t.equals(lastTip)) {
                    lastTip = t;
                    setTooltip(Tooltip.create(t));
                }
            }
            boolean lit = selected.get() && active;
            int edge = !active ? GolemGui.BRASS_DARK : (hover || lit) ? GolemGui.CYAN : GolemGui.BRASS;
            int fill = !active ? GolemGui.WOOD_DISABLED : lit ? 0xFF1B4A48 : hover ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;
            g.fill(getX(), getY(), getX() + width, getY() + height, GolemGui.WOOD_DARK);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, edge);
            g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, fill);
            if (lit) {
                g.fill(getX() + 2, getY() + height - 3, getX() + width - 2, getY() + height - 2, GolemGui.CYAN);
            }
            g.pose().pushMatrix();
            g.pose().translate(getX() + 2.5f, getY() + 2f);
            g.pose().scale(0.5625f, 0.5625f);
            g.item(icon.get(), 0, 0);
            g.pose().popMatrix();
        }
    }

    private int clampPage(int total) {
        int pages = Math.max(1, (total + PICKER_PAGE_SIZE - 1) / PICKER_PAGE_SIZE);
        if (stonecutPage >= pages) {
            stonecutPage = pages - 1;
        }
        if (stonecutPage < 0) {
            stonecutPage = 0;
        }
        return pages;
    }

    private static void drawGrate(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xE0120B07);
        for (int k = 2; k < 16; k += 5) {
            g.fill(x + k, y + 1, x + k + 1, y + 15, GolemGui.WOOD_LIGHT);
        }
        g.fill(x + 1, y + 7, x + 15, y + 8, GolemGui.SLOT_EDGE_LIGHT);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        updateBatchButtons();
        GolemGui.craftingArrow(g, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_W, ARROW_H, 1.0);
        for (int i = 0; i < PatternEncoderMenu.OUT_START + 3; i++) {
            if (!menu.isSlotActiveInMode(i)) {
                Slot s = menu.slots.get(i);
                drawGrate(g, leftPos + s.x, topPos + s.y);
            }
        }
        if (menu.mode() == PatternData.Mode.SMITHING) {
            drawSlotHint(g, PatternEncoderMenu.SMITH_TEMPLATE, HINT_TEMPLATE.get());
            drawSlotHint(g, PatternEncoderMenu.SMITH_BASE, HINT_BASE.get());
            drawSlotHint(g, PatternEncoderMenu.SMITH_ADDITION, HINT_ADDITION.get());
        }
        if (menu.mode() == PatternData.Mode.STONECUTTING) {
            renderStonecutPicker(g, mouseX, mouseY);
        }
        arbiter.renderButton(g, mouseX, mouseY);
    }

    private void drawSlotHint(GuiGraphicsExtractor g, int slotId, ItemStack hint) {
        Slot s = menu.slots.get(slotId);
        if (!s.hasItem()) {
            int x = leftPos + s.x, y = topPos + s.y;
            g.item(hint, x, y);
            g.fill(x, y, x + 16, y + 16, 0xB8241A12);
        }
    }

    private void renderStonecutPicker(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<ItemStack> opts = menu.stonecutOptions();
        if (opts.isEmpty()) {
            stonecutPage = 0;
            return;
        }
        int pages = clampPage(opts.size());
        int px = leftPos + PICKER_X, py = topPos + PICKER_Y;
        int pw = PICKER_COLS * PICKER_CELL + 2, ph = PICKER_ROWS * PICKER_CELL + 2;
        g.fill(px, py, px + pw, py + ph, GolemGui.WOOD_DARK);
        g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, GolemGui.SLOT_BG);

        ItemStack selected = menu.getContainer().getItem(PatternEncoderMenu.OUT_START);
        ItemKey selectedKey = selected.isEmpty() ? null : ItemKey.of(selected);
        int start = stonecutPage * PICKER_PAGE_SIZE;
        for (int i = 0; i < PICKER_PAGE_SIZE && start + i < opts.size(); i++) {
            int cx = px + 1 + (i % PICKER_COLS) * PICKER_CELL;
            int cy = py + 1 + (i / PICKER_COLS) * PICKER_CELL;
            ItemStack opt = opts.get(start + i);
            boolean isSel = selectedKey != null && selectedKey.equals(ItemKey.of(opt));
            boolean hover = mouseX >= cx && mouseX < cx + PICKER_CELL && mouseY >= cy && mouseY < cy + PICKER_CELL;
            if (isSel) {
                g.fill(cx, cy, cx + PICKER_CELL, cy + PICKER_CELL, GolemGui.CYAN);
                g.fill(cx + 1, cy + 1, cx + PICKER_CELL - 1, cy + PICKER_CELL - 1, 0xFF1B4A48);
            } else if (hover) {
                g.fill(cx, cy, cx + PICKER_CELL, cy + PICKER_CELL, 0x60FFFFFF);
            }
            g.item(opt, cx, cy);
            if (opt.getCount() > 1) {
                g.itemDecorations(font, opt, cx, cy);
            }
        }
        if (pages > 1) {
            int ny = topPos + PICKER_NAV_Y;
            drawMiniNav(g, px, ny, 16, 11, "<", stonecutPage > 0, mouseX, mouseY);
            drawMiniNav(g, px + 18, ny, 16, 11, ">", stonecutPage + 1 < pages, mouseX, mouseY);
        }
    }

    private void drawMiniNav(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean enabled,
                             int mouseX, int mouseY) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int edge = !enabled ? GolemGui.BRASS_DARK : hover ? GolemGui.CYAN : GolemGui.BRASS;
        int fill = !enabled ? GolemGui.WOOD_DISABLED : hover ? GolemGui.WOOD_LIGHT : GolemGui.WOOD;
        g.fill(x, y, x + w, y + h, GolemGui.WOOD_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, edge);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
        g.centeredText(font, label, x + w / 2, y + 2, !enabled ? 0xFF6B5C4A : hover ? GolemGui.CYAN : GolemGui.PARCHMENT);
    }

    private int pickerIndexAt(double mouseX, double mouseY, List<ItemStack> opts) {
        int px = leftPos + PICKER_X + 1, py = topPos + PICKER_Y + 1;
        int rx = (int) mouseX - px, ry = (int) mouseY - py;
        if (rx < 0 || ry < 0 || rx >= PICKER_COLS * PICKER_CELL || ry >= PICKER_ROWS * PICKER_CELL) {
            return -1;
        }
        int idx = stonecutPage * PICKER_PAGE_SIZE + (ry / PICKER_CELL) * PICKER_COLS + (rx / PICKER_CELL);
        return idx < opts.size() ? idx : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (arbiter.mouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        if (event.button() == 0 && menu.mode() == PatternData.Mode.STONECUTTING) {
            List<ItemStack> opts = menu.stonecutOptions();
            if (!opts.isEmpty()) {
                int pages = clampPage(opts.size());
                int idx = pickerIndexAt(event.x(), event.y(), opts);
                if (idx >= 0) {
                    menuButton(PatternEncoderMenu.BUTTON_SELECT_STONECUT_BASE + idx);
                    return true;
                }
                if (pages > 1) {
                    int px = leftPos + PICKER_X, ny = topPos + PICKER_NAV_Y;
                    if (event.y() >= ny && event.y() < ny + 11) {
                        if (event.x() >= px && event.x() < px + 16 && stonecutPage > 0) {
                            stonecutPage--;
                            return true;
                        }
                        if (event.x() >= px + 18 && event.x() < px + 34 && stonecutPage + 1 < pages) {
                            stonecutPage++;
                            return true;
                        }
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (arbiter.mouseDragged(event.x())) {
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        arbiter.mouseReleased();
        return super.mouseReleased(event);
    }

    boolean consumeArbiterMouseClickPre(double mouseX, double mouseY, int button) {
        return arbiter.mouseClicked(mouseX, mouseY, button);
    }

    boolean consumeArbiterMouseDragPre(double mouseX, double mouseY) {
        return arbiter.mouseDragged(mouseX) || arbiter.blocksMouse(mouseX, mouseY);
    }

    boolean consumeModScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (arbiter.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        double shiftDelta = scrollY != 0 ? scrollY : scrollX;
        if (shiftDelta != 0 && net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
            Slot outSlot = menu.getSlot(PatternEncoderMenu.OUT_START);
            if (mouseX >= leftPos + outSlot.x - 1 && mouseX < leftPos + outSlot.x + 17
                    && mouseY >= topPos + outSlot.y - 1 && mouseY < topPos + outSlot.y + 17) {
                int count = menu.mode() == PatternData.Mode.STONECUTTING
                        ? menu.stonecutOptions().size() : menu.conflictOptions().size();
                if (count > 1) {
                    menuButton(shiftDelta < 0 ? PatternEncoderMenu.BUTTON_CYCLE_CONFLICT_NEXT
                            : PatternEncoderMenu.BUTTON_CYCLE_CONFLICT_PREV);
                    BlueprintArbiterOverlay.playCycleTick();
                    return true;
                }
            }
        }
        if (scrollY != 0 && menu.mode() == PatternData.Mode.STONECUTTING) {
            List<ItemStack> opts = menu.stonecutOptions();
            if (opts.size() > PICKER_PAGE_SIZE) {
                int px = leftPos + PICKER_X, py = topPos + PICKER_Y;
                if (mouseX >= px && mouseX < px + PICKER_COLS * PICKER_CELL + 2
                        && mouseY >= py && mouseY < py + PICKER_ROWS * PICKER_CELL + 16) {
                    int pages = clampPage(opts.size());
                    stonecutPage = Math.clamp(stonecutPage + (scrollY < 0 ? 1 : -1), 0, pages - 1);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return consumeModScroll(mouseX, mouseY, scrollX, scrollY)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (!arbiter.isPopupOpen() && hoveredSlot != null && hoveredSlot.index == PatternEncoderMenu.OUT_START
                && hoveredSlot.getItem() == stack) {
            List<ItemStack> opts = menu.conflictOptions();
            if (opts.size() > 1) {
                int selIdx = com.golemlogix.system.RecipeConflicts.indexOfChoice(opts, stack);
                lines = new java.util.ArrayList<>(lines);
                lines.add(BlueprintArbiterOverlay.slotConflictHint(selIdx, opts.size()));
            }
        }
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        boolean masked = arbiter.blocksMouse(mouseX, mouseY);
        super.extractRenderState(g, masked ? -1000 : mouseX, masked ? -1000 : mouseY, partialTick);
        arbiter.renderPopupAndTooltips(g, font, mouseX, mouseY, menu.getCarried().isEmpty());
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (arbiter.blocksMouse(mouseX, mouseY) || arbiter.overButton(mouseX, mouseY)) {
            return;
        }
        if (menu.getCarried().isEmpty()) {
            if (menu.mode() == PatternData.Mode.STONECUTTING) {
                List<ItemStack> opts = menu.stonecutOptions();
                if (!opts.isEmpty()) {
                    clampPage(opts.size());
                    int idx = pickerIndexAt(mouseX, mouseY, opts);
                    if (idx >= 0) {
                        g.setTooltipForNextFrame(font, opts.get(idx), mouseX, mouseY);
                        return;
                    }
                }
            }
            if (!menu.isProcessingMode()
                    && mouseX >= leftPos + 117 && mouseX < leftPos + 135
                    && mouseY >= topPos + 35 && mouseY < topPos + 71) {
                GolemGui.tooltip(g, font, Component.translatable("gui.golem_logix.encoder.crafting_out_disabled")
                        .withStyle(ChatFormatting.GRAY), mouseX, mouseY);
                return;
            }
            if (menu.mode() == PatternData.Mode.SMITHING && hoveredSlot != null && !hoveredSlot.hasItem()) {
                String key = switch (hoveredSlot.index) {
                    case PatternEncoderMenu.SMITH_TEMPLATE -> "gui.golem_logix.encoder.smithing_template";
                    case PatternEncoderMenu.SMITH_BASE -> "gui.golem_logix.encoder.smithing_base";
                    case PatternEncoderMenu.SMITH_ADDITION -> "gui.golem_logix.encoder.smithing_addition";
                    default -> null;
                };
                if (key != null) {
                    GolemGui.tooltip(g, font, Component.translatable(key).withStyle(ChatFormatting.GRAY), mouseX, mouseY);
                    return;
                }
            }
        }
        super.extractTooltip(g, mouseX, mouseY);
    }

    /** A middle-click on a processing pattern cell (nine inputs, three outputs) opens its window: count or mB, and tag. */
    @Override
    protected int filterSlots() {
        return menu.isProcessingMode() ? PatternEncoderMenu.OUT_START + 3 : -1;
    }

    @Override
    protected FilterSlotScreen slotWindow(com.golemlogix.menu.GolemMenu gm, int slot) {
        return FilterSlotScreen.count(this, gm, slot);
    }
}
