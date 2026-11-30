package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoPumpBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay lines for the standalone Cryo-Pump: water tank, catalyst frost charge, output rate, and status. */
public enum CryoPumpProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "cryo_pump");
    private static final String TAG = "golem_logix_cryo_pump";

    public enum Server implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CryoPumpBlockEntity be)) {
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putInt("water", be.waterAmount());
            t.putInt("waterCap", CryoPumpBlockEntity.WATER_CAPACITY);
            t.putInt("charge", be.catalystCharge());
            t.putInt("chargeMax", be.catalystMax());
            boolean disabled = be.status() == CryoPumpBlockEntity.STATUS_MAGIC_MOD_PRESENT
                    || be.status() == CryoPumpBlockEntity.STATUS_DISABLED_BY_CONFIG;
            t.putInt("rate", disabled ? 0 : be.ratePerSecond());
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
        int water = t.getIntOr("water", 0);
        int waterCap = t.getIntOr("waterCap", CryoPumpBlockEntity.WATER_CAPACITY);
        int charge = t.getIntOr("charge", 0);
        int chargeMax = t.getIntOr("chargeMax", 0);
        int rate = t.getIntOr("rate", 0);
        int status = t.getIntOr("status", CryoPumpBlockEntity.STATUS_NO_WATER);

        tooltip.add(Component.translatable("jade.golem_logix.cryo_pump.water", water, waterCap)
                .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("jade.golem_logix.cryo_pump.catalyst", charge, chargeMax)
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("jade.golem_logix.cryo_pump.rate", rate)
                .withStyle(ChatFormatting.AQUA));
        ChatFormatting statusColor = switch (status) {
            case CryoPumpBlockEntity.STATUS_WORKING -> ChatFormatting.GREEN;
            case CryoPumpBlockEntity.STATUS_MAGIC_MOD_PRESENT, CryoPumpBlockEntity.STATUS_DISABLED_BY_CONFIG -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        tooltip.add(Component.translatable("gui.golem_logix.cryo_pump.status." + status).withStyle(statusColor));
    }

    @Override
    public Identifier getUid() {
        return UID;
    }
}
