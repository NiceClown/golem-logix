package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.system.DiskStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

/** Jade overlay for Copper Reel Cabinet: lists custom-named magnetic cassettes cleanly when present. */
public enum DriveBayProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "copper_drive_bay");
    private static final String TAG = "golem_logix_drive_bay";
    private static final int MAX_SHOWN = 4;

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            CopperDriveBayBlockEntity bay = CopperDriveBayBlock.entityOf(
                    accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
            if (bay == null) {
                return;
            }
            ListTag names = new ListTag();
            for (int i = 0; i < CopperDriveBayBlockEntity.SLOTS; i++) {
                ItemStack disk = bay.getContainer().getItem(i);
                if (!DiskStorage.isDisk(disk)) {
                    continue;
                }
                Component custom = disk.get(DataComponents.CUSTOM_NAME);
                if (custom != null && !custom.getString().isEmpty()) {
                    names.add(StringTag.valueOf(custom.getString()));
                }
            }
            if (!names.isEmpty()) {
                CompoundTag t = new CompoundTag();
                t.put("names", names);
                data.put(TAG, t);
            }
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!accessor.getServerData().contains(TAG)) {
            return;
        }
        ListTag list = accessor.getServerData().getCompoundOrEmpty(TAG).getListOrEmpty("names");
        if (list.isEmpty()) {
            return;
        }
        List<String> names = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            String s = list.getStringOr(i, "");
            if (!s.isEmpty()) {
                names.add(s);
            }
        }
        if (names.isEmpty()) {
            return;
        }
        int shown = Math.min(MAX_SHOWN, names.size());
        MutableComponent joined = Component.empty();
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                joined.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
            }
            joined.append(Component.literal(names.get(i)).withStyle(ChatFormatting.AQUA));
        }
        if (names.size() > shown) {
            joined.append(Component.literal(" +" + (names.size() - shown)).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("jade.golem_logix.drive_bay.cassettes", joined).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
