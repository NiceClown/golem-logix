package com.golemlogix.blocks;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.menu.LogicalManaReceiverMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Logical Mana Receiver: a 1x2x1 mossy Livingrock and brass Cryo-Mana Basin with a livingwood trellis arch.
 * Accepts Botania Mana Spreader bursts on both halves and Mana Sparks on the canonical LOWER half, converting
 * Mana into Cryo-Source for adjacent and network-connected Cryo-Source Jars.
 */
public class LogicalManaReceiverBlock extends Block implements EntityBlock, RemovalAware {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    // Both colliders cover center (0.5, 0.499, 0.5) so horizontal Mana Spreader bursts reliably collide with either half.
    private static final VoxelShape LOWER_SHAPE = Block.box(0.5, 0.0, 0.5, 15.5, 16.0, 15.5);
    private static final VoxelShape UPPER_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);

    public LogicalManaReceiverBlock(Properties properties) {
        super(properties.sound(SoundType.STONE).strength(3.5f).requiresCorrectToolForDrops().noOcclusion()
                .pushReaction(PushReaction.BLOCK).lightLevel(state -> 8));
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPE : UPPER_SHAPE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    public static BlockPos lowerOf(BlockPos pos, BlockState state) {
        return state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    public static List<BlockPos> cells(BlockPos lower) {
        return List.of(lower.immutable(), lower.above().immutable());
    }

    @Nullable
    public static LogicalManaReceiverBlockEntity entityOf(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(HALF)) {
            return null;
        }
        BlockPos lower = lowerOf(pos, state);
        if (level instanceof Level l && !l.isLoaded(lower)) {
            return null;
        }
        return level.getBlockEntity(lower) instanceof LogicalManaReceiverBlockEntity receiver ? receiver : null;
    }

    /** Places both halves of the receiver (commands, tests). */
    public static void place(Level level, BlockPos lower, Direction facing, Block block) {
        BlockState s = block.defaultBlockState().setValue(FACING, facing);
        level.setBlock(lower, s.setValue(HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        level.setBlock(lower.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (!level.isInWorldBounds(pos.above()) || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        Direction toOther = half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        if (direction == toOther && (!neighbor.is(this)
                || neighbor.getValue(HALF) == half
                || neighbor.getValue(FACING) != state.getValue(FACING))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lower = pos.below();
            BlockState lowerState = level.getBlockState(lower);
            if (lowerState.is(this) && lowerState.getValue(HALF) == DoubleBlockHalf.LOWER
                    && lowerState.getValue(FACING) == state.getValue(FACING)) {
                level.destroyBlock(lower, !player.isCreative(), player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.isEmpty()) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (BotaniaCompat.MANA_SPARK_ID.equals(itemId)) {
                // Delegate clicks on the UPPER half directly onto the canonical LOWER half so clicking either half attaches a Spark.
                if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                    BlockPos lower = pos.below();
                    BlockHitResult delegatedHit = new BlockHitResult(
                            Vec3.atCenterOf(lower).add(0.0, 0.5, 0.0), Direction.UP, lower, false);
                    return stack.useOn(new UseOnContext(level, player, hand, stack, delegatedHit));
                }
                return InteractionResult.PASS;
            }
            if (BotaniaCompat.WAND_OF_THE_FOREST_ID.equals(itemId)
                    || BotaniaCompat.WAND_OF_THE_ELVEN_FOREST_ID.equals(itemId)) {
                return InteractionResult.PASS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        LogicalManaReceiverBlockEntity be = entityOf(level, pos, state);
        if (!level.isClientSide() && be != null) {
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new LogicalManaReceiverMenu(id, inv, be.getUpgrades(), be.menuData(),
                            ContainerLevelAccess.create(level, be.getBlockPos())),
                    Component.translatable("block.golem_logix.logical_mana_receiver")), buf -> buf.writeBlockPos(be.getBlockPos()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemoved(BlockState state, Level level, BlockPos pos) {
        if (!level.isClientSide()
                && state.hasProperty(HALF)
                && state.getValue(HALF) == DoubleBlockHalf.LOWER
                && level.getBlockEntity(pos) instanceof LogicalManaReceiverBlockEntity be) {
            be.dropContents();
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        LogicalManaReceiverBlockEntity be = entityOf(level, pos, state);
        return be != null ? be.comparatorSignal() : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new LogicalManaReceiverBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.LOGICAL_MANA_RECEIVER.get() || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return null;
        }
        return level.isClientSide()
                ? (lvl, p, st, be) -> ((LogicalManaReceiverBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((LogicalManaReceiverBlockEntity) be).serverTick();
    }
}
