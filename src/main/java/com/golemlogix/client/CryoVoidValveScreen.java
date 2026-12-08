package com.golemlogix.client;

import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.menu.CryoVoidValveMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Large walnut-and-brass GUI for the Cryo-Void Relief Valve &amp; Cassette Partition Workbench (212x246).
 */
public class CryoVoidValveScreen extends GolemScreen<CryoVoidValveMenu> {
    private static final int VOID_BORDER = 0xFFB44CFF;
    private static final int VOID_FILL = 0x389A38E8;
    private static final int AMBER = 0xFFE6A84C;
    private static final int AMBER_SPEC = 0xFFFFE09A;
    private static final int GREEN_SPEC = 0xFFB8FFD0;
    private static final int DENY_ACCENT = 0xFFE06A44;
    private static final int DENY_BRIGHT = 0xFFFF8860;
    private static final int DENY_TINT = 0x48D84E3A;

    private static final Component STATUS_ATTACHED = Component.translatable("gui.golem_logix.valve.status.attached");
    private static final Component STATUS_STANDALONE = Component.translatable("gui.golem_logix.valve.status.standalone");
    private static final Component BTN_ALLOW = Component.translatable("gui.golem_logix.valve.btn.allow");
    private static final Component BTN_DENY = Component.translatable("gui.golem_logix.valve.btn.deny");
    private static final Component BTN_EQUAL = Component.translatable("gui.golem_logix.valve.btn.equal");
    private static final Component BTN_FUZZY = Component.translatable("gui.golem_logix.valve.btn.fuzzy");
    private static final Component BTN_FROM_DISK = Component.translatable("gui.golem_logix.valve.btn.from_disk");
    private static final Component BTN_VOID_ALL = Component.translatable("gui.golem_logix.valve.btn.void_all");
    private static final Component BTN_CLEAR = Component.translatable("gui.golem_logix.valve.btn.clear");

    private static final Component TIP_MODE_ALLOW = Component.translatable("gui.golem_logix.valve.tip.mode_allow");
    private static final Component TIP_MODE_DENY = Component.translatable("gui.golem_logix.valve.tip.mode_deny");
    private static final Component TIP_EQUAL = Component.translatable("gui.golem_logix.valve.tip.equal");
    private static final Component TIP_EQUAL_LOCKED = Component.translatable("gui.golem_logix.valve.tip.equal_locked");
    private static final Component TIP_FUZZY = Component.translatable("gui.golem_logix.valve.tip.fuzzy");
    private static final Component TIP_FROM_DISK = Component.translatable("gui.golem_logix.valve.tip.from_disk");
    private static final Component TIP_VOID_ALL = Component.translatable("gui.golem_logix.valve.tip.void_all");
    private static final Component TIP_VOID_LOCKED = Component.translatable("gui.golem_logix.valve.tip.void_locked");
    private static final Component TIP_CLEAR = Component.translatable("gui.golem_logix.valve.tip.clear");

    private static final Component TIP_DISK_SLOT = Component.translatable("gui.golem_logix.valve.tip.disk_slot");
    private static final Component TIP_EMPTY_ITEM = Component.translatable("gui.golem_logix.valve.tip.empty_item");
    private static final Component TIP_EMPTY_FLUID = Component.translatable("gui.golem_logix.valve.tip.empty_fluid");
    private static final Component TIP_EMPTY_ITEM_DENY = Component.translatable("gui.golem_logix.valve.tip.empty_item_deny");
    private static final Component TIP_EMPTY_FLUID_DENY = Component.translatable("gui.golem_logix.valve.tip.empty_fluid_deny");
    private static final Component TIP_VOID_ON = Component.translatable("gui.golem_logix.valve.tip.void_on").withStyle(ChatFormatting.LIGHT_PURPLE);
    private static final Component TIP_VOID_OFF = Component.translatable("gui.golem_logix.valve.tip.void_off").withStyle(ChatFormatting.GRAY);
    private static final Component TIP_TOGGLE_VOID = Component.translatable("gui.golem_logix.valve.tip.toggle_void").withStyle(ChatFormatting.DARK_GRAY);
    private static final Component TIP_BLACKLIST_LOCKED = Component.translatable("gui.golem_logix.valve.tip.blacklist_locked").withStyle(ChatFormatting.GOLD);
    private static final Component TIP_CLEAR_SLOT = Component.translatable("gui.golem_logix.valve.tip.clear_slot").withStyle(ChatFormatting.DARK_GRAY);
    private static final Component TIP_RENAME_DISK = Component.translatable("gui.golem_logix.valve.tip.rename_disk");

    private GolemButton modeButton;
    private GolemButton equalButton;
    private GolemButton fuzzyButton;
    private GolemButton fromDiskButton;
    private GolemButton voidAllButton;
    private GolemButton clearButton;
    private InlineNameEditor nameEditor;

