package com.golemlogix.blocks;

import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.menu.CryoVoidValveMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Cryo-Void Relief Valve &amp; Cassette Partition Workbench (0 network channels).
 * Mounts directly onto any horizontal side face of a Copper Reel Cabinet to vent explicitly whitelisted
 * void-overflow resources, and can also be placed standalone anywhere to configure cassette partitions.
 */
public class CryoVoidValveBlock extends HorizontalDirectionalBlock implements EntityBlock, RemovalAware {
    public static final MapCodec<CryoVoidValveBlock> CODEC = simpleCodec(CryoVoidValveBlock::new);
    public static final BooleanProperty ATTACHED = BooleanProperty.create("attached");

    private static final VoxelShape SHAPE_STANDALONE = Block.box(3, 0, 3, 13, 16, 14);
    private static final VoxelShape SHAPE_ATTACHED_NORTH = Block.box(3, 0, 3, 13, 16, 16);
    private static final VoxelShape SHAPE_ATTACHED_SOUTH = Block.box(3, 0, 0, 13, 16, 13);
    private static final VoxelShape SHAPE_ATTACHED_WEST = Block.box(3, 0, 3, 16, 16, 13);
    private static final VoxelShape SHAPE_ATTACHED_EAST = Block.box(0, 0, 3, 13, 16, 13);

    public CryoVoidValveBlock(Properties properties) {
        super(properties.sound(SoundType.COPPER).strength(3.5f).requiresCorrectToolForDrops().noOcclusion()
                .lightLevel(state -> state.getValue(GolemProperties.ACTIVE) ? 6 : 0));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ATTACHED, false)
                .setValue(GolemProperties.ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ATTACHED, GolemProperties.ACTIVE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(ATTACHED)) {
            return SHAPE_STANDALONE;
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_ATTACHED_SOUTH;
            case WEST -> SHAPE_ATTACHED_WEST;
            case EAST -> SHAPE_ATTACHED_EAST;
            default -> SHAPE_ATTACHED_NORTH;
        };
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();

        if (clickedFace.getAxis().isHorizontal()) {
            BlockPos mountPos = pos.relative(clickedFace.getOpposite());
            BlockState mountState = level.getBlockState(mountPos);
            if (mountState.getBlock() instanceof CopperDriveBayBlock) {
                return this.defaultBlockState()
                        .setValue(FACING, clickedFace)
                        .setValue(ATTACHED, true)
                        .setValue(GolemProperties.ACTIVE, mountState.getValue(GolemProperties.ACTIVE));
            }
        }

        // Placed on floor/top/other wall: snap to an adjacent Copper Drive Bay if one borders this block
        Direction playerDir = context.getHorizontalDirection();
        Direction[] probe = {playerDir, playerDir.getClockWise(), playerDir.getCounterClockWise(), playerDir.getOpposite()};
        for (Direction towardCabinet : probe) {
            BlockState neighbor = level.getBlockState(pos.relative(towardCabinet));
            if (neighbor.getBlock() instanceof CopperDriveBayBlock) {
                return this.defaultBlockState()
                        .setValue(FACING, towardCabinet.getOpposite())
                        .setValue(ATTACHED, true)
                        .setValue(GolemProperties.ACTIVE, neighbor.getValue(GolemProperties.ACTIVE));
            }
        }

        return this.defaultBlockState()
                .setValue(FACING, playerDir.getOpposite())
                .setValue(ATTACHED, false)
                .setValue(GolemProperties.ACTIVE, false);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        Direction mountDir = state.getValue(FACING).getOpposite();
        if (direction == mountDir) {
            boolean attached = neighbor.getBlock() instanceof CopperDriveBayBlock;
            if (attached != state.getValue(ATTACHED)) {
                return state.setValue(ATTACHED, attached)
                        .setValue(GolemProperties.ACTIVE, attached && neighbor.getValue(GolemProperties.ACTIVE));
            }
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (level.isClientSide()) {
            return;
        }
        BlockPos mountPos = pos.relative(state.getValue(FACING).getOpposite());
        BlockState mountState = level.getBlockState(mountPos);
        boolean attached = mountState.getBlock() instanceof CopperDriveBayBlock;
        if (attached != state.getValue(ATTACHED)) {
            boolean active = attached && mountState.getValue(GolemProperties.ACTIVE);
            level.setBlock(pos, state.setValue(ATTACHED, attached).setValue(GolemProperties.ACTIVE, active), Block.UPDATE_ALL);
            CryoVoidValveBlockEntity.bumpTopologyEpoch();
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CryoVoidValveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == ModBlockEntities.CRYO_VOID_VALVE.get()
                ? (lvl, p, st, be) -> CryoVoidValveBlockEntity.serverTick(lvl, p, st, (CryoVoidValveBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(ATTACHED)) {
            BlockPos mountPos = pos.relative(state.getValue(FACING).getOpposite());
            if (!BlockSecurity.allowBuild(level, mountPos, player)) {
                return InteractionResult.CONSUME;
            }
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof CryoVoidValveBlockEntity be) {
            sp.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new CryoVoidValveMenu(id, inv, be),
                    Component.translatable("block.golem_logix.cryo_void_valve")));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemoved(BlockState state, Level level, BlockPos pos) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CryoVoidValveBlockEntity be) {
            Containers.dropContents(level, pos, be.getDiskSlot());
            CryoVoidValveBlockEntity.bumpTopologyEpoch();
        }
    }
}
