package com.golemlogix.client;

import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.BusMenu;
import com.golemlogix.menu.GolemMenu;
import com.golemlogix.menu.StockManometerMenu;
import com.golemlogix.menu.StockRequesterMenu;
import com.golemlogix.network.FilterSlotPayload;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.Transfers;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Settings window for one filter slot (bus, requester, manometer, or encoder), opened by a middle-click on the slot:
 * the item; with a Fuzzy Card a list of matching tags; clearing the slot; and optionally a keep/count amount typed or
 * picked via step and preset buttons (for fluids in mB or buckets "16B"). Enter applies, Esc goes back.
 */
public class FilterSlotScreen extends Screen {
    private static final int W = 176;
    private static final Component LABEL_COUNT_WHAT = Component.translatable("gui.golem_logix.encoder.count_what");
    private static final Component LABEL_KEEP_WHAT = Component.translatable("gui.golem_logix.bus.keep_what");
    private static final Component LABEL_SLOT_WHAT = Component.translatable("gui.golem_logix.bus.slot_what");
    private static final Component LABEL_COUNT = Component.translatable("gui.golem_logix.encoder.count");
    private static final Component LABEL_KEEP = Component.translatable("gui.golem_logix.bus.keep");
    private static final Component INFO_COUNT = Component.translatable("gui.golem_logix.encoder.count_info");
    private static final Component INFO_KEEP_NONE = Component.translatable("gui.golem_logix.bus.keep_info_none");
    private static final Component KEEP_NONE_BTN = Component.translatable("gui.golem_logix.bus.keep_none");
    private static final Component TOGGLE_MODE_TIP = Component.translatable("gui.golem_logix.interface.toggle_mode");

    private final Screen parent;
    private final GolemMenu menu;
    private final int slot;
    private final boolean keep;
    /** The Pattern Encoder's cells: the amount is the ghost's own count (a fluid's mB), not a keep amount. */
    private boolean count;
    private EditBox amount;
    private int left, top, h;
    private boolean fluid;
    private boolean initialized;
    private int syncedAmount;
    /** The fuzzy tag list (with a Fuzzy Card), kept over a resize so its scroll stays. */
    private TagPicker picker;

    public FilterSlotScreen(Screen parent, GolemMenu menu, int slot, boolean keep) {
        super(Component.translatable("gui.golem_logix.bus.slot_title", slot + 1));
        this.parent = parent;
        this.menu = menu;
        this.slot = slot;
        this.keep = keep;
    }

    /** The encoder's slot window: the number of items (or mB) of a pattern cell. */
    public static FilterSlotScreen count(Screen parent, GolemMenu menu, int slot) {
        FilterSlotScreen s = new FilterSlotScreen(parent, menu, slot, true);
        s.count = true;
        return s;
    }

    private ItemStack filter() {
        return menu.getSlot(slot).getItem();
    }

    /** Buses support switching filled fluid containers between Fluid mode and Item mode; other menus use FluidGhostItem exclusively. */
    private boolean isFluid(ItemStack f) {
        return menu instanceof BusMenu ? BusMenu.isFluidFilter(f) : FluidGhostItem.is(f);
    }

    private int currentAmount(ItemStack f) {
        if (count) {
            return FluidGhostItem.is(f) ? FluidGhostItem.amount(f) : f.getCount();
        }
        if (menu instanceof StockManometerMenu mano) {
            return mano.getThreshold();
        }
        return BusMenu.keep(f);
    }

    private boolean fuzzy() {
        return menu.canCycleFuzzy(slot) && !isFluid(filter());
    }

    /** The rows: the item (top 20), the keep amount (46..102, when enabled), the tag list (with a Fuzzy Card). */
    private int tagY() {
        return keep ? 116 : 46;
    }

