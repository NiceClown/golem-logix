package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.menu.GolemMenu;
import com.golemlogix.menu.Priority;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Base of the mod's screens: panel, background of all slots, labels; the upgrade column to the right of the window and settings buttons on the left.
 */
public abstract class GolemScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private static final Supplier<ItemStack> ICON_REDSTONE = Suppliers.memoize(() -> new ItemStack(Items.REDSTONE));
    private static final Supplier<ItemStack> ICON_REDSTONE_TORCH = Suppliers.memoize(() -> new ItemStack(Items.REDSTONE_TORCH));
    private static final Supplier<ItemStack> ICON_LEVER = Suppliers.memoize(() -> new ItemStack(Items.LEVER));
    private static final Supplier<ItemStack> ICON_REPEATER = Suppliers.memoize(() -> new ItemStack(Items.REPEATER));
    private static final Component PRIORITY_LABEL = Component.translatable("gui.golem_logix.priority");
    private static final Component PRIORITY_RESET = Component.translatable("gui.golem_logix.priority.reset");
    private static final Component PRIORITY_TOOLTIP = Component.translatable("gui.golem_logix.priority.tooltip");
    private static final Component FUZZY_HINT_BUS = Component.translatable("tooltip.golem_logix.fuzzy.hint_bus").withStyle(net.minecraft.ChatFormatting.DARK_GRAY);
    private static final Component FUZZY_HINT = Component.translatable("tooltip.golem_logix.fuzzy.hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY);
    private static final Component SLOT_WINDOW_HINT = Component.translatable("tooltip.golem_logix.slot_window_hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY);

    protected GolemScreen(T menu, Inventory inv, Component title, int width, int height) {
        super(menu, inv, title, width, height);
    }

    private IntSupplier priorityValue = null;
    private int priorityX, priorityY;
    private int sideButtons = 0;
    protected final List<IconButton> sideButtonWidgets = new ArrayList<>();
    private Rect2i cachedUpgradePanel;
    private List<Rect2i> cachedExtraAreas = List.of();
    private int cachedExtraAreasSideButtons = -1;
    private com.golemlogix.upgrade.UpgradeSpec cachedHintsSpec;
    private boolean cachedHintsSecrets;
    private List<ItemStack> cachedHints = List.of();
    private int pendingScrollSlot = -1;
    private int pendingScrollAmount = -1;
    private int pendingScrollBase = -1;
    private int pendingScrollTicks = 0;
    private boolean pendingScrollFluid = false;
    private ItemStack pendingScrollPlain = ItemStack.EMPTY;

    /**
     * Priority panel (label, number, buttons -10 -1 +1 +10 and reset). Coordinates are from the top left corner of the window;
     * width 54. Call from init() after super.init(). The action goes to the server as a menu button press.
     */
    protected void addPriorityPanel(int x, int y, IntSupplier value) {
        priorityValue = value;
        priorityX = x;
        priorityY = y;
        int bx = leftPos + x, by = topPos + y;
        addRenderableWidget(new GolemButton(bx, by + 22, 26, 14, Component.literal("-1"), b -> menuButton(Priority.BUTTON_MINUS_1)));
        addRenderableWidget(new GolemButton(bx + 28, by + 22, 26, 14, Component.literal("+1"), b -> menuButton(Priority.BUTTON_PLUS_1)));
        addRenderableWidget(new GolemButton(bx, by + 38, 26, 14, Component.literal("-10"), b -> menuButton(Priority.BUTTON_MINUS_10)));
        addRenderableWidget(new GolemButton(bx + 28, by + 38, 26, 14, Component.literal("+10"), b -> menuButton(Priority.BUTTON_PLUS_10)));
        addRenderableWidget(new GolemButton(bx, by + 54, 54, 12, () -> PRIORITY_RESET,
                () -> PRIORITY_TOOLTIP, () -> false, b -> menuButton(Priority.BUTTON_RESET)));
    }

    protected void menuButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    /** A settings button in the column to the left of the window (top to bottom). */
    protected void addSideButton(Supplier<ItemStack> icon, Supplier<Component> tip, BooleanSupplier visible, BooleanSupplier lit, int menuButtonId) {
        IconButton button = new IconButton(leftPos - 21, topPos + 4 + sideButtons * 20, icon, tip, visible, lit, b -> menuButton(menuButtonId));
        sideButtonWidgets.add(button);
        addRenderableWidget(button);
        updateSideButtons();
    }

    /** Redstone mode button: visible only when a Redstone Module sits in the upgrade slots. */
    protected void addRedstoneButton(Supplier<RedstoneMode> mode) {
        addSideButton(() -> switch (mode.get()) {
                    case IGNORE -> ICON_REDSTONE.get();
                    case HIGH -> ICON_REDSTONE_TORCH.get();
                    case LOW -> ICON_LEVER.get();
                    case PULSE -> ICON_REPEATER.get();
                },
                () -> Component.translatable("gui.golem_logix.redstone.title").append("\n")
                        .append(Component.translatable(mode.get().key())).append("\n")
                        .append(Component.translatable(mode.get().key() + ".hint").withStyle(net.minecraft.ChatFormatting.GRAY)),
                () -> menu instanceof GolemMenu gm && gm.hasUpgrade(UpgradeType.REDSTONE),
                () -> mode.get() != RedstoneMode.IGNORE, GolemMenu.BUTTON_REDSTONE);
    }

    @Override
    protected void init() {
        super.init();
        this.sideButtonWidgets.clear();
        this.sideButtons = 0;
        this.cachedUpgradePanel = computeUpgradePanel();
        this.cachedExtraAreasSideButtons = -1;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private Rect2i computeUpgradePanel() {
        if (!(menu instanceof GolemMenu gm) || !gm.hasUpgradeSlots()) {
            return null;
        }
        Slot first = menu.slots.get(gm.upgradeStart());
        int n = gm.upgradeEnd() - gm.upgradeStart();
        return new Rect2i(leftPos + first.x - 5, topPos + first.y - 5, GolemMenu.UPGRADE_COLUMN, n * 18 + 8);
    }

    /** Recomputes visibility and packs the side buttons vertically without gaps. */
    protected void updateSideButtons() {
        int count = 0;
        for (IconButton b : sideButtonWidgets) {
            if (b.updateVisibility()) {
                b.setX(leftPos - 21);
                b.setY(topPos + 4 + count * 20);
                count++;
            }
        }
        this.sideButtons = count;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateSideButtons();
        if (pendingScrollSlot >= 0) {
            if (pendingScrollSlot >= menu.slots.size() || !menu.getSlot(pendingScrollSlot).hasItem()) {
                clearPendingScroll();
            } else {
                ItemStack slotStack = menu.getSlot(pendingScrollSlot).getItem();
                boolean slotFluid = isFluidScrollFilter(slotStack);
                int synced = currentSlotKeep(pendingScrollSlot, slotStack);
                if (!matchesPendingScrollTarget(pendingScrollSlot, slotStack, slotFluid)
                        || synced == pendingScrollAmount
                        || synced != pendingScrollBase
                        || --pendingScrollTicks <= 0) {
                    clearPendingScroll();
                }
            }
        }
    }

    /** The upgrade column (to the right of the window), if the menu has one: x, y, width, height in screen coordinates. */
    protected Rect2i upgradePanel() {
        return cachedUpgradePanel;
    }

    /** Areas outside the window that belong to it (upgrade column, buttons on the left): JEI avoids them, and a click on them is not "outside the window". */
    public List<Rect2i> extraAreas() {
        if (cachedExtraAreasSideButtons != sideButtons) {
            cachedExtraAreasSideButtons = sideButtons;
            Rect2i up = upgradePanel();
            if (up == null && sideButtons == 0) {
                cachedExtraAreas = List.of();
            } else {
                List<Rect2i> out = new ArrayList<>(2);
                if (up != null) {
                    out.add(up);
                }
                if (sideButtons > 0) {
                    out.add(new Rect2i(leftPos - 23, topPos + 2, 23, sideButtons * 20 + 2));
                }
                cachedExtraAreas = out;
            }
        }
        return cachedExtraAreas;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        for (Rect2i r : extraAreas()) {
            if (r.contains((int) mouseX, (int) mouseY)) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GolemGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Rect2i up = upgradePanel();
        if (up != null) {
            GolemGui.panel(g, up.getX(), up.getY(), up.getWidth(), up.getHeight());
        }
        renderExtraBg(g, partialTick, mouseX, mouseY);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                GolemGui.slot(g, leftPos + slot.x - 1, topPos + slot.y - 1);
            }
        }
        if (up != null && menu instanceof GolemMenu gm && gm.upgradeSpec() != null) {
            // empty upgrade slots: a translucent "projection" of the one kind of upgrade the slot takes
            List<ItemStack> hints = cachedUpgradeHints(gm.upgradeSpec());
            for (int i = gm.upgradeStart(); i < gm.upgradeEnd(); i++) {
                Slot s = menu.slots.get(i);
                int k = i - gm.upgradeStart();
                if (!s.hasItem() && k < hints.size() && !hints.get(k).isEmpty()) {
                    int x = leftPos + s.x, y = topPos + s.y;
                    g.item(hints.get(k), x, y);
                    g.fill(x, y, x + 16, y + 16, 0xA8241A12);
                }
            }
        }
        renderOverlay(g, partialTick, mouseX, mouseY);
    }

    private List<ItemStack> cachedUpgradeHints(com.golemlogix.upgrade.UpgradeSpec spec) {
        boolean secrets = ClientSecrets.all();
        if (cachedHintsSpec != spec || cachedHintsSecrets != secrets) {
            cachedHintsSpec = spec;
            cachedHintsSecrets = secrets;
            cachedHints = upgradeHints(spec, secrets);
        }
        return cachedHints;
    }

    /** The ghost of each upgrade slot: the kind of upgrade it is for (the Plasma Temper's only once its secret is known). */
    private static List<ItemStack> upgradeHints(com.golemlogix.upgrade.UpgradeSpec spec, boolean secretsUnlocked) {
        List<ItemStack> out = new ArrayList<>(spec.slots());
        for (int i = 0; i < spec.slots(); i++) {
            UpgradeType t = spec.typeAt(i);
            out.add(t == null ? ItemStack.EMPTY : new ItemStack(switch (t) {
                case SPEED -> com.golemlogix.init.ModItems.COMPRESSED_COPROCESSOR.get();
                case CRAFTING -> com.golemlogix.init.ModItems.AUTOCRAFT_MODULE.get();
                case REDSTONE -> com.golemlogix.init.ModItems.REDSTONE_MODULE.get();
                case FUZZY -> com.golemlogix.init.ModItems.FUZZY_CARD.get();
                case TEMPER -> secretsUnlocked ? com.golemlogix.init.ModItems.PLASMA_TEMPER.get() : net.minecraft.world.item.Items.AIR;
            }));
        }
        return out;
    }

    /** Drawn UNDER the slot frames (insets, background elements). */
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
    }

    /** Drawn ON TOP of the slot frames, but under the items. */
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
    }

    /** Fluid ghosts in ghost slots are drawn as their fluid; their mB label unless the screen labels slots itself. */
    @Override
    protected void extractSlot(GuiGraphicsExtractor g, net.minecraft.world.inventory.Slot slot, int mouseX, int mouseY) {
        boolean labelGhost = labelFluidGhosts()
                && (!(menu instanceof com.golemlogix.menu.GolemMenu gm) || gm.countsGhostStack(slot.index));
        if (FluidIcons.drawGhost(g, font, slot.getItem(), slot.x, slot.y, labelGhost)) {
            return;
        }
        super.extractSlot(g, slot, mouseX, mouseY);
        // the game shows no count for one item: a slot that holds many says so, so a lone upgrade does not look like the limit
        if (menu instanceof com.golemlogix.menu.GolemMenu up && slot.getItem().getCount() == 1 && up.hasUpgradeSlots()
                && slot.index >= up.upgradeStart() && slot.index < up.upgradeEnd() && slot.getMaxStackSize() > 1) {
            g.itemDecorations(font, slot.getItem(), slot.x, slot.y, "1");
        }
        // a fuzzy ghost: "#" with a tag chosen, "≈" for the same item with any components
        if (menu instanceof com.golemlogix.menu.GolemMenu gm && slot.hasItem() && gm.fuzzyActive(slot.index)) {
            String mark = com.golemlogix.system.Fuzzy.tag(slot.getItem()) != null ? "#" : "≈";
            g.pose().pushMatrix();
            g.pose().translate(slot.x + 10.5f, slot.y - 1f);
            g.pose().scale(0.75f, 0.75f);
            g.text(font, mark, 0, 0, GolemGui.CYAN, true);
            g.pose().popMatrix();
        }
    }

    /**
     * The filter slot window of a bus: the screens of buses say which ghost slots are filters (a middle-click on a filled one opens
     * FilterSlotScreen); -1 elsewhere.
     */
    protected int filterSlots() {
        return -1;
    }

    /** Whether the bus window can set a keep amount in its slot windows (the Export Bus). */
    protected boolean keepsAmounts() {
        return false;
    }

    /** The ghost filter slot under the point (screen coordinates), or -1. */
    protected int filterSlotAt(double x, double y) {
        for (int i = 0; i < filterSlots() && i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (x >= leftPos + slot.x - 1 && x < leftPos + slot.x + 17 && y >= topPos + slot.y - 1 && y < topPos + slot.y + 17) {
                return i;
            }
        }
        return -1;
    }

    /** The window a middle-click on a filled ghost filter slot opens. */
    protected FilterSlotScreen slotWindow(com.golemlogix.menu.GolemMenu gm, int slot) {
        return new FilterSlotScreen(this, gm, slot, keepsAmounts());
    }

    protected boolean slotWindowClick(double x, double y, int button) {
        if (!(menu instanceof com.golemlogix.menu.GolemMenu gm) || minecraft == null) {
            return false;
        }
        boolean bareLeft = button == 0 && menu.getCarried().isEmpty()
                && !net.minecraft.client.Minecraft.getInstance().hasShiftDown()
                && !net.minecraft.client.Minecraft.getInstance().hasControlDown();
        if (button != 2 && !bareLeft) {
            return false;
        }
        int i = filterSlotAt(x, y);
        if (i >= 0 && menu.getSlot(i).hasItem() && (button == 2 || !gm.countsGhostStack(i))) {
            minecraft.setScreen(slotWindow(gm, i));
            return true;
        }
        return false;
    }

    private void clearPendingScroll() {
        pendingScrollSlot = -1;
        pendingScrollAmount = -1;
        pendingScrollBase = -1;
        pendingScrollTicks = 0;
        pendingScrollFluid = false;
        pendingScrollPlain = ItemStack.EMPTY;
    }

    private boolean isFluidScrollFilter(ItemStack stack) {
        return menu instanceof com.golemlogix.menu.BusMenu
                ? com.golemlogix.menu.BusMenu.isFluidFilter(stack)
                : com.golemlogix.items.FluidGhostItem.is(stack);
    }

    private boolean matchesPendingScrollTarget(int slot, ItemStack stack, boolean fluid) {
        return pendingScrollSlot == slot
                && pendingScrollTicks > 0
                && pendingScrollFluid == fluid
                && ItemStack.isSameItemSameComponents(pendingScrollPlain, com.golemlogix.system.Fuzzy.plain(stack));
    }

    protected int currentSlotKeep(int slot, ItemStack stack) {
        if (menu instanceof com.golemlogix.menu.StockManometerMenu mano) {
            return mano.getThreshold();
        }
        return com.golemlogix.menu.BusMenu.keep(stack);
    }

    protected void onSlotKeepScrolled(int slot, int nextAmount) {
    }

    boolean consumeModScroll(double mx, double my, double sx, double sy) {
        if (!keepsAmounts()) {
            return false;
        }
        double delta = sy != 0 ? sy : sx;
        if (delta == 0) {
            return false;
        }
        int i = filterSlotAt(mx, my);
        if (i < 0 || !menu.getSlot(i).hasItem()) {
            return false;
        }
        ItemStack stack = menu.getSlot(i).getItem();
        boolean fluid = isFluidScrollFilter(stack);
        int synced = currentSlotKeep(i, stack);
        boolean samePending = matchesPendingScrollTarget(i, stack, fluid);
        if (samePending && synced != pendingScrollBase && synced != pendingScrollAmount) {
            samePending = false;
        }
        int current = samePending ? pendingScrollAmount : synced;
        boolean shift = net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        int min = menu instanceof com.golemlogix.menu.StockManometerMenu ? 1 : 0;
        int maxStack = Math.max(1, stack.getMaxStackSize());
        int dir = delta > 0 ? 1 : -1;
        int steps = Math.clamp((int) Math.round(Math.abs(delta)), 1, 64);
        int next = current;
        for (int step = 0; step < steps; step++) {
            next = SlotAmountHelper.wheelKeepStep(next, dir, fluid, shift, maxStack, min);
        }
        if (next != current) {
            pendingScrollSlot = i;
            pendingScrollAmount = next;
            pendingScrollBase = synced;
            pendingScrollTicks = 10;
            pendingScrollFluid = fluid;
            pendingScrollPlain = com.golemlogix.system.Fuzzy.plain(stack).copyWithCount(1);
            onSlotKeepScrolled(i, next);
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    new com.golemlogix.network.FilterSlotPayload(menu.containerId, i, next));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return consumeModScroll(mx, my, sx, sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    /** A middle-click (or Ctrl+left-click) on a fuzzy ghost slot asks the server for its next tag. True if it was such a click. */
    protected boolean fuzzyClick(int button) {
        if (menu instanceof com.golemlogix.menu.GolemMenu gm && hoveredSlot != null && hoveredSlot.hasItem()
                && (button == 2 || (button == 0 && net.minecraft.client.Minecraft.getInstance().hasControlDown())) && gm.canCycleFuzzy(hoveredSlot.index)) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    new com.golemlogix.network.FuzzyCyclePayload(menu.containerId, hoveredSlot.index));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        clearPendingScroll();
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        return slotWindowClick(mouseX, mouseY, button) || fuzzyClick(button) || super.mouseClicked(event, doubleClick);
    }

    static boolean isFluidGhostAmountLine(Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                && "tooltip.golem_logix.fluid_ghost.amount".equals(tc.getKey());
    }

    /** The item tooltip of a fuzzy ghost slot says what it takes, and how to change it. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (menu instanceof com.golemlogix.menu.GolemMenu gm && hoveredSlot != null && hoveredSlot.getItem() == stack) {
            boolean stripSampleAmount = com.golemlogix.items.FluidGhostItem.is(stack) && !gm.countsGhostStack(hoveredSlot.index);
            Component line = gm.fuzzyLine(hoveredSlot.index);
            boolean canCycle = gm.canCycleFuzzy(hoveredSlot.index);
            boolean slotWindowHint = hoveredSlot.index < filterSlots();
            if (stripSampleAmount || line != null || slotWindowHint) {
                lines = new java.util.ArrayList<>(lines);
                if (stripSampleAmount) {
                    lines.removeIf(GolemScreen::isFluidGhostAmountLine);
                }
                if (line != null) {
                    lines.add(line);
                    if (canCycle) {
                        lines.add(hoveredSlot.index < filterSlots() ? FUZZY_HINT_BUS : FUZZY_HINT);
                    }
                }
                if (slotWindowHint) {
                    lines.add(SLOT_WINDOW_HINT);
                }
            }
        }
        return lines;
    }

    protected boolean labelFluidGhosts() {
        return true;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, imageWidth - titleLabelX - 8, GolemGui.PARCHMENT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
        if (priorityValue != null) {
            g.text(font, PRIORITY_LABEL, priorityX + (54 - font.width(PRIORITY_LABEL)) / 2, priorityY, GolemGui.PARCHMENT, false);
            String v = Integer.toString(priorityValue.getAsInt());
            g.text(font, v, priorityX + (54 - font.width(v)) / 2, priorityY + 11, GolemGui.CYAN, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateSideButtons();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
