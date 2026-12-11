package com.golemlogix.client;

import com.google.common.base.Suppliers;
import com.golemlogix.crafting.CraftingJob;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.CalculatorMenu;
import com.golemlogix.network.CalculatorStatusPayload;
import com.golemlogix.network.CancelCraftingJobPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.function.Supplier;

public class CalculatorScreen extends GolemScreen<CalculatorMenu> {
    private static final Supplier<ItemStack> ICON_COPROCESSOR = Suppliers.memoize(() -> new ItemStack(ModBlocks.COOLING_COPROCESSOR.get()));
    private static final Supplier<ItemStack> ICON_COMPRESSED = Suppliers.memoize(() -> new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));

    public CalculatorScreen(CalculatorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, CalculatorMenu.IMAGE_WIDTH, CalculatorMenu.IMAGE_HEIGHT);
    }

    private GolemButton cancel;

    private boolean canCancel() {
        return menu.clientStatus != null && menu.clientStatus.state() >= 0 && !menu.clientStatus.helping();
    }

    @Override
    protected void init() {
        super.init();
        cancel = addRenderableWidget(new GolemButton(leftPos + 58, topPos + 112, 60, 14,
                Component.translatable("gui.golem_logix.calc.cancel"),
                b -> {
                    if (canCancel() && menu.clientStatus.jobId() != 0L) {
                        ClientPacketDistributor.sendToServer(new CancelCraftingJobPayload(menu.containerId, -1, menu.clientStatus.jobId()));
                    }
                }));
        cancel.visible = canCancel();
        addRedstoneButton(menu::redstoneMode);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // "Abort" only when this calculator owns an active job (not idle or lending steps)
        cancel.visible = canCancel();
    }

    /** A 10x10 item icon with a number to the right; returns x after the label. */
    private int smallIcon(GuiGraphicsExtractor g, ItemStack icon, int x, int y, String count, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.625f, 0.625f);
        g.item(icon, 0, 0);
        g.pose().popMatrix();
        g.text(font, count, x + 12, y + 1, color, false);
        return x + 12 + font.width(count);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        CalculatorStatusPayload s = menu.clientStatus;
        if (s == null) {
            return;
        }
        // Hover tooltip on the job status line when active
        if (s.state() >= 0 && mouseX >= leftPos + 14 && mouseX < leftPos + 162 && mouseY >= topPos + 39 && mouseY < topPos + 50) {
            Component stComp = s.helping()
                    ? Component.translatable("gui.golem_logix.calc.helping")
                    : Component.translatable("gui.golem_logix.calc.status." + status(s.state()).name().toLowerCase(Locale.ROOT));
            g.setTooltipForNextFrame(font, stComp, mouseX, mouseY);
            return;
        }
        // Hover tooltips on contents items inside the calculator frame
        int cx = leftPos + 13;
        int cy = topPos + 76;
        if (mouseY >= cy && mouseY < cy + 16 && mouseX >= cx) {
            int idx = (mouseX - cx) / 19;
            int rem = (mouseX - cx) % 19;
            if (idx >= 0 && idx < Math.min(8, s.contents().size()) && rem < 16) {
                ItemStack item = s.contents().get(idx);
                if (!item.isEmpty()) {
                    g.setTooltipForNextFrame(font, item, mouseX, mouseY);
                    return;
                }
            }
        }
        // tooltip for the speed-up line
        if (mouseX >= leftPos + 8 && mouseX < leftPos + 168 && mouseY >= topPos + 98 && mouseY < topPos + 111) {
            g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.calc.power", s.coprocessors(), s.workers()),
                    mouseX, mouseY);
        }
    }

    /** Job state colour (shared by the calculator and the Recipe Monitor). */
    public static int statusColor(CraftingJob.Status st) {
        return switch (st) {
            case RUNNING, DONE, DELIVERING -> GolemGui.GREEN;
            case WAITING_MACHINE -> GolemGui.CYAN;
            case PAUSED -> GolemGui.COPPER;
            default -> GolemGui.RED;
        };
    }

    public static CraftingJob.Status status(int ordinal) {
        CraftingJob.Status[] all = CraftingJob.Status.values();
        return all[Math.max(0, Math.min(ordinal, all.length - 1))];
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        CalculatorStatusPayload s = menu.clientStatus;
        GolemGui.inset(g, leftPos + 8, topPos + 18, 160, 78);
        // text inside a frame 160 px wide: long lines wrap or get cut
        if (s == null) {
            g.textWithWordWrap(font, Component.translatable("gui.golem_logix.calc.waiting"), leftPos + 14, topPos + 24, 148, GolemGui.PARCHMENT);
            return;
        }

        int x = leftPos + 14;
        int y = topPos + 24;
        if (!s.online() && s.state() < 0) {
            g.textWithWordWrap(font, Component.translatable("gui.golem_logix.calc.offline"), x, y, 148, GolemGui.RED);
        } else if (s.state() < 0) {
            g.textWithWordWrap(font, Component.translatable("gui.golem_logix.calc.idle"), x, y, 148, GolemGui.CYAN);
        } else {
            ItemStack target = s.target();
            if (!target.isEmpty()) {
                if (!FluidIcons.drawGhost(g, font, target, x, y - 3, false)) {
                    g.item(target, x, y - 3);
                }
                GolemGui.drawFitted(g, font, s.amount() + "x " + target.getHoverName().getString(), x + 20, y + 1, 128, GolemGui.PARCHMENT, false);
            }
            CraftingJob.Status st = status(s.state());
            if (!s.online()) {
                GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.calc.offline"), x, y + 16, 148, GolemGui.RED);
            } else if (s.helping()) {
                GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.calc.helping"), x, y + 16, 148, GolemGui.CYAN);
            } else {
                GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.calc.status." + st.name().toLowerCase(Locale.ROOT)), x, y + 16, 148, statusColor(st));
            }
            double frac = s.total() <= 0 ? 0 : (double) s.done() / s.total();
            GolemGui.bar(g, x, y + 28, 148, 10, frac, GolemGui.CYAN_DARK);
            g.centeredText(font, s.done() + " / " + s.total(), x + 74, y + 29, GolemGui.PARCHMENT);
            if (s.awaiting() > 0) {
                GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.calc.awaiting", s.awaiting()),
                        x, y + 41, 148, GolemGui.PARCHMENT);
            }
        }
        // speed-up: icons of placed and compressed coprocessors with counts, crafts per second on the right
        int compressed = Math.max(0, (s.workers() - com.golemlogix.blockentity.CryoCalculatorBlockEntity.BASE_WORKERS
                - com.golemlogix.blockentity.CryoCalculatorBlockEntity.WORKERS_PER_COPROCESSOR * s.coprocessors())
                / com.golemlogix.blockentity.CryoCalculatorBlockEntity.WORKERS_PER_COMPRESSED);
        int color = s.online() ? GolemGui.PARCHMENT : GolemGui.RED;
        int px = leftPos + 10, py = topPos + 100;
        px = smallIcon(g, ICON_COPROCESSOR.get(), px, py, "" + s.coprocessors(), color);
        smallIcon(g, ICON_COMPRESSED.get(), px + 6, py, "" + compressed, color);
        Component steps = Component.translatable("gui.golem_logix.calc.steps", s.workers());
        g.text(font, steps, leftPos + 166 - font.width(steps), py + 1, color, false);

        // the contents stay inside the frame (bottom at 96), icons keep a pixel away from it, numbers do not stick out past the edge
        int cx = leftPos + 13;
        int cy = topPos + 76;
        int i = 0;
        for (ItemStack c : s.contents()) {
            if (i >= 8) {
                break;
            }
            if (!FluidIcons.drawGhost(g, font, c, cx + i * 19, cy, true)) {
                g.item(c, cx + i * 19, cy);
                g.itemDecorations(font, c, cx + i * 19, cy);
            }
            i++;
        }
    }
}
