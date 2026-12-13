package com.golemlogix.client;

import com.golemlogix.client.book.BookScreen;
import com.golemlogix.config.GolemClientConfig;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.network.TerminalActionPayload;
import com.golemlogix.network.TerminalActionPayload.Action;
import com.google.common.base.Suppliers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Terminal screen: search, sorting, scrolling; the "Crafting" variant also has a 3x3 grid. The window height follows the "Size" button:
 * normal, tall or full screen (more list rows). In the Portable Chronometer, to the right of the grid there is a charge gauge.
 * By default items and fluids are in one list (combined mode): fluid is counted in buckets (1000 mB = "one item").
 *
 * Filtering/sorting/metadata caching live in {@link TerminalCatalog}; status bar, charge gauge, and tooltips in {@link TerminalHud}.
 */
public class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    /** Ingredient under the cursor for JEI (R and U keys): an ItemStack or FluidStack and its place on the screen. */
    public record Hit(Object ingredient, Rect2i area) {
    }

    private static final int SIDE_BTN_W = 44;
    private static final int TITLE_MAX_W = 79;
    private static final Component LABEL_EMPTY = Component.translatable("gui.golem_logix.terminal.empty");
    private static final Component LABEL_NOT_FOUND = Component.translatable("gui.golem_logix.catalog.not_found");
    private static final Component TIP_ASPIRATOR_SLOT = Component.translatable("gui.golem_logix.chronometer.aspirator.slot_tip");
    private static final Component TIP_ASPIRATOR_CONFIG = Component.translatable("gui.golem_logix.chronometer.aspirator.config_tip");
    private static final Component TIP_ASPIRATOR_TOGGLE_ON = Component.translatable("gui.golem_logix.chronometer.aspirator.toggle_on");
    private static final Component TIP_ASPIRATOR_TOGGLE_OFF = Component.translatable("gui.golem_logix.chronometer.aspirator.toggle_off");
    private static final Component BTN_ASPIRATOR_ON = Component.translatable("gui.golem_logix.aspirator.short.on");
    private static final Component BTN_ASPIRATOR_OFF = Component.translatable("gui.golem_logix.aspirator.short.off");
    private static final Supplier<ItemStack> ICON_ASPIRATOR = Suppliers.memoize(() -> new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
    private static final int PAUSED_ACCENT = 0xFFE6A84C;
    private static final int PAUSED_TINT = 0x38D89238;

    private final boolean crafting;
    private final TerminalCatalog catalog = new TerminalCatalog();
    private final TerminalHud hud = new TerminalHud();

    private EditBox search;
    @Nullable
    private GolemButton aspiratorConfigButton;
    @Nullable
    private GolemButton aspiratorToggleButton;
    /** Last JEI search line seen: if it changed in JEI, it is picked up here. */
    private String lastJei;
    private int scroll = 0;
    private boolean draggingScroll = false;
    private List<Rect2i> cachedExtraAreas = List.of();
    private final BlueprintArbiterOverlay arbiter;

    public TerminalScreen(TerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.crafting = menu.crafting;
        this.imageWidth = TerminalMenu.WIDTH;
        this.imageHeight = TerminalMenu.imageHeight(crafting, menu.rows);
        this.arbiter = new BlueprintArbiterOverlay(
                menu::craftConflictOptions,
                () -> menu.slots.isEmpty() ? ItemStack.EMPTY : menu.getSlot(0).getItem(),
                idx -> clickTerminalButton(TerminalMenu.BUTTON_SELECT_CRAFT_CONFLICT_BASE + idx),
                dir -> clickTerminalButton(dir > 0
                        ? TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_NEXT
                        : TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_PREV),
                true);
    }

    private void clickTerminalButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private int rows() {
        return menu.rows;
    }

    /** How many list rows to show for the selected size and screen height. */
    private int wantedRows() {
        int base = TerminalMenu.defaultRows(crafting);
        int fixed = TerminalMenu.imageHeight(crafting, 0);
        int fit = Math.max(base, (height - 6 - fixed) / 18);
        return switch (TerminalCatalog.sizeMode()) {
            case NORMAL -> base;
            case TALL -> Math.min(fit, base + 4);
            case FULL -> fit;
        };
    }

    @Override
    protected void init() {
        catalog.clearCaches();
        menu.relayout(wantedRows());
        this.imageHeight = TerminalMenu.imageHeight(crafting, rows());
        super.init();
        this.titleLabelX = TerminalMenu.LIST_X;
        this.titleLabelY = 6;
        this.inventoryLabelX = TerminalMenu.LIST_X;
        this.inventoryLabelY = TerminalMenu.invY(crafting, rows()) - 11;
        this.cachedExtraAreas = List.of(new Rect2i(
                leftPos + imageWidth, topPos + 2,
                SIDE_BTN_W + 4,
                menu.wireless ? (TerminalMenu.ASPIRATOR_TAB_Y + TerminalMenu.ASPIRATOR_TAB_H) : 110));

        initSearchBox();
        initSideButtons();
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private void initSearchBox() {
        search = new EditBox(font, leftPos + 97, topPos + 8, 74, 12, Component.translatable("gui.golem_logix.search"));
        search.setBordered(false);
        search.setMaxLength(48);
        search.setTextColor(GolemGui.PARCHMENT);
        search.setHint(Component.translatable("gui.golem_logix.search").withStyle(ChatFormatting.DARK_GRAY));
        // search is shared with JEI: on open the JEI line is taken (if JEI is there), what is typed here goes to JEI
        // the mode is chosen with the "JEI" button on the right: no link, only to JEI, both ways
        String jei = TerminalCatalog.jeiSync().readsFromJei() ? ClientHooks.jeiGetSearch.get() : null;
        search.setValue(jei != null ? jei : TerminalCatalog.lastSearch());
        lastJei = jei;
        search.setResponder(s -> {
            TerminalCatalog.setLastSearch(s);
            catalog.markDirty();
            scroll = 0;
            lastJei = s;
            if (TerminalCatalog.jeiSync().sendsToJei()) {
                ClientHooks.jeiSetSearch.accept(s);
            }
        });
        addRenderableWidget(search);
    }

    private void initSideButtons() {
        int bx = leftPos + imageWidth + 2;
        int by = topPos + 4;
        addRenderableWidget(new GolemButton(bx, by, SIDE_BTN_W, 16,
                () -> Component.translatable(TerminalCatalog.sortMode().langKey()),
                () -> Component.translatable("gui.golem_logix.sort.tooltip"), () -> false,
                b -> {
                    TerminalCatalog.cycleSort();
                    catalog.markDirty();
                }));
        addRenderableWidget(new GolemButton(bx, by + 18, SIDE_BTN_W, 16,
                () -> Component.translatable(TerminalCatalog.reverse() ? "gui.golem_logix.dir.desc" : "gui.golem_logix.dir.asc"),
                () -> Component.translatable("gui.golem_logix.dir.tooltip"), () -> false,
                b -> {
                    TerminalCatalog.toggleReverse();
                    catalog.markDirty();
                }));
        addRenderableWidget(new GolemButton(bx, by + 36, SIDE_BTN_W, 16,
                () -> Component.translatable(TerminalCatalog.viewMode().langKey()),
                () -> Component.translatable("gui.golem_logix.view.tooltip"),
                () -> TerminalCatalog.viewMode() != TerminalCatalog.ViewMode.ALL,
                b -> {
                    TerminalCatalog.cycleView();
                    catalog.markDirty();
                    scroll = 0;
                }));
        addRenderableWidget(new GolemButton(bx, by + 54, SIDE_BTN_W, 16,
                () -> Component.translatable(TerminalCatalog.craftableOnly() ? "gui.golem_logix.filter.craft" : "gui.golem_logix.filter.all"),
                () -> Component.translatable("gui.golem_logix.filter.tooltip"), TerminalCatalog::craftableOnly,
                b -> {
                    TerminalCatalog.toggleCraftableOnly();
                    catalog.markDirty();
                    scroll = 0;
                }));
        addRenderableWidget(new GolemButton(bx, by + 72, SIDE_BTN_W, 16,
                () -> Component.translatable("gui.golem_logix.size." + TerminalCatalog.sizeMode().name().toLowerCase(Locale.ROOT)),
                () -> Component.translatable("gui.golem_logix.size.tooltip"),
                () -> TerminalCatalog.sizeMode() != GolemClientConfig.TerminalSize.NORMAL,
                b -> {
                    TerminalCatalog.setSizeMode(TerminalCatalog.sizeMode().next());
                    rebuildWidgets();
                }));
        // search sync with JEI (the button is visible only when JEI is installed)
        if (ClientHooks.jeiGetSearch.get() != null) {
            addRenderableWidget(new GolemButton(bx, by + 90, SIDE_BTN_W, 16,
                    () -> Component.translatable("gui.golem_logix.jei_sync." + TerminalCatalog.jeiSync().name().toLowerCase(Locale.ROOT)),
                    () -> Component.translatable("gui.golem_logix.jei_sync.tooltip"),
                    () -> TerminalCatalog.jeiSync() != GolemClientConfig.JeiSync.OFF,
                    b -> {
                        TerminalCatalog.setJeiSync(TerminalCatalog.jeiSync().next());
                        if (TerminalCatalog.jeiSync().sendsToJei()) {
                            ClientHooks.jeiSetSearch.accept(search.getValue());
                            lastJei = search.getValue();
                        }
                    }));
        }
        if (crafting) {
            int cy = topPos + TerminalMenu.craftY(rows());
            arbiter.place(leftPos + TerminalMenu.RESULT_X + 1, cy + 2, leftPos + imageWidth - 3);
            addRenderableWidget(new ClearGridButton(leftPos + TerminalMenu.LIST_X, cy + 36, 18, 16,
                    b -> clickTerminalButton(TerminalMenu.BUTTON_CLEAR_GRID)));
        }
        aspiratorConfigButton = null;
        aspiratorToggleButton = null;
        if (menu.wireless) {
            int tx = leftPos + TerminalMenu.ASPIRATOR_TAB_X + 5;
            int ty = topPos + TerminalMenu.ASPIRATOR_TAB_Y;
            aspiratorConfigButton = addRenderableWidget(new GearConfigButton(tx, ty + 30, 36, 15,
                    b -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TerminalMenu.BUTTON_OPEN_ASPIRATOR);
                        }
                    }));
            aspiratorToggleButton = addRenderableWidget(new GolemButton(tx, ty + 47, 36, 15,
                    () -> menu.isAspiratorEnabled() ? BTN_ASPIRATOR_ON : BTN_ASPIRATOR_OFF,
                    () -> menu.isAspiratorEnabled() ? TIP_ASPIRATOR_TOGGLE_ON : TIP_ASPIRATOR_TOGGLE_OFF,
                    menu::isAspiratorEnabled,
                    b -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TerminalMenu.BUTTON_TOGGLE_ASPIRATOR);
                        }
                    }) {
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
            updateAspiratorButtons();
        }
    }

    private void updateAspiratorButtons() {
        boolean has = menu.hasAspirator();
        if (aspiratorConfigButton != null) {
            aspiratorConfigButton.active = has;
        }
        if (aspiratorToggleButton != null) {
            aspiratorToggleButton.active = has;
        }
    }

    /** Compact brass configure button with a pixel-drawn clockwork gear icon for opening the Aspirator GUI. */
    private static class GearConfigButton extends GolemButton {
        GearConfigButton(int x, int y, int w, int h, OnPress onPress) {
            super(x, y, w, h, Component::empty, () -> TIP_ASPIRATOR_CONFIG, () -> false, onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            super.renderWidget(g, mouseX, mouseY, partial);
            int cx = getX() + width / 2;
            int cy = getY() + height / 2;
            int col = !active ? 0xFF6B5C4A : GolemGui.isHighlightedHover(this) ? GolemGui.CYAN : GolemGui.BRASS_L;
            // 9x9 pixel clockwork gear silhouette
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

    /** Crafting grid clear button with a pixel-drawn downward brass/parchment arrow instead of raw ASCII "v". */
    private static class ClearGridButton extends GolemButton {
        ClearGridButton(int x, int y, int w, int h, OnPress onPress) {
            super(x, y, w, h, Component::empty, () -> Component.translatable("gui.golem_logix.clear_grid"), () -> false, onPress);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            super.renderWidget(g, mouseX, mouseY, partial);
            int cx = getX() + width / 2;
            int cy = getY() + height / 2;
            int col = GolemGui.isHighlightedHover(this) && active ? GolemGui.CYAN : GolemGui.PARCHMENT;
            g.fill(cx - 1, cy - 4, cx + 1, cy + 1, col);
            g.fill(cx - 3, cy, cx + 3, cy + 1, col);
            g.fill(cx - 2, cy + 1, cx + 2, cy + 2, col);
            g.fill(cx - 1, cy + 2, cx + 1, cy + 3, col);
        }
    }

    /** Relative area of the crafting arrow for JEI recipe click areas (null on storage-only terminals). */
    @Nullable
    public Rect2i craftingArrowArea() {
        if (!crafting) {
            return null;
        }
        return new Rect2i(98, TerminalMenu.craftY(rows()) + 21, 22, 12);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        String jei = TerminalCatalog.jeiSync().readsFromJei() ? ClientHooks.jeiGetSearch.get() : null;
        if (jei != null && !jei.equals(lastJei) && search != null && !jei.equals(search.getValue())) {
            lastJei = jei;
            search.setValue(jei);
        }
    }

    /** For rig checks: index of a list row by part of its name (-1 if there is none). */
    public int indexOfName(String part) {
        return catalog.indexOfName(menu, search != null ? search.getValue() : "", minecraft, part);
    }

    private int maxScroll() {
        return Math.max(0, (catalog.size() + TerminalMenu.COLS - 1) / TerminalMenu.COLS - rows());
    }

    /** The sort and view buttons sit to the right of the window: JEI must avoid them, not cover them with its panel. */
    public List<Rect2i> extraAreas() {
        Rect2i pop = crafting ? arbiter.popupBounds() : null;
        if (pop == null) {
            return cachedExtraAreas;
        }
        List<Rect2i> out = new java.util.ArrayList<>(cachedExtraAreas.size() + 1);
        out.addAll(cachedExtraAreas);
        out.add(pop);
        return out;
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        for (Rect2i r : extraAreas()) {
            if (r.contains((int) mouseX, (int) mouseY)) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        if (catalog.ensureBuilt(menu, search != null ? search.getValue() : "", minecraft)) {
            scroll = Math.max(0, Math.min(scroll, maxScroll()));
        }
        GolemGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        if (menu.wireless) {
            GolemGui.panel(g, leftPos + TerminalMenu.ASPIRATOR_TAB_X, topPos + TerminalMenu.ASPIRATOR_TAB_Y,
                    TerminalMenu.ASPIRATOR_TAB_W, TerminalMenu.ASPIRATOR_TAB_H);
        }
        GolemGui.inset(g, leftPos + 91, topPos + 5, 80, 15);

        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        for (int r = 0; r < rows(); r++) {
            for (int c = 0; c < TerminalMenu.COLS; c++) {
                GolemGui.slot(g, lx + c * 18, ly + r * 18);
            }
        }
        renderScrollbar(g, lx + TerminalMenu.COLS * 18 + 3, ly, rows() * 18);
        hud.renderInfo(g, font, menu.clientInfo, TerminalCatalog.viewMode(), lx, topPos + TerminalMenu.infoY(rows()));

        for (Slot slot : menu.slots) {
            GolemGui.slot(g, leftPos + slot.x - 1, topPos + slot.y - 1);
        }
        if (menu.wireless && !menu.hasAspirator() && menu.aspiratorMenuSlot() >= 0) {
            Slot as = menu.slots.get(menu.aspiratorMenuSlot());
            int ax = leftPos + as.x, ay = topPos + as.y;
            g.renderItem(ICON_ASPIRATOR.get(), ax, ay);
            g.fill(ax, ay, ax + 16, ay + 16, 0xA8241A12);
        }
        renderLockedChronometerOutline(g);
        if (crafting) {
            int cy = topPos + TerminalMenu.craftY(rows());
            GolemGui.craftingArrow(g, leftPos + 98, cy + 21, 22, 12, 1.0);
            arbiter.renderButton(g, mouseX, mouseY);
            if (hasChargeGauge()) {
                TerminalHud.renderChargeGauge(g, minecraft, menu.clientInfo, leftPos + TerminalMenu.GAUGE_X, cy, 54);
            }
        }
        renderEntries(g, mouseX, mouseY);
    }

    private void renderScrollbar(GuiGraphics g, int sbX, int ly, int sbH) {
        int max = maxScroll();
        GolemGui.scrollbar(g, sbX - 1, ly - 1, 7, sbH + 2, scroll, max, rows(), rows() + max);
    }

    private void renderLockedChronometerOutline(GuiGraphics g) {
        // the slot of the Chronometer the window was opened through is locked: a teal frame outlines it
        if (menu.lockedMenuSlot() >= 0 && menu.lockedMenuSlot() < menu.slots.size()) {
            Slot lock = menu.slots.get(menu.lockedMenuSlot());
            GolemGui.slotSelected(g, leftPos + lock.x - 1, topPos + lock.y - 1);
        }
    }

    /** For the Chronometer (if Source is needed) a charge gauge to the right of the result. */
    private boolean hasChargeGauge() {
        return menu.wireless && crafting && menu.clientInfo != null && menu.clientInfo.charge() >= 0;
    }

    private void renderEntries(GuiGraphics g, int mouseX, int mouseY) {
        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        int gridW = TerminalMenu.COLS * 18;
        int gridH = rows() * 18;
        if (menu.clientInfo != null && !menu.clientInfo.error().isEmpty()) {
            int pw = gridW - 8;
            int ph = Math.min(gridH - 4, Math.max(46, Math.min(68, gridH - 8)));
            GolemGui.offlinePlaque(g, font, TerminalHud.shortError(menu.clientInfo.error()),
                    TerminalHud.fullError(menu.clientInfo.error()), lx + 4, ly + (gridH - ph) / 2, pw, ph);
            return;
        }
        if (catalog.size() == 0) {
            Component msg = (search == null || search.getValue().isBlank()) ? LABEL_EMPTY : LABEL_NOT_FOUND;
            var lines = font.split(msg, gridW - 16);
            int totalH = lines.size() * 9;
            int startY = ly + (gridH - totalH) / 2;
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                g.drawString(font, line, lx + (gridW - font.width(line)) / 2, startY + i * 9, GolemGui.PARCHMENT_DIM, false);
            }
            return;
        }
        int hovered = hoveredIndex(mouseX, mouseY);
        TerminalCatalog.ViewMode mode = TerminalCatalog.viewMode();

        for (int r = 0; r < rows(); r++) {
            for (int c = 0; c < TerminalMenu.COLS; c++) {
                int idx = (scroll + r) * TerminalMenu.COLS + c;
                if (idx >= catalog.size()) {
                    return;
                }
                int x = lx + c * 18 + 1;
                int y = ly + r * 18 + 1;
                TerminalCatalog.Row row = catalog.get(idx);
                if (row.isFluid()) {
                    drawFluid(g, row.fluid(), x, y);
                    TerminalHud.drawSlotDrop(g, mode, x, y);
                    drawCount(g, row.countText(), x, y, row.count() <= 0 ? GolemGui.CYAN : 0xFFFFFFFF);
                    if (row.craftable() && row.count() > 0) {
                        // Top-right corner so it does not overlap the fluid droplet at top-left
                        g.fill(x + 13, y - 1, x + 17, y + 3, GolemGui.CYAN);
                    }
                } else {
                    g.renderItem(row.stack(), x, y);
                    drawCount(g, row.countText(), x, y, row.count() > 0 ? 0xFFFFFFFF : GolemGui.CYAN);
                    if (row.craftable() && row.count() > 0) {
                        g.fill(x - 1, y - 1, x + 3, y + 3, GolemGui.CYAN);
                    }
                    if (row.gear()) {
                        // a yellow exclamation mark in the top right corner: see overGearMark
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 300);
                        g.fill(x + 11, y - 1, x + 17, y + 8, 0xE0201808);
                        g.fill(x + 13, y, x + 15, y + 4, 0xFFFFD83A);
                        g.fill(x + 13, y + 5, x + 15, y + 7, 0xFFFFD83A);
                        g.pose().popPose();
                    }
                }
                if (idx == hovered) {
                    g.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
                }
            }
        }
    }

    private void drawCount(GuiGraphics g, String text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.drawString(font, text, (x + 17) * 2 - font.width(text), (y + 11) * 2, color, true);
        g.pose().popPose();
    }

    private void drawFluid(GuiGraphics g, FluidStack fluid, int x, int y) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation tex = ext.getStillTexture(fluid);
        if (tex == null) {
            return;
        }
        TextureAtlasSprite sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(tex);
        int tint = ext.getTintColor(fluid);
        float a = ((tint >> 24) & 0xFF) / 255f;
        float r = ((tint >> 16) & 0xFF) / 255f;
        float gr = ((tint >> 8) & 0xFF) / 255f;
        float b = (tint & 0xFF) / 255f;
        g.blit(x, y, 0, 16, 16, sprite, r, gr, b, a == 0 ? 1f : a);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, TITLE_MAX_W, GolemGui.PARCHMENT, false);
        if (!crafting) {
            g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (crafting && !arbiter.isPopupOpen() && hoveredSlot != null && hoveredSlot.index == 0 && hoveredSlot.getItem() == stack) {
            List<ItemStack> opts = menu.craftConflictOptions();
            if (opts.size() > 1) {
                int selIdx = com.golemlogix.system.RecipeConflicts.indexOfChoice(opts, stack);
                lines = new java.util.ArrayList<>(lines);
                lines.add(BlueprintArbiterOverlay.slotConflictHint(selIdx, opts.size()));
            }
        }
        return lines;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateAspiratorButtons();
        boolean masked = crafting && arbiter.blocksMouse(mouseX, mouseY);
        super.render(g, masked ? -1000 : mouseX, masked ? -1000 : mouseY, partialTick);
        if (crafting) {
            arbiter.renderPopupAndTooltips(g, font, mouseX, mouseY, menu.getCarried().isEmpty());
            if (masked || arbiter.overButton(mouseX, mouseY)) {
                return;
            }
        }
        renderTooltip(g, mouseX, mouseY);
        if (menu.wireless && menu.getCarried().isEmpty() && hoveredSlot != null
                && hoveredSlot.index == menu.aspiratorMenuSlot() && !hoveredSlot.hasItem()) {
            GolemGui.tooltip(g, font, TIP_ASPIRATOR_SLOT, mouseX, mouseY);
            return;
        }
        if (font.width(title) > TITLE_MAX_W
                && mouseX >= leftPos + titleLabelX && mouseX < leftPos + titleLabelX + TITLE_MAX_W
                && mouseY >= topPos + titleLabelY && mouseY < topPos + titleLabelY + 10) {
            GolemGui.tooltip(g, font, title, mouseX, mouseY);
            return;
        }
        int idx = hoveredIndex(mouseX, mouseY);
        TerminalCatalog.Row hovered = idx >= 0 ? catalog.get(idx) : null;
        TerminalHud.renderTooltips(g, font, minecraft, menu, hovered, overGearMark(mouseX, mouseY),
                hasChargeGauge(), leftPos, topPos, rows(), mouseX, mouseY);
    }

    // ------------------------------------------------------------------ hit testing & JEI

    /** Whether the cursor is on the exclamation mark of a piece of equipment in the list. */
    private boolean overGearMark(double mouseX, double mouseY) {
        int idx = hoveredIndex(mouseX, mouseY);
        if (idx < 0 || !catalog.get(idx).gear()) {
            return false;
        }
        double cx = (mouseX - (leftPos + TerminalMenu.LIST_X)) % 18, cy = (mouseY - (topPos + TerminalMenu.LIST_Y)) % 18;
        return cx >= 11 && cy < 10;
    }

    private int hoveredIndex(double mouseX, double mouseY) {
        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        if (mouseX < lx || mouseY < ly || mouseX >= lx + TerminalMenu.COLS * 18 || mouseY >= ly + rows() * 18) {
            return -1;
        }
        int c = (int) ((mouseX - lx) / 18);
        int r = (int) ((mouseY - ly) / 18);
        int idx = (scroll + r) * TerminalMenu.COLS + c;
        return idx < catalog.size() ? idx : -1;
    }

    /** For JEI (R and U keys, bookmarks): what is in the list slot under the cursor. */
    @Nullable
    public Hit ingredientAt(double mouseX, double mouseY) {
        int idx = hoveredIndex(mouseX, mouseY);
        if (idx < 0 || idx >= catalog.size()) {
            return null;
        }
        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        int c = (int) ((mouseX - lx) / 18);
        int r = (int) ((mouseY - ly) / 18);
        Rect2i area = new Rect2i(lx + c * 18 + 1, ly + r * 18 + 1, 16, 16);
        TerminalCatalog.Row row = catalog.get(idx);
        return new Hit(row.isFluid() ? row.fluid() : row.stack(), area);
    }

    private boolean overList(double mouseX, double mouseY) {
        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        return mouseX >= lx && mouseY >= ly && mouseX < lx + TerminalMenu.COLS * 18 && mouseY < ly + rows() * 18;
    }

    // ------------------------------------------------------------------ input

    private void send(Action action, ItemStack key, FluidStack fluid) {
        PacketDistributor.sendToServer(new TerminalActionPayload(menu.containerId, action, key, fluid));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (crafting && arbiter.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        // a right-click on the search field clears it
        if (button == 1 && search.isMouseOver(mouseX, mouseY)) {
            search.setValue("");
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        // scroll bar
        int lx = leftPos + TerminalMenu.LIST_X;
        int ly = topPos + TerminalMenu.LIST_Y;
        int sbX = lx + TerminalMenu.COLS * 18 + 3;
        if (button == 0 && mouseX >= sbX - 1 && mouseX < sbX + 6 && mouseY >= ly - 1 && mouseY < ly + rows() * 18 + 1) {
            draggingScroll = true;
            dragScroll(mouseY);
            return true;
        }
        if (button == 0 && menu.getCarried().isEmpty() && overGearMark(mouseX, mouseY)) {
            // close the terminal first (as Escape would) so wireless charge stops and inventory clicks remain valid
            if (minecraft != null) {
                if (minecraft.player != null) {
                    minecraft.player.closeContainer();
                }
                minecraft.setScreen(BookScreen.openAt("st_gear"));
            }
            return true;
        }
        if (overList(mouseX, mouseY) && handleListClick(mouseX, mouseY, button)) {
            return true;
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (!search.isMouseOver(mouseX, mouseY) && search.isFocused() && button == 0) {
            search.setFocused(false);
        }
        return handled;
    }

    private boolean handleListClick(double mouseX, double mouseY, int button) {
        ItemStack carried = menu.getCarried();
        int idx = hoveredIndex(mouseX, mouseY);
        TerminalCatalog.Row row = idx >= 0 ? catalog.get(idx) : null;

        IFluidHandlerItem handler = carried.isEmpty() ? null : carried.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        boolean fullContainer = handler != null && !handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE).isEmpty();

        if (TerminalCatalog.viewMode() == TerminalCatalog.ViewMode.FLUIDS && !carried.isEmpty()) {
            // in the fluid list any click with a container: a full one empties into the network, an empty one takes the selected fluid
            if (handler == null) {
                return true;
            }
            if (fullContainer) {
                send(Action.FLUID_DRAIN_CARRIED, ItemStack.EMPTY, FluidStack.EMPTY);
            } else if (row != null) {
                send(Action.FLUID_FILL_CARRIED, ItemStack.EMPTY, row.fluid());
            }
            return true;
        }
        if (!carried.isEmpty()) {
            if (row != null && row.isFluid() && handler != null) {
                if (fullContainer) {
                    send(Action.FLUID_DRAIN_CARRIED, ItemStack.EMPTY, FluidStack.EMPTY);
                } else {
                    send(Action.FLUID_FILL_CARRIED, ItemStack.EMPTY, row.fluid());
                }
                return true;
            }
            if (button == 1 && fullContainer) {
                send(Action.FLUID_DRAIN_CARRIED, ItemStack.EMPTY, FluidStack.EMPTY);
                return true;
            }
            send(button == 1 ? Action.INSERT_ONE : Action.INSERT_ALL, ItemStack.EMPTY, FluidStack.EMPTY);
            return true;
        }
        if (row == null) {
            return true;
        }
        boolean ctrl = hasControlDown();
        if (row.isFluid()) {
            if (row.craftable() && (ctrl || row.count() <= 0) && button == 0) {
                if (minecraft != null) {
                    minecraft.setScreen(new CraftRequestScreen(this, menu, row.stack()));
                }
            } else if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable("gui.golem_logix.fluid_need_container"), true);
            }
            return true;
        }
        if (row.craftable() && (ctrl || row.count() <= 0) && button == 0) {
            if (minecraft != null) {
                minecraft.setScreen(new CraftRequestScreen(this, menu, row.stack()));
            }
            return true;
        }
        if (row.count() <= 0) {
            return true;
        }
        ItemStack key = TerminalMenu.keyOf(row.stack());
        if (button == 0) {
            send(hasShiftDown() ? Action.TO_INVENTORY : Action.TAKE_STACK, key, FluidStack.EMPTY);
        } else if (button == 1) {
            send(Action.TAKE_HALF, key, FluidStack.EMPTY);
        } else if (button == 2) {
            send(Action.TAKE_ONE, key, FluidStack.EMPTY);
        }
        return true;
    }

    private void dragScroll(double mouseY) {
        int max = maxScroll();
        if (max <= 0) {
            return;
        }
        int ly = topPos + TerminalMenu.LIST_Y;
        double f = (mouseY - ly) / (rows() * 18.0);
        scroll = (int) Math.round(Math.max(0, Math.min(1, f)) * max);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (crafting && arbiter.mouseDragged(mouseX)) {
            return true;
        }
        if (draggingScroll) {
            dragScroll(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        arbiter.mouseReleased();
        draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    boolean consumeArbiterMouseClickPre(double mouseX, double mouseY, int button) {
        return crafting && arbiter.mouseClicked(mouseX, mouseY, button);
    }

    boolean consumeArbiterMouseDragPre(double mouseX, double mouseY) {
        return crafting && (arbiter.mouseDragged(mouseX) || arbiter.blocksMouse(mouseX, mouseY));
    }

    boolean consumeModScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (crafting && arbiter.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        double shiftDelta = scrollY != 0 ? scrollY : scrollX;
        if (crafting && shiftDelta != 0 && hasShiftDown() && !menu.slots.isEmpty()) {
            Slot outSlot = menu.getSlot(0);
            if (mouseX >= leftPos + outSlot.x - 1 && mouseX < leftPos + outSlot.x + 17
                    && mouseY >= topPos + outSlot.y - 1 && mouseY < topPos + outSlot.y + 17
                    && menu.craftConflictOptions().size() > 1) {
                clickTerminalButton(shiftDelta < 0 ? TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_NEXT
                        : TerminalMenu.BUTTON_CYCLE_CRAFT_CONFLICT_PREV);
                BlueprintArbiterOverlay.playCycleTick();
                return true;
            }
        }
        if (scrollY != 0 && mouseX >= leftPos && mouseX < leftPos + imageWidth
                && mouseY >= topPos + TerminalMenu.LIST_Y && mouseY < topPos + TerminalMenu.LIST_Y + rows() * 18) {
            int max = maxScroll();
            if (max > 0) {
                scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(scrollY)));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return consumeModScroll(mouseX, mouseY, scrollX, scrollY)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            return super.keyPressed(key, scanCode, modifiers);
        }
        if (search.isFocused()) {
            search.keyPressed(key, scanCode, modifiers);
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB || (key == GLFW.GLFW_KEY_SLASH && !search.isFocused())) {
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (search.isFocused()) {
            return search.charTyped(c, modifiers);
        }
        return super.charTyped(c, modifiers);
    }
}
