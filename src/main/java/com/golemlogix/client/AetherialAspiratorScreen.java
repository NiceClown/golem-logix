package com.golemlogix.client;

import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.menu.AetherialAspiratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Walnut-and-brass 54-slot (9x6) filter and settings GUI for the {@code Aetherial Aspirator} (212x252).
 */
public class AetherialAspiratorScreen extends GolemScreen<AetherialAspiratorMenu> {
    private static final int AMBER = 0xFFE6A84C;
    private static final int AMBER_TINT = 0x38D89238;
    private static final int DENY_ACCENT = 0xFFE06A44;
    private static final int DENY_BRIGHT = 0xFFFF8860;
    private static final int DENY_TINT = 0x48D84E3A;

    private static final Component BTN_ACTIVE = Component.translatable("gui.golem_logix.aspirator.btn.active");
    private static final Component BTN_PAUSED = Component.translatable("gui.golem_logix.aspirator.btn.paused");
    private static final Component BTN_GOLEM_ON = Component.translatable("gui.golem_logix.aspirator.btn.golem_on");
    private static final Component BTN_GOLEM_OFF = Component.translatable("gui.golem_logix.aspirator.btn.golem_off");
    private static final Component BTN_ALLOW = Component.translatable("gui.golem_logix.aspirator.btn.allow");
    private static final Component BTN_DENY = Component.translatable("gui.golem_logix.aspirator.btn.deny");
    private static final Component BTN_FUZZY = Component.translatable("gui.golem_logix.aspirator.btn.fuzzy");
    private static final Component BTN_CLEAR = Component.translatable("gui.golem_logix.aspirator.btn.clear");
    private static final Component BTN_BACK = Component.literal("\u2190");

    private static final Component TIP_ACTIVE = Component.translatable("gui.golem_logix.aspirator.tip.active");
    private static final Component TIP_PAUSED = Component.translatable("gui.golem_logix.aspirator.tip.paused");
    private static final Component TIP_RADIUS_DEC = Component.translatable("gui.golem_logix.aspirator.tip.radius_dec");
    private static final Component TIP_RADIUS_INC = Component.translatable("gui.golem_logix.aspirator.tip.radius_inc");
    private static final Component TIP_GOLEM_ON = Component.translatable("gui.golem_logix.aspirator.tip.golem_on");
    private static final Component TIP_GOLEM_OFF = Component.translatable("gui.golem_logix.aspirator.tip.golem_off");
    private static final Component TIP_ALLOW = Component.translatable("gui.golem_logix.aspirator.tip.allow");
    private static final Component TIP_DENY = Component.translatable("gui.golem_logix.aspirator.tip.deny");
    private static final Component TIP_FUZZY = Component.translatable("gui.golem_logix.aspirator.tip.fuzzy");
    private static final Component TIP_CLEAR = Component.translatable("gui.golem_logix.aspirator.tip.clear");
    private static final Component TIP_BACK = Component.translatable("gui.golem_logix.aspirator.tip.back");
    private static final Component TIP_BACK_INTERFACE = Component.translatable("gui.golem_logix.aspirator.tip.back_interface");
    private static final Component TIP_EMPTY_ALLOW = Component.translatable("gui.golem_logix.aspirator.tip.empty_allow");
    private static final Component TIP_EMPTY_DENY = Component.translatable("gui.golem_logix.aspirator.tip.empty_deny");
    private static final Component TIP_CLEAR_SLOT = Component.translatable("gui.golem_logix.aspirator.tip.clear_slot")
            .withStyle(ChatFormatting.DARK_GRAY);

    private GolemButton radiusDecBtn;
    private GolemButton radiusIncBtn;
    private GolemButton clearBtn;

