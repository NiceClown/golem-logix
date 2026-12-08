package com.golemlogix.data;

import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.AspiratorMath;
import com.golemlogix.system.Fuzzy;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration stored on an {@code Aetherial Aspirator} module:
 * up to {@link #SLOTS} (9x6 = 54) ghost item filter entries, Allow/Deny mode, Fuzzy matching (including per-slot
 * {@code FUZZY_TAG}), master On/Off toggle, collection radius ({@code 1..11}, default {@code 7}), and
 * Phantom Vacuum Copper Golem 3D visualization toggle.
 * <p>
 * When {@code filters} is empty, {@link #allows(ItemStack)} returns {@code true} for any non-empty item so a freshly
 * crafted unconfigured Aspirator immediately gathers all nearby items.
 */
public record AspiratorConfigData(
        List<ItemStack> filters,
        boolean blacklist,
        boolean fuzzy,
        boolean enabled,
        int radius,
        boolean showGolem
) {
    public static final int COLS = AspiratorMath.COLS;
    public static final int ROWS = AspiratorMath.ROWS;
    public static final int SLOTS = AspiratorMath.SLOTS;
    public static final int MIN_RADIUS = AspiratorMath.MIN_RADIUS;
    public static final int MAX_RADIUS = AspiratorMath.MAX_RADIUS;
    public static final int DEFAULT_RADIUS = AspiratorMath.DEFAULT_RADIUS;

    public static final AspiratorConfigData DEFAULT =
            new AspiratorConfigData(List.of(), false, false, true, DEFAULT_RADIUS, true);

    public static final Codec<AspiratorConfigData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("filters", List.of()).forGetter(AspiratorConfigData::filters),
            Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(AspiratorConfigData::blacklist),
            Codec.BOOL.optionalFieldOf("fuzzy", false).forGetter(AspiratorConfigData::fuzzy),
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(AspiratorConfigData::enabled),
            Codec.INT.optionalFieldOf("radius", DEFAULT_RADIUS).forGetter(AspiratorConfigData::radius),
            Codec.BOOL.optionalFieldOf("show_golem", true).forGetter(AspiratorConfigData::showGolem)
    ).apply(i, AspiratorConfigData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AspiratorConfigData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, AspiratorConfigData::filters,
            ByteBufCodecs.BOOL, AspiratorConfigData::blacklist,
            ByteBufCodecs.BOOL, AspiratorConfigData::fuzzy,
            ByteBufCodecs.BOOL, AspiratorConfigData::enabled,
            ByteBufCodecs.VAR_INT, AspiratorConfigData::radius,
            ByteBufCodecs.BOOL, AspiratorConfigData::showGolem,
            AspiratorConfigData::new);

    public AspiratorConfigData {
        radius = clampRadius(radius);
        int limit = filters == null ? 0 : Math.min(filters.size(), SLOTS);
        int lastNonEmpty = -1;
        for (int i = 0; i < limit; i++) {
            ItemStack s = filters.get(i);
            if (s != null && !s.isEmpty() && !FluidGhostItem.is(s)) {
                lastNonEmpty = i;
            }
        }
        if (lastNonEmpty < 0) {
            filters = List.of();
        } else {
            List<ItemStack> copy = new ArrayList<>(lastNonEmpty + 1);
            for (int i = 0; i <= lastNonEmpty; i++) {
                ItemStack s = filters.get(i);
                if (s == null || s.isEmpty() || FluidGhostItem.is(s)) {
                    copy.add(ItemStack.EMPTY);
                } else {
                    copy.add(s.copyWithCount(1));
                }
            }
            filters = List.copyOf(copy);
        }
    }

    public static int clampRadius(int r) {
        return AspiratorMath.clampRadius(r);
    }

    /** True when every field equals {@link #DEFAULT} (component can be omitted from the stack). */
    public boolean isDefault() {
        return AspiratorMath.isDefaultState(filters.isEmpty(), blacklist, fuzzy, enabled, radius, showGolem);
    }

    public ItemStack filterAt(int slot) {
        return slot >= 0 && slot < filters.size() ? filters.get(slot) : ItemStack.EMPTY;
    }

    public int filterCount() {
        int n = 0;
        for (ItemStack s : filters) {
            if (!s.isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** Whether {@code candidate} matches at least one configured filter slot (respecting {@code fuzzy} and {@code FUZZY_TAG}). */
    public boolean matches(ItemStack candidate) {
        if (candidate == null || candidate.isEmpty() || filters.isEmpty()) {
            return false;
        }
        for (int i = 0, n = filters.size(); i < n; i++) {
            ItemStack f = filters.get(i);
            if (!f.isEmpty() && Fuzzy.matches(f, candidate, fuzzy)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code candidate} is permitted for pickup.
     * Unconfigured Aspirators ({@code filters.isEmpty()}) allow all non-empty items immediately.
     */
    public boolean allows(ItemStack candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        return AspiratorMath.allowsByRule(filters.isEmpty(), blacklist, !filters.isEmpty() && matches(candidate));
    }

    public AspiratorConfigData withFilters(List<ItemStack> nextFilters) {
        return new AspiratorConfigData(nextFilters, blacklist, fuzzy, enabled, radius, showGolem);
    }

    public AspiratorConfigData withBlacklist(boolean nextBlacklist) {
        return new AspiratorConfigData(filters, nextBlacklist, fuzzy, enabled, radius, showGolem);
    }

    public AspiratorConfigData withFuzzy(boolean nextFuzzy) {
        return new AspiratorConfigData(filters, blacklist, nextFuzzy, enabled, radius, showGolem);
    }

    public AspiratorConfigData withEnabled(boolean nextEnabled) {
        return new AspiratorConfigData(filters, blacklist, fuzzy, nextEnabled, radius, showGolem);
    }

    public AspiratorConfigData withRadius(int nextRadius) {
        return new AspiratorConfigData(filters, blacklist, fuzzy, enabled, clampRadius(nextRadius), showGolem);
    }

    public AspiratorConfigData withShowGolem(boolean nextShowGolem) {
        return new AspiratorConfigData(filters, blacklist, fuzzy, enabled, radius, nextShowGolem);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AspiratorConfigData other
                && blacklist == other.blacklist
                && fuzzy == other.fuzzy
                && enabled == other.enabled
                && radius == other.radius
                && showGolem == other.showGolem
                && ItemStack.listMatches(filters, other.filters);
    }

    @Override
    public int hashCode() {
        int h = radius;
        h = h * 31 + (blacklist ? 1 : 0);
        h = h * 31 + (fuzzy ? 1 : 0);
        h = h * 31 + (enabled ? 1 : 0);
        h = h * 31 + (showGolem ? 1 : 0);
        for (ItemStack s : filters) {
            h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s));
        }
        return h;
    }
}