    public CryoVoidValveScreen(CryoVoidValveMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, CryoVoidValveMenu.IMAGE_WIDTH, CryoVoidValveMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 10;
        this.titleLabelY = 5;
        this.inventoryLabelX = CryoVoidValveMenu.GRID_X;
        this.inventoryLabelY = 156;

        int by = topPos + 27;
        modeButton = addRenderableWidget(new GolemButton(
                leftPos + 29, by, 29, 16,
                () -> menu.isBlacklist() ? BTN_DENY : BTN_ALLOW,
                () -> menu.isBlacklist() ? TIP_MODE_DENY : TIP_MODE_ALLOW,
                menu::hasDisk,
                b -> { menuButton(CryoVoidValveMenu.BUTTON_MODE); setFocused(null); }) {
            @Override
            protected int highlightColor() {
                return menu.isBlacklist() ? DENY_BRIGHT : GolemGui.CYAN;
            }

            @Override
            protected int idleEdgeColor() {
                return menu.isBlacklist() ? DENY_ACCENT : GolemGui.BRASS;
            }

            @Override
            protected int fillTint() {
                return menu.isBlacklist() ? DENY_TINT : 0;
            }
        });

        equalButton = addRenderableWidget(new GolemButton(
                leftPos + 59, by, 28, 16,
                () -> BTN_EQUAL,
                () -> menu.isBlacklist() ? TIP_EQUAL_LOCKED : TIP_EQUAL,
                () -> !menu.isBlacklist() && menu.isEqual(),
                b -> { menuButton(CryoVoidValveMenu.BUTTON_EQUAL); setFocused(null); }));

        fuzzyButton = addRenderableWidget(new GolemButton(
                leftPos + 88, by, 28, 16,
                () -> BTN_FUZZY, () -> TIP_FUZZY,
                () -> menu.isItemDisk() && menu.isFuzzy(),
                b -> { menuButton(CryoVoidValveMenu.BUTTON_FUZZY); setFocused(null); }));

        fromDiskButton = addRenderableWidget(new GolemButton(
                leftPos + 117, by, 33, 16,
                () -> BTN_FROM_DISK, () -> TIP_FROM_DISK,
                () -> false,
                b -> { menuButton(CryoVoidValveMenu.BUTTON_FROM_DISK); setFocused(null); }));

        voidAllButton = addRenderableWidget(new GolemButton(
                leftPos + 151, by, 26, 16,
                () -> BTN_VOID_ALL,
                () -> menu.isBlacklist() ? TIP_VOID_LOCKED : TIP_VOID_ALL,
                menu::allFilledVoid,
                b -> { menuButton(CryoVoidValveMenu.BUTTON_TOGGLE_VOID_ALL); setFocused(null); }));

        clearButton = addRenderableWidget(new GolemButton(
                leftPos + 178, by, 24, 16,
                () -> BTN_CLEAR, () -> TIP_CLEAR,
                () -> false,
                b -> { menuButton(CryoVoidValveMenu.BUTTON_CLEAR); setFocused(null); }));

        nameEditor = new InlineNameEditor(
                font,
                menu.containerId,
                leftPos + imageWidth - 24, topPos + 3, 14, 10,
                leftPos + 10, topPos + 13, imageWidth - 20, 12,
                () -> {
                    String cur = menu.currentDiskCustomName();
                    return cur.isEmpty() ? TIP_RENAME_DISK
                            : TIP_RENAME_DISK.copy().append("\n").append(Component.literal(cur).withStyle(ChatFormatting.AQUA));
                },
                menu::hasDisk,
                menu::currentDiskCustomName,
                saved -> {},
                this::addRenderableWidget);

        updateButtons();
    }