    @Override
    protected void init() {
        picker = !fuzzy() ? null : picker != null ? picker : new TagPicker(menu, slot, filter());
        h = tagY() + (picker != null ? picker.height() + 6 : 4) + 24;
        left = (width - W) / 2;
        top = (height - h) / 2;
        if (picker != null) {
            picker.place(left + 8, top + tagY(), W - 16);
        }
        ItemStack f = filter();
        boolean nextFluid = isFluid(f);
        boolean modeChanged = initialized && nextFluid != fluid;
        fluid = nextFluid;
        initialized = true;
        if (keep) {
            initAmountControls(f, modeChanged);
        }
        boolean canSwitchFluid = (keep && menu instanceof StockRequesterMenu && StockRequesterMenu.fluidSwitchable(f))
                || (menu instanceof BusMenu bus && !bus.isFormation() && BusMenu.fluidSwitchable(f));
        if (canSwitchFluid) {
            // keep/filter the filled containers themselves or the fluid in them (in mB), as the Interface's mode button does
            addRenderableWidget(new GolemButton(left + 8, top + h - 22, 70, 16,
                    () -> Component.translatable(isFluid(filter()) ? "gui.golem_logix.interface.mode_fluid" : "gui.golem_logix.interface.mode_item"),
                    () -> TOGGLE_MODE_TIP, () -> false,
                    b -> {
                        if (keep) {
                            apply();
                        }
                        ClientPacketDistributor.sendToServer(new FilterSlotPayload(menu.containerId, slot, StockRequesterMenu.TOGGLE_FLUID));
                    }));
        }
        addRenderableWidget(new GolemButton(left + 80, top + h - 22, 42, 16, SlotAmountHelper.Ui.CLEAR_LABEL, b -> {
            ClientPacketDistributor.sendToServer(new FilterSlotPayload(menu.containerId, slot, -1));
            onClose();
        }));
        addRenderableWidget(new GolemButton(left + 124, top + h - 22, 44, 16, SlotAmountHelper.Ui.DONE_LABEL, b -> {
            apply();
            onClose();
        }));
    }

    private int minAmount() {
        return count || menu instanceof StockManometerMenu ? 1 : 0;
    }

    private void initAmountControls(ItemStack f, boolean modeChanged) {
        int serverAmount = currentAmount(f);
        String initial = amount != null && !modeChanged ? amount.getValue() : Integer.toString(serverAmount);
        syncedAmount = serverAmount;
        amount = SlotAmountHelper.Ui.createAmountBox(font, left + 62, top + 50, 66, 11, "\\d{1,10}[bBвВ]?", initial);
        addRenderableWidget(amount);
        setInitialFocus(amount);

        int min = minAmount();
        int[] deltas = fluid ? SlotAmountHelper.FLUID_DELTAS : SlotAmountHelper.ITEM_DELTAS;
        for (int k = 0; k < deltas.length; k++) {
            int d = deltas[k];
            addRenderableWidget(new GolemButton(left + 8 + k * 27, top + 70, 25, 14,
                    Component.literal(SlotAmountHelper.deltaLabel(d)),
                    b -> set(SlotAmountHelper.stepAmount(value(), d, fluid, min, Integer.MAX_VALUE))));
        }
        int stack = Math.max(1, f.getMaxStackSize());
        boolean manometer = menu instanceof StockManometerMenu;
        int[] presets = count ? (fluid ? new int[]{100, 250, 1000, 4000, 16_000} : new int[]{1, 2, 4, 8, 16, 64})
                : manometer ? (fluid ? new int[]{1000, 4000, 16_000, 64_000, 256_000} : SlotAmountHelper.itemThresholdPresets(stack))
                : fluid ? new int[]{0, 1000, 4000, 16_000, 64_000} : SlotAmountHelper.itemKeepPresets(stack);
        int pw = (160 - (presets.length - 1) * 2) / presets.length;
        for (int k = 0; k < presets.length; k++) {
            int p = presets[k];
            Component label = p == 0 ? KEEP_NONE_BTN
                    : Component.literal(fluid ? SlotAmountHelper.bucketText(p) : Integer.toString(p));
            addRenderableWidget(new GolemButton(left + 8 + k * (pw + 2), top + 88, pw, 14, label, b -> set(p)));
        }
    }

