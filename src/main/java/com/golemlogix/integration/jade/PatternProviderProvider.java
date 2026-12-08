package com.golemlogix.integration.jade;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade overlay for Stamping Gateway: shows its custom nameplate when renamed. */
public enum PatternProviderProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "pattern_provider");
    private static final String TAG = "golem_logix_pattern_provider";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof PatternProviderBlockEntity be)) {
            return;
        }
        Component custom = be.getCustomName();
        if (custom != null && !custom.getString().isEmpty()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", custom.getString());
            data.put(TAG, t);
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        String name = "";
        if (accessor.getServerData().contains(TAG)) {
            name = accessor.getServerData().getCompound(TAG).getString("name");
        } else if (accessor.getBlockEntity() instanceof PatternProviderBlockEntity be && be.getCustomName() != null) {
            name = be.getCustomName().getString();
        }
        if (!name.isEmpty()) {
            tooltip.add(Component.translatable("jade.golem_logix.provider.name",
                    Component.literal(name).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
