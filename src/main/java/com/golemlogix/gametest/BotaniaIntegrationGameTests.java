package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.botania.BotaniaCompat;
import com.golemlogix.recipe.SourceProviderCondition;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.violetmoon.botania.api.mana.ManaReceiver;
import org.violetmoon.botania.api.mana.capability.ManaSparkAttachable;
import org.violetmoon.botania.api.recipe.PureDaisyRecipe;
import org.violetmoon.botania.api.recipe.RunicAltarRecipe;
import org.violetmoon.botania.common.block.entity.flower.misc.PureDaisyBlockEntity;
import org.violetmoon.botania.common.block.entity.mana.ManaPoolBlockEntity;
import org.violetmoon.botania.common.block.entity.mana.ManaSpreaderBlockEntity;
import org.violetmoon.botania.common.item.BotaniaItems;
import org.violetmoon.botania.common.item.ManaSparkItem;

/**
 * End-to-end NeoForge GameTests for the Botania integration:
 * Pure Daisy transmutation (Atlas Core -> Overgrown Atlas Core), Runic Altar recipe loading,
 * live Mana Spreader burst delivery & 25:1 lossless conversion, 4-accelerator 150 Source/s hard cap,
 * Mana Spark transfer & backpressure on full jar / redstone pause, and clean dormant mode under {@code -PnoBotania}.
 *
 * <p>Direct references to {@code org.violetmoon.botania.*} are isolated inside {@link BotaniaApi}, which is only
 * loaded when {@link BotaniaCompat#isLoaded()} is {@code true}.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BotaniaIntegrationGameTests {
    private static final String T = "empty";

    private BotaniaIntegrationGameTests() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    private static Block botaniaBlock(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(BotaniaCompat.MOD_ID, path));
    }

    private static void placeCryoJar(ServerLevel level, BlockPos base) {
        BlockState lower = ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                .setValue(CryoJarBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                .setValue(CryoJarBlock.HALF, DoubleBlockHalf.UPPER);
        level.setBlock(base, lower, Block.UPDATE_ALL);
        level.setBlock(base.above(), upper, Block.UPDATE_ALL);
    }

    /**
     * Dual-mode test (passes WITH and WITHOUT Botania):
     * - Without Botania: conditional recipes absent, SourceProviderCondition("botania") false, receiver ticks cleanly into STATUS_NO_BOTANIA.
     * - With Botania: Pure Daisy + Runic Altar recipes loaded, Overgrown Atlas Core has zero BE & zero channels,
     *   and toggling [source_providers].botania = false disables capabilities and enters STATUS_DISABLED_BY_CONFIG.
     */
    @GameTest(template = T, batch = "botania_config", timeoutTicks = 120)
    public static void botania_recipesAndDormancy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        boolean loaded = BotaniaCompat.isLoaded();
        helper.assertTrue(loaded == SourceHelper.botaniaLoaded(),
                "BotaniaCompat.isLoaded must match SourceHelper.botaniaLoaded");

        BlockPos recPos = new BlockPos(3, 1, 3);
        BlockPos corePos = new BlockPos(5, 1, 3);
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        helper.setBlock(corePos, ModBlocks.OVERGROWN_ATLAS_CORE.get().defaultBlockState());

        // Overgrown Atlas Core is always inert: zero BlockEntity, zero channels
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(corePos)) == null,
                "Overgrown Atlas Core must have zero BlockEntity");
        helper.assertTrue(!GolemNetwork.get(level, helper.absolutePos(corePos)).hasCore(),
                "Overgrown Atlas Core must not form a GolemNetwork core");

        if (!loaded) {
            helper.assertTrue(server.getRecipeManager().byKey(id("botania/overgrown_atlas_core")).isEmpty(),
                    "Pure Daisy recipe must be absent without Botania");
            helper.assertTrue(server.getRecipeManager().byKey(id("botania/logical_mana_receiver")).isEmpty(),
                    "Runic Altar recipe must be absent without Botania");
            helper.assertTrue(!new SourceProviderCondition("botania").test(ICondition.IContext.EMPTY),
                    "SourceProviderCondition(botania) must be false without Botania");
            helper.assertTrue(!SourceHelper.botaniaSourceEnabled(),
                    "botaniaSourceEnabled must be false without Botania");
            helper.assertTrue(!BotaniaCompat.hasAttachedSpark(level, helper.absolutePos(recPos)),
                    "hasAttachedSpark fallback must be false without Botania");

            helper.runAfterDelay(5, () -> {
                LogicalManaReceiverBlockEntity be = (LogicalManaReceiverBlockEntity) helper.getBlockEntity(recPos);
                helper.assertTrue(be.status() == LogicalManaReceiverBlockEntity.STATUS_NO_BOTANIA,
                        "Expected STATUS_NO_BOTANIA without Botania, got " + be.status());
                helper.succeed();
            });
            return;
        }

        // Botania loaded: verify Pure Daisy and Runic Altar recipes
        var daisyHolder = server.getRecipeManager().byKey(id("botania/overgrown_atlas_core"));
        var altarHolder = server.getRecipeManager().byKey(id("botania/logical_mana_receiver"));
        helper.assertTrue(daisyHolder.isPresent(), "Pure Daisy recipe must be loaded");
        helper.assertTrue(altarHolder.isPresent(), "Runic Altar recipe must be loaded");
        BotaniaApi.assertRecipes(helper, level, helper.absolutePos(corePos), daisyHolder.get().value(), altarHolder.get().value());
        helper.assertTrue(new SourceProviderCondition("botania").test(ICondition.IContext.EMPTY),
                "SourceProviderCondition(botania) must be true with Botania");

        boolean prev = GolemConfig.SOURCE_BOTANIA.get();
        GolemConfig.SOURCE_BOTANIA.set(false);
        helper.runAfterDelay(4, () -> {
            try {
                LogicalManaReceiverBlockEntity be = (LogicalManaReceiverBlockEntity) helper.getBlockEntity(recPos);
                helper.assertTrue(be.status() == LogicalManaReceiverBlockEntity.STATUS_DISABLED_BY_CONFIG,
                        "Expected STATUS_DISABLED_BY_CONFIG when disabled, got " + be.status());
                helper.assertTrue(be.isFull(), "Disabled receiver must report isFull() == true");
                helper.assertTrue(be.availableSpaceForMana() == 0, "Disabled receiver must report 0 available space");
                BotaniaApi.assertCapabilitiesAbsent(helper, level, helper.absolutePos(recPos));
            } finally {
                GolemConfig.SOURCE_BOTANIA.set(prev);
            }
            helper.succeed();
        });
    }

    /** Verifies live Pure Daisy transmutation: golem_logix:atlas_core -> golem_logix:overgrown_atlas_core. */
    @GameTest(template = T, timeoutTicks = 200)
    public static void botania_pureDaisyTransmutation(GameTestHelper helper) {
        if (!BotaniaCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos daisyRel = new BlockPos(4, 2, 4);
        BlockPos coreRel = new BlockPos(5, 2, 4);
        helper.setBlock(daisyRel.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        helper.setBlock(daisyRel, botaniaBlock("pure_daisy").defaultBlockState());
        helper.setBlock(coreRel, ModBlocks.ATLAS_CORE.get().defaultBlockState());

        BotaniaApi.acceleratePureDaisy(helper, level, helper.absolutePos(daisyRel), helper.absolutePos(coreRel));
        helper.assertTrue(level.getBlockState(helper.absolutePos(coreRel)).is(ModBlocks.OVERGROWN_ATLAS_CORE.get()),
                "Pure Daisy must transmute Atlas Core into Overgrown Atlas Core");
        helper.succeed();
    }

    /**
     * Verifies 25:1 lossless conversion (1024 Mana -> 40 Source + 24 remainder; +1 Mana -> 41 Source + 0 remainder),
     * capability forwarding on BOTH LOWER and UPPER halves (including null Direction), and 4-accelerator 150 Source/s hard cap.
     */
    @GameTest(template = T, timeoutTicks = 160)
    public static void botania_conversionRemainderAndFourCoprocessorCap(GameTestHelper helper) {
        if (!BotaniaCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos recRel = new BlockPos(3, 1, 3);
        BlockPos jarRel = new BlockPos(4, 1, 3);
        BlockPos recAbs = helper.absolutePos(recRel);
        BlockPos jarAbs = helper.absolutePos(jarRel);

        LogicalManaReceiverBlock.place(level, recAbs, Direction.NORTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeCryoJar(level, jarAbs);

        // Verify ManaReceiver capability works on BOTH halves & null Direction, and deliver 1024 Mana via UPPER half
        BotaniaApi.verifyCapabilitiesAndDeliver(helper, level, recAbs, 1024);

        helper.runAfterDelay(12, () -> {
            LogicalManaReceiverBlockEntity rec = (LogicalManaReceiverBlockEntity) level.getBlockEntity(recAbs);
            CryoJarBlockEntity jar = (CryoJarBlockEntity) level.getBlockEntity(jarAbs);
            // At base 30 Source/s = 15 Source/10t, after 12t at least 15 Source converted; wait 35 more ticks to drain all 40 Source
            helper.assertTrue(jar.available() >= 15, "Expected at least 15 Source after first 10-tick batch, got " + jar.available());

            helper.runAfterDelay(35, () -> {
                helper.assertTrue(jar.available() == 40,
                        "Expected exact 40 Source from 1024 Mana (25:1), got " + jar.available());
                helper.assertTrue(rec.currentMana() == 24,
                        "Expected lossless 24 Mana remainder, got " + rec.currentMana());

                // Add 1 more Mana -> 25 Mana -> 1 extra Source, 0 remainder
                rec.receiveMana(1);
                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(jar.available() == 41,
                            "Expected 41 Source after adding 1 Mana to 24 remainder, got " + jar.available());
                    helper.assertTrue(rec.currentMana() == 0,
                            "Expected 0 Mana remaining, got " + rec.currentMana());

                    // Slot 4 Compressed Co-Processors -> rate hard-capped at 150 Source/s (75 Source per 10 ticks)
                    for (int i = 0; i < 4; i++) {
                        rec.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                    }
                    helper.assertTrue(rec.ratePerSecond() == 150,
                            "Expected 150 Source/s with 4 coprocessors, got " + rec.ratePerSecond());

                    int before = jar.available();
                    rec.receiveMana(10000);
                    helper.runAfterDelay(20, () -> {
                        int gained = jar.available() - before;
                        helper.assertTrue(gained == 150,
                                "Expected exactly 150 Source in 20 ticks (1s) at 4-coprocessor cap, got " + gained);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Verifies a live Botania Mana Spreader shooting bursts into LogicalManaReceiver (converting into Cryo-Source)
     * plus backpressure on full jar and redstone pause.
     */
    @GameTest(template = T, timeoutTicks = 200)
    public static void botania_liveSpreaderBurstAndBackpressure(GameTestHelper helper) {
        if (!BotaniaCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos spreaderRel = new BlockPos(2, 1, 4);
        BlockPos recRel = new BlockPos(5, 1, 4);
        BlockPos jarRel = new BlockPos(6, 1, 4);
        BlockPos redstoneRel = new BlockPos(5, 1, 5);

        BlockPos spreaderAbs = helper.absolutePos(spreaderRel);
        BlockPos recAbs = helper.absolutePos(recRel);
        BlockPos jarAbs = helper.absolutePos(jarRel);

        LogicalManaReceiverBlock.place(level, recAbs, Direction.NORTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeCryoJar(level, jarAbs);
        helper.setBlock(spreaderRel, botaniaBlock("mana_spreader").defaultBlockState());

        BotaniaApi.aimAndChargeSpreader(helper, level, spreaderAbs, recAbs, 1000);

        // Wait for live ManaBurstEntity flight, collision, and 10-tick Source conversion
        helper.runAfterDelay(45, () -> {
            CryoJarBlockEntity jar = (CryoJarBlockEntity) level.getBlockEntity(jarAbs);
            LogicalManaReceiverBlockEntity rec = (LogicalManaReceiverBlockEntity) level.getBlockEntity(recAbs);
            helper.assertTrue(jar.available() > 0 || rec.currentMana() > 0,
                    "Live Mana Spreader burst must collide with LogicalManaReceiver and deliver Mana (jar=" + jar.available() + ", mana=" + rec.currentMana() + ")");

            // Redstone pause -> halts Spreader & Spark intake immediately
            helper.setBlock(redstoneRel, Blocks.REDSTONE_BLOCK.defaultBlockState());
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(rec.isRedstonePaused(), "Receiver must be redstone-paused");
                helper.assertTrue(rec.status() == LogicalManaReceiverBlockEntity.STATUS_REDSTONE,
                        "Expected STATUS_REDSTONE, got " + rec.status());
                helper.assertTrue(rec.isFull(), "Redstone-paused receiver must report isFull() == true");
                helper.assertTrue(!rec.canReceiveFromBursts(), "Redstone-paused receiver must reject bursts");
                helper.assertTrue(rec.availableSpaceForMana() == 0, "Redstone-paused receiver must expose 0 Spark space");

                // Remove redstone, fill jar completely & fill Mana buffer -> backpressure STATUS_NO_JAR + isFull()
                helper.setBlock(redstoneRel, Blocks.AIR.defaultBlockState());
                jar.fill(Integer.MAX_VALUE, false);
                rec.receiveMana(rec.maxMana());
                helper.runAfterDelay(15, () -> {
                    helper.assertTrue(rec.status() == LogicalManaReceiverBlockEntity.STATUS_NO_JAR,
                            "Expected STATUS_NO_JAR when jar is full, got " + rec.status());
                    helper.assertTrue(rec.isFull(), "Full Mana buffer must report isFull() == true");
                    helper.assertTrue(rec.availableSpaceForMana() == 0, "Full buffer must report 0 Spark space");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Verifies Mana Spark attachment on Logical Mana Receiver LOWER half, live Mana streaming from a nearby Mana Pool Spark,
     * Cryo-Source conversion, and clean backpressure when paused by redstone.
     */
    @GameTest(template = T, timeoutTicks = 180)
    public static void botania_manaSparkTransferAndPause(GameTestHelper helper) {
        if (!BotaniaCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos poolRel = new BlockPos(2, 1, 3);
        BlockPos recRel = new BlockPos(5, 1, 3);
        BlockPos jarRel = new BlockPos(6, 1, 3);
        BlockPos redstoneRel = new BlockPos(5, 1, 4);

        BlockPos poolAbs = helper.absolutePos(poolRel);
        BlockPos recAbs = helper.absolutePos(recRel);
        BlockPos jarAbs = helper.absolutePos(jarRel);

        helper.setBlock(poolRel, botaniaBlock("mana_pool").defaultBlockState());
        LogicalManaReceiverBlock.place(level, recAbs, Direction.NORTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeCryoJar(level, jarAbs);

        BotaniaApi.setupSparkPair(helper, level, poolAbs, recAbs, 50000);

        LogicalManaReceiverBlockEntity rec = (LogicalManaReceiverBlockEntity) level.getBlockEntity(recAbs);
        helper.assertTrue(rec.hasAttachedSpark(), "Receiver must detect attached Botania Mana Spark");

        helper.runAfterDelay(35, () -> {
            CryoJarBlockEntity jar = (CryoJarBlockEntity) level.getBlockEntity(jarAbs);
            int poolManaAfter = BotaniaApi.poolMana(level, poolAbs);
            helper.assertTrue(poolManaAfter < 50000,
                    "Mana Pool must have transferred Mana via Sparks (poolMana=" + poolManaAfter + ")");
            helper.assertTrue(jar.available() > 0,
                    "Spark-delivered Mana must convert into Cryo-Source in adjacent jar (jar=" + jar.available() + ")");

            // Redstone pause -> areIncomingTransfersDone() == true and Spark stops draining Pool
            helper.setBlock(redstoneRel, Blocks.REDSTONE_BLOCK.defaultBlockState());
            helper.runAfterDelay(6, () -> {
                BotaniaApi.assertSparkPaused(helper, level, recAbs);
                int poolAtPause = BotaniaApi.poolMana(level, poolAbs);
                helper.runAfterDelay(15, () -> {
                    int poolLater = BotaniaApi.poolMana(level, poolAbs);
                    helper.assertTrue(poolLater == poolAtPause,
                            "Mana Pool must stop draining via Spark while receiver is redstone-paused (" + poolAtPause + " -> " + poolLater + ")");
                    helper.succeed();
                });
            });
        });
    }

    /** Isolated inner helper referencing Botania classes only when Botania is loaded. */
    private static final class BotaniaApi {
        private static void assertRecipes(GameTestHelper helper, ServerLevel level, BlockPos pos, Object daisyVal, Object altarVal) {
            helper.assertTrue(daisyVal instanceof PureDaisyRecipe,
                    "Expected PureDaisyRecipe, got " + daisyVal.getClass().getName());
            PureDaisyRecipe daisy = (PureDaisyRecipe) daisyVal;
            helper.assertTrue(daisy.matches(level, pos, ModBlocks.ATLAS_CORE.get().defaultBlockState()),
                    "Pure Daisy recipe must match golem_logix:atlas_core");

            helper.assertTrue(altarVal instanceof RunicAltarRecipe,
                    "Expected RunicAltarRecipe, got " + altarVal.getClass().getName());
            RunicAltarRecipe altar = (RunicAltarRecipe) altarVal;
            helper.assertTrue(altar.getMana() == 12000,
                    "Expected Runic Altar Mana cost 12000, got " + altar.getMana());
            ItemStack out = altar.getResultItem(level.registryAccess());
            helper.assertTrue(out.is(ModBlocks.LOGICAL_MANA_RECEIVER.get().asItem()),
                    "Runic Altar output must be logical_mana_receiver, got " + out);
        }

        private static void assertCapabilitiesAbsent(GameTestHelper helper, ServerLevel level, BlockPos basePos) {
            helper.assertTrue(ManaReceiver.LOOKUP.find(level, basePos, Direction.NORTH) == null,
                    "Disabled receiver must not expose ManaReceiver capability");
            helper.assertTrue(ManaSparkAttachable.LOOKUP.find(level, basePos) == null,
                    "Disabled receiver must not expose ManaSparkAttachable capability");
        }

        private static void acceleratePureDaisy(GameTestHelper helper, ServerLevel level, BlockPos daisyPos, BlockPos corePos) {
            BlockEntity be = level.getBlockEntity(daisyPos);
            helper.assertTrue(be instanceof PureDaisyBlockEntity,
                    "Expected PureDaisyBlockEntity at " + daisyPos + ", got " + be);
            PureDaisyBlockEntity daisy = (PureDaisyBlockEntity) be;
            // Pure Daisy ticks each of its 8 neighbors; stepping tickFlower up to 1600 times finishes the 150-cycle transmutation immediately
            for (int i = 0; i < 1600; i++) {
                if (level.getBlockState(corePos).is(ModBlocks.OVERGROWN_ATLAS_CORE.get())) {
                    break;
                }
                daisy.tickFlower();
            }
        }

        private static void verifyCapabilitiesAndDeliver(GameTestHelper helper, ServerLevel level, BlockPos basePos, int mana) {
            ManaReceiver lowerNull = ManaReceiver.LOOKUP.find(level, basePos, null);
            ManaReceiver lowerUp = ManaReceiver.LOOKUP.find(level, basePos, Direction.UP);
            ManaReceiver upperNorth = ManaReceiver.LOOKUP.find(level, basePos.above(), Direction.NORTH);
            ManaReceiver upperNull = ManaReceiver.LOOKUP.find(level, basePos.above(), null);
            helper.assertTrue(lowerNull != null && lowerUp != null && upperNorth != null && upperNull != null,
                    "ManaReceiver must be exposed on BOTH LOWER and UPPER halves for any Direction including null");
            helper.assertTrue(ManaSparkAttachable.LOOKUP.find(level, basePos) != null,
                    "ManaSparkAttachable must be exposed on LOWER half");
            helper.assertTrue(ManaSparkAttachable.LOOKUP.find(level, basePos.above()) == null,
                    "ManaSparkAttachable must be canonical on LOWER half only");
            upperNorth.receiveMana(mana);
        }

        private static void aimAndChargeSpreader(GameTestHelper helper, ServerLevel level, BlockPos spreaderPos, BlockPos targetPos, int mana) {
            BlockEntity be = level.getBlockEntity(spreaderPos);
            helper.assertTrue(be instanceof ManaSpreaderBlockEntity,
                    "Expected ManaSpreaderBlockEntity at " + spreaderPos + ", got " + be);
            ManaSpreaderBlockEntity spreader = (ManaSpreaderBlockEntity) be;
            spreader.bindTo(helper.makeMockPlayer(GameType.SURVIVAL), ItemStack.EMPTY, targetPos, Direction.WEST);
            spreader.receiveMana(mana);
            spreader.checkForReceiver();
        }

        private static void setupSparkPair(GameTestHelper helper, ServerLevel level, BlockPos poolPos, BlockPos recPos, int poolMana) {
            BlockEntity pbe = level.getBlockEntity(poolPos);
            helper.assertTrue(pbe instanceof ManaPoolBlockEntity, "Expected ManaPoolBlockEntity");
            ManaPoolBlockEntity pool = (ManaPoolBlockEntity) pbe;
            pool.receiveMana(poolMana);

            boolean attachedPool = ManaSparkItem.attachSpark(level, poolPos, new ItemStack(BotaniaItems.MANA_SPARK), ItemStack.EMPTY);
            boolean attachedRec = ManaSparkItem.attachSpark(level, recPos, new ItemStack(BotaniaItems.MANA_SPARK), ItemStack.EMPTY);
            helper.assertTrue(attachedPool, "Must attach Mana Spark to Mana Pool");
            helper.assertTrue(attachedRec, "Must attach Mana Spark to Logical Mana Receiver LOWER half");
        }

        private static int poolMana(ServerLevel level, BlockPos poolPos) {
            return level.getBlockEntity(poolPos) instanceof ManaPoolBlockEntity pool ? pool.getCurrentMana() : -1;
        }

        private static void assertSparkPaused(GameTestHelper helper, ServerLevel level, BlockPos recPos) {
            ManaSparkAttachable attachable = ManaSparkAttachable.LOOKUP.find(level, recPos);
            helper.assertTrue(attachable != null, "ManaSparkAttachable must stay registered while paused");
            helper.assertTrue(attachable.areIncomingTransfersDone(), "areIncomingTransfersDone must be true when redstone-paused");
            helper.assertTrue(attachable.getAvailableSpaceForMana() == 0, "getAvailableSpaceForMana must be 0 when redstone-paused");
        }
    }
}