    private int value() {
        return SlotAmountHelper.parseAmount(amount.getValue(), fluid, syncedAmount);
    }

    private void set(int v) {
        amount.setValue(Integer.toString(Math.max(minAmount(), count && !fluid ? Math.min(99, v) : v)));
    }

    private void apply() {
        if (keep && amount != null) {
            int parsed = SlotAmountHelper.parseAmount(amount.getValue(), fluid, -1);
            if (parsed >= 0) {
                int clamped = Math.max(minAmount(), count && !fluid ? Math.min(99, parsed) : parsed);
                ClientPacketDistributor.sendToServer(new FilterSlotPayload(menu.containerId, slot, clamped));
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        ItemStack f = filter();
        if (f.isEmpty()) {
            onClose();
            return;
        }
        if (isFluid(f) != fluid) {
            rebuildWidgets();
            return;
        }
        if (keep && amount != null) {
            int now = currentAmount(f);
            if (now != syncedAmount) {
                if (amount.getValue().equals(Integer.toString(syncedAmount))) {
                    amount.setValue(Integer.toString(now));
                }
                syncedAmount = now;
            }
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GolemGui.panel(g, left, top, W, h);
        GolemGui.slot(g, left + 8, top + 20);
        if (keep) {
            GolemGui.inset(g, left + 58, top + 46, 74, 16);
        }
        if (picker != null) {
            picker.background(g);
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return picker != null && picker.clicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        return picker != null && picker.dragged(event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (picker != null) {
            picker.released();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return picker != null && picker.scrolled(sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        GolemGui.drawFitted(g, font, title, left + 8, top + 7, W - 16, GolemGui.PARCHMENT, false);
        ItemStack cfg = filter();
        ItemStack plain = Fuzzy.plain(cfg);
        if (!FluidIcons.drawGhost(g, font, cfg, left + 9, top + 21, false)) {
            g.item(plain.getCount() == 1 ? plain : plain.copyWithCount(1), left + 9, top + 21);
        }
        Language lang = Language.getInstance();
        g.text(font, lang.getVisualOrder(font.substrByWidth(plain.getHoverName(), W - 38)), left + 30, top + 20, GolemGui.CYAN, false);
        Component what = count ? LABEL_COUNT_WHAT : keep ? LABEL_KEEP_WHAT : LABEL_SLOT_WHAT;
        g.text(font, lang.getVisualOrder(font.substrByWidth(what, W - 38)), left + 30, top + 30, 0xFFA89880, false);
        if (keep) {
            GolemGui.drawFitted(g, font, count ? LABEL_COUNT : LABEL_KEEP, left + 8, top + 50, 48, GolemGui.PARCHMENT, false);
            g.text(font, fluid ? SlotAmountHelper.Ui.UNIT_MB : SlotAmountHelper.Ui.UNIT_ITEMS, left + 136, top + 50, 0xFFA89880, false);
            int v = value();
            Component info = count ? INFO_COUNT
                    : v == 0 ? INFO_KEEP_NONE
                    : Component.translatable("gui.golem_logix.bus.keep_info", fluid ? SlotAmountHelper.bucketText(v) : Integer.toString(v));
            g.text(font, lang.getVisualOrder(font.substrByWidth(info, W - 16)), left + 8, top + 106, 0xFF8A7A66, false);
        }
        if (picker != null) {
            picker.extract(g, font, cfg, mouseX, mouseY);
        }
        if (mouseX >= left + 8 && mouseX < left + 26 && mouseY >= top + 20 && mouseY < top + 38) {
            if (!count && FluidGhostItem.is(cfg) && minecraft != null) {
                java.util.List<Component> lines = new java.util.ArrayList<>(Screen.getTooltipFromItem(minecraft, cfg));
                lines.removeIf(GolemScreen::isFluidGhostAmountLine);
                GolemGui.tooltip(g, font, lines, mouseX, mouseY);
            } else {
                g.setTooltipForNextFrame(font, cfg, mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (SlotAmountHelper.isEnterKey(event.key())) {
            apply();
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
