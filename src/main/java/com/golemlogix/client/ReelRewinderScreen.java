package com.golemlogix.client;

import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.menu.ReelRewinderMenu;
import com.golemlogix.system.DiskStorage;
import com.golemlogix.system.ReelRewinderMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Screen for the Copper Reel Rewinder: input queue on the left, active cassette deck and controls in the middle,
 * finished cassettes on the right, upgrade column outside right, redstone button on the left.
 */
public class ReelRewinderScreen extends GolemScreen<ReelRewinderMenu> {
    public static final int BAR_X = 36, BAR_Y = 41, BAR_W = 104, BAR_H = 6;
    private static final int BAR_FILL_ITEM = 0xFF38C8D6;
    private static final int BAR_FILL_FLUID = 0xFF3E8BE8;
    private static final int BAR_FILL_DISC = 0xFFE6A84C;
    private static final int BAR_HIGHLIGHT = 0xFFB8F4FA;
    private static final int BAR_HIGHLIGHT_DISC = 0xFFFFE6A8;

    private GolemButton directionButton;
    private GolemButton policyButton;

    public ReelRewinderScreen(ReelRewinderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, ReelRewinderMenu.IMAGE_WIDTH, ReelRewinderMenu.IMAGE_HEIGHT);
    }

    private boolean isMusicDiscActive() {
        return ReelRewinderBlockEntity.isAnyMusicDisc(menu.activeDisk());
    }

    @Override
    protected void init() {
        super.init();
        directionButton = addRenderableWidget(new GolemButton(leftPos + 34, topPos + 60, 108, 14,
                () -> isMusicDiscActive()
                        ? Component.translatable("gui.golem_logix.rewinder.dir.disc_record")
                        : Component.translatable(menu.directionMode() == ReelRewinderBlockEntity.REEL_TO_NETWORK
                                ? "gui.golem_logix.rewinder.dir.reel_to_net"
                                : "gui.golem_logix.rewinder.dir.net_to_reel"),
                () -> Component.translatable(isMusicDiscActive()
                        ? "gui.golem_logix.rewinder.dir.disc_tip"
                        : "gui.golem_logix.rewinder.dir.tip"),
                () -> false,
                b -> menuButton(ReelRewinderMenu.BUTTON_DIRECTION)));

        policyButton = addRenderableWidget(new GolemButton(leftPos + 34, topPos + 77, 64, 14,
                () -> Component.translatable(menu.completionPolicy() == ReelRewinderBlockEntity.WHEN_DONE
                        ? "gui.golem_logix.rewinder.policy.when_done"
                        : "gui.golem_logix.rewinder.policy.when_idle"),
                () -> Component.translatable(isMusicDiscActive()
                        ? "gui.golem_logix.rewinder.dir.disc_tip"
                        : (menu.completionPolicy() == ReelRewinderBlockEntity.WHEN_DONE
                                ? "gui.golem_logix.rewinder.policy.when_done.tip"
                                : "gui.golem_logix.rewinder.policy.when_idle.tip")),
                () -> !isMusicDiscActive() && menu.completionPolicy() == ReelRewinderBlockEntity.WHEN_IDLE,
                b -> menuButton(ReelRewinderMenu.BUTTON_POLICY)));

        addRenderableWidget(new GolemButton(leftPos + 100, topPos + 77, 42, 14,
                () -> Component.translatable("gui.golem_logix.rewinder.eject"),
                () -> Component.translatable("gui.golem_logix.rewinder.eject.tip"),
                () -> false,
                b -> menuButton(ReelRewinderMenu.BUTTON_EJECT)));

        addRedstoneButton(menu::redstoneMode);
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean disc = isMusicDiscActive();
        if (directionButton != null) {
            directionButton.active = !disc;
        }
        if (policyButton != null) {
            policyButton.active = !disc;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtonStates();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateButtonStates();
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // Center readout frame
        GolemGui.inset(g, leftPos + 32, topPos + 16, 112, 42);
        // Active cassette fill bar
        GolemGui.inset(g, leftPos + BAR_X - 1, topPos + BAR_Y - 1, BAR_W + 2, BAR_H + 2);
        int fillW = Math.clamp(Math.round(BAR_W * (menu.fillPermille() / 1000.0f)), 0, BAR_W);
        if (fillW > 0) {
            ItemStack disk = menu.activeDisk();
            boolean musicDisc = ReelRewinderBlockEntity.isAnyMusicDisc(disk);
            int color = musicDisc ? BAR_FILL_DISC : (DiskStorage.isFluidDisk(disk) ? BAR_FILL_FLUID : BAR_FILL_ITEM);
            int hi = musicDisc ? BAR_HIGHLIGHT_DISC : BAR_HIGHLIGHT;
            g.fill(leftPos + BAR_X, topPos + BAR_Y, leftPos + BAR_X + fillW, topPos + BAR_Y + BAR_H, color);
            g.fill(leftPos + BAR_X, topPos + BAR_Y, leftPos + BAR_X + fillW, topPos + BAR_Y + 1, hi);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int status = menu.status();
        int color = switch (status) {
            case ReelRewinderBlockEntity.STATUS_WORKING -> GolemGui.GREEN;
            case ReelRewinderBlockEntity.STATUS_IDLE, ReelRewinderBlockEntity.STATUS_NO_DISK -> GolemGui.PARCHMENT_DIM;
            case ReelRewinderBlockEntity.STATUS_REDSTONE, ReelRewinderBlockEntity.STATUS_OUTPUT_FULL -> GolemGui.COPPER;
            default -> GolemGui.RED;
        };
        ItemStack disk = menu.activeDisk();
        boolean musicDisc = ReelRewinderBlockEntity.isAnyMusicDisc(disk);
        String statusKey = musicDisc && status == ReelRewinderBlockEntity.STATUS_WORKING
                ? "gui.golem_logix.rewinder.status.disc_working"
                : "gui.golem_logix.rewinder.status." + status;
        Component statusText = Component.translatable(statusKey);
        GolemGui.drawFitted(g, font, statusText, 36, 49, 104, color);

        // Compact throughput caption to left/right of active slot
        int speed = menu.speedCount();
        boolean isFluid = !musicDisc && DiskStorage.isFluidDisk(disk);
        int perOp = musicDisc ? ReelRewinderMath.discSourcePerOperation(speed)
                : (isFluid ? ReelRewinderMath.fluidPerOperation(speed) : ReelRewinderMath.itemsPerOperation(speed));
        int interval = ReelRewinderMath.interval(speed);
        String formattedRate = ReelRewinderMath.formatPerTick(perOp, interval);
        String rate = musicDisc ? formattedRate + " Src/t"
                : (isFluid ? formattedRate + " mB/t" : formattedRate + "/t");
        GolemGui.drawFitted(g, font, Component.literal(rate), 35, 25, 42, musicDisc ? BAR_FILL_DISC : GolemGui.CYAN);

        int cap = menu.activeCapacity();
        if (cap > 0) {
            String pct = (menu.fillPermille() / 10) + "%";
            GolemGui.drawFitted(g, font, Component.literal(pct), 100, 25, 40, GolemGui.PARCHMENT);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + BAR_X - 1 && mouseX < leftPos + BAR_X + BAR_W + 1
                && mouseY >= topPos + BAR_Y - 1 && mouseY < topPos + BAR_Y + BAR_H + 1) {
            int cap = menu.activeCapacity();
            if (cap > 0) {
                ItemStack disk = menu.activeDisk();
                boolean musicDisc = ReelRewinderBlockEntity.isAnyMusicDisc(disk);
                boolean fluid = !musicDisc && DiskStorage.isFluidDisk(disk);
                String tipKey = musicDisc ? "gui.golem_logix.rewinder.bar_disc"
                        : (fluid ? "gui.golem_logix.rewinder.bar_fluid" : "gui.golem_logix.rewinder.bar_item");
                GolemGui.tooltip(g, font, Component.translatable(tipKey, menu.activeStored(), cap)
                        .withStyle(musicDisc ? ChatFormatting.GOLD : ChatFormatting.AQUA), mouseX, mouseY);
            }
        }
    }
}
