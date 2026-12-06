package com.golemlogix.blocks;

import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.menu.LogicalManaReceiverMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Logical Mana Receiver: a 1x2 Livingrock cryo-mana basin and livingwood vine arch ({@code half=lower/upper}) that
 * absorbs Botania Mana bursts (on either half) and Mana Sparks (canonically attached to {@code LOWER}, transparently
 * delegated when clicking either half) to convert Mana into Cryo-Source for adjacent and network-joined jars.
 */
public class LogicalManaReceiverBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final VoxelShape LOWER_SHAPE = Shapes.block();
    /** Collision collider for UPPER: covers y = 0.499 from all directions so Mana Spreader bursts aimed at UPPER always hit. */
    private static final VoxelShape UPPER_COLLISION_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);
    /** Open arch outline for UPPER (N/S facing) so players can aim straight through the arch at an attached Mana Spark. */
    private static final VoxelShape UPPER_OUTLINE_NS = Shapes.or(
            Block.box(0.0, 0.0, 5.5, 3.5, 16.0, 10.5),
            Block.box(12.5, 0.0, 5.5, 16.0, 16.0, 10.5),
            Block.box(0.0, 12.0, 5.5, 16.0, 16.0, 10.5));
    /** Open arch outline for UPPER (E/W facing). */
    private static final VoxelShape UPPER_OUTLINE_EW = Shapes.or(
            Block.box(5.5, 0.0, 0.0, 10.5, 16.0, 3.5),
            Block.box(5.5, 0.0, 12.5, 10.5, 16.0, 16.0),
            Block.box(5.5, 12.0, 0.0, 10.5, 16.0, 16.0));

    public LogicalManaReceiverBlock(Properties properties) {
        super(properties
                .sound(SoundType.STONE)
                .strength(4.0f)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK)
                .lightLevel(state -> state.getValue(HALF) == DoubleBlockHalf.LOWER ? 8 : 6));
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
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return LOWER_SHAPE;
        }
        Direction facing = state.getValue(FACING);
        return facing.getAxis() == Direction.Axis.Z ? UPPER_OUTLINE_NS : UPPER_OUTLINE_EW;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPE : UPPER_COLLISION_SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    public static BlockPos baseOf(BlockPos pos, BlockState state) {
        return state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    public static List<BlockPos> cells(BlockPos base) {
        return List.of(base.immutable(), base.above().immutable());
    }

    @Nullable
    public static LogicalManaReceiverBlockEntity entityOf(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos base = baseOf(pos, state);
        return level.getBlockEntity(base) instanceof LogicalManaReceiverBlockEntity be ? be : null;
    }

    /** Places both halves of the receiver (commands, tests). */
    public static void place(Level level, BlockPos base, Direction facing, Block block) {
        BlockState lower = block.defaultBlockState().setValue(FACING, facing).setValue(HALF, DoubleBlockHalf.LOWER);
        BlockState upper = block.defaultBlockState().setValue(FACING, facing).setValue(HALF, DoubleBlockHalf.UPPER);
        level.setBlock(base, lower, Block.UPDATE_ALL);
        level.setBlock(base.above(), upper, Block.UPDATE_ALL);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        Level level = context.getLevel();
        if (above.getY() >= level.getMaxBuildHeight() || !level.getBlockState(above).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() == Direction.Axis.Y
                && ((half == DoubleBlockHalf.LOWER && direction == Direction.UP)
                || (half == DoubleBlockHalf.UPPER && direction == Direction.DOWN))) {
            boolean valid = neighbor.is(this)
                    && neighbor.getValue(HALF) != half
                    && neighbor.getValue(FACING) == state.getValue(FACING);
            return valid ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState base = level.getBlockState(below);
            if (base.is(this) && base.getValue(HALF) == DoubleBlockHalf.LOWER) {
                if (player.isCreative()) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    level.destroyBlock(below, true, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && state.getValue(HALF) == DoubleBlockHalf.LOWER && !isMoving) {
            if (level.getBlockEntity(pos) instanceof LogicalManaReceiverBlockEntity be) {
                be.dropContents();
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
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
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        LogicalManaReceiverBlockEntity be = entityOf(level, pos, state);
        return be == null ? 0 : be.comparatorSignal();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (BotaniaCompat.isManaSpark(stack)) {
            BlockPos basePos = baseOf(pos, state);
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack otherStack = player.getItemInHand(otherHand);
            if (BotaniaCompat.tryAttachSpark(level, basePos, stack, otherStack, player)) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
            return ItemInteractionResult.CONSUME;
        }
        if (BotaniaCompat.isWandOfTheForest(stack) && player.isSecondaryUseActive()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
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

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new LogicalManaReceiverBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.LOGICAL_MANA_RECEIVER.get()) {
            return null;
        }
        return level.isClientSide()
                ? (lvl, p, st, be) -> ((LogicalManaReceiverBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((LogicalManaReceiverBlockEntity) be).serverTick();
    }
}
