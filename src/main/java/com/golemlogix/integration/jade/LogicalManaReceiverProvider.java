package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for a Logical Mana Receiver (both halves): Mana buffer, Source/s cap, Spark state, and status. */
public enum LogicalManaReceiverProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "logical_mana_receiver");
    private static final String TAG = "golem_logix_logical_mana_receiver";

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
        t.putInt("rate", be.ratePerSecond());
        t.putInt("status", be.status());
        t.putBoolean("spark", be.hasAttachedSpark());
        data.put(TAG, t);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!accessor.getServerData().contains(TAG)) {
            return;
        }
        CompoundTag t = accessor.getServerData().getCompound(TAG);
        int mana = t.getInt("mana");
        int maxMana = Math.max(1, t.getInt("maxMana"));
        int rate = Math.max(1, t.getInt("rate"));
        int status = t.contains("status") ? t.getInt("status") : LogicalManaReceiverBlockEntity.STATUS_WAITING_MANA;
        boolean spark = t.getBoolean("spark");

        tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.mana", mana, maxMana)
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.rate", rate)
                .withStyle(ChatFormatting.DARK_AQUA));
        if (spark) {
            tooltip.add(Component.translatable("jade.golem_logix.mana_receiver.spark_attached")
                    .withStyle(ChatFormatting.GOLD));
        }

        ChatFormatting statusColor = switch (status) {
            case LogicalManaReceiverBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA,
                 LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        tooltip.add(Component.translatable("gui.golem_logix.mana_receiver.status." + status)
                .withStyle(statusColor));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
