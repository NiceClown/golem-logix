package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.system.LogicalManaReceiverMath;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for a Logical Mana Receiver (both halves): Mana buffer, Source/s output, Spark state, and status. */
public enum LogicalManaReceiverProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "logical_mana_receiver");
    private static final String TAG = "golem_logix_logical_mana_receiver";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            LogicalManaReceiverBlockEntity be = LogicalManaReceiverBlock.entityOf(
                    accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
            if (be == null) {
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putInt("mana", be.currentMana());
            t.putInt("maxMana", be.maxMana());
            t.putInt("rate", be.maxSourcePerSecond());
            t.putBoolean("spark", be.hasAttachedSpark());
            t.putInt("status", be.status());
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
        int mana = t.getIntOr("mana", 0);
        int maxMana = Math.max(1, t.getIntOr("maxMana", LogicalManaReceiverMath.DEFAULT_MANA_BUFFER));
        int rate = t.getIntOr("rate", LogicalManaReceiverMath.DEFAULT_BASE_SOURCE_PER_SECOND);
        boolean spark = t.getBooleanOr("spark", false);
        int status = t.getIntOr("status", LogicalManaReceiverBlockEntity.STATUS_WAITING_MANA);

        tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.mana", mana, maxMana)
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.rate", rate)
                .withStyle(ChatFormatting.DARK_AQUA));
        if (spark) {
            tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.spark_attached")
                    .withStyle(ChatFormatting.GREEN));
        }

        ChatFormatting statusColor = switch (status) {
            case LogicalManaReceiverBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG,
                 LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        tooltip.add(Component.translatable("gui.golem_logix.mana_receiver.status." + status)
                .withStyle(statusColor));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
