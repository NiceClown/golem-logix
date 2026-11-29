package com.golemlogix.event;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.init.ModSounds;
import com.golemlogix.recipe.AnvilCrushingRecipe;
import com.golemlogix.secret.SecretKnowledge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class AnvilCrushingHandler {
    /** A freshly spawned Wither is invulnerable for 220 ticks; the anvil "collapses" it during the first 4 seconds (80 ticks). */
    public static final int WITHER_SPAWN_TICKS = 220;
    public static final int WITHER_WINDOW_TICKS = 80;

    private static boolean isInWitherWindow(WitherBoss wither) {
        int invul = wither.getInvulnerableTicks();
        return invul >= WITHER_SPAWN_TICKS - WITHER_WINDOW_TICKS && invul <= WITHER_SPAWN_TICKS;
    }

    /**
     * Catches falling anvils crushing a placed Chilled Copper Golem statue block (fallback when no copper-golem mod
     * is installed) as well as falling anvils intersecting a freshly summoned Wither during its invulnerable window.
     */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof FallingBlockEntity fb
                && fb.level() instanceof ServerLevel serverLevel
                && !fb.isRemoved()
                && fb.getBlockState().getBlock() instanceof AnvilBlock
                && fb.getDeltaMovement().y <= 0) {
            BlockPos hitPos = findChilledCopperGolem(serverLevel, fb);
            if (hitPos != null) {
                crushChilledCopperGolem(serverLevel, hitPos);
                return;
            }
        }
        if (!(event.getEntity() instanceof WitherBoss wither)
                || !(wither.level() instanceof ServerLevel serverLevel)
                || wither.isRemoved()
                || !isInWitherWindow(wither)) {
            return;
        }
        for (FallingBlockEntity fb : serverLevel.getEntitiesOfClass(FallingBlockEntity.class, wither.getBoundingBox().inflate(0.4))) {
            if (fb.getBlockState().getBlock() instanceof AnvilBlock) {
                implodeWither(serverLevel, wither);
                fb.discard();
                return;
            }
        }
    }

    private static BlockPos findChilledCopperGolem(ServerLevel level, FallingBlockEntity fb) {
        BlockPos p1 = fb.blockPosition();
        if (level.isLoaded(p1) && level.getBlockState(p1).is(ModBlocks.CHILLED_COPPER_GOLEM.get())) {
            return p1;
        }
        BlockPos p2 = BlockPos.containing(fb.getX(), fb.getY() - 0.1, fb.getZ());
        if (!p2.equals(p1) && level.isLoaded(p2) && level.getBlockState(p2).is(ModBlocks.CHILLED_COPPER_GOLEM.get())) {
            return p2;
        }
        BlockPos p3 = BlockPos.containing(fb.getX(), fb.getY() + fb.getDeltaMovement().y, fb.getZ());
        if (!p3.equals(p1) && !p3.equals(p2) && level.isLoaded(p3) && level.getBlockState(p3).is(ModBlocks.CHILLED_COPPER_GOLEM.get())) {
            return p3;
        }
        return null;
    }

    private static void crushChilledCopperGolem(ServerLevel serverLevel, BlockPos hitPos) {
        serverLevel.removeBlock(hitPos, false);
        ItemStack reward = new ItemStack(ModItems.FLATTENED_COPPER_MATRIX.get());
        awardPlateEffects(serverLevel, hitPos, hitPos.getX() + 0.5, hitPos.getY() + 0.2, hitPos.getZ() + 0.5, reward);
    }

    private static void implodeWither(ServerLevel serverLevel, WitherBoss wither) {
        ItemEntity drop = new ItemEntity(serverLevel, wither.getX(), wither.getY() + 0.5, wither.getZ(),
                new ItemStack(ModItems.IMPLODED_WITHER_PLASMA.get()));
        serverLevel.addFreshEntity(drop);

        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, wither.getX(), wither.getY() + 1.0, wither.getZ(),
                60, 0.4, 0.4, 0.4, 0.08);
        serverLevel.sendParticles(ParticleTypes.ENCHANTED_HIT, wither.getX(), wither.getY() + 1.0, wither.getZ(),
                40, 0.5, 0.5, 0.5, 0.1);

        serverLevel.playSound(null, wither.getX(), wither.getY(), wither.getZ(),
                ModSounds.ANVIL_CRUSH.get(), SoundSource.BLOCKS, 1.5f, 0.7f);
        serverLevel.playSound(null, wither.getX(), wither.getY(), wither.getZ(),
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0f, 1.8f);

        notifyNearbyPlayers(serverLevel, wither.blockPosition(),
                Component.translatable("message.golem_logix.wither_imploded").withStyle(ChatFormatting.DARK_PURPLE));
        wither.discard();
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        Entity victim = event.getEntity();
        Level level = victim.level();
        if (level.isClientSide() || victim.isRemoved() || !isAnvilDamage(level, victim, event.getSource())) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) level;
        // 1. The Wither in its spawn window (in case damage did get through)
        if (victim instanceof WitherBoss wither && isInWitherWindow(wither)) {
            implodeWither(serverLevel, wither);
            event.setNewDamage(0.0f);
            return;
        }

        // 2. The golem rituals (recipes "golem_logix:anvil_crushing" from data packs)
        AnvilCrushingRecipe ritual = AnvilCrushingRecipe.find(serverLevel, victim);
        if (ritual == null) {
            return;
        }
        float currentHealth = event.getEntity().getHealth();
        if (currentHealth > ritual.maxHealth()) {
            warnHealthTooHigh(serverLevel, victim, currentHealth);
            return;
        }
        ItemStack reward = ritual.battered(currentHealth) ? ritual.rollResult(serverLevel.getRandom()) : ItemStack.EMPTY;
        if (!reward.isEmpty()) {
            completeCrush(serverLevel, victim, reward);
            event.setNewDamage(0.0f);
        }
    }

    private static void warnHealthTooHigh(ServerLevel serverLevel, Entity victim, float currentHealth) {
        Component warning = victim instanceof SnowGolem
                ? Component.translatable("message.golem_logix.snow_golem_full_hp").withStyle(ChatFormatting.YELLOW)
                : Component.translatable("message.golem_logix.golem_hp_too_high", String.format(Locale.ROOT, "%.0f", currentHealth))
                        .withStyle(ChatFormatting.YELLOW);
        notifyNearbyPlayers(serverLevel, victim.blockPosition(), warning);
        serverLevel.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 1.0, victim.getZ(),
                15, 0.3, 0.3, 0.3, 0.1);
    }

    private static void completeCrush(ServerLevel serverLevel, Entity victim, ItemStack reward) {
        awardPlateEffects(serverLevel, victim.blockPosition(), victim.getX(), victim.getY() + 0.2, victim.getZ(), reward);
        victim.discard();
    }

    private static void awardPlateEffects(ServerLevel serverLevel, BlockPos effectPos, double x, double y, double z, ItemStack reward) {
        Component rewardName = reward.getCount() > 1
                ? Component.literal(reward.getCount() + "x ").append(reward.getHoverName())
                : reward.getHoverName();
        serverLevel.addFreshEntity(new ItemEntity(serverLevel, x, y, z, reward));

        serverLevel.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 0.3, z,
                35, 0.3, 0.3, 0.3, 0.05);
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.3, z,
                25, 0.2, 0.2, 0.2, 0.03);

        serverLevel.playSound(null, x, y, z,
                ModSounds.ANVIL_CRUSH.get(), SoundSource.BLOCKS, 1.2f, 1.0f);
        serverLevel.playSound(null, x, y, z,
                SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.0f, 0.9f);

        notifyNearbyPlayers(serverLevel, effectPos,
                Component.translatable("message.golem_logix.crush_success", rewardName).withStyle(ChatFormatting.AQUA));
        // the first plate made on an anvil opens the Dispel method to everyone who saw it
        for (Player p : serverLevel.getEntitiesOfClass(Player.class, new AABB(effectPos).inflate(12.0))) {
            if (p instanceof ServerPlayer sp) {
                SecretKnowledge.plateMade(sp);
            }
        }
    }

    private static boolean isAnvilDamage(Level level, Entity victim, DamageSource source) {
        Entity directSource = source.getDirectEntity();
        if (directSource instanceof FallingBlockEntity fallingBlock) {
            return fallingBlock.getBlockState().getBlock() instanceof AnvilBlock;
        }
        if (source.is(DamageTypes.FALLING_ANVIL)) {
            return true;
        }
        if (!source.is(DamageTypes.FALLING_BLOCK)) {
            return false;
        }
        BlockPos pos = victim.blockPosition();
        if (level.getBlockState(pos).getBlock() instanceof AnvilBlock
                || level.getBlockState(pos.above()).getBlock() instanceof AnvilBlock
                || level.getBlockState(pos.above(2)).getBlock() instanceof AnvilBlock) {
            return true;
        }
        AABB box = victim.getBoundingBox().inflate(1.0, 2.0, 1.0);
        for (FallingBlockEntity fb : level.getEntitiesOfClass(FallingBlockEntity.class, box)) {
            if (fb.getBlockState().getBlock() instanceof AnvilBlock) {
                return true;
            }
        }
        return false;
    }

    private static void notifyNearbyPlayers(ServerLevel level, BlockPos pos, Component message) {
        List<Player> players = level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(12.0));
        for (Player p : players) {
            p.displayClientMessage(message, true);
        }
    }
}
