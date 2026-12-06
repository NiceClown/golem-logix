package com.golemlogix.blocks;

import com.golemlogix.blockentity.CoolingCoprocessorBlockEntity;
import com.golemlogix.init.ModBlockEntities;
import com.golemlogix.system.GolemNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Cryo-Accelerator (Cooling Co-Processor): takes no channels, speeds up the adjacent Cryo-Calculator or Mana Saturator.
 * Miniature Copper Golem Walking-Beam Forge Bellows: front face ({@link #FACING}) carries the glowing cyan capillary tube,
 * while the right side ({@code facing.getCounterClockWise()}) houses the brass louver exhaust grille.
 */
public class CoolingCoprocessorBlock extends Block implements GolemNode, EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CoolingCoprocessorBlock(Properties properties) {
        super(properties.sound(SoundType.AMETHYST).strength(3.0f).lightLevel(state -> 6).requiresCorrectToolForDrops().noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction playerFace = ctx.getHorizontalDirection().getOpposite();

        // Prefer orienting so the brass exhaust louver (facing.getCounterClockWise()) aims directly into an adjacent Cryo-Calculator
        Direction preferredExhaust = playerFace.getCounterClockWise();
        if (level.getBlockState(pos.relative(preferredExhaust)).getBlock() instanceof CryoCalculatorBlock) {
            return this.defaultBlockState().setValue(FACING, playerFace);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).getBlock() instanceof CryoCalculatorBlock) {
                return this.defaultBlockState().setValue(FACING, d.getClockWise());
            }
        }
        return this.defaultBlockState().setValue(FACING, playerFace);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoolingCoprocessorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() && type == ModBlockEntities.COOLING_COPROCESSOR.get()) {
            return (lvl, p, st, be) -> CoolingCoprocessorBlockEntity.clientTick(lvl, p, st, (CoolingCoprocessorBlockEntity) be);
        }
        return null;
    }
}
