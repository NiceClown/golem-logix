package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.InterfaceMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Interface window. Under every occupied "keep in stock" slot there is a gear (the slot settings window: amount, volume,
 * quick buttons); containers with fluid also get a mode switch next to it: a drop (keep the fluid, the default) or a
 * square (keep the items themselves). Clicking a slot with an empty hand also opens the settings; the mouse wheel over the slots does
 * nothing. In the stock row a fluid slot shows the container and how many buckets. Items can be put into the input row by hand.
 */
public class InterfaceScreen extends GolemScreen<InterfaceMenu> {
    private static final int BOX = 8;
    private static final int[] ROW_Y = {InterfaceMenu.CONFIG_Y, InterfaceMenu.STOCK_Y, InterfaceMenu.INBOX_Y};
    private static final String[] GEAR_ROWS = {"X.XX.X", ".XXXX.", "XX..XX", "XX..XX", ".XXXX.", "X.XX.X"};
    private static final int PAUSED_ACCENT = 0xFFE6A84C;
    private static final int PAUSED_TINT = 0x38D89238;

    private static final Component LABEL_KEEP = Component.translatable("gui.golem_logix.interface.keep");
    private static final Component LABEL_STOCK = Component.translatable("gui.golem_logix.interface.stock");
    private static final Component LABEL_INBOX = Component.translatable("gui.golem_logix.interface.inbox");
    private static final Component PLANNING_DEFERRED = Component.translatable("gui.golem_logix.planning_deferred");
    private static final int AMBER = 0xFFFFB74D;
    private static final Component SLOT_HINT = Component.translatable("gui.golem_logix.interface.slot_hint").withStyle(ChatFormatting.DARK_GRAY);
    private static final Component MODE_CLICK = Component.translatable("gui.golem_logix.interface.mode_click").withStyle(ChatFormatting.DARK_GRAY);
    private static final List<Component> EMPTY_KEEP_TIP = List.of(
            LABEL_KEEP, Component.translatable("gui.golem_logix.interface.empty_hint").withStyle(ChatFormatting.GRAY));
    private static final List<Component> INBOX_TIP = List.of(
            LABEL_INBOX, Component.translatable("gui.golem_logix.interface.inbox.hint").withStyle(ChatFormatting.GRAY));
    private static final List<Component> GEAR_TIP = List.of(
            Component.translatable("gui.golem_logix.interface.gear"),
            Component.translatable("gui.golem_logix.interface.gear.hint").withStyle(ChatFormatting.GRAY));

