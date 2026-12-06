package com.golemlogix.integration.botania;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.UnknownNullability;
import org.violetmoon.botania.api.mana.ManaReceiver;
import org.violetmoon.botania.api.mana.capability.ManaSparkAttachable;
import org.violetmoon.botania.api.mana.spark.ManaSpark;
import org.violetmoon.botania.api.neoforge.BotaniaNeoForgeCapabilities;

/**
 * Registers Botania {@link ManaReceiver} (on both halves, any Direction including {@code null}) and
 * {@link ManaSparkAttachable} (on the canonical {@code LOWER} half so attached Sparks sit dead-center inside
 * the arch at {@code baseY + 1.25}). Only loaded when Botania is present.
 */
final class BotaniaCapabilities {
    private BotaniaCapabilities() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        BlockCapability<ManaReceiver, Direction> manaCap =
                BotaniaNeoForgeCapabilities.getBlockApiLookupById(ManaReceiver.LOOKUP);
        if (manaCap != null) {
            event.registerBlock(manaCap, (level, pos, state, be, side) -> {
                if (!SourceHelper.botaniaSourceEnabled()) {
                    return null;
                }
                LogicalManaReceiverBlockEntity receiver = LogicalManaReceiverBlock.entityOf(level, pos, state);
                return receiver == null ? null : new ReceiverAdapter(receiver);
            }, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        }

        BlockCapability<ManaSparkAttachable, Void> sparkCap =
                BotaniaNeoForgeCapabilities.getBlockApiLookupById(ManaSparkAttachable.LOOKUP);
        if (sparkCap != null) {
            event.registerBlock(sparkCap, (level, pos, state, be, ctx) -> {
                if (!SourceHelper.botaniaSourceEnabled()
                        || !state.hasProperty(LogicalManaReceiverBlock.HALF)
                        || state.getValue(LogicalManaReceiverBlock.HALF) != DoubleBlockHalf.LOWER) {
                    return null;
                }
                return be instanceof LogicalManaReceiverBlockEntity receiver ? new SparkAdapter(receiver) : null;
            }, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        }
    }

    private static final class ReceiverAdapter implements ManaReceiver {
        private final LogicalManaReceiverBlockEntity be;

        private ReceiverAdapter(LogicalManaReceiverBlockEntity be) {
            this.be = be;
        }

        @Override
        public @UnknownNullability Level getManaReceiverLevel() {
            return be.getLevel();
        }

        @Override
        public BlockPos getManaReceiverPos() {
            return be.getBlockPos();
        }

        @Override
        public int getCurrentMana() {
            return be.currentMana();
        }

        @Override
        public boolean isFull() {
            return be.isFull();
        }

        @Override
        public void receiveMana(int mana) {
            be.receiveMana(mana);
        }

        @Override
        public boolean canReceiveManaFromBursts() {
            return be.canReceiveFromBursts();
        }
    }

    private static final class SparkAdapter implements ManaSparkAttachable {
        private final LogicalManaReceiverBlockEntity be;

        private SparkAdapter(LogicalManaReceiverBlockEntity be) {
            this.be = be;
        }

        @Override
        public boolean canAttachSpark(ItemStack stack) {
            return SourceHelper.botaniaSourceEnabled();
        }

        @Override
        public void attachSpark(ManaSpark entity) {
            be.onSparkAttached();
        }

        @Override
        public boolean canHaveAugment(ItemStack augment) {
            return false;
        }

        @Override
        public int getAvailableSpaceForMana() {
            return be.availableSpaceForMana();
        }

        @Override
        public boolean areIncomingTransfersDone() {
            return be.isFull();
        }
    }
}
