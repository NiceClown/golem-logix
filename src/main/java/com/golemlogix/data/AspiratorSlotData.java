package com.golemlogix.data;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Immutable DataComponent wrapper around an installed {@code Aetherial Aspirator} {@link ItemStack} stored on a
 * {@code Portable Chronometer}. Serializes with {@link ItemStack#OPTIONAL_CODEC} / {@link ItemStack#OPTIONAL_STREAM_CODEC}
 * while implementing value-based {@link #equals} and {@link #hashCode} required by NeoForge DataComponents.
 */
public final class AspiratorSlotData {
    public static final AspiratorSlotData EMPTY = new AspiratorSlotData(ItemStack.EMPTY);

    public static final Codec<AspiratorSlotData> CODEC = ItemStack.OPTIONAL_CODEC
            .xmap(AspiratorSlotData::of, d -> d.stack);

    public static final StreamCodec<RegistryFriendlyByteBuf, AspiratorSlotData> STREAM_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.map(AspiratorSlotData::of, d -> d.stack);

    private final ItemStack stack;

    private AspiratorSlotData(ItemStack stack) {
        this.stack = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    public static AspiratorSlotData of(ItemStack stack) {
        return (stack == null || stack.isEmpty()) ? EMPTY : new AspiratorSlotData(stack);
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    /** Returns a defensive copy of the stored module stack (or EMPTY). */
    public ItemStack copyStack() {
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AspiratorSlotData other && ItemStack.matches(this.stack, other.stack);
    }

    @Override
    public int hashCode() {
        return stack.isEmpty() ? 0 : ItemStack.hashItemAndComponents(stack);
    }
}
