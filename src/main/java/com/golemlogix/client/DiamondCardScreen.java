package com.golemlogix.client;

import com.golemlogix.items.DiamondPunchCardItem;
import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.menu.DiamondCardMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Walnut, aged-brass, and diamond-cyan routing configuration screen for {@link DiamondPunchCardItem}.
 * Clicking any non-empty input tile cycles its target machine face (Left = next, Right = prev, Middle = Default).
 */
public class DiamondCardScreen extends GolemScreen<DiamondCardMenu> {
    private static final int GRID_X = 12;
    private static final int GRID_Y = 20;
    private static final int TILE = 24;
    private static final int GAP = 3;
    private static final int STEP = TILE + GAP;

    private static final int ARROW_X = 97;
    private static final int ARROW_Y = 53;

    private static final int OUT_X = 126;
    private static final int OUT_Y = 26;
    private static final int OUT_STEP = 22;

    private GolemButton resetButton;

    public DiamondCardScreen(DiamondCardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, DiamondCardMenu.IMAGE_WIDTH, DiamondCardMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        resetButton = addRenderableWidget(new GolemButton(
                leftPos + 12, topPos + 104, 74, 16,
                () -> Component.translatable("gui.golem_logix.diamond_card.reset"),
                () -> Component.translatable("gui.golem_logix.diamond_card.reset_tooltip"),
                () -> false,
                b -> menuButton(DiamondCardMenu.BUTTON_RESET_ALL)));
        addRenderableWidget(new ClearPatternButton(
                leftPos + 90, topPos + 104, 74, 16,
                () -> Component.translatable("gui.golem_logix.diamond_card.clear"),
                () -> Component.translatable("gui.golem_logix.diamond_card.clear_tooltip"),
                b -> menuButton(DiamondCardMenu.BUTTON_CLEAR_PATTERN)));
        updateButtons();
    }

    private void updateButtons() {
        if (resetButton != null) {
            resetButton.active = menu.supportsRouting() && menu.hasAnyFaceOverride();
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Subtle diamond-cyan jewel accent beside the header title
        int jx = leftPos + imageWidth - 15;
        int jy = topPos + 7;
        g.fill(jx + 1, jy, jx + 4, jy + 5, GolemGui.CYAN);
        g.fill(jx, jy + 1, jx + 5, jy + 4, GolemGui.CYAN);
        g.fill(jx + 2, jy + 2, jx + 3, jy + 3, GolemGui.CYAN_CORE);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        GolemGui.drawFitted(g, font, title, titleLabelX, titleLabelY, imageWidth - titleLabelX - 18, GolemGui.PARCHMENT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GolemGui.PARCHMENT, false);
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        updateButtons();
        List<ItemStack> inputs = menu.inputs();
        List<ItemStack> outputs = menu.outputs();
        boolean routing = menu.supportsRouting();

        // 3x3 interactive input routing tiles
        for (int i = 0; i < DiamondCardMenu.INPUT_SLOTS; i++) {
            int tx = leftPos + GRID_X + (i % 3) * STEP;
            int ty = topPos + GRID_Y + (i / 3) * STEP;
            ItemStack in = i < inputs.size() ? inputs.get(i) : ItemStack.EMPTY;
            boolean active = !in.isEmpty();
            Direction face = active && routing ? menu.faceFor(i) : null;
            boolean hovered = active && routing
                    && mouseX >= tx && mouseX < tx + TILE && mouseY >= ty && mouseY < ty + TILE;

            // Tile frame
            GolemGui.inset(g, tx, ty, TILE, TILE);
            if (active && routing) {
                int rim = hovered ? GolemGui.CYAN_CORE : (face != null ? faceTextColor(face) : GolemGui.BRASS_DARK);
                g.fill(tx, ty, tx + TILE, ty + 1, rim);
                g.fill(tx, ty + TILE - 1, tx + TILE, ty + TILE, rim);
                g.fill(tx, ty, tx + 1, ty + TILE, rim);
                g.fill(tx + TILE - 1, ty, tx + TILE, ty + TILE, rim);
                if (hovered) {
                    g.fill(tx + 1, ty + 1, tx + TILE - 1, ty + TILE - 1, 0x2638D9D6);
                }
            }

            if (active) {
                drawPreviewItem(g, in, tx + 4, ty + 1);
                if (routing) {
                    // Bottom face badge strip
                    int bg = faceBadgeBg(face);
                    int fg = faceTextColor(face);
                    g.fill(tx + 1, ty + TILE - 8, tx + TILE - 1, ty + TILE - 1, bg);
                    String badge = DiamondPunchCardItem.faceBadge(face);
                    g.pose().pushMatrix();
                    g.pose().translate(tx + TILE / 2f, ty + TILE - 7.5f);
                    g.pose().scale(0.68f, 0.68f);
                    g.centeredText(font, badge, 0, 0, fg);
                    g.pose().popMatrix();
                }
            }
        }

        // Brass-and-cyan arrow
        GolemGui.craftingArrow(g, leftPos + ARROW_X, topPos + ARROW_Y, 20, 12, 1.0);

        // Up to 3 output preview slots
        for (int i = 0; i < 3; i++) {
            int ox = leftPos + OUT_X;
            int oy = topPos + OUT_Y + i * OUT_STEP;
            GolemGui.slot(g, ox - 1, oy - 1);
            if (i < outputs.size() && !outputs.get(i).isEmpty()) {
                drawPreviewItem(g, outputs.get(i), ox, oy);
            }
        }

        // Subtle diamond-cyan lock ring around the held card slot in player inventory
        int lockedIdx = menu.lockedMenuSlot();
        if (lockedIdx >= 0 && lockedIdx < menu.slots.size()) {
            Slot s = menu.slots.get(lockedIdx);
            GolemGui.slotSelected(g, leftPos + s.x - 1, topPos + s.y - 1);
        }

        // Mode hint if this card is not a Machine Processing pattern
        if (!routing) {
            Component note = Component.translatable("gui.golem_logix.diamond_card.processing_only");
            GolemGui.drawFittedCentered(g, font, note, leftPos + 135, topPos + 92, 66, GolemGui.PARCHMENT_DIM, false);
        }
    }

    private void drawPreviewItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (FluidIcons.drawGhost(g, font, stack, x, y, true)) {
            return;
        }
        g.item(stack, x, y);
        if (stack.getCount() > 1) {
            g.itemDecorations(font, stack, x, y);
        }
    }

