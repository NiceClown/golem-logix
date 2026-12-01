package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PrometheusCageBlockEntity;
import com.golemlogix.blocks.PrometheusCageBlock;
import com.golemlogix.items.SpiritGemItem.SpiritTier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

/** Jade overlay lines for a Prometheus Cage (both halves): Spirit tier, durability %, output rate/s, queue, and status. */
public enum PrometheusCageProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "prometheus_cage");
    private static final String TAG = "golem_logix_prometheus_cage";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            PrometheusCageBlockEntity be = PrometheusCageBlock.entityOf(
                    accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
            if (be == null) {
                return;
            }
            CompoundTag t = new CompoundTag();
            SpiritTier tier = be.activeTier();
            t.putInt("tierId", tier != null ? tier.dataId() : 0);
            t.putInt("dur", be.activeDurability());
            t.putInt("maxDur", be.activeMaxDurability());
            t.putInt("rateTenths", (int) Math.round(be.ratePerSecond() * 10.0));
            t.putBoolean("queue", be.hasQueuedGem());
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
        int tierId = t.getIntOr("tierId", 0);
        int dur = t.getIntOr("dur", 0);
        int maxDur = t.getIntOr("maxDur", 0);
        double ratePerSec = t.getIntOr("rateTenths", 0) / 10.0;
        boolean hasQueue = t.getBooleanOr("queue", false);
        int status = t.getIntOr("status", PrometheusCageBlockEntity.STATUS_NO_GEM);

        if (tierId > 0) {
            SpiritTier tier = SpiritTier.byDataId(tierId);
            ChatFormatting tierColor = tier != null ? tier.color() : ChatFormatting.AQUA;
            int pct = maxDur > 0 ? (int) Math.round(100.0 * dur / maxDur) : 0;
            Component tierName = Component.translatable("gui.golem_logix.prometheus_cage.tier." + tierId);
            tooltip.add(Component.translatable("jade.golem_logix.prometheus_cage.spirit", tierName, dur, maxDur)
                    .append(Component.literal(" (" + pct + "%)"))
                    .withStyle(tierColor));
        } else {
            tooltip.add(Component.translatable("gui.golem_logix.prometheus_cage.tier.0")
                    .withStyle(ChatFormatting.GRAY));
        }

        String rateStr = String.format(Locale.ROOT,
                ratePerSec == Math.rint(ratePerSec) ? "%.0f" : "%.1f", ratePerSec);
        tooltip.add(Component.translatable("jade.golem_logix.prometheus_cage.rate", rateStr)
                .withStyle(ChatFormatting.AQUA));

        if (hasQueue) {
            tooltip.add(Component.translatable("jade.golem_logix.prometheus_cage.queue")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        ChatFormatting statusColor = switch (status) {
            case PrometheusCageBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case PrometheusCageBlockEntity.STATUS_DISABLED_BY_CONFIG,
                 PrometheusCageBlockEntity.STATUS_NO_OCCULTISM -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        tooltip.add(Component.translatable("gui.golem_logix.prometheus_cage.status." + status)
                .withStyle(statusColor));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
