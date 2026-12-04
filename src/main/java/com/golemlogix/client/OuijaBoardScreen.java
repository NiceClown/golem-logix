package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.menu.OuijaBoardMenu;
import com.golemlogix.system.SourceHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Spirit-Fire Ouija Crucible window: Igniter & Demon's Dream Fruit catalyst slots on the left with a
 * Brewing-Stand-style Spirit-Fire charge gauge, craft progress arrow from Input to Output, Source cost & pace readout,
 * status banner, and upgrade column + Redstone control button.
 */
public class OuijaBoardScreen extends GolemScreen<OuijaBoardMenu> {
    private static final int FIRE_BAR_X = 10, FIRE_BAR_Y = 21, FIRE_BAR_W = 10, FIRE_BAR_H = 48;
    public static final int ARROW_X = 83, ARROW_Y = 39, ARROW_W = 38, ARROW_H = 12;
    private static final int INFO_X = 81, INFO_Y = 16, INFO_W = 87, INFO_H = 20;
    private static final int STATUS_X = 8, STATUS_Y = 72, STATUS_W = 160, STATUS_H = 13;

    private static final int SPIRIT_FIRE_DARK = 0xFF1A6C98;
    private static final int SPIRIT_FIRE_BRIGHT = 0xFF38D9E8;
    private static final int SPIRIT_FIRE_CORE = 0xFF9CF8FF;

    private static final Supplier<ItemStack> ICON_HOPPER = Suppliers.memoize(() -> new ItemStack(Items.HOPPER));
    private static final Supplier<ItemStack> ICON_CHEST = Suppliers.memoize(() -> new ItemStack(Items.CHEST));
    private static final Supplier<ItemStack> HINT_IGNITER = Suppliers.memoize(() -> new ItemStack(Items.FLINT_AND_STEEL));
    private static final Supplier<ItemStack> HINT_CATALYST = Suppliers.memoize(() -> {
        Item item = BuiltInRegistries.ITEM.getOptional(OuijaBoardBlockEntity.DATURA_ID).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    });

