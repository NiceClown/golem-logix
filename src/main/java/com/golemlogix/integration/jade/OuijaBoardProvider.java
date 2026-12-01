package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for a Spirit-Fire Ouija Crucible: Spirit-Fire charges (X/16), craft progress %, and status. */
public enum OuijaBoardProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "ouija_board");
    private static final String TAG = "golem_logix_ouija_board";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof OuijaBoardBlockEntity be)) {
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putInt("fire", be.fireCharges());
            t.putInt("maxFire", be.maxFireCharges());
            int maxProg = Math.max(1, be.maxProgress());
            int pct = (int) Math.round(100.0 * Math.clamp(be.progress() / (double) maxProg, 0.0, 1.0));
            t.putInt("progressPct", pct);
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
        int fire = t.getIntOr("fire", 0);
        int maxFire = t.getIntOr("maxFire", 16);
        int pct = t.getIntOr("progressPct", 0);
        int status = t.getIntOr("status", OuijaBoardBlockEntity.STATUS_NO_INPUT);

        tooltip.add(Component.translatable("jade.golem_logix.ouija_board.fire", fire, maxFire)
                .withStyle(fire > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        tooltip.add(Component.translatable("jade.golem_logix.ouija_board.progress", pct)
                .withStyle(pct > 0 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));

        ChatFormatting statusColor = switch (status) {
            case OuijaBoardBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case OuijaBoardBlockEntity.STATUS_NO_INPUT, OuijaBoardBlockEntity.STATUS_REDSTONE -> ChatFormatting.GOLD;
            default -> ChatFormatting.RED;
        };
        tooltip.add(Component.translatable("gui.golem_logix.ouija_board.status." + status)
                .withStyle(statusColor));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