    private void updateButtons() {
        boolean hasDisk = menu.hasDisk();
        boolean blacklist = menu.isBlacklist();
        boolean hasFilters = menu.filledCount() > 0;
        if (modeButton != null) {
            modeButton.active = hasDisk;
            equalButton.active = hasDisk && !blacklist && hasFilters;
            fuzzyButton.active = menu.isItemDisk();
            fromDiskButton.active = hasDisk;
            voidAllButton.active = hasDisk && !blacklist && hasFilters;
            clearButton.active = hasDisk && (hasFilters || menu.isFuzzy() || menu.isEqual() || blacklist);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
        if (nameEditor != null) {
            nameEditor.tick();
        }
    }

    @Override
    protected boolean labelFluidGhosts() {
        return false;
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Live attachment status strip (replaced by inline cassette nameplate editor while renaming)
        if (nameEditor != null && nameEditor.isEditing()) {
            nameEditor.renderBackground(g);
        } else {
            int sx = leftPos + 10;
            int sy = topPos + 14;
            int sw = imageWidth - 20;
            GolemGui.inset(g, sx, sy, sw, 10);
            boolean attached = menu.isAttached();
            GolemGui.statusLamp(g, sx + 3, sy + 2, attached ? GolemGui.GREEN : AMBER, attached ? GREEN_SPEC : AMBER_SPEC);
            Component statusText = attached ? STATUS_ATTACHED : STATUS_STANDALONE;
            int statusColor = attached ? GolemGui.GREEN : AMBER;
            GolemGui.drawFitted(g, font, statusText, sx + 12, sy + 1, sw - 15, statusColor, false);
        }

        // Sunken frame around the 9x6 filter grid
        GolemGui.inset(g, leftPos + CryoVoidValveMenu.GRID_X - 1, topPos + CryoVoidValveMenu.GRID_Y - 1,
                DiskPartitionData.COLS * 18 + 2, DiskPartitionData.ROWS * 18 + 2);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, imageWidth - titleLabelX - 28, GolemGui.PARCHMENT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (nameEditor != null && nameEditor.mouseClicked(event)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (nameEditor != null && nameEditor.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (nameEditor != null && nameEditor.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Subtle brass cassette outline in slot 0 when empty
        if (!menu.getSlot(CryoVoidValveMenu.DISK_SLOT).hasItem()) {
            int dx = leftPos + CryoVoidValveMenu.DISK_X;
            int dy = topPos + CryoVoidValveMenu.DISK_Y;
            g.fill(dx + 2, dy + 3, dx + 14, dy + 13, 0xFF2A1E15);
            g.fill(dx + 3, dy + 4, dx + 13, dy + 5, GolemGui.BRASS_DARK);
            g.fill(dx + 4, dy + 7, dx + 7, dy + 10, GolemGui.CYAN_DARK);
            g.fill(dx + 9, dy + 7, dx + 12, dy + 10, GolemGui.CYAN_DARK);
        }

        // Purple-cyan glowing border under items for every slot marked Void Overflow (Whitelist mode only)
        long mask = menu.voidMask();
        if (!menu.isBlacklist() && mask != 0L) {
            for (int i = 0; i < CryoVoidValveMenu.FILTER_COUNT; i++) {
                if ((mask & (1L << i)) == 0L) {
                    continue;
                }
                Slot slot = menu.getSlot(CryoVoidValveMenu.FILTER_START + i);
                if (!slot.hasItem()) {
                    continue;
                }
                drawVoidFrame(g, leftPos + slot.x - 1, topPos + slot.y - 1);
            }
        }
    }

    private static void drawVoidFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 1, VOID_BORDER);
        g.fill(x, y + 17, x + 18, y + 18, VOID_BORDER);
        g.fill(x, y, x + 1, y + 18, VOID_BORDER);
        g.fill(x + 17, y, x + 18, y + 18, VOID_BORDER);
        g.fill(x + 1, y + 1, x + 17, y + 17, VOID_FILL);
        // Cyan corner accents
        g.fill(x, y, x + 3, y + 1, GolemGui.CYAN);
        g.fill(x, y, x + 1, y + 3, GolemGui.CYAN);
        g.fill(x + 15, y, x + 18, y + 1, GolemGui.CYAN);
        g.fill(x + 17, y, x + 18, y + 3, GolemGui.CYAN);
        g.fill(x, y + 17, x + 3, y + 18, GolemGui.CYAN);
        g.fill(x, y + 15, x + 1, y + 18, GolemGui.CYAN);
        g.fill(x + 15, y + 17, x + 18, y + 18, GolemGui.CYAN);
        g.fill(x + 17, y + 15, x + 18, y + 18, GolemGui.CYAN);
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (menu.isFilterSlot(slot.index) && slot.hasItem() && menu.isVoidSlot(slot.index - CryoVoidValveMenu.FILTER_START)) {
            // Crisp glowing corner void marker over the slot item
            g.fill(slot.x, slot.y, slot.x + 4, slot.y + 4, 0xE01A0826);
            g.fill(slot.x, slot.y, slot.x + 3, slot.y + 3, VOID_BORDER);
            g.fill(slot.x + 1, slot.y + 1, slot.x + 2, slot.y + 2, GolemGui.CYAN_CORE);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && menu.isFilterSlot(hoveredSlot.index) && hoveredSlot.getItem() == stack) {
            int fi = hoveredSlot.index - CryoVoidValveMenu.FILTER_START;
            lines = new ArrayList<>(lines);
            if (menu.isBlacklist()) {
                lines.add(TIP_BLACKLIST_LOCKED);
            } else {
                lines.add(menu.isVoidSlot(fi) ? TIP_VOID_ON : TIP_VOID_OFF);
                lines.add(TIP_TOGGLE_VOID);
            }
            lines.add(TIP_CLEAR_SLOT);
        }
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateButtons();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem()) {
            if (hoveredSlot.index == CryoVoidValveMenu.DISK_SLOT) {
                g.setTooltipForNextFrame(font, TIP_DISK_SLOT, mouseX, mouseY);
            } else if (menu.isFilterSlot(hoveredSlot.index) && menu.hasDisk()) {
                Component tip = menu.isBlacklist()
                        ? (menu.isFluidDisk() ? TIP_EMPTY_FLUID_DENY : TIP_EMPTY_ITEM_DENY)
                        : (menu.isFluidDisk() ? TIP_EMPTY_FLUID : TIP_EMPTY_ITEM);
                g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
            }
        }
    }
}
