package com.golemlogix.data;

import com.golemlogix.items.FluidGhostItem;
import com.golemlogix.system.Fuzzy;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Cassette partition (Whitelist or Blacklist), Equal Distribution quota, and per-slot overflow-void configuration
 * stored on a magnetic disk. Up to {@link #SLOTS} (9x6) filter entries; bit {@code i} of {@code voidMask} marks
 * slot {@code i} for overflow voiding when in Whitelist mode and the cabinet has an attached Cryo-Void Relief Valve.
 * <p>
 * Safety invariant: when {@code blacklist} is {@code true} or {@code filters} is empty, {@code voidMask} is forced
 * to {@code 0L} and {@code equal} is forced to {@code false}.
 */
public record DiskPartitionData(List<ItemStack> filters, long voidMask, boolean fuzzy, boolean equal, boolean blacklist) {
    public static final int COLS = 9;
    public static final int ROWS = 6;
    public static final int SLOTS = COLS * ROWS;
    public static final long ALL_SLOTS_MASK = (1L << SLOTS) - 1L;
    public static final DiskPartitionData EMPTY = new DiskPartitionData(List.of(), 0L, false, false, false);

    public static final Codec<DiskPartitionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("filters", List.of()).forGetter(DiskPartitionData::filters),
            Codec.LONG.optionalFieldOf("void_mask", 0L).forGetter(DiskPartitionData::voidMask),
            Codec.BOOL.optionalFieldOf("fuzzy", false).forGetter(DiskPartitionData::fuzzy),
            Codec.BOOL.optionalFieldOf("equal", false).forGetter(DiskPartitionData::equal),
            Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(DiskPartitionData::blacklist)
    ).apply(i, DiskPartitionData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DiskPartitionData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, DiskPartitionData::filters,
            ByteBufCodecs.VAR_LONG, DiskPartitionData::voidMask,
            ByteBufCodecs.BOOL, DiskPartitionData::fuzzy,
            ByteBufCodecs.BOOL, DiskPartitionData::equal,
            ByteBufCodecs.BOOL, DiskPartitionData::blacklist,
            DiskPartitionData::new);

    /** Convenience constructor for standard Whitelist partitions (equal=false, blacklist=false). */
    public DiskPartitionData(List<ItemStack> filters, long voidMask, boolean fuzzy) {
        this(filters, voidMask, fuzzy, false, false);
    }

    public DiskPartitionData {
        int limit = filters == null ? 0 : Math.min(filters.size(), SLOTS);
        int lastNonEmpty = -1;
        for (int i = 0; i < limit; i++) {
            ItemStack s = filters.get(i);
            if (s != null && !s.isEmpty()) {
                lastNonEmpty = i;
            }
        }
        if (lastNonEmpty < 0) {
            filters = List.of();
            voidMask = 0L;
            equal = false;
        } else {
            List<ItemStack> copy = new ArrayList<>(lastNonEmpty + 1);
            long cleanedMask = 0L;
            long rawMask = blacklist ? 0L : (voidMask & ALL_SLOTS_MASK);
            for (int i = 0; i <= lastNonEmpty; i++) {
                ItemStack s = filters.get(i);
                if (s == null || s.isEmpty()) {
                    copy.add(ItemStack.EMPTY);
                } else {
                    copy.add(s.copyWithCount(1));
                    if ((rawMask & (1L << i)) != 0L) {
                        cleanedMask |= 1L << i;
                    }
                }
            }
            filters = List.copyOf(copy);
            voidMask = cleanedMask;
            if (blacklist) {
                equal = false;
            }
        }
    }

    /** True when no filter entries are configured (unpartitioned disk accepts all compatible resources). */
    public boolean isEmpty() {
        return filters.isEmpty();
    }

    /** True when this component carries no filter entries and default settings (can be removed from the stack). */
    public boolean isDefault() {
        return filters.isEmpty() && voidMask == 0L && !fuzzy && !equal && !blacklist;
    }

    public ItemStack filterAt(int slot) {
        return slot >= 0 && slot < filters.size() ? filters.get(slot) : ItemStack.EMPTY;
    }

    public boolean isVoidSlot(int slot) {
        return !blacklist && slot >= 0 && slot < filters.size() && (voidMask & (1L << slot)) != 0L && !filters.get(slot).isEmpty();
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

    public int voidCount() {
        return blacklist ? 0 : Long.bitCount(voidMask);
    }

    /** Bitmask of all non-fluid filter slots matching {@code candidate} (respecting fuzzy mode and FUZZY_TAG). */
    public long matchingItemSlots(ItemStack candidate) {
        if (candidate.isEmpty() || filters.isEmpty()) {
            return 0L;
        }
        long mask = 0L;
        for (int i = 0, n = filters.size(); i < n; i++) {
            ItemStack f = filters.get(i);
            if (!f.isEmpty() && !FluidGhostItem.is(f) && Fuzzy.matches(f, candidate, fuzzy)) {
                mask |= 1L << i;
            }
        }
        return mask;
    }

    /** Lowest slot index matching {@code candidate}, or {@code -1} if no non-fluid filter slot matches. */
    public int firstMatchingItemSlot(ItemStack candidate) {
        if (candidate.isEmpty() || filters.isEmpty()) {
            return -1;
        }
        for (int i = 0, n = filters.size(); i < n; i++) {
            ItemStack f = filters.get(i);
            if (!f.isEmpty() && !FluidGhostItem.is(f) && Fuzzy.matches(f, candidate, fuzzy)) {
                return i;
            }
        }
        return -1;
    }

    /** True when any slot indicated by {@code slotMask} carries a {@code FUZZY_TAG} component. */
    public boolean anySlotHasFuzzyTag(long slotMask) {
        long m = slotMask;
        int n = filters.size();
        while (m != 0L) {
            int i = Long.numberOfTrailingZeros(m);
            m &= m - 1L;
            if (i < n && Fuzzy.tag(filters.get(i)) != null) {
                return true;
            }
        }
        return false;
    }

    /** Whether an item stack matches any non-fluid filter entry (respecting fuzzy mode and FUZZY_TAG). */
    public boolean matchesItem(ItemStack candidate) {
        return firstMatchingItemSlot(candidate) >= 0;
    }

    /** Whether an item stack matches an explicit whitelist entry whose void-overflow bit is set (always false in Blacklist mode). */
    public boolean voidsItem(ItemStack candidate) {
        if (blacklist || candidate.isEmpty() || voidMask == 0L || filters.isEmpty()) {
            return false;
        }
        for (int i = 0, n = filters.size(); i < n; i++) {
            if ((voidMask & (1L << i)) == 0L) {
                continue;
            }
            ItemStack f = filters.get(i);
            if (!f.isEmpty() && !FluidGhostItem.is(f) && Fuzzy.matches(f, candidate, fuzzy)) {
                return true;
            }
        }
        return false;
    }

    /** Number of fluid filter slots matching {@code candidate} (exact fluid + components). */
    public int matchingFluidSlotCount(FluidStack candidate) {
        if (candidate.isEmpty() || filters.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (int i = 0, n = filters.size(); i < n; i++) {
            FluidStack gf = fluidOfFilter(filters.get(i));
            if (!gf.isEmpty() && FluidStack.isSameFluidSameComponents(gf, candidate)) {
                count++;
            }
        }
        return count;
    }

    /** Whether a fluid stack matches any fluid filter entry (exact fluid + components). */
    public boolean matchesFluid(FluidStack candidate) {
        if (candidate.isEmpty() || filters.isEmpty()) {
            return false;
        }
        for (int i = 0, n = filters.size(); i < n; i++) {
            FluidStack gf = fluidOfFilter(filters.get(i));
            if (!gf.isEmpty() && FluidStack.isSameFluidSameComponents(gf, candidate)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a fluid stack matches an explicit fluid whitelist entry whose void-overflow bit is set (always false in Blacklist mode). */
    public boolean voidsFluid(FluidStack candidate) {
        if (blacklist || candidate.isEmpty() || voidMask == 0L || filters.isEmpty()) {
            return false;
        }
        for (int i = 0, n = filters.size(); i < n; i++) {
            if ((voidMask & (1L << i)) == 0L) {
                continue;
            }
            FluidStack gf = fluidOfFilter(filters.get(i));
            if (!gf.isEmpty() && FluidStack.isSameFluidSameComponents(gf, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static FluidStack fluidOfFilter(ItemStack filter) {
        if (filter.isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack ghost = FluidGhostItem.fluid(filter);
        return ghost.isEmpty() ? FluidUtil.getFluidContained(filter).filter(f -> !f.isEmpty()).orElse(FluidStack.EMPTY) : ghost;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DiskPartitionData other
                && voidMask == other.voidMask
                && fuzzy == other.fuzzy
                && equal == other.equal
                && blacklist == other.blacklist
                && ItemStack.listMatches(filters, other.filters);
    }

    @Override
    public int hashCode() {
        int h = Long.hashCode(voidMask);
        h = h * 31 + (fuzzy ? 1 : 0);
        h = h * 31 + (equal ? 1 : 0);
        h = h * 31 + (blacklist ? 1 : 0);
        for (ItemStack s : filters) {
            h = h * 31 + (s.isEmpty() ? 0 : ItemStack.hashItemAndComponents(s));
        }
        return h;
    }
}