    private static final Component TIP_ASPIRATOR_SLOT = Component.translatable("gui.golem_logix.interface.aspirator.slot_tip");
    private static final Component TIP_ASPIRATOR_CONFIG = Component.translatable("gui.golem_logix.chronometer.aspirator.config_tip");
    private static final Component TIP_ASPIRATOR_TOGGLE_ON = Component.translatable("gui.golem_logix.chronometer.aspirator.toggle_on");
    private static final Component TIP_ASPIRATOR_TOGGLE_OFF = Component.translatable("gui.golem_logix.chronometer.aspirator.toggle_off");
    private static final Component BTN_ASPIRATOR_ON = Component.translatable("gui.golem_logix.aspirator.short.on");
    private static final Component BTN_ASPIRATOR_OFF = Component.translatable("gui.golem_logix.aspirator.short.off");
    private static final Component BTN_ACTIVE = Component.translatable("gui.golem_logix.aspirator.btn.active");
    private static final Component BTN_PAUSED = Component.translatable("gui.golem_logix.aspirator.btn.paused");
    private static final Component BTN_GOLEM_ON = Component.translatable("gui.golem_logix.aspirator.btn.golem_on");
    private static final Component BTN_GOLEM_OFF = Component.translatable("gui.golem_logix.aspirator.btn.golem_off");
    private static final Component TIP_GOLEM_ON = Component.translatable("gui.golem_logix.aspirator.tip.golem_on");
    private static final Component TIP_GOLEM_OFF = Component.translatable("gui.golem_logix.aspirator.tip.golem_off");
    private static final Component MAGNET_TITLE = Component.translatable("gui.golem_logix.interface.magnet.title");
    private static final Component MAGNET_DESC = Component.translatable("gui.golem_logix.interface.magnet.desc");
    private static final Component MAGNET_FLUSHING = Component.translatable("gui.golem_logix.interface.magnet.flushing");
    private static final Component MAGNET_CONFIGURE = Component.translatable("gui.golem_logix.interface.magnet.configure");
    private static final Supplier<ItemStack> ICON_ASPIRATOR = Suppliers.memoize(() -> new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));

    @Nullable
    private GolemButton aspiratorConfigButton;
    @Nullable
    private GolemButton aspiratorToggleButton;
    @Nullable
    private GolemButton magnetConfigureButton;
    @Nullable
    private GolemButton magnetToggleButton;
    @Nullable
    private GolemButton magnetGolemButton;

    public InterfaceScreen(InterfaceMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, InterfaceMenu.IMAGE_WIDTH, InterfaceMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addRedstoneButton(menu::redstoneMode);

        int tx = leftPos + InterfaceMenu.ASPIRATOR_TAB_X + 5;
        int ty = topPos + InterfaceMenu.ASPIRATOR_TAB_Y;
        aspiratorConfigButton = addRenderableWidget(new AspiratorGearButton(tx, ty + 30, 36, 15,
                b -> { menuButton(InterfaceMenu.BUTTON_OPEN_ASPIRATOR); setFocused(null); }));
        aspiratorToggleButton = addRenderableWidget(new GolemButton(tx, ty + 47, 36, 15,
                () -> menu.isAspiratorEnabled() ? BTN_ASPIRATOR_ON : BTN_ASPIRATOR_OFF,
                () -> menu.isAspiratorEnabled() ? TIP_ASPIRATOR_TOGGLE_ON : TIP_ASPIRATOR_TOGGLE_OFF,
                menu::isAspiratorEnabled,
                b -> { menuButton(InterfaceMenu.BUTTON_TOGGLE_ASPIRATOR); setFocused(null); }) {
            @Override
            protected int highlightColor() {
                return menu.isAspiratorEnabled() ? GolemGui.CYAN : PAUSED_ACCENT;
            }

            @Override
            protected int idleEdgeColor() {
                return menu.hasAspirator() && !menu.isAspiratorEnabled() ? PAUSED_ACCENT : GolemGui.BRASS;
            }

            @Override
            protected int fillTint() {
                return menu.hasAspirator() && !menu.isAspiratorEnabled() ? PAUSED_TINT : 0;
            }
        });

        int dx = leftPos + 6;
        int dy = topPos + 18;
        magnetConfigureButton = addRenderableWidget(new GolemButton(
                dx + 5, dy + 79, 58, 16,
                () -> MAGNET_CONFIGURE, () -> TIP_ASPIRATOR_CONFIG, () -> false,
                b -> { menuButton(InterfaceMenu.BUTTON_OPEN_ASPIRATOR); setFocused(null); }));
        magnetToggleButton = addRenderableWidget(new GolemButton(
                dx + 65, dy + 79, 43, 16,
                () -> menu.isAspiratorEnabled() ? BTN_ACTIVE : BTN_PAUSED,
                () -> menu.isAspiratorEnabled() ? TIP_ASPIRATOR_TOGGLE_ON : TIP_ASPIRATOR_TOGGLE_OFF,
                menu::isAspiratorEnabled,
                b -> { menuButton(InterfaceMenu.BUTTON_TOGGLE_ASPIRATOR); setFocused(null); }) {
            @Override
            protected int highlightColor() {
                return menu.isAspiratorEnabled() ? GolemGui.CYAN : PAUSED_ACCENT;
            }

            @Override
            protected int idleEdgeColor() {
                return menu.hasAspirator() && !menu.isAspiratorEnabled() ? PAUSED_ACCENT : GolemGui.BRASS;
            }

            @Override
            protected int fillTint() {
                return menu.hasAspirator() && !menu.isAspiratorEnabled() ? PAUSED_TINT : 0;
            }
        });
        magnetGolemButton = addRenderableWidget(new GolemButton(
                dx + 110, dy + 79, 49, 16,
                () -> menu.isAspiratorShowGolem() ? BTN_GOLEM_ON : BTN_GOLEM_OFF,
                () -> menu.isAspiratorShowGolem() ? TIP_GOLEM_ON : TIP_GOLEM_OFF,
                menu::isAspiratorShowGolem,
                b -> { menuButton(InterfaceMenu.BUTTON_TOGGLE_ASPIRATOR_GOLEM); setFocused(null); }));

        updateAspiratorButtons();
    }

    private void updateAspiratorButtons() {
        boolean has = menu.hasAspirator();
        if (aspiratorConfigButton != null) {
            aspiratorConfigButton.active = has;
        }
        if (aspiratorToggleButton != null) {
            aspiratorToggleButton.active = has;
        }
        if (magnetConfigureButton != null) {
            magnetConfigureButton.visible = has;
            magnetConfigureButton.active = has;
        }
        if (magnetToggleButton != null) {
            magnetToggleButton.visible = has;
            magnetToggleButton.active = has;
        }
        if (magnetGolemButton != null) {
            magnetGolemButton.visible = has;
            magnetGolemButton.active = has;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateAspiratorButtons();
    }

    @Override
    public List<Rect2i> extraAreas() {
        List<Rect2i> base = super.extraAreas();
        List<Rect2i> out = new ArrayList<>(base.size() + 1);
        out.addAll(base);
        out.add(new Rect2i(
                leftPos + InterfaceMenu.ASPIRATOR_TAB_X,
                topPos + InterfaceMenu.ASPIRATOR_TAB_Y,
                InterfaceMenu.ASPIRATOR_TAB_W,
                InterfaceMenu.ASPIRATOR_TAB_H));
        return out;
    }

    /** Compact brass configure button with a pixel-drawn clockwork gear icon for opening the Aspirator GUI. */
    private static class AspiratorGearButton extends GolemButton {
        AspiratorGearButton(int x, int y, int w, int h, OnPress onPress) {
            super(x, y, w, h, Component::empty, () -> TIP_ASPIRATOR_CONFIG, () -> false, onPress);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            super.extractContents(g, mouseX, mouseY, partial);
            int cx = getX() + width / 2;
            int cy = getY() + height / 2;
            int col = !active ? 0xFF6B5C4A : GolemGui.isHighlightedHover(this) ? GolemGui.CYAN : GolemGui.BRASS_L;
            g.fill(cx - 1, cy - 4, cx + 1, cy - 3, col);
            g.fill(cx - 1, cy + 3, cx + 1, cy + 4, col);
            g.fill(cx - 4, cy - 1, cx - 3, cy + 1, col);
            g.fill(cx + 3, cy - 1, cx + 4, cy + 1, col);
            g.fill(cx - 3, cy - 3, cx - 2, cy - 2, col);
            g.fill(cx + 2, cy - 3, cx + 3, cy - 2, col);
            g.fill(cx - 3, cy + 2, cx - 2, cy + 3, col);
            g.fill(cx + 2, cy + 2, cx + 3, cy + 3, col);
            g.fill(cx - 2, cy - 3, cx + 2, cy + 3, col);
            g.fill(cx - 3, cy - 2, cx + 3, cy + 2, col);
            g.fill(cx - 1, cy - 1, cx + 1, cy + 1, GolemGui.WOOD_DARK);
        }
    }

    private boolean hasGear(int i) {
        return !menu.configItem(i).isEmpty();
    }

    /** Whether the slot has a switch: the config holds a container with fluid. */
    private boolean hasToggle(int i) {
        // a fluid ghost is always fluid: only real containers can be kept as items
        ItemStack cfg = menu.configItem(i);
        return !FluidGhostItem.is(cfg) && !InterfaceBlockEntity.containedFluid(cfg).isEmpty();
    }

    private int gearX(int i) {
        return leftPos + 8 + i * 18;
    }

    private int toggleX(int i) {
        return gearX(i) + BOX;
    }

    private boolean inBox(double mx, double my, int x) {
        int y = topPos + InterfaceMenu.TOGGLE_Y;
        return mx >= x && mx < x + BOX && my >= y && my < y + BOX;
    }

    private int hoveredGear(double mx, double my) {
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            if (hasGear(i) && inBox(mx, my, gearX(i))) {
                return i;
            }
        }
        return -1;
    }

    private int hoveredToggle(double mx, double my) {
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            if (hasToggle(i) && inBox(mx, my, toggleX(i))) {
                return i;
            }
        }
        return -1;
    }

    /** Config slot under the cursor (number 0..8) or -1. */
    private int hoveredConfig() {
        return hoveredSlot != null && hoveredSlot.index < InterfaceBlockEntity.SLOTS ? hoveredSlot.index : -1;
    }

    private void openSlot(int i) {
        if (minecraft != null) {
            minecraft.setScreen(new InterfaceSlotScreen(this, menu, i));
        }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (menu.hasAspirator()) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = event.x(), my = event.y();
        int button = event.button();
        // a middle-click or Ctrl+click on a config slot with a Fuzzy Card chooses its tag (before the settings window)
        if (fuzzyClick(button)) {
            return true;
        }
        int g = hoveredGear(mx, my);
        if (g >= 0 && button == 0) {
            openSlot(g);
            return true;
        }
        int t = hoveredToggle(mx, my);
        if (t >= 0 && button == 0) {
            menuButton(InterfaceMenu.BUTTON_MODE + t);
            return true;
        }
        int c = hoveredConfig();
        if (c >= 0 && menu.getCarried().isEmpty() && !Minecraft.getInstance().hasShiftDown()) {
            // an empty hand on a slot opens the settings window (the click does not go to the server: there is nothing to take from a ghost slot)
            if (hasGear(c) && (button == 0 || button == 1 || button == 2)) {
                openSlot(c);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    boolean consumeModScroll() {
        return !menu.hasAspirator() && hoveredConfig() >= 0;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        // the wheel over config slots changes nothing (and keeps scrolling mods from moving the ghosts)
        if (consumeModScroll()) {
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        GolemGui.panel(g, leftPos + InterfaceMenu.ASPIRATOR_TAB_X, topPos + InterfaceMenu.ASPIRATOR_TAB_Y,
                InterfaceMenu.ASPIRATOR_TAB_W, InterfaceMenu.ASPIRATOR_TAB_H);
        if (menu.hasAspirator()) {
            renderMagnetDashboard(g);
            return;
        }
        for (int y : ROW_Y) {
            GolemGui.inset(g, leftPos + 6, topPos + y - 2, 164, 20);
        }
        int ty = topPos + InterfaceMenu.TOGGLE_Y;
        int gearHover = hoveredGear(mouseX, mouseY), toggleHover = hoveredToggle(mouseX, mouseY);
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            if (hasGear(i)) {
                box(g, gearX(i), ty, gearHover == i);
                gear(g, gearX(i) + 1, ty + 1, gearHover == i ? GolemGui.CYAN : GolemGui.PARCHMENT);
            }
            if (hasToggle(i)) {
                drawModeToggle(g, toggleX(i), ty, toggleHover == i, !menu.itemMode(i));
            }
        }
    }

    private void renderMagnetDashboard(GuiGraphicsExtractor g) {
        int dx = leftPos + 6;
        int dy = topPos + 18;
        int dw = 164;
        int dh = 100;
        GolemGui.inset(g, dx, dy, dw, dh);

        boolean enabled = menu.isAspiratorEnabled();
        GolemGui.statusLamp(g, dx + 6, dy + 6,
                enabled ? GolemGui.CYAN : PAUSED_ACCENT,
                enabled ? GolemGui.CYAN_CORE : GolemGui.BRASS_L);
        GolemGui.drawFitted(g, font, MAGNET_TITLE, dx + 15, dy + 5, dw - 21,
                enabled ? GolemGui.CYAN : PAUSED_ACCENT, false);
        g.fill(dx + 5, dy + 15, dx + dw - 5, dy + 16, GolemGui.BRASS_DARK);

        List<FormattedCharSequence> descLines = font.split(MAGNET_DESC, dw - 12);
        int maxDesc = Math.min(3, descLines.size());
        for (int i = 0; i < maxDesc; i++) {
            g.text(font, descLines.get(i), dx + 6, dy + 18 + i * 9, GolemGui.PARCHMENT, false);
        }

        // Live telemetry inset
        int sx = dx + 5;
        int sy = dy + 47;
        int sw = dw - 10;
        int sh = 28;
        GolemGui.inset(g, sx, sy, sw, sh);

        Component stateComp = Component.translatable(enabled
                        ? "tooltip.golem_logix.aspirator.state.active"
                        : "tooltip.golem_logix.aspirator.state.paused")
                .withStyle(enabled ? ChatFormatting.AQUA : ChatFormatting.GOLD);
        Component radComp = Component.translatable("gui.golem_logix.aspirator.radius_short", menu.aspiratorRadius())
                .withStyle(ChatFormatting.AQUA);
        Component golemState = Component.translatable(menu.isAspiratorShowGolem()
                        ? "tooltip.golem_logix.aspirator.golem.visible"
                        : "tooltip.golem_logix.aspirator.golem.hidden")
                .withStyle(menu.isAspiratorShowGolem() ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY);
        Component rowA = Component.empty()
                .append(stateComp)
                .append(Component.literal(" \u2022 ").withStyle(ChatFormatting.DARK_GRAY))
                .append(radComp)
                .append(Component.literal(" \u2022 ").withStyle(ChatFormatting.DARK_GRAY))
                .append(golemState);
        GolemGui.drawFitted(g, font, rowA, sx + 4, sy + 4, sw - 8, GolemGui.PARCHMENT, false);

        if (menu.hasRemainingInterfaceBuffer()) {
            GolemGui.drawFitted(g, font, MAGNET_FLUSHING, sx + 4, sy + 15, sw - 8, AMBER, false);
        } else {
            int count = menu.aspiratorFilterCount();
            Component filterVal;
            if (count == 0) {
                filterVal = Component.translatable("tooltip.golem_logix.aspirator.filter.all")
                        .withStyle(ChatFormatting.GRAY);
            } else {
                String key = menu.isAspiratorBlacklist()
                        ? "tooltip.golem_logix.aspirator.filter.deny"
                        : "tooltip.golem_logix.aspirator.filter.allow";
                ChatFormatting col = menu.isAspiratorBlacklist() ? ChatFormatting.RED : ChatFormatting.GREEN;
                Component base = Component.translatable(key, count).withStyle(col);
                filterVal = menu.isAspiratorFuzzy()
                        ? base.copy().append(Component.literal(" "))
                                .append(Component.translatable("tooltip.golem_logix.aspirator.filter.fuzzy_tag")
                                        .withStyle(ChatFormatting.AQUA))
                        : base;
            }
            Component rowB = Component.translatable("tooltip.golem_logix.aspirator.filter_line", filterVal)
                    .withStyle(ChatFormatting.GRAY);
            GolemGui.drawFitted(g, font, rowB, sx + 4, sy + 15, sw - 8, GolemGui.PARCHMENT_DIM, false);
        }
    }

    private static void drawModeToggle(GuiGraphicsExtractor g, int x, int ty, boolean hover, boolean fluidMode) {
        box(g, x, ty, hover);
        if (fluidMode) {
            // drop: blue, with a highlight
            g.fill(x + 3, ty + 1, x + 5, ty + 2, 0xFF3E8CE6);
            g.fill(x + 2, ty + 2, x + 6, ty + 4, 0xFF3E8CE6);
            g.fill(x + 1, ty + 4, x + 7, ty + 6, 0xFF2A68C8);
            g.fill(x + 2, ty + 6, x + 6, ty + 7, 0xFF2A68C8);
            g.fill(x + 2, ty + 4, x + 3, ty + 6, 0xFFCFE4FF);
        } else {
            // item: the warm walnut square of a slot
            g.fill(x + 1, ty + 1, x + 7, ty + 7, GolemGui.SLOT_BG);
            g.fill(x + 2, ty + 2, x + 6, ty + 6, GolemGui.PARCHMENT);
        }
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, boolean hover) {
        g.fill(x, y, x + BOX, y + BOX, 0xFF1A0F08);
        g.fill(x + 1, y + 1, x + BOX - 1, y + BOX - 1, hover ? GolemGui.BRASS_L : GolemGui.BRASS_DARK);
    }

    /** A 6x6 gear: teeth at the corners and sides, a hole in the middle. */
    private static void gear(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int r = 0; r < GEAR_ROWS.length; r++) {
            String row = GEAR_ROWS[r];
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == 'X') {
                    g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
                }
            }
        }
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        if (!menu.hasAspirator() && menu.aspiratorMenuSlot() >= 0 && menu.aspiratorMenuSlot() < menu.slots.size()) {
            Slot as = menu.slots.get(menu.aspiratorMenuSlot());
            int ax = leftPos + as.x, ay = topPos + as.y;
            g.item(ICON_ASPIRATOR.get(), ax, ay);
            g.fill(ax, ay, ax + 16, ay + 16, 0xA8241A12);
        }
        if (menu.hasAspirator()) {
            return;
        }
        // fluid stock in the output row: the container drawn translucent and how many buckets
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            if (!menu.isFluidSlot(i)) {
                continue;
            }
            ItemStack icon = menu.configItem(i);
            int x = leftPos + 8 + i * 18, y = topPos + InterfaceMenu.STOCK_Y;
            int amount = menu.fluidAmount(i);
            if (amount > 0 && !FluidIcons.drawGhost(g, font, icon, x, y, false)) {
                g.item(icon.getCount() == 1 ? icon : icon.copyWithCount(1), x, y);
            }
            String text = amount >= 1000 ? SlotAmountHelper.bucketText(amount) : Integer.toString(amount);
            small(g, text, x, y, amount > 0 ? 0xFF96F2EE : GolemGui.PARCHMENT_DIM);
        }
    }

    /** The config row labels its slots itself (how much to keep). */
    @Override
    protected boolean labelFluidGhosts() {
        return false;
    }

    /** Small label in the bottom right corner of a slot (over the item). */
    private void small(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().scale(0.5f, 0.5f);
        g.text(font, text, (x + 17) * 2 - font.width(text), (y + 12) * 2, color, true);
        g.pose().popMatrix();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        if (menu.hasAspirator()) {
            return;
        }
        boolean deferred = menu.planningDeferred();
        GolemGui.drawFitted(g, font, LABEL_KEEP, 8, InterfaceMenu.CONFIG_Y - 11, deferred ? 80 : 160, GolemGui.CYAN, false);
        if (deferred) {
            GolemGui.drawFitted(g, font, PLANNING_DEFERRED, 92, InterfaceMenu.CONFIG_Y - 11, 76, AMBER, true);
        }
        GolemGui.drawFitted(g, font, LABEL_STOCK, 8, InterfaceMenu.STOCK_Y - 11, 160, GolemGui.CYAN, false);
        GolemGui.drawFitted(g, font, LABEL_INBOX, 8, InterfaceMenu.INBOX_Y - 11, 160, GolemGui.CYAN, false);
        // how much to keep, as a number on the config slot (the ghost itself is always 1)
        for (int i = 0; i < InterfaceBlockEntity.SLOTS; i++) {
            if (menu.configItem(i).isEmpty()) {
                continue;
            }
            int x = 8 + i * 18, y = InterfaceMenu.CONFIG_Y, n = menu.amount(i);
            if (menu.isFluidSlot(i)) {
                small(g, n >= 1000 ? SlotAmountHelper.bucketText(n) : Integer.toString(n), x, y, 0xFF96F2EE);
            } else if (n > 1) {
                String s = Integer.toString(n);
                g.text(font, s, x + 17 - font.width(s), y + 9, 0xFFFFFFFF, true);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateAspiratorButtons();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (menu.getCarried().isEmpty() && hoveredSlot != null
                && hoveredSlot.index == menu.aspiratorMenuSlot() && !hoveredSlot.hasItem()) {
            GolemGui.tooltip(g, font, TIP_ASPIRATOR_SLOT, mouseX, mouseY);
            return;
        }
        if (menu.hasAspirator()) {
            super.extractTooltip(g, mouseX, mouseY);
            return;
        }
        int c = hoveredConfig();
        if (c >= 0 && menu.getCarried().isEmpty() && hoveredSlot.hasItem()) {
            ItemStack stack = hoveredSlot.getItem();
            List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(stack));
            int n = menu.amount(c);
            lines.add(Component.translatable("gui.golem_logix.interface.keep_amount",
                    menu.isFluidSlot(c) ? n + " mB (" + SlotAmountHelper.bucketText(n) + ")" : Integer.toString(n)).withStyle(ChatFormatting.AQUA));
            lines.add(SLOT_HINT);
            g.setTooltipForNextFrame(font, lines, stack.getTooltipImage(), mouseX, mouseY);
            return;
        }
        if (c >= 0 && menu.getCarried().isEmpty()) {
            GolemGui.tooltip(g, font, EMPTY_KEEP_TIP, mouseX, mouseY);
            return;
        }
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()
                && hoveredSlot.index >= 2 * InterfaceBlockEntity.SLOTS && hoveredSlot.index < 3 * InterfaceBlockEntity.SLOTS) {
            GolemGui.tooltip(g, font, INBOX_TIP, mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredGear(mouseX, mouseY) >= 0) {
            GolemGui.tooltip(g, font, GEAR_TIP, mouseX, mouseY);
            return;
        }
        int i = hoveredToggle(mouseX, mouseY);
        if (i >= 0) {
            var fluid = InterfaceBlockEntity.containedFluid(menu.configItem(i));
            boolean fluidMode = !menu.itemMode(i);
            GolemGui.tooltip(g, font, List.of(
                    Component.translatable(fluidMode ? "gui.golem_logix.interface.mode_fluid" : "gui.golem_logix.interface.mode_item"),
                    Component.translatable(fluidMode ? "gui.golem_logix.interface.mode_fluid.hint" : "gui.golem_logix.interface.mode_item.hint",
                            fluid.getHoverName()).withStyle(ChatFormatting.GRAY),
                    MODE_CLICK), mouseX, mouseY);
        }
    }
}