    private int inputTileAt(double mouseX, double mouseY) {
        for (int i = 0; i < DiamondCardMenu.INPUT_SLOTS; i++) {
            int tx = leftPos + GRID_X + (i % 3) * STEP;
            int ty = topPos + GRID_Y + (i / 3) * STEP;
            if (mouseX >= tx && mouseX < tx + TILE && mouseY >= ty && mouseY < ty + TILE) {
                return i;
            }
        }
        return -1;
    }

    private int outputSlotAt(double mouseX, double mouseY) {
        for (int i = 0; i < 3; i++) {
            int ox = leftPos + OUT_X - 1;
            int oy = topPos + OUT_Y + i * OUT_STEP - 1;
            if (mouseX >= ox && mouseX < ox + 18 && mouseY >= oy && mouseY < oy + 18) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (menu.supportsRouting()) {
            int slot = inputTileAt(event.x(), event.y());
            List<ItemStack> inputs = menu.inputs();
            if (slot >= 0 && slot < inputs.size() && !inputs.get(slot).isEmpty()) {
                int button = event.button();
                int action = switch (button) {
                    case 0 -> DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + slot;
                    case 1 -> DiamondCardMenu.BUTTON_CYCLE_PREV_BASE + slot;
                    case 2 -> DiamondCardMenu.BUTTON_RESET_SLOT_BASE + slot;
                    default -> -1;
                };
                if (action >= 0) {
                    menuButton(action);
                    if (minecraft != null) {
                        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (menu.getCarried().isEmpty()) {
            int inIdx = inputTileAt(mouseX, mouseY);
            List<ItemStack> inputs = menu.inputs();
            if (inIdx >= 0 && inIdx < inputs.size() && !inputs.get(inIdx).isEmpty()) {
                ItemStack in = inputs.get(inIdx);
                List<Component> lines = new ArrayList<>();
                lines.add(previewHeader(in));
                if (menu.supportsRouting()) {
                    Direction face = menu.faceFor(inIdx);
                    lines.add(Component.translatable("gui.golem_logix.diamond_card.tooltip.side",
                                    DiamondPunchCardItem.faceLabel(face))
                            .withStyle(face != null ? ChatFormatting.AQUA : ChatFormatting.GOLD));
                    lines.add(Component.translatable("gui.golem_logix.diamond_card.tooltip.controls")
                            .withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(Component.translatable("gui.golem_logix.diamond_card.processing_only_tip")
                            .withStyle(ChatFormatting.GRAY));
                }
                g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
                return;
            }
            int outIdx = outputSlotAt(mouseX, mouseY);
            List<ItemStack> outputs = menu.outputs();
            if (outIdx >= 0 && outIdx < outputs.size() && !outputs.get(outIdx).isEmpty()) {
                ItemStack out = outputs.get(outIdx);
                g.setComponentTooltipForNextFrame(font, List.of(previewHeader(out)), mouseX, mouseY);
                return;
            }
        }
        super.extractTooltip(g, mouseX, mouseY);
    }

    private static Component previewHeader(ItemStack stack) {
        if (FluidGhostItem.is(stack)) {
            FluidStack f = FluidGhostItem.fluid(stack);
            return Component.literal(f.getAmount() + " mB ").append(f.getHoverName()).withStyle(ChatFormatting.WHITE);
        }
        return Component.literal(stack.getCount() + "x ").append(stack.getHoverName()).withStyle(ChatFormatting.WHITE);
    }

    private static int faceTextColor(@Nullable Direction face) {
        if (face == null) {
            return GolemGui.PARCHMENT_DIM;
        }
        return switch (face) {
            case UP -> GolemGui.CYAN_CORE;
            case DOWN -> 0xFF70B8FF;
            case NORTH -> GolemGui.BRASS_L;
            case SOUTH -> 0xFFFF9B6A;
            case EAST -> GolemGui.GREEN;
            case WEST -> 0xFFD4A8FF;
        };
    }

    private static int faceBadgeBg(@Nullable Direction face) {
        if (face == null) {
            return 0xFF241A12;
        }
        return switch (face) {
            case UP -> 0xFF144E54;
            case DOWN -> 0xFF163254;
            case NORTH -> 0xFF4D3712;
            case SOUTH -> 0xFF4D2414;
            case EAST -> 0xFF184A28;
            case WEST -> 0xFF3E2258;
        };
    }

    /** Danger-accented brass button for erasing the encoded pattern. */
    private static final class ClearPatternButton extends GolemButton {
        ClearPatternButton(int x, int y, int w, int h, java.util.function.Supplier<Component> label,
                           java.util.function.Supplier<Component> tooltip, OnPress onPress) {
            super(x, y, w, h, label, tooltip, () -> false, onPress);
        }

        @Override
        protected int highlightColor() {
            return GolemGui.RED;
        }

        @Override
        protected int idleEdgeColor() {
            return GolemGui.RED_DARK;
        }

        @Override
        protected int fillTint() {
            return 0x24E05A4F;
        }
    }
}
