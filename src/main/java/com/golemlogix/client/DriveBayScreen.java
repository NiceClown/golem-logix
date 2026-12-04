package com.golemlogix.client;

import com.golemlogix.menu.DriveBayMenu;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.items.MagneticDiskItem;
import com.golemlogix.system.DiskStorage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class DriveBayScreen extends GolemScreen<DriveBayMenu> {
    private static final int INFO_X = 8, INFO_W = 54;
    private Summary frameSummary;

    public DriveBayScreen(DriveBayMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, DriveBayMenu.IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        addPriorityPanel(114, 18, menu::getPriority);
    }

    /** Cassette summary to the left of the display: how many disks there are and how full the item and fluid ones are. */
    private record Summary(int disks, long itemStored, long itemCapacity, long fluidStored, long fluidCapacity) {
    }

    private Summary summary() {
        int disks = 0;
        long is = 0, ic = 0, fs = 0, fc = 0;
        for (int i = 0; i < CopperDriveBayBlockEntity.SLOTS && i < menu.slots.size(); i++) {
            ItemStack d = menu.slots.get(i).getItem();
            if (d.isEmpty()) {
                continue;
            }
            disks++;
            // the fill comes from the synced counter on the disk itself: disk contents exist only on the server
            if (DiskStorage.isFluidDisk(d)) {
                fs += MagneticDiskItem.getStoredCount(d);
                fc += DiskStorage.capacity(d);
            } else {
                is += MagneticDiskItem.getStoredCount(d);
                ic += DiskStorage.capacity(d);
            }
        }
        return new Summary(disks, is, ic, fs, fc);
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        // the cabinet's glass door with brass shelves between the cassette rows
        int rows = DriveBayMenu.ROWS;
        GolemGui.inset(g, leftPos + 66, topPos + 15, 44, rows * 18 + 8);
        for (int row = 1; row < rows; row++) {
            int y = topPos + 19 + row * 18 - 2;
            g.fill(leftPos + 67, y, leftPos + 109, y + 1, GolemGui.BRASS_DARK);
        }
        // summary on the left: two fill counters (cached for extractLabels in the same frame)
        Summary s = summary();
        frameSummary = s;
        GolemGui.bar(g, leftPos + INFO_X, topPos + 58, INFO_W, 8, s.itemCapacity > 0 ? (double) s.itemStored / s.itemCapacity : 0, GolemGui.BRASS);
        GolemGui.bar(g, leftPos + INFO_X, topPos + 90, INFO_W, 8, s.fluidCapacity > 0 ? (double) s.fluidStored / s.fluidCapacity : 0, GolemGui.CYAN);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        Summary s = frameSummary != null ? frameSummary : summary();
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.drive_bay.cassettes"), INFO_X, 20, INFO_W, GolemGui.PARCHMENT);
        GolemGui.drawFitted(g, font, s.disks + " / " + CopperDriveBayBlockEntity.SLOTS, INFO_X, 31, INFO_W, GolemGui.CYAN, false);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.drive_bay.items"), INFO_X, 47, INFO_W, GolemGui.PARCHMENT);
        GolemGui.drawFitted(g, font, GolemGui.formatCount(s.itemStored) + "/" + GolemGui.formatCount(s.itemCapacity), INFO_X, 69, INFO_W, GolemGui.BRASS_L, false);
        GolemGui.drawFitted(g, font, Component.translatable("gui.golem_logix.drive_bay.fluids"), INFO_X, 79, INFO_W, GolemGui.PARCHMENT);
        GolemGui.drawFitted(g, font, GolemGui.formatBuckets(s.fluidStored) + "/" + GolemGui.formatBuckets(s.fluidCapacity) + "B", INFO_X, 101, INFO_W, GolemGui.CYAN, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + INFO_X && mouseX < leftPos + INFO_X + INFO_W) {
            Summary s = frameSummary != null ? frameSummary : summary();
            if (mouseY >= topPos + 46 && mouseY < topPos + 78) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.info.items",
                        String.format(java.util.Locale.ROOT, "%,d", s.itemStored),
                        String.format(java.util.Locale.ROOT, "%,d", s.itemCapacity)), mouseX, mouseY);
            } else if (mouseY >= topPos + 78 && mouseY < topPos + 111) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.golem_logix.info.fluids",
                        String.format(java.util.Locale.ROOT, "%,d", s.fluidStored),
                        String.format(java.util.Locale.ROOT, "%,d", s.fluidCapacity)), mouseX, mouseY);
            }
        }
    }
}
