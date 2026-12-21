package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.system.DiskStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for the Copper Reel Rewinder: direction, accelerator count, active cassette, and status. */
public enum ReelRewinderProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "copper_reel_rewinder");
    private static final String TAG = "golem_logix_reel_rewinder";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ReelRewinderBlockEntity be)) {
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putInt("dir", be.directionMode());
            t.putInt("speed", be.speedCount());
            t.putInt("status", be.menuData().get(3));
            ItemStack disk = be.getActive().getItem(0);
            if (DiskStorage.isDisk(disk)) {
                t.putBoolean("hasDisk", true);
                t.putBoolean("fluid", DiskStorage.isFluidDisk(disk));
                t.putLong("stored", DiskStorage.storedItems(disk));
                t.putInt("cap", DiskStorage.capacity(disk));
            } else if (ReelRewinderBlockEntity.isAnyMusicDisc(disk)) {
                t.putBoolean("hasMusicDisc", true);
                t.putInt("stored", be.activeDiscProgress());
                t.putInt("cap", com.golemlogix.system.ReelRewinderMath.DISC_RECORD_SOURCE);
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
        int dir = t.getIntOr("dir", ReelRewinderBlockEntity.REEL_TO_NETWORK);
        int speed = t.getIntOr("speed", 0);
        int status = t.getIntOr("status", ReelRewinderBlockEntity.STATUS_NO_DISK);
        boolean hasMusicDisc = t.getBooleanOr("hasMusicDisc", false);

        String dirKey = hasMusicDisc
                ? "gui.golem_logix.rewinder.dir.disc_record"
                : (dir == ReelRewinderBlockEntity.REEL_TO_NETWORK
                        ? "gui.golem_logix.rewinder.dir.reel_to_net"
                        : "gui.golem_logix.rewinder.dir.net_to_reel");
        tooltip.add(Component.translatable("jade.golem_logix.rewinder.dir", Component.translatable(dirKey))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("jade.golem_logix.rewinder.accelerators", speed, 28)
                .withStyle(ChatFormatting.GRAY));

        if (t.getBooleanOr("hasDisk", false)) {
            boolean fluid = t.getBooleanOr("fluid", false);
            long stored = t.getLongOr("stored", 0L);
            int cap = t.getIntOr("cap", 0);
            String key = fluid ? "jade.golem_logix.rewinder.cassette_fluid" : "jade.golem_logix.rewinder.cassette_item";
            tooltip.add(Component.translatable(key, stored, cap).withStyle(ChatFormatting.GOLD));
        } else if (hasMusicDisc) {
            int stored = t.getIntOr("stored", 0);
            int cap = t.getIntOr("cap", com.golemlogix.system.ReelRewinderMath.DISC_RECORD_SOURCE);
            tooltip.add(Component.translatable("jade.golem_logix.rewinder.disc_recording", stored, cap).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("jade.golem_logix.rewinder.no_cassette").withStyle(ChatFormatting.DARK_GRAY));
        }

        ChatFormatting statusColor = switch (status) {
            case ReelRewinderBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case ReelRewinderBlockEntity.STATUS_OFFLINE, ReelRewinderBlockEntity.STATUS_NO_SOURCE -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        String statusKey = hasMusicDisc && status == ReelRewinderBlockEntity.STATUS_WORKING
                ? "gui.golem_logix.rewinder.status.disc_working"
                : "gui.golem_logix.rewinder.status." + status;
        tooltip.add(Component.translatable(statusKey).withStyle(statusColor));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
