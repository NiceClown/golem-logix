package com.golemlogix.blockentity;

import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.menu.PatternEncoderMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

/**
 * The encoder keeps its contents: the stock of blank punch cards, the finished card and the entered recipe (grid and outputs) with its mode.
 * Before, everything lived in the window and went back to the player on close, so the stack of blank cards had to be carried around.
 */
public class PatternEncoderBlockEntity extends BlockEntity implements Clearable {
    private final OwnedContainer items = new OwnedContainer(PatternEncoderMenu.SLOT_COUNT, this, s -> true) {
        @Override
        public void setItem(int slot, net.minecraft.world.item.ItemStack stack) {
            // Ghost recipe cells hold processing counts up to MAX_ITEM_GHOST (99) regardless of the item's normal stack size.
            if (slot >= 0 && slot < PatternEncoderMenu.CARD_IN) {
                getItems().set(slot, stack);
                stack.limitSize(PatternEncoderMenu.MAX_ITEM_GHOST);
                setChanged();
                return;
            }
            super.setItem(slot, stack);
        }
    };
    private int mode;
    /** Fuzzy mode of the entered recipe (0 off, 1 on). */
    private int fuzzy;
    private boolean loading;
    private boolean clientHasInputCard;
    private boolean clientHasOutputCard;
    private int clientMode;

    /** Client-only animation state for {@code PatternEncoderRenderer} (never serialized). */
    public float clientCrankAngle;
    public float clientDialNeedle;
    public float clientActiveMix;
    public float clientStampBurst;
    public boolean clientPrevHasOut;
    public long clientAnimTick = Long.MIN_VALUE;

    public PatternEncoderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PATTERN_ENCODER.get(), pos, state);
    }

    public OwnedContainer getItems() {
        return items;
    }

    private boolean hasCard(int slot) {
        return !items.getItem(slot).isEmpty();
    }

    public boolean clientHasInputCard() {
        return level != null && !level.isClientSide() ? hasCard(PatternEncoderMenu.CARD_IN) : clientHasInputCard;
    }

    public boolean clientHasOutputCard() {
        return level != null && !level.isClientSide() ? hasCard(PatternEncoderMenu.CARD_OUT) : clientHasOutputCard;
    }

    public int clientMode() {
        return level != null && !level.isClientSide() ? mode : clientMode;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide() && !loading) {
            boolean in = hasCard(PatternEncoderMenu.CARD_IN);
            boolean out = hasCard(PatternEncoderMenu.CARD_OUT);
            if (in != clientHasInputCard || out != clientHasOutputCard || mode != clientMode) {
                clientHasInputCard = in;
                clientHasOutputCard = out;
                clientMode = mode;
                BlockEntities.sendUpdate(this, 3);
            }
        }
    }

    @Override
    public void clearContent() {
        BlockEntities.clearContainers(items);
    }

    /** Window data: 0 = mode (0 crafting table, 1 processing), 1 = fuzzy mode (0 off, 1 on). */
    public ContainerData data() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return index == 1 ? fuzzy : mode;
            }

            @Override
            public void set(int index, int value) {
                if (index == 1) {
                    fuzzy = value;
                } else {
                    mode = value;
                }
                setChanged();
            }

            @Override
            public int getCount() {
                return 2;
            }
        };
    }

    protected void saveTag(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Items", items.createTag(registries));
        tag.putInt("Mode", mode);
        tag.putInt("Fuzzy", fuzzy);
    }

    protected void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        loading = true;
        try {
            items.fromTag(tag.getListOrEmpty("Items"), registries);
            mode = tag.getIntOr("Mode", 0);
            fuzzy = tag.getIntOr("Fuzzy", 0);
        } finally {
            loading = false;
        }
        clientHasInputCard = hasCard(PatternEncoderMenu.CARD_IN);
        clientHasOutputCard = hasCard(PatternEncoderMenu.CARD_OUT);
        clientMode = mode;
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        BlockEntities.save(this, output, this::saveTag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        BlockEntities.load(input, this::loadTag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("ClientHasIn", hasCard(PatternEncoderMenu.CARD_IN));
        tag.putBoolean("ClientHasOut", hasCard(PatternEncoderMenu.CARD_OUT));
        tag.putInt("ClientMode", mode);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(ValueInput in) {
        BlockEntities.load(in, this::loadClientTag);
    }

    @Override
    public void onDataPacket(Connection net, ValueInput in) {
        handleUpdateTag(in);
    }

    private void loadClientTag(CompoundTag tag) {
        clientHasInputCard = tag.getBooleanOr("ClientHasIn", false);
        clientHasOutputCard = tag.getBooleanOr("ClientHasOut", false);
        clientMode = tag.getIntOr("ClientMode", 0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
