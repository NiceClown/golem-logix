package com.golemlogix.items;

import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class MagneticDiskItem extends Item {
    private final int capacity;
    private final boolean isFluid;
    private final String formattedCapacity;

    public MagneticDiskItem(int capacity, boolean isFluid, Properties properties) {
        super(properties.stacksTo(1));
        this.capacity = capacity;
        this.isFluid = isFluid;
        this.formattedCapacity = isFluid ? formatWithCommas(capacity) + " mB" : formatWithCommas(capacity);
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isFluid() {
        return isFluid;
    }

    public static int getStoredCount(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.STORED.get(), 0);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getStoredCount(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Mth.clamp(Math.round(13.0F * getStoredCount(stack) / (float) capacity), 1, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float f = Math.max(0.0F, 1.0F - getStoredCount(stack) / (float) capacity);
        // teal -> amber -> red as it fills
        return Mth.hsvToRgb(0.5F * f, 0.8F, 0.95F);
    }

    private static String formatWithCommas(int value) {
        String s = Integer.toString(value);
        int minIndex = value < 0 ? 1 : 0;
        if (s.length() - minIndex <= 3) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s);
        for (int i = sb.length() - 3; i > minIndex; i -= 3) {
            sb.insert(i, ',');
        }
        return sb.toString();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String formattedStored = formatWithCommas(getStoredCount(stack));

        if (isFluid) {
            tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.fluid_capacity", formattedStored + " mB", formattedCapacity)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.item_capacity", formattedStored, formattedCapacity)
                    .withStyle(ChatFormatting.GOLD));
            tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.no_type_limit")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }

        DiskPartitionData part = stack.get(ModDataComponents.DISK_PARTITION.get());
        if (part != null) {
            int filters = part.filterCount();
            if (filters > 0) {
                if (part.blacklist()) {
                    tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.partitioned_blacklist", filters, DiskPartitionData.SLOTS)
                            .withStyle(ChatFormatting.RED));
                } else {
                    tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.partitioned_whitelist", filters, DiskPartitionData.SLOTS)
                            .withStyle(ChatFormatting.AQUA));
                    if (part.equal()) {
                        tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.equal_quotas")
                                .withStyle(ChatFormatting.GREEN));
                    }
                    int voids = part.voidCount();
                    if (voids > 0) {
                        tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.void_overflow", voids)
                                .withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                }
            } else if (part.blacklist()) {
                tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.mode_blacklist")
                        .withStyle(ChatFormatting.RED));
            }
            if (!isFluid && part.fuzzy()) {
                tooltipComponents.add(Component.translatable("tooltip.golem_logix.disk.fuzzy")
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