    public AetherialAspiratorScreen(AetherialAspiratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, AetherialAspiratorMenu.IMAGE_WIDTH, AetherialAspiratorMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 10;
        this.titleLabelY = 5;
        this.inventoryLabelX = AetherialAspiratorMenu.GRID_X;
        this.inventoryLabelY = 161;

        if (menu.hasBackButton()) {
            addRenderableWidget(new GolemButton(
                    leftPos + imageWidth - 26, topPos + 3, 18, 11,
                    () -> BTN_BACK, () -> menu.fromInterface() ? TIP_BACK_INTERFACE : TIP_BACK, () -> false,
                    b -> { menuButton(AetherialAspiratorMenu.BUTTON_BACK); setFocused(null); }));
        }

        // Row 1 (y = 16): Active/Paused | Radius (- [Nm] +) | Golem ON/OFF
        int r1y = topPos + 16;
        addRenderableWidget(new GolemButton(
                leftPos + 10, r1y, 54, 15,
                () -> menu.isEnabled() ? BTN_ACTIVE : BTN_PAUSED,
                () -> menu.isEnabled() ? TIP_ACTIVE : TIP_PAUSED,
                menu::isEnabled,
                b -> { menuButton(AetherialAspiratorMenu.BUTTON_TOGGLE_ENABLED); setFocused(null); }) {
            @Override
            protected int highlightColor() {
                return menu.isEnabled() ? GolemGui.CYAN : AMBER;
            }

            @Override
            protected int idleEdgeColor() {
                return menu.isEnabled() ? GolemGui.BRASS : AMBER;
            }

            @Override
            protected int fillTint() {
                return menu.isEnabled() ? 0 : AMBER_TINT;
            }
        });

        radiusDecBtn = addRenderableWidget(new GolemButton(
                leftPos + 67, r1y, 14, 15,
                () -> Component.literal("-"), () -> TIP_RADIUS_DEC, () -> false,
                b -> {
                    boolean shift = Minecraft.getInstance().hasShiftDown();
                    menuButton(shift ? AetherialAspiratorMenu.BUTTON_RADIUS_MIN : AetherialAspiratorMenu.BUTTON_RADIUS_DEC);
                    setFocused(null);
                }));

        radiusIncBtn = addRenderableWidget(new GolemButton(
                leftPos + 123, r1y, 14, 15,
                () -> Component.literal("+"), () -> TIP_RADIUS_INC, () -> false,
                b -> {
                    boolean shift = Minecraft.getInstance().hasShiftDown();
                    menuButton(shift ? AetherialAspiratorMenu.BUTTON_RADIUS_MAX : AetherialAspiratorMenu.BUTTON_RADIUS_INC);
                    setFocused(null);
                }));

        addRenderableWidget(new GolemButton(
                leftPos + 140, r1y, 62, 15,
                () -> menu.isShowGolem() ? BTN_GOLEM_ON : BTN_GOLEM_OFF,
                () -> menu.isShowGolem() ? TIP_GOLEM_ON : TIP_GOLEM_OFF,
                menu::isShowGolem,
                b -> { menuButton(AetherialAspiratorMenu.BUTTON_TOGGLE_GOLEM); setFocused(null); }));

        // Row 2 (y = 33): Allow/Deny | Fuzzy | Clear | Filter count inset
        int r2y = topPos + 33;
        addRenderableWidget(new GolemButton(
                leftPos + 10, r2y, 56, 15,
                () -> menu.isBlacklist() ? BTN_DENY : BTN_ALLOW,
                () -> menu.isBlacklist() ? TIP_DENY : TIP_ALLOW,
                () -> true,
                b -> { menuButton(AetherialAspiratorMenu.BUTTON_TOGGLE_MODE); setFocused(null); }) {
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

        addRenderableWidget(new GolemButton(
                leftPos + 69, r2y, 48, 15,
                () -> BTN_FUZZY, () -> TIP_FUZZY,
                menu::isFuzzy,
                b -> { menuButton(AetherialAspiratorMenu.BUTTON_TOGGLE_FUZZY); setFocused(null); }));

        clearBtn = addRenderableWidget(new GolemButton(
                leftPos + 120, r2y, 42, 15,
                () -> BTN_CLEAR, () -> TIP_CLEAR,
                () -> false,
                b -> { menuButton(AetherialAspiratorMenu.BUTTON_CLEAR); setFocused(null); }));

        updateButtons();
    }

    private void updateButtons() {
        int r = menu.radius();
        if (radiusDecBtn != null) {
            radiusDecBtn.active = r > AspiratorConfigData.MIN_RADIUS;
        }
        if (radiusIncBtn != null) {
            radiusIncBtn.active = r < AspiratorConfigData.MAX_RADIUS;
        }
        if (clearBtn != null) {
            clearBtn.active = menu.filledCount() > 0;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Radius readout inset between '-' and '+'
        int rx = leftPos + 82;
        int ry = topPos + 16;
        GolemGui.inset(g, rx, ry, 40, 15);
        Component radLabel = Component.translatable("gui.golem_logix.aspirator.radius_short", menu.radius());
        GolemGui.drawFittedCentered(g, font, radLabel, rx + 20, ry + 4, 36, GolemGui.CYAN, false);

        // Filter count readout inset on the right of Row 2
        int cx = leftPos + 165;
        int cy = topPos + 33;
        GolemGui.inset(g, cx, cy, 37, 15);
        int count = menu.filledCount();
        Component countLabel = count == 0
                ? Component.translatable("gui.golem_logix.aspirator.count.all")
                : Component.literal(count + "/" + AetherialAspiratorMenu.FILTER_COUNT);
        int countColor = count == 0 ? GolemGui.PARCHMENT_DIM : (menu.isBlacklist() ? DENY_BRIGHT : GolemGui.CYAN);
        GolemGui.drawFittedCentered(g, font, countLabel, cx + 18, cy + 4, 33, countColor, false);

        // Sunken frame around the 9x6 filter grid
        GolemGui.inset(g, leftPos + AetherialAspiratorMenu.GRID_X - 1, topPos + AetherialAspiratorMenu.GRID_Y - 1,
                AspiratorConfigData.COLS * 18 + 2, AspiratorConfigData.ROWS * 18 + 2);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        if (menu.lockedMenuSlot() >= 0 && menu.lockedMenuSlot() < menu.slots.size()) {
            Slot lock = menu.slots.get(menu.lockedMenuSlot());
            GolemGui.slotSelected(g, leftPos + lock.x - 1, topPos + lock.y - 1);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int maxTitleW = menu.hasBackButton() ? imageWidth - titleLabelX - 32 : imageWidth - titleLabelX - 10;
        GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, maxTitleW, GolemGui.PARCHMENT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && menu.isFilterSlot(hoveredSlot.index) && hoveredSlot.getItem() == stack) {
            lines = new ArrayList<>(lines);
            lines.add(TIP_CLEAR_SLOT);
        }
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateButtons();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem()
                && menu.isFilterSlot(hoveredSlot.index)) {
            g.setTooltipForNextFrame(font, menu.isBlacklist() ? TIP_EMPTY_DENY : TIP_EMPTY_ALLOW, mouseX, mouseY);
        }
    }
}
