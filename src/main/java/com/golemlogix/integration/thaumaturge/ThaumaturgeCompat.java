package com.golemlogix.integration.thaumaturge;

import com.golemlogix.blockentity.EssentiaCauldronBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.EssentiaCauldronBlock;
import com.golemlogix.blocks.EternalFrostResonatorBlock;
import com.golemlogix.integration.ModCompatGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Safe soft-dependency entry point for Thaumaturge. Contains ZERO references to Thaumaturge classes so Golem Logix
 * boots and runs cleanly with {@code -PnoThaumaturge} or an incompatible fork sharing {@code modId = "thaumaturge"}.
 */
public final class ThaumaturgeCompat {
    public static final String MOD_ID = "thaumaturge";

    private static final ModCompatGuard GUARD = ModCompatGuard.of(MOD_ID,
            "com.leclowndu93150.thaumaturge.api.aura.AuraHelper",
            "com.leclowndu93150.thaumaturge.api.aspect.IAspect",
            "com.leclowndu93150.thaumaturge.api.aspect.TTAspects",
            "com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities",
            "com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport",
            "com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage",
            "com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStreamPort",
            "com.leclowndu93150.thaumaturge.api.infusion.IInfusionStabiliser",
            "com.leclowndu93150.thaumaturge.api.transaction.SnapshotJournal",
            "com.leclowndu93150.thaumaturge.content.essentia.tube.BlockEssentiaTransport",
            "com.leclowndu93150.thaumaturge.content.infusion.BlockInfusionMatrix",
            "com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment");

    public record AuraSnapshot(float vis, int base, float flux) {
        public static final AuraSnapshot EMPTY = new AuraSnapshot(0f, 0, 0f);
    }

    private ThaumaturgeCompat() {
    }

    public static boolean isLoaded() {
        return GUARD.isAvailable();
    }

    /** Creates the Thaumaturge {@code IEssentiaStreamPort} subclass when loaded, or plain {@link EssentiaCauldronBlock}. */
    public static EssentiaCauldronBlock createCauldronBlock(BlockBehaviour.Properties properties) {
        EssentiaCauldronBlock block = GUARD.call(() -> ThaumaturgeCauldronFactory.create(properties), null);
        return block != null ? block : new EssentiaCauldronBlock(properties);
    }

    /** Creates the Thaumaturge {@code IInfusionStabiliser} subclass when loaded, or plain {@link EternalFrostResonatorBlock}. */
    public static EternalFrostResonatorBlock createResonatorBlock(BlockBehaviour.Properties properties) {
        EternalFrostResonatorBlock block = GUARD.call(() -> ThaumaturgeStabiliserFactory.createResonator(properties), null);
        return block != null ? block : new EternalFrostResonatorBlock(properties);
    }

    /** Creates the Thaumaturge {@code IInfusionStabiliser} subclass when loaded, or plain {@link CryoJarBlock}. */
    public static CryoJarBlock createCryoJarBlock(BlockBehaviour.Properties properties) {
        CryoJarBlock block = GUARD.call(() -> ThaumaturgeStabiliserFactory.createCryoJar(properties), null);
        return block != null ? block : new CryoJarBlock(properties);
    }

    /**
     * Returns the Y offset (4..7) of a valid Thaumaturge Infusion Matrix centered directly above a 3x3
     * Antigravity Reactor whose lower-NW corner is {@code controllerPos}, or {@code -1} if absent/invalid.
     */
    public static int infusionAltarOffsetAboveReactor(Level level, BlockPos controllerPos) {
        return GUARD.callInt(() -> ThaumaturgeBridge.infusionAltarOffsetAboveReactor(level, controllerPos), -1);
    }

    /** Registers Thaumaturge essentia capabilities when Thaumaturge is loaded. */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        GUARD.run(() -> ThaumaturgeCapabilities.register(event));
    }

    public static AuraSnapshot readAura(Level level, BlockPos pos) {
        return GUARD.call(() -> ThaumaturgeBridge.readAura(level, pos), AuraSnapshot.EMPTY);
    }

    public static float drainVis(Level level, BlockPos pos, float amount, boolean simulate) {
        return GUARD.call(() -> ThaumaturgeBridge.drainVis(level, pos, amount, simulate), 0f);
    }

    public static void polluteAura(Level level, BlockPos pos, float flux, boolean showEffect) {
        GUARD.run(() -> ThaumaturgeBridge.polluteAura(level, pos, flux, showEffect));
    }

    public static int pullEssentia(Level level, BlockPos cauldronPos, Direction face, boolean primary, int maxAmount) {
        return GUARD.callInt(() -> ThaumaturgeBridge.pullEssentia(level, cauldronPos, face, primary, maxAmount), 0);
    }

    public static ItemInteractionResult interactPhial(ItemStack stack, Level level, EssentiaCauldronBlockEntity be,
                                                      Player player, InteractionHand hand) {
        return GUARD.call(() -> ThaumaturgeBridge.interactPhial(stack, level, be, player, hand),
                ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
    }

    /** Refreshes visual pipe connections on loaded horizontal adjacent Thaumaturge essentia tubes; returns true once all 4 sides were loaded. */
    public static boolean refreshAdjacentTubes(Level level, BlockPos cauldronPos) {
        return GUARD.callBoolean(() -> ThaumaturgeBridge.refreshAdjacentTubes(level, cauldronPos), true);
    }
}
