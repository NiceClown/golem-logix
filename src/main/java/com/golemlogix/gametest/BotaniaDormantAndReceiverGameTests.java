package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.blocks.OvergrownAtlasCoreBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.recipe.SourceProviderCondition;
import com.golemlogix.system.GolemNode;
import com.golemlogix.system.Recipes;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.system.SourceProviderPolicy;
import com.golemlogix.upgrade.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * NeoForge 26.1.2 GameTests for the universal dormant Botania integration and Logical Mana Receiver:
 * dormant gating, Cryo-Pump AUTO policy, Overgrown Atlas Core static block, 25:1 lossless Mana->Source conversion
 * into adjacent &amp; networked Cryo-Source Jars, 4-coprocessor 150 Source/s hard cap, redstone pause &amp; full-buffer
 * backpressure, and Spark flag sync.
 */
public final class BotaniaDormantAndReceiverGameTests {
    private BotaniaDormantAndReceiverGameTests() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    /**
     * Verifies dormant gating when Botania is absent on 26.1.2:
     * - Botania recipes are skipped cleanly via neoforge:mod_loaded + golem_logix:source_provider
     * - SourceHelper.botaniaLoaded() / botaniaSourceEnabled() / SourceProviderCondition("botania") are all false
     * - Cryo-Pump AUTO policy honors botaniaEnabled properly
     * - Overgrown Atlas Core has zero BlockEntity and is not a GolemNode
     * - Logical Mana Receiver places as 1x2x1 (LOWER owns BE, UPPER has no BE), ticks into STATUS_NO_BOTANIA,
     *   advertises full backpressure while dormant, and cleans up both halves when broken.
     */
    public static void botaniaDormantGatingAndCryoPumpAuto(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();

        helper.assertTrue(!BotaniaCompat.isLoaded(), "Botania is absent in 26.1.2 runtime");
        helper.assertTrue(!SourceHelper.botaniaLoaded(), "SourceHelper.botaniaLoaded is false without Botania");
        helper.assertTrue(!SourceHelper.botaniaSourceEnabled(), "SourceHelper.botaniaSourceEnabled is false without Botania");
        helper.assertTrue(!new SourceProviderCondition("botania").test(ICondition.IContext.EMPTY),
                "SourceProviderCondition(botania) is false without Botania");

        helper.assertTrue(server.getRecipeManager().byKey(Recipes.key(id("botania/overgrown_atlas_core"))).isEmpty(),
                "Pure Daisy recipe must be absent when Botania is not loaded");
        helper.assertTrue(server.getRecipeManager().byKey(Recipes.key(id("botania/logical_mana_receiver"))).isEmpty(),
                "Runic Altar recipe must be absent when Botania is not loaded");

        // Policy verification for Cryo-Pump AUTO & Cryo-Source Jar
        helper.assertTrue(!SourceHelper.resolveCryoPumpEnabled(
                SourceProviderPolicy.CryoPumpMode.AUTO, false, false, false, false, true),
                "Cryo-Pump AUTO disables when Botania is active");
        helper.assertTrue(SourceHelper.resolveCryoSourceJarEnabled(false, false, false, true, false),
                "Cryo-Source Jar stays enabled when Botania is active");

        // Overgrown Atlas Core: plain static block, zero BlockEntity, zero GolemNode
        BlockPos corePos = new BlockPos(2, 1, 2);
        helper.setBlock(corePos, ModBlocks.OVERGROWN_ATLAS_CORE.get().defaultBlockState());
        BlockState coreState = helper.getBlockState(corePos);
        helper.assertTrue(coreState.getBlock() instanceof OvergrownAtlasCoreBlock
                        && !(coreState.getBlock() instanceof GolemNode),
                "Overgrown Atlas Core is a plain non-network block");
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(corePos)) == null,
                "Overgrown Atlas Core must have zero BlockEntity");

        // Logical Mana Receiver 1x2x1 placement & dormant tick
        BlockPos recvPos = new BlockPos(5, 1, 2);
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        BlockState lower = helper.getBlockState(recvPos);
        BlockState upper = helper.getBlockState(recvPos.above());
        helper.assertTrue(lower.is(ModBlocks.LOGICAL_MANA_RECEIVER.get())
                        && lower.getValue(LogicalManaReceiverBlock.HALF) == DoubleBlockHalf.LOWER,
                "lower cell has LOWER half");
        helper.assertTrue(upper.is(ModBlocks.LOGICAL_MANA_RECEIVER.get())
                        && upper.getValue(LogicalManaReceiverBlock.HALF) == DoubleBlockHalf.UPPER,
                "upper cell has UPPER half");
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(recvPos)) instanceof LogicalManaReceiverBlockEntity,
                "LOWER owns LogicalManaReceiverBlockEntity");
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(recvPos.above())) == null,
                "UPPER has no separate BlockEntity");

        LogicalManaReceiverBlockEntity be = helper.getBlockEntity(recvPos, LogicalManaReceiverBlockEntity.class);
        be.serverTick();
        helper.assertTrue(be.status() == LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA,
                "dormant receiver enters STATUS_NO_BOTANIA, got " + be.status());
        helper.assertTrue(be.isFullForMana() && be.availableSpaceForMana() == 0 && !be.canReceiveManaFromBursts(),
                "dormant receiver advertises full backpressure");

        // Paired break: breaking UPPER removes LOWER cleanly
        level.destroyBlock(helper.absolutePos(recvPos.above()), false);
        helper.assertBlockNotPresent(ModBlocks.LOGICAL_MANA_RECEIVER.get(), recvPos);
        helper.assertBlockNotPresent(ModBlocks.LOGICAL_MANA_RECEIVER.get(), recvPos.above());
        helper.succeed();
    }

    /**
     * Verifies 25:1 Mana-to-Source conversion, lossless remainder preservation, and delivery into both
     * adjacent and Snow-Pipe networked Cryo-Source Jars.
     */
    public static void botaniaReceiverConversionRemainderAndNetworkJars(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // 1. Adjacent Cryo-Source Jar: 160 Mana -> 6 Source + 10 Mana remainder, then +15 Mana -> 1 Source + 0 remainder
        BlockPos recvPos = new BlockPos(3, 1, 3);
        BlockPos jarPos = recvPos.east();
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        LogicalManaReceiverBlockEntity recv = helper.getBlockEntity(recvPos, LogicalManaReceiverBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        recv.setAllowConversionWhenDormantForTest(true);

        recv.receiveMana(160);
        helper.assertTrue(recv.currentMana() == 160, "buffer holds 160 Mana before conversion");

        helper.runAfterDelay(15, () -> {
            helper.assertTrue(jar.available() == 6,
                    "160 Mana converts at 25:1 into 6 Source, got " + jar.available());
            helper.assertTrue(recv.currentMana() == 10,
                    "10 Mana remainder preserved losslessly, got " + recv.currentMana());

            recv.receiveMana(15); // 10 + 15 = 25 -> +1 Source, 0 remainder
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(jar.available() == 7 && recv.currentMana() == 0,
                        "25 Mana produces +1 Source (total 7) with 0 remainder, got src=" + jar.available() + " mana=" + recv.currentMana());

                // 2. Networked Cryo-Source Jar connected via bottom-docked Snow Pipes (no adjacent jar)
                BlockPos netRecvPos = new BlockPos(3, 2, 7);
                BlockPos pipe1 = netRecvPos.below();
                BlockPos pipe2 = pipe1.east();
                BlockPos netJarPos = pipe2.east();
                LogicalManaReceiverBlock.place(level, helper.absolutePos(netRecvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
                helper.setBlock(pipe1, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState());
                helper.setBlock(pipe2, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState());
                CryoJarBlock.place(level, helper.absolutePos(netJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

                LogicalManaReceiverBlockEntity netRecv = helper.getBlockEntity(netRecvPos, LogicalManaReceiverBlockEntity.class);
                CryoJarBlockEntity netJar = helper.getBlockEntity(netJarPos, CryoJarBlockEntity.class);
                netRecv.setAllowConversionWhenDormantForTest(true);
                netRecv.receiveMana(250); // 10 Source

                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(netJar.available() == 10 && netRecv.currentMana() == 0,
                            "networked Cryo-Source Jar receives 10 Source from 250 Mana via Snow Pipes, got src="
                                    + netJar.available() + " mana=" + netRecv.currentMana());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Verifies 4-coprocessor 150 Source/s hard cap (75 Source per 10 ticks vs 15 Source base),
     * full-buffer &amp; full-jar backpressure, Redstone Module pause, config toggle, and Spark flag sync.
     */
    public static void botaniaReceiverCoprocessorCapRedstoneBackpressureAndSpark(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos recvPos = new BlockPos(4, 1, 4);
        BlockPos jarPos = recvPos.east();
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        LogicalManaReceiverBlockEntity recv = helper.getBlockEntity(recvPos, LogicalManaReceiverBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        recv.setAllowConversionWhenDormantForTest(true);

        // Base rate = 30 Source/s -> 15 Source per 10t step
        helper.assertTrue(recv.maxSourcePerSecond() == 30, "base rate is 30 Source/s, got " + recv.maxSourcePerSecond());
        recv.receiveMana(10_000);
        helper.assertTrue(recv.isFullForMana() && recv.availableSpaceForMana() == 0,
                "10,000 Mana buffer triggers full backpressure");

        // Install 4 Compressed Co-Processors -> 150 Source/s hard cap (75 Source per 10t step)
        for (int i = 0; i < 4; i++) {
            recv.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }
        helper.assertTrue(recv.maxSourcePerSecond() == 150,
                "4 coprocessors cap rate at 150 Source/s, got " + recv.maxSourcePerSecond());
        helper.assertTrue(!recv.getUpgrades().canPlaceItem(4, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get())),
                "slot 4 is reserved for Redstone Module and rejects a 5th coprocessor");

        // Spark flag sync check (server -> update tag -> client readUpdateTag)
        helper.assertTrue(!recv.hasAttachedSpark(), "spark initially absent");
        recv.setSparkAttachedForTest(true);
        helper.assertTrue(recv.hasAttachedSpark(), "spark test hook activates hasAttachedSpark");
        CompoundTag updateTag = recv.getUpdateTag(level.registryAccess());
        helper.assertTrue(updateTag.getBooleanOr("Spark", false), "update tag carries Spark=true");
        recv.readUpdateTag(updateTag, level.registryAccess());
        helper.assertTrue(recv.clientSparkAttached, "clientSparkAttached synced from update tag");

        // Run 20 ticks -> 2 conversion cycles at 75 Source/step = 150 Source delivered (3,750 Mana consumed -> 6,250 left)
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(jar.available() == 150,
                    "20 ticks at 150 Source/s delivers exactly 150 Source, got " + jar.available());
            helper.assertTrue(recv.currentMana() == 6_250,
                    "3,750 Mana consumed (6,250 remain), got " + recv.currentMana());
            helper.assertTrue(recv.availableSpaceForMana() == 3_750 && !recv.isFullForMana(),
                    "3,750 Mana space reopened after conversion, got " + recv.availableSpaceForMana());

            // Redstone Module pause: HIGH mode with no signal pauses conversion & advertises full backpressure
            recv.getUpgrades().setItem(4, new ItemStack(ModItems.REDSTONE_MODULE.get()));
            recv.redstone().setMode(RedstoneMode.HIGH);
            int manaBeforePause = recv.currentMana();
            int jarBeforePause = jar.available();

            helper.runAfterDelay(15, () -> {
                helper.assertTrue(recv.status() == LogicalManaReceiverBlockEntity.STATUS_REDSTONE,
                        "unpowered HIGH redstone pauses receiver, got status=" + recv.status());
                helper.assertTrue(recv.isFullForMana() && recv.availableSpaceForMana() == 0 && !recv.canReceiveManaFromBursts(),
                        "redstone-paused receiver halts Spreaders & Sparks");
                helper.assertTrue(recv.currentMana() == manaBeforePause && jar.available() == jarBeforePause,
                        "redstone pause consumes zero Mana and delivers zero Source");

                // Power the receiver -> resumes conversion!
                BlockPos torchPos = recvPos.west();
                helper.setBlock(torchPos, Blocks.REDSTONE_TORCH.defaultBlockState());
                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(jar.available() > jarBeforePause && recv.currentMana() < manaBeforePause,
                            "powering HIGH redstone resumes conversion");

                    // Config disable check
                    boolean oldCfg = GolemConfig.SOURCE_BOTANIA.get();
                    try {
                        GolemConfig.SOURCE_BOTANIA.set(false);
                        recv.serverTick();
                        helper.assertTrue(recv.status() == LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG,
                                "config=false sets STATUS_DISABLED_BY_CONFIG, got " + recv.status());
                        helper.assertTrue(recv.isFullForMana() && recv.availableSpaceForMana() == 0,
                                "config=false advertises full backpressure");
                    } finally {
                        GolemConfig.SOURCE_BOTANIA.set(oldCfg);
                    }
                    helper.succeed();
                });
            });
        });
    }
}