    public OuijaBoardScreen(OuijaBoardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, OuijaBoardMenu.IMAGE_WIDTH, OuijaBoardMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addSideButton(() -> menu.autoOutput() ? ICON_HOPPER.get() : ICON_CHEST.get(),
                () -> Component.translatable("gui.golem_logix.auto_output.title").append("\n")
                        .append(Component.translatable(menu.autoOutput() ? "gui.golem_logix.auto_output.on" : "gui.golem_logix.auto_output.off")
                                .withStyle(ChatFormatting.AQUA)).append("\n")
                        .append(Component.translatable("gui.golem_logix.auto_output.hint").withStyle(ChatFormatting.GRAY)),
                () -> true, menu::autoOutput, OuijaBoardMenu.BUTTON_AUTO_OUTPUT);
        addRedstoneButton(menu::redstoneMode);
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int fire = menu.fireCharges();
        int maxFire = menu.maxFireCharges();
        double fireFrac = Math.clamp(fire / (double) maxFire, 0.0, 1.0);
        boolean working = menu.isWorking();

        // Brewing-Stand-style vertical Spirit-Fire bar to the left of Igniter/Catalyst
        int fx = leftPos + FIRE_BAR_X, fy = topPos + FIRE_BAR_Y;
        GolemGui.inset(g, fx, fy, FIRE_BAR_W, FIRE_BAR_H);
        int innerH = FIRE_BAR_H - 2;
        int filledH = (int) Math.round(innerH * fireFrac);
        if (filledH > 0) {
            int topY = fy + 1 + innerH - filledH;
            g.fill(fx + 1, topY, fx + FIRE_BAR_W - 1, fy + FIRE_BAR_H - 1, SPIRIT_FIRE_DARK);
            g.fill(fx + 2, topY, fx + FIRE_BAR_W - 2, fy + FIRE_BAR_H - 1, SPIRIT_FIRE_BRIGHT);
            g.fill(fx + 3, topY, fx + FIRE_BAR_W - 3, Math.min(fy + FIRE_BAR_H - 1, topY + 2), SPIRIT_FIRE_CORE);
        }
        for (int k = 1; k < 4; k++) {
            int ty = fy + 1 + innerH * k / 4;
            g.fill(fx + FIRE_BAR_W - 4, ty, fx + FIRE_BAR_W - 1, ty + 1, GolemGui.BRASS_DARK);
        }

        // Animated flame / Spirit-Fire pipe connecting Igniter (26,22) <-> Catalyst (26,52) -> Input (62,37)
        int pipeX = leftPos + OuijaBoardMenu.IGNITER_X + 7;
        int pipeTop = topPos + OuijaBoardMenu.IGNITER_Y + 17;
        int pipeBot = topPos + OuijaBoardMenu.CATALYST_Y - 1;
        int pipeCol = fire > 0 ? SPIRIT_FIRE_BRIGHT : GolemGui.BRASS_DARK;
        g.fill(pipeX, pipeTop, pipeX + 2, pipeBot, GolemGui.BRASS_DARK);
        if (fire > 0) {
            g.fill(pipeX, pipeTop + 1, pipeX + 2, pipeBot - 1, pipeCol);
            // Small animated flame diamond midway between Igniter and Catalyst
            int midY = (pipeTop + pipeBot) / 2;
            int flicker = working ? (int) ((System.currentTimeMillis() / 140L) % 2L) : 0;
            g.fill(pipeX - 2, midY - 2, pipeX + 4, midY + 2, SPIRIT_FIRE_BRIGHT);
            g.fill(pipeX - 1, midY - 3 - flicker, pipeX + 3, midY + 1, SPIRIT_FIRE_CORE);
        }
        // Horizontal conduit from Igniter/Catalyst column to Input slot (62,37)
        int hY = topPos + OuijaBoardMenu.INPUT_Y + 7;
        g.fill(leftPos + OuijaBoardMenu.IGNITER_X + 17, hY, leftPos + OuijaBoardMenu.INPUT_X - 1, hY + 2,
                fire > 0 ? SPIRIT_FIRE_BRIGHT : GolemGui.BRASS_DARK);

        // Source cost & pace box above progress arrow
        GolemGui.inset(g, leftPos + INFO_X, topPos + INFO_Y, INFO_W, INFO_H);
        if (menu.sourceShortage()) {
            int ix = leftPos + INFO_X, iy = topPos + INFO_Y;
            g.fill(ix + 1, iy + 1, ix + INFO_W - 1, iy + 2, GolemGui.RED);
            g.fill(ix + 1, iy + INFO_H - 2, ix + INFO_W - 1, iy + INFO_H - 1, GolemGui.RED);
        }

        // Craft progress arrow between Input (62,37) and Output (126,37)
        double progFrac = Math.clamp(menu.progress() / (double) menu.maxProgress(), 0.0, 1.0);
        GolemGui.craftingArrow(g, leftPos + ARROW_X, topPos + ARROW_Y, ARROW_W, ARROW_H, progFrac);

        // Bottom status banner
        GolemGui.inset(g, leftPos + STATUS_X, topPos + STATUS_Y, STATUS_W, STATUS_H);
        if (menu.sourceShortage()) {
            int sx = leftPos + STATUS_X, sy = topPos + STATUS_Y;
            g.fill(sx + 1, sy + 1, sx + STATUS_W - 1, sy + 2, GolemGui.RED);
            g.fill(sx + 1, sy + STATUS_H - 2, sx + STATUS_W - 1, sy + STATUS_H - 1, GolemGui.RED);
        }
    }

