package com.golemlogix.data;

import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable configuration snapshot stored on a Brass Setting Caliper ({@code ModDataComponents.CALIPER_SETTINGS}).
 * Keeps the source block id for tooltips/messages and a version-safe NBT payload of machine modes, filters, and upgrade counts.
 */
public record CaliperSettingsData(ResourceLocation sourceBlockId, CompoundTag payload) {
    public static final String KEY_UPGRADES = "Upgrades";
    public static final String KEY_REDSTONE_MODE = "RedstoneMode";
    public static final String KEY_PRIORITY = "Priority";
    public static final String KEY_PROVIDER_OUTPUT = "ProviderOutput";
    public static final String KEY_PROVIDER_BLOCKING = "ProviderBlocking";
    public static final String KEY_FACING = "Facing";
    public static final String KEY_ORDER = "Order";
    public static final String KEY_DENY_LIST = "DenyList";
    public static final String KEY_PERISCOPE_ACCESS = "PeriscopeAccess";
    public static final String KEY_REPLACE_FLUIDS = "ReplaceFluids";
    public static final String KEY_ANNIHILATION_MODE = "AnnihilationMode";
    public static final String KEY_ANNIHILATION_SNEAK = "AnnihilationSneak";
    public static final String KEY_ANNIHILATION_GROWN = "AnnihilationGrown";
    public static final String KEY_FILTERS = "Filters";
    public static final String KEY_INTERFACE_CONFIG = "InterfaceConfig";
    public static final String KEY_INTERFACE_AMOUNTS = "InterfaceAmounts";
    public static final String KEY_INTERFACE_ITEM_MASK = "InterfaceItemModeMask";
    public static final String KEY_INTERFACE_HAS_ASPIRATOR = "InterfaceHasAspirator";
    public static final String KEY_INTERFACE_ASPIRATOR_CONFIG = "InterfaceAspiratorConfig";
    public static final String KEY_MANOMETER_FILTER = "ManometerFilter";
    public static final String KEY_MANOMETER_MODE = "ManometerMode";
    public static final String KEY_MANOMETER_THRESHOLD = "ManometerThreshold";
    public static final String KEY_MANOMETER_HYSTERESIS = "ManometerHysteresis";
    public static final String KEY_REWINDER_DIR = "RewinderDirection";
    public static final String KEY_REWINDER_POLICY = "RewinderPolicy";
    public static final String KEY_MIXER_MODE = "MixerMode";
    public static final String KEY_AUTO_OUTPUT = "AutoOutput";

    public static final Codec<CaliperSettingsData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("source").forGetter(CaliperSettingsData::sourceBlockId),
            CompoundTag.CODEC.fieldOf("payload").forGetter(CaliperSettingsData::payload)
    ).apply(i, CaliperSettingsData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CaliperSettingsData> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CaliperSettingsData::sourceBlockId,
            ByteBufCodecs.COMPOUND_TAG, CaliperSettingsData::payload,
            CaliperSettingsData::new);

    public CaliperSettingsData {
        Objects.requireNonNull(sourceBlockId, "sourceBlockId");
        payload = payload == null ? new CompoundTag() : payload.copy();
    }

    @Override
    public CompoundTag payload() {
        return payload.copy();
    }

    public boolean hasUpgrades() {
        return payload.contains(KEY_UPGRADES, Tag.TAG_COMPOUND);
    }

    public Map<UpgradeType, Integer> upgrades() {
        EnumMap<UpgradeType, Integer> map = new EnumMap<>(UpgradeType.class);
        if (!payload.contains(KEY_UPGRADES, Tag.TAG_COMPOUND)) {
            return map;
        }
        CompoundTag up = payload.getCompound(KEY_UPGRADES);
        for (UpgradeType type : UpgradeType.values()) {
            int c = up.getInt(type.name());
            if (c > 0) {
                map.put(type, c);
            }
        }
        return map;
    }

    @Nullable
    public RedstoneMode redstoneMode() {
        return payload.contains(KEY_REDSTONE_MODE)
                ? RedstoneMode.byId(payload.getInt(KEY_REDSTONE_MODE)) : null;
    }

    @Nullable
    public Integer priority() {
        return payload.contains(KEY_PRIORITY) ? payload.getInt(KEY_PRIORITY) : null;
    }

    @Nullable
    public Integer providerOutputOrdinal() {
        return payload.contains(KEY_PROVIDER_OUTPUT) ? payload.getInt(KEY_PROVIDER_OUTPUT) : null;
    }

    @Nullable
    public Integer rewinderDirection() {
        return payload.contains(KEY_REWINDER_DIR) ? payload.getInt(KEY_REWINDER_DIR) : null;
    }

    @Nullable
    public Direction facing() {
        if (!payload.contains(KEY_FACING)) {
            return null;
        }
        int id = payload.getInt(KEY_FACING);
        Direction[] vals = Direction.values();
        return id >= 0 && id < vals.length ? vals[id] : null;
    }

    public int filterCount() {
        if (payload.contains(KEY_INTERFACE_CONFIG, Tag.TAG_LIST)) {
            return payload.getList(KEY_INTERFACE_CONFIG, Tag.TAG_COMPOUND).size();
        }
        if (payload.contains(KEY_FILTERS, Tag.TAG_LIST)) {
            return payload.getList(KEY_FILTERS, Tag.TAG_COMPOUND).size();
        }
        if (payload.contains(KEY_MANOMETER_FILTER, Tag.TAG_COMPOUND)) {
            return 1;
        }
        return 0;
    }

    public int totalUpgrades() {
        int sum = 0;
        for (int v : upgrades().values()) {
            sum += v;
        }
        return sum;
    }

    public static CompoundTag serializeUpgrades(Map<UpgradeType, Integer> counts) {
        CompoundTag tag = new CompoundTag();
        for (UpgradeType type : UpgradeType.values()) {
            int c = counts.getOrDefault(type, 0);
            if (c > 0) {
                tag.putInt(type.name(), c);
            }
        }
        return tag;
    }

    public static int listCount(CompoundTag tag, String key) {
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        return list.size();
    }
}
