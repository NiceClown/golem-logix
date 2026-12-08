package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.data.DiskPartitionData;
import com.golemlogix.system.DiskStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for the Cryo-Void Relief Valve: attachment state, voiding status, and bench cassette. */
public enum CryoVoidValveProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "cryo_void_valve");
    private static final String TAG = "golem_logix_cryo_void_valve";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CryoVoidValveBlockEntity be)) {
                return;
            }
            CompoundTag t = new CompoundTag();
            boolean attached = be.isAttachedToCabinet();
            boolean active = accessor.getBlockState().hasProperty(GolemProperties.ACTIVE)
                    && accessor.getBlockState().getValue(GolemProperties.ACTIVE);
            t.putBoolean("attached", attached);
            t.putBoolean("active", active);
            t.putBoolean("voiding", be.isVoiding());
            ItemStack disk = be.getDiskSlot().getItem(0);
            if (DiskStorage.isDisk(disk)) {
                DiskPartitionData part = DiskStorage.partition(disk);
                t.putBoolean("hasDisk", true);
                t.putInt("parts", part == null ? 0 : part.filterCount());
                t.putInt("voids", part == null ? 0 : part.voidCount());
                Component custom = disk.get(DataComponents.CUSTOM_NAME);
                if (custom != null && !custom.getString().isEmpty()) {
                    t.putString("diskName", custom.getString());
                }
            }
            data.put(TAG, t);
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
        CompoundTag t = accessor.getServerData().getCompoundOrEmpty(TAG);
        boolean attached = t.getBooleanOr("attached", false);
        boolean active = t.getBooleanOr("active", false);
        boolean voiding = t.getBooleanOr("voiding", false);

        if (attached) {
            tooltip.add(Component.translatable("jade.golem_logix.valve.attached").withStyle(ChatFormatting.AQUA));
            if (voiding) {
                tooltip.add(Component.translatable("jade.golem_logix.valve.voiding").withStyle(ChatFormatting.LIGHT_PURPLE));
            } else if (active) {
                tooltip.add(Component.translatable("jade.golem_logix.valve.armed").withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.add(Component.translatable("jade.golem_logix.valve.offline").withStyle(ChatFormatting.GOLD));
            }
        } else {
            tooltip.add(Component.translatable("jade.golem_logix.valve.standalone").withStyle(ChatFormatting.GRAY));
        }

        if (t.getBooleanOr("hasDisk", false)) {
            String diskName = t.getStringOr("diskName", "");
            if (!diskName.isEmpty()) {
                tooltip.add(Component.translatable("jade.golem_logix.valve.disk_name",
                        Component.literal(diskName).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GOLD));
            }
            int parts = t.getIntOr("parts", 0);
            int voids = t.getIntOr("voids", 0);
            tooltip.add(Component.translatable("jade.golem_logix.valve.disk", parts, voids).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
