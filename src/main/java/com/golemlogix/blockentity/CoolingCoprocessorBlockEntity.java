package com.golemlogix.blockentity;

import com.golemlogix.blocks.CoolingCoprocessorBlock;
import com.golemlogix.blocks.CryoCalculatorBlock;
import com.golemlogix.blocks.GolemProperties;
import com.golemlogix.blocks.ManaSaturatorBlock;
import com.golemlogix.blocks.SaturatorPartBlock;
import com.golemlogix.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cryo-Accelerator (Cooling Co-Processor): stores no server data, driving the walking-beam forge bellows animation
 * and cold mist exhaust puffs whenever an adjacent Cryo-Calculator or Mana Saturator is actively working.
 */
public class CoolingCoprocessorBlockEntity extends BlockEntity {
    /** Built-up pumping motion 0..1 and stroke phase (radians); prev values interpolate smoothly between ticks. */
    public float speed = 0f;
    public float speedPrev = 0f;
    public float phase = 0f;
    public float phasePrev = 0f;

    public CoolingCoprocessorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COOLING_COPROCESSOR.get(), pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CoolingCoprocessorBlockEntity be) {
        boolean driven = false;
        for (Direction d : BlockEntities.DIRECTIONS) {
            BlockPos np = pos.relative(d);
            BlockState ns = level.getBlockState(np);
            if (ns.getBlock() instanceof CryoCalculatorBlock) {
                if (ns.hasProperty(GolemProperties.ACTIVE) && ns.getValue(GolemProperties.ACTIVE)) {
                    driven = true;
                    break;
                }
                if (level.getBlockEntity(np) instanceof CryoCalculatorBlockEntity calcBe
                        && (calcBe.visualWorkTimer > 0 || calcBe.spin > 0.05f)) {
                    driven = true;
                    break;
                }
            } else if (ns.getBlock() instanceof ManaSaturatorBlock) {
                if (level.getBlockEntity(np) instanceof ManaSaturatorBlockEntity satBe && satBe.isCrafting()) {
                    driven = true;
                    break;
                }
            } else if (ns.getBlock() instanceof SaturatorPartBlock) {
                BlockPos master = SaturatorPartBlock.controllerOf(np, ns);
                if (level.getBlockEntity(master) instanceof ManaSaturatorBlockEntity satBe && satBe.isCrafting()) {
                    driven = true;
                    break;
                }
            }
        }
        be.speedPrev = be.speed;
        be.phasePrev = be.phase;
        // spins up faster than it coasts down, like a weighted walking-beam bellows
        float target = driven ? 1f : 0f;
        be.speed += (target - be.speed) * (driven ? 0.035f : 0.018f);
        if (be.speed < 0.003f && !driven) {
            be.speed = 0f;
        }
        be.phase += 0.32f * be.speed;
        if (be.phase > (float) (Math.PI * 2000)) {
            be.phase -= (float) (Math.PI * 2000);
            be.phasePrev -= (float) (Math.PI * 2000);
        }

        // Cold frost-mist puffs shooting horizontally out of the brass exhaust louver on each compression downstroke
        if (be.speed > 0.35f && Math.sin(be.phase) > 0.7) {
            Direction facing = state.hasProperty(CoolingCoprocessorBlock.FACING)
                    ? state.getValue(CoolingCoprocessorBlock.FACING) : Direction.NORTH;
            Direction exhaust = facing.getCounterClockWise();
            RandomSource rand = level.getRandom();
            double ox = pos.getX() + 0.5 + exhaust.getStepX() * 0.53;
            double oz = pos.getZ() + 0.5 + exhaust.getStepZ() * 0.53;
            double lateralX = exhaust.getStepZ();
            double lateralZ = -exhaust.getStepX();
            int count = rand.nextBoolean() ? 2 : 1;
            for (int i = 0; i < count; i++) {
                double spread = (rand.nextDouble() - 0.5) * 0.44;
                double px = ox + lateralX * spread;
                double py = pos.getY() + 0.11 + rand.nextDouble() * 0.14;
                double pz = oz + lateralZ * spread;
                double vel = (0.042 + rand.nextDouble() * 0.034) * be.speed;
                double vx = exhaust.getStepX() * vel + (rand.nextDouble() - 0.5) * 0.008;
                double vy = -0.006 + rand.nextDouble() * 0.014;
                double vz = exhaust.getStepZ() * vel + (rand.nextDouble() - 0.5) * 0.008;
                level.addParticle(i == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.WHITE_ASH, px, py, pz, vx, vy, vz);
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        BlockEntities.onPreRemove(this, pos, state);
    }
}
