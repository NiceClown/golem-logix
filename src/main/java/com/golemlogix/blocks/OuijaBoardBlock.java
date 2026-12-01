package com.golemlogix.blocks;

import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.menu.OuijaBoardMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Spirit-Fire Ouija Crucible: a 1x1x1 tabletop spirit board that automates Occultism Spirit Fire
 * recipes and Golem Logix Cryo-Shackle transmutations using flint-and-steel charges, Demon's Dream Fruit,
 * and Cryo-Source.
 */
public class OuijaBoardBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.0, 0.0, 1.0, 15.0, 4.0, 15.0),
            Block.box(2.0, 4.0, 2.0, 14.0, 10.0, 14.0));

    public OuijaBoardBlock(Properties properties) {
        super(properties.sound(SoundType.STONE).strength(3.0f).requiresCorrectToolForDrops().noOcclusion()
                .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** Places an Ouija Board (commands, tests). */
    public static void place(Level level, BlockPos pos, Direction facing, Block block) {
        level.setBlock(pos, block.defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof OuijaBoardBlockEntity be)) {
            return;
        }
        if (be.isWorking()) {
            double cx = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.34;
            double cy = pos.getY() + 0.66 + random.nextDouble() * 0.08;
            double cz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.34;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 0.0, 0.022, 0.0);
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.SOUL, cx, cy + 0.05, cz,
                        (random.nextDouble() - 0.5) * 0.01, 0.025, (random.nextDouble() - 0.5) * 0.01);
            }
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, cx, cy + 0.08, cz,
                        (random.nextDouble() - 0.5) * 0.015, 0.015, (random.nextDouble() - 0.5) * 0.015);
            }
        } else if (be.fireCharges() > 0 && random.nextInt(4) == 0) {
            double cx = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.28;
            double cy = pos.getY() + 0.65;
            double cz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.28;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OuijaBoardBlockEntity be) {
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new OuijaBoardMenu(id, inv, be.getInventory(), be.getUpgrades(), be.menuData(),
                            ContainerLevelAccess.create(level, pos)),
                    Component.translatable("block.golem_logix.ouija_board")), buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof OuijaBoardBlockEntity be) {
            be.dropContents();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof OuijaBoardBlockEntity be ? be.comparatorSignal() : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OuijaBoardBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.OUIJA_BOARD.get()) {
            return null;
        }
        return level.isClientSide()
                ? (lvl, p, st, be) -> ((OuijaBoardBlockEntity) be).clientTick()
                : (lvl, p, st, be) -> ((OuijaBoardBlockEntity) be).serverTick();
    }
}