    @Override
    protected void renderOverlay(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        if (menu.slots.size() >= 2) {
            if (!menu.slots.get(OuijaBoardBlockEntity.SLOT_IGNITER).hasItem()) {
                int sx = leftPos + OuijaBoardMenu.IGNITER_X;
                int sy = topPos + OuijaBoardMenu.IGNITER_Y;
                g.item(HINT_IGNITER.get(), sx, sy);
                g.fill(sx, sy, sx + 16, sy + 16, 0xA8241A12);
            }
            ItemStack catHint = HINT_CATALYST.get();
            if (!catHint.isEmpty() && !menu.slots.get(OuijaBoardBlockEntity.SLOT_CATALYST).hasItem()) {
                int sx = leftPos + OuijaBoardMenu.CATALYST_X;
                int sy = topPos + OuijaBoardMenu.CATALYST_Y;
                g.item(catHint, sx, sy);
                g.fill(sx, sy, sx + 16, sy + 16, 0xA8241A12);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);

        int sourceCost = SourceHelper.sourceRequired()
                ? (GolemConfig.SPEC.isLoaded() ? GolemConfig.OUIJA_SOURCE_PER_CRAFT.get() : 200)
                : 0;
        Component costComp = Component.translatable("gui.golem_logix.ouija_board.source_cost", sourceCost);
        int costColor = menu.sourceShortage() ? GolemGui.RED : GolemGui.CYAN;
        GolemGui.drawFitted(g, font, costComp, INFO_X + 4, INFO_Y + 2, INFO_W - 8, costColor, false);

        String paceSec = String.format(Locale.ROOT, "%.1f", menu.maxProgress() / 20.0);
        Component paceComp = Component.translatable("gui.golem_logix.ouija_board.pace", paceSec);
        GolemGui.drawFitted(g, font, paceComp, INFO_X + 4, INFO_Y + 11, INFO_W - 8, GolemGui.PARCHMENT_DIM, false);

        int status = menu.status();
        int statusColor = switch (status) {
            case OuijaBoardBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case OuijaBoardBlockEntity.STATUS_NO_INPUT, OuijaBoardBlockEntity.STATUS_REDSTONE -> GolemGui.COPPER;
            default -> GolemGui.RED;
        };
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.ouija_board.status." + status),
                STATUS_X + 4, STATUS_Y + 3, STATUS_W - 8, statusColor, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        boolean overFireBar = mouseX >= leftPos + FIRE_BAR_X && mouseX < leftPos + FIRE_BAR_X + FIRE_BAR_W
                && mouseY >= topPos + FIRE_BAR_Y && mouseY < topPos + FIRE_BAR_Y + FIRE_BAR_H;
        boolean overPipe = mouseX >= leftPos + OuijaBoardMenu.IGNITER_X && mouseX < leftPos + OuijaBoardMenu.IGNITER_X + 16
                && mouseY >= topPos + OuijaBoardMenu.IGNITER_Y + 17 && mouseY < topPos + OuijaBoardMenu.CATALYST_Y;
        if (overFireBar || overPipe) {
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.ouija_board.fire", menu.fireCharges(), menu.maxFireCharges())
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.ouija_board.catalyst_tip", menu.maxFireCharges())
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + INFO_X && mouseX < leftPos + INFO_X + INFO_W
                && mouseY >= topPos + INFO_Y && mouseY < topPos + INFO_Y + INFO_H) {
            int sourceCost = SourceHelper.sourceRequired()
                    ? (GolemConfig.SPEC.isLoaded() ? GolemConfig.OUIJA_SOURCE_PER_CRAFT.get() : 200)
                    : 0;
            String paceSec = String.format(Locale.ROOT, "%.1f", menu.maxProgress() / 20.0);
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.ouija_board.source_cost", sourceCost).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.golem_logix.ouija_board.pace", paceSec).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (mouseX >= leftPos + ARROW_X && mouseX < leftPos + ARROW_X + ARROW_W
                && mouseY >= topPos + ARROW_Y && mouseY < topPos + ARROW_Y + ARROW_H) {
            int pct = (int) Math.round(100.0 * Math.clamp(menu.progress() / (double) Math.max(1, menu.maxProgress()), 0.0, 1.0));
            g.setComponentTooltipForNextFrame(font, List.of(
                    Component.translatable("gui.golem_logix.ouija_board.status." + menu.status()).withStyle(ChatFormatting.GOLD),
                    Component.literal(pct + "%").withStyle(ChatFormatting.AQUA)
            ), mouseX, mouseY);
            return;
        }
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            Component tip = switch (hoveredSlot.index) {
                case OuijaBoardBlockEntity.SLOT_IGNITER ->
                        Component.translatable("gui.golem_logix.ouija_board.igniter_tip");
                case OuijaBoardBlockEntity.SLOT_CATALYST ->
                        Component.translatable("gui.golem_logix.ouija_board.catalyst_tip", menu.maxFireCharges());
                case OuijaBoardBlockEntity.SLOT_INPUT ->
                        Component.translatable("gui.golem_logix.ouija_board.input_tip");
                case OuijaBoardBlockEntity.SLOT_OUTPUT ->
                        Component.translatable("gui.golem_logix.ouija_board.output_tip");
                default -> null;
            };
            if (tip != null) {
                g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
            }
        }
    }
}
