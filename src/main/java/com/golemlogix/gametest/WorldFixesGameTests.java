package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.LogicalManaReceiverBlockEntity;
import com.golemlogix.blockentity.PipeBlockEntity;
import com.golemlogix.blocks.AtlantBlock;
import com.golemlogix.blocks.AtlasCasingBlock;
import com.golemlogix.blocks.AtlasConduitBlock;
import com.golemlogix.blocks.ChannelExpanderBlock;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.LogicalManaReceiverBlock;
import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.system.AtlasStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.function.Consumer;

/**
 * Targeted GameTests for world/network/lighting fixes:
 * - Logical Mana Receiver bottom-face-only Frost Pipe docking (basic &amp; dense) and network Source delivery
 * - Side/top pipe rejection and plugged bottom pipe rejection
 * - Atlas Array corner Atlants FORMED dressing and light emission (12 when formed, 0 when unformed)
 * Self-registers when GameTests are enabled without touching GolemGameTestRegistry.java.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID)
public final class WorldFixesGameTests {
    private record TestSpec(String name, Consumer<GameTestHelper> body, int maxTicks) {
    }

    private static final List<TestSpec> TESTS = List.of(
            new TestSpec("worldfixes_manareceiverbottompipeconnectsanddeliverssource",
                    WorldFixesGameTests::manaReceiverBottomPipeConnectsAndDeliversSource, 100),
            new TestSpec("worldfixes_manareceiversideandtoppipesrejected",
                    WorldFixesGameTests::manaReceiverSideAndTopPipesRejected, 100),
            new TestSpec("worldfixes_manareceiverbottompluggedpiperejected",
                    WorldFixesGameTests::manaReceiverBottomPluggedPipeRejected, 100),
            new TestSpec("worldfixes_atlasarraydressesandlightsatlants",
                    WorldFixesGameTests::atlasArrayDressesAndLightsAtlants, 120),
            new TestSpec("worldfixes_legacycasingarrayautomigratestoconduits",
                    WorldFixesGameTests::legacyCasingArrayAutoMigratesToConduits, 120)
    );

    private WorldFixesGameTests() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    @SubscribeEvent
    public static void onRegisterFunctions(RegisterEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (TestSpec t : TESTS) {
                helper.register(id(t.name()), t.body());
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(
                id("world_fixes"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (TestSpec t : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> fn = ResourceKey.create(Registries.TEST_FUNCTION, id(t.name()));
            event.registerTest(id(t.name()), new FunctionGameTestInstance(fn, new TestData<>(env, id("empty"), t.maxTicks(), 0, true)));
        }
    }

    private static void placeRelinkedPipe(GameTestHelper helper, BlockPos rel, SnowPipeBlock pipe) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(rel);
        BlockState state = pipe.relink(pipe.defaultBlockState(), level, abs);
        level.setBlock(abs, state, Block.UPDATE_ALL);
    }

    /**
     * Verifies both Basic Snow Pipe and Dense Frost Pipe connect UP == Link.DEVICE strictly at lowerPos.below(),
     * deliver converted Cryo-Source to a remote Cryo-Source Jar, and set STATUS_WORKING.
     */
    public static void manaReceiverBottomPipeConnectsAndDeliversSource(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Rig 1: Basic Snow Pipe under LOWER half -> pipe run -> remote Cryo-Source Jar
        BlockPos recv1Pos = new BlockPos(2, 2, 2);
        BlockPos pipe1Under = recv1Pos.below();
        BlockPos pipe1Mid = pipe1Under.east();
        BlockPos jar1Pos = pipe1Mid.east();
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recv1Pos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeRelinkedPipe(helper, pipe1Under, ModBlocks.BASIC_SNOW_PIPE.get());
        placeRelinkedPipe(helper, pipe1Mid, ModBlocks.BASIC_SNOW_PIPE.get());
        CryoJarBlock.place(level, helper.absolutePos(jar1Pos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        BlockState under1State = helper.getBlockState(pipe1Under);
        helper.assertTrue(SnowPipeBlock.link(under1State, Direction.UP) == SnowPipeBlock.Link.DEVICE,
                "Basic Snow Pipe below LOWER half must link UP == Link.DEVICE, got " + SnowPipeBlock.link(under1State, Direction.UP));

        // Rig 2: Dense Frost Pipe under LOWER half -> pipe run -> remote Cryo-Source Jar
        BlockPos recv2Pos = new BlockPos(2, 2, 6);
        BlockPos pipe2Under = recv2Pos.below();
        BlockPos pipe2Mid = pipe2Under.east();
        BlockPos jar2Pos = pipe2Mid.east();
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recv2Pos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeRelinkedPipe(helper, pipe2Under, ModBlocks.DENSE_FROST_PIPE.get());
        placeRelinkedPipe(helper, pipe2Mid, ModBlocks.DENSE_FROST_PIPE.get());
        CryoJarBlock.place(level, helper.absolutePos(jar2Pos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        BlockState under2State = helper.getBlockState(pipe2Under);
        helper.assertTrue(SnowPipeBlock.link(under2State, Direction.UP) == SnowPipeBlock.Link.DEVICE,
                "Dense Frost Pipe below LOWER half must link UP == Link.DEVICE, got " + SnowPipeBlock.link(under2State, Direction.UP));

        LogicalManaReceiverBlockEntity recv1 = helper.getBlockEntity(recv1Pos, LogicalManaReceiverBlockEntity.class);
        LogicalManaReceiverBlockEntity recv2 = helper.getBlockEntity(recv2Pos, LogicalManaReceiverBlockEntity.class);
        CryoJarBlockEntity jar1 = helper.getBlockEntity(jar1Pos, CryoJarBlockEntity.class);
        CryoJarBlockEntity jar2 = helper.getBlockEntity(jar2Pos, CryoJarBlockEntity.class);

        recv1.setAllowConversionWhenDormantForTest(true);
        recv2.setAllowConversionWhenDormantForTest(true);
        recv1.receiveMana(1000); // 40 Source total -> 15 Source per 10-tick step
        recv2.receiveMana(1000);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(jar1.available() == 15 && recv1.currentMana() == 625
                            && recv1.status() == LogicalManaReceiverBlockEntity.STATUS_WORKING,
                    "Basic Snow Pipe bottom rig delivers 15 Source and enters STATUS_WORKING, got src="
                            + jar1.available() + " mana=" + recv1.currentMana() + " status=" + recv1.status());
            helper.assertTrue(jar2.available() == 15 && recv2.currentMana() == 625
                            && recv2.status() == LogicalManaReceiverBlockEntity.STATUS_WORKING,
                    "Dense Frost Pipe bottom rig delivers 15 Source and enters STATUS_WORKING, got src="
                            + jar2.available() + " mana=" + recv2.currentMana() + " status=" + recv2.status());
            helper.succeed();
        });
    }

    /**
     * Verifies pipes on N/S/E/W of LOWER and N/UP of UPPER stay Link.NONE toward the receiver
     * and deliver 0 Source (leaving the receiver in STATUS_NO_JAR with untouched Mana).
     */
    public static void manaReceiverSideAndTopPipesRejected(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos recvPos = new BlockPos(4, 2, 4);
        BlockPos upperPos = recvPos.above();
        LogicalManaReceiverBlock.place(level, helper.absolutePos(recvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());

        // Place pipes on N/S/E/W of LOWER, plus N and UP of UPPER, each reaching a remote Cryo-Source Jar
        BlockPos lowerN = recvPos.north();
        BlockPos lowerS = recvPos.south();
        BlockPos lowerE = recvPos.east();
        BlockPos lowerW = recvPos.west();
        BlockPos upperN = upperPos.north();
        BlockPos upperTop = upperPos.above();

        placeRelinkedPipe(helper, lowerN, ModBlocks.BASIC_SNOW_PIPE.get());
        placeRelinkedPipe(helper, lowerS, ModBlocks.DENSE_FROST_PIPE.get());
        placeRelinkedPipe(helper, lowerE, ModBlocks.BASIC_SNOW_PIPE.get());
        placeRelinkedPipe(helper, lowerW, ModBlocks.DENSE_FROST_PIPE.get());
        placeRelinkedPipe(helper, upperN, ModBlocks.BASIC_SNOW_PIPE.get());
        placeRelinkedPipe(helper, upperTop, ModBlocks.BASIC_SNOW_PIPE.get());

        // Connect remote jar to lowerE pipe (two blocks away from receiver so not adjacent to receiver)
        BlockPos farPipe = lowerE.east();
        BlockPos farJarPos = farPipe.east();
        placeRelinkedPipe(helper, farPipe, ModBlocks.BASIC_SNOW_PIPE.get());
        CryoJarBlock.place(level, helper.absolutePos(farJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        // Connect another remote jar to upperTop via east pipe run
        BlockPos topPipe2 = upperTop.east();
        BlockPos topJarPos = topPipe2.east();
        placeRelinkedPipe(helper, topPipe2, ModBlocks.BASIC_SNOW_PIPE.get());
        CryoJarBlock.place(level, helper.absolutePos(topJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(lowerN), Direction.SOUTH) == SnowPipeBlock.Link.NONE,
                "North pipe beside LOWER must stay Link.NONE toward receiver");
        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(lowerS), Direction.NORTH) == SnowPipeBlock.Link.NONE,
                "South dense pipe beside LOWER must stay Link.NONE toward receiver");
        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(lowerE), Direction.WEST) == SnowPipeBlock.Link.NONE,
                "East pipe beside LOWER must stay Link.NONE toward receiver");
        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(lowerW), Direction.EAST) == SnowPipeBlock.Link.NONE,
                "West dense pipe beside LOWER must stay Link.NONE toward receiver");
        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(upperN), Direction.SOUTH) == SnowPipeBlock.Link.NONE,
                "North pipe beside UPPER must stay Link.NONE toward receiver");
        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(upperTop), Direction.DOWN) == SnowPipeBlock.Link.NONE,
                "Top pipe above UPPER must stay Link.NONE toward receiver");

        LogicalManaReceiverBlockEntity recv = helper.getBlockEntity(recvPos, LogicalManaReceiverBlockEntity.class);
        CryoJarBlockEntity farJar = helper.getBlockEntity(farJarPos, CryoJarBlockEntity.class);
        CryoJarBlockEntity topJar = helper.getBlockEntity(topJarPos, CryoJarBlockEntity.class);
        recv.setAllowConversionWhenDormantForTest(true);
        recv.receiveMana(250);

        helper.runAfterDelay(15, () -> {
            helper.assertTrue(farJar.available() == 0 && topJar.available() == 0,
                    "Side/top pipes must deliver 0 Source, got far=" + farJar.available() + " top=" + topJar.available());
            helper.assertTrue(recv.currentMana() == 250 && recv.status() == LogicalManaReceiverBlockEntity.STATUS_NO_JAR,
                    "Receiver with only side/top pipes must stay STATUS_NO_JAR with 250 Mana, got mana="
                            + recv.currentMana() + " status=" + recv.status());
            helper.succeed();
        });
    }

    /**
     * Verifies plugging Direction.UP on the bottom Frost Pipe yields Link.NONE and STATUS_NO_JAR.
     */
    public static void manaReceiverBottomPluggedPipeRejected(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos recvPos = new BlockPos(3, 2, 3);
        BlockPos pipeUnder = recvPos.below();
        BlockPos pipeMid = pipeUnder.east();
        BlockPos jarPos = pipeMid.east();

        LogicalManaReceiverBlock.place(level, helper.absolutePos(recvPos), Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
        placeRelinkedPipe(helper, pipeUnder, ModBlocks.BASIC_SNOW_PIPE.get());
        placeRelinkedPipe(helper, pipeMid, ModBlocks.BASIC_SNOW_PIPE.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        // Plug the UP face of the bottom pipe and relink it
        PipeBlockEntity pipeBe = helper.getBlockEntity(pipeUnder, PipeBlockEntity.class);
        pipeBe.setPlugged(Direction.UP, true);
        BlockPos absUnder = helper.absolutePos(pipeUnder);
        level.setBlock(absUnder, ModBlocks.BASIC_SNOW_PIPE.get().relink(helper.getBlockState(pipeUnder), level, absUnder), Block.UPDATE_ALL);

        helper.assertTrue(SnowPipeBlock.link(helper.getBlockState(pipeUnder), Direction.UP) == SnowPipeBlock.Link.NONE,
                "Plugged UP face on bottom pipe must yield Link.NONE");

        LogicalManaReceiverBlockEntity recv = helper.getBlockEntity(recvPos, LogicalManaReceiverBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        recv.setAllowConversionWhenDormantForTest(true);
        recv.receiveMana(250);

        helper.runAfterDelay(15, () -> {
            helper.assertTrue(jar.available() == 0, "Plugged bottom pipe must transfer 0 Source, got " + jar.available());
            helper.assertTrue(recv.currentMana() == 250 && recv.status() == LogicalManaReceiverBlockEntity.STATUS_NO_JAR,
                    "Plugged bottom pipe must leave receiver in STATUS_NO_JAR with 250 Mana, got mana="
                            + recv.currentMana() + " status=" + recv.status());
            helper.succeed();
        });
    }

    /**
     * Verifies assembling a valid 3x3x4 Atlas Array dresses all 8 corner Atlant blocks with FORMED == true
     * and light emission == 12, and breaking a casing undresses all 8 back to FORMED == false and light emission == 0.
     */
    public static void atlasArrayDressesAndLightsAtlants(GameTestHelper helper) {
        BlockPos origin = new BlockPos(4, 1, 4);
        BlockPos corePos = origin.offset(0, 3, 0);

        for (int dy = 0; dy <= 3; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    boolean corner = dx != 0 && dz != 0;
                    boolean center = dx == 0 && dz == 0;
                    switch (dy) {
                        case 0 -> helper.setBlock(p, corner || center ? ModBlocks.CABLE_BUSHING.get() : ModBlocks.ATLAS_CONDUIT.get());
                        case 1, 2 -> {
                            if (corner) {
                                BlockState atl = ModBlocks.ATLAS_ATLANT.get().defaultBlockState()
                                        .setValue(AtlantBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                                helper.setBlock(p, atl);
                            } else if (center) {
                                helper.setBlock(p, ModBlocks.ATLAS_CONDUIT.get());
                            } else {
                                helper.setBlock(p, ModBlocks.ATLAS_CONDUIT.get());
                            }
                        }
                        default -> helper.setBlock(p, center ? ModBlocks.ATLAS_CORE.get() : ModBlocks.ATLAS_CASING.get());
                    }
                }
            }
        }

        // Before refresh, all 8 corner Atlants start unformed with light emission 0
        for (int dx : new int[]{-1, 1}) {
            for (int dz : new int[]{-1, 1}) {
                for (int dy = 1; dy <= 2; dy++) {
                    BlockState s = helper.getBlockState(origin.offset(dx, dy, dz));
                    helper.assertTrue(!s.getValue(AtlantBlock.FORMED) && s.getLightEmission() == 0,
                            "Fresh Atlant starts FORMED=false and light=0");
                }
            }
        }

        AtlasCoreBlockEntity core = helper.getBlockEntity(corePos, AtlasCoreBlockEntity.class);
        core.refresh(helper.getLevel(), helper.absolutePos(corePos));

        // Formed Atlas Array: all 8 corner Atlant cells must be FORMED=true and emit light level 12,
        // and all 4 side columns must form seamless 3-block vertical Atlas Conduit pillars
        for (int dx : new int[]{-1, 1}) {
            for (int dz : new int[]{-1, 1}) {
                for (int dy = 1; dy <= 2; dy++) {
                    BlockState s = helper.getBlockState(origin.offset(dx, dy, dz));
                    helper.assertTrue(s.getValue(AtlantBlock.FORMED),
                            "Formed Atlas Array Atlant at (" + dx + "," + dy + "," + dz + ") must have FORMED=true");
                    helper.assertTrue(s.getLightEmission() == 12,
                            "Formed Atlas Array Atlant must emit light 12, got " + s.getLightEmission());
                }
            }
        }
        for (int[] edge : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
            BlockState c0 = helper.getBlockState(origin.offset(edge[0], 0, edge[1]));
            BlockState c1 = helper.getBlockState(origin.offset(edge[0], 1, edge[1]));
            BlockState c2 = helper.getBlockState(origin.offset(edge[0], 2, edge[1]));
            helper.assertTrue(c0.getValue(AtlasConduitBlock.UP) && !c0.getValue(AtlasConduitBlock.DOWN)
                            && c1.getValue(AtlasConduitBlock.UP) && c1.getValue(AtlasConduitBlock.DOWN)
                            && !c2.getValue(AtlasConduitBlock.UP) && c2.getValue(AtlasConduitBlock.DOWN),
                    "Side edge (" + edge[0] + "," + edge[1] + ") must form a seamless 3-block vertical conduit pillar");
        }

        // Negative control: Atlas Casing in a middle side edge is rejected (expects Atlas Conduit)
        BlockPos sideEdge = origin.offset(1, 1, 0);
        helper.setBlock(sideEdge, ModBlocks.ATLAS_CASING.get());
        AtlasStructure.Result badEdge = AtlasStructure.check(helper.getLevel(), helper.absolutePos(corePos));
        helper.assertTrue(!badEdge.valid() && badEdge.expected() == ModBlocks.ATLAS_CONDUIT.get(),
                "Atlas Casing in middle side edge must be rejected expecting ATLAS_CONDUIT, got valid="
                        + badEdge.valid() + " expected=" + badEdge.expected());
        helper.setBlock(sideEdge, ModBlocks.ATLAS_CONDUIT.get());
        core.refresh(helper.getLevel(), helper.absolutePos(corePos));

        // Break a crown casing -> within 25 ticks the core undresses all 8 Atlants back to FORMED=false and light=0
        helper.setBlock(origin.offset(1, 3, 0), Blocks.AIR);
        helper.runAfterDelay(25, () -> {
            for (int dx : new int[]{-1, 1}) {
                for (int dz : new int[]{-1, 1}) {
                    for (int dy = 1; dy <= 2; dy++) {
                        BlockState s = helper.getBlockState(origin.offset(dx, dy, dz));
                        helper.assertTrue(!s.getValue(AtlantBlock.FORMED),
                                "Broken Atlas Array Atlant at (" + dx + "," + dy + "," + dz + ") must undress to FORMED=false");
                        helper.assertTrue(s.getLightEmission() == 0,
                                "Undressed Atlant must emit light 0, got " + s.getLightEmission());
                    }
                }
            }
            helper.succeed();
        });
    }

    /**
     * Verifies automatic in-place migration of previously valid legacy 3x3x4 Atlas Arrays whose middle side-edge
     * cells still contain {@code ATLAS_CASING}, and verifies incomplete structures are NEVER prematurely converted.
     */
    public static void legacyCasingArrayAutoMigratesToConduits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(4, 1, 4);
        BlockPos corePos = origin.offset(0, 3, 0);

        // Build a complete legacy Atlas Array: 6 middle-edge ATLAS_CASING blocks + 2 CHANNEL_EXPANDER blocks
        int expandersLeft = 2;
        for (int dy = 0; dy <= 3; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    boolean corner = dx != 0 && dz != 0;
                    boolean center = dx == 0 && dz == 0;
                    switch (dy) {
                        case 0 -> helper.setBlock(p, corner || center ? ModBlocks.CABLE_BUSHING.get() : ModBlocks.ATLAS_CONDUIT.get());
                        case 1, 2 -> {
                            if (corner) {
                                BlockState atl = ModBlocks.ATLAS_ATLANT.get().defaultBlockState()
                                        .setValue(AtlantBlock.HALF, dy == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                                helper.setBlock(p, atl);
                            } else if (center) {
                                helper.setBlock(p, ModBlocks.ATLAS_CONDUIT.get());
                            } else if (expandersLeft > 0) {
                                helper.setBlock(p, ModBlocks.CHANNEL_EXPANDER.get());
                                expandersLeft--;
                            } else {
                                helper.setBlock(p, ModBlocks.ATLAS_CASING.get());
                            }
                        }
                        default -> helper.setBlock(p, center ? ModBlocks.ATLAS_CORE.get() : ModBlocks.ATLAS_CASING.get());
                    }
                }
            }
        }

        // Negative safety check first: remove 1 crown casing so the array is incomplete, then refresh -> ZERO conversion
        BlockPos missingCrown = origin.offset(1, 3, 0);
        helper.setBlock(missingCrown, Blocks.AIR);
        AtlasCoreBlockEntity core = helper.getBlockEntity(corePos, AtlasCoreBlockEntity.class);
        core.refresh(level, helper.absolutePos(corePos));

        int untouchedCasings = 0;
        for (int dy = 1; dy <= 2; dy++) {
            for (int[] edge : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
                if (helper.getBlockState(origin.offset(edge[0], dy, edge[1])).is(ModBlocks.ATLAS_CASING.get())) {
                    untouchedCasings++;
                }
            }
        }
        helper.assertTrue(untouchedCasings == 6,
                "Incomplete legacy array must NOT convert middle-edge casings, remaining=" + untouchedCasings);

        // Now restore the crown block so the legacy structure is 100% validly assembled -> refresh auto-migrates all 6 casings
        helper.setBlock(missingCrown, ModBlocks.ATLAS_CASING.get());
        core.refresh(level, helper.absolutePos(corePos));

        AtlasStructure.Result res = AtlasStructure.check(level, helper.absolutePos(corePos));
        helper.assertTrue(res.valid() && res.expanders() == 2,
                "Migrated legacy Atlas Array must be valid with 2 expanders, got valid=" + res.valid() + " exp=" + res.expanders());

        int migratedConduits = 0;
        int preservedExpanders = 0;
        for (int dy = 1; dy <= 2; dy++) {
            for (int[] edge : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
                BlockState st = helper.getBlockState(origin.offset(edge[0], dy, edge[1]));
                if (st.is(ModBlocks.ATLAS_CONDUIT.get())) {
                    migratedConduits++;
                    boolean expectUp = dy == 1;
                    helper.assertTrue(st.getValue(AtlasConduitBlock.UP) == expectUp && st.getValue(AtlasConduitBlock.DOWN),
                            "Migrated conduit at dy=" + dy + " must have UP=" + expectUp + ", DOWN=true");
                } else if (st.is(ModBlocks.CHANNEL_EXPANDER.get())) {
                    preservedExpanders++;
                    helper.assertTrue(st.getValue(ChannelExpanderBlock.FORMED),
                            "Preserved Channel Expander must be FORMED=true");
                }
            }
        }
        helper.assertTrue(migratedConduits == 6 && preservedExpanders == 2,
                "Expected 6 migrated conduits and 2 preserved expanders, got " + migratedConduits + "/" + preservedExpanders);

        // Verify all 8 crown ATLAS_CASING blocks remained casings and dressed properly
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockState crown = helper.getBlockState(origin.offset(dx, 3, dz));
                helper.assertTrue(crown.is(ModBlocks.ATLAS_CASING.get())
                                && crown.getValue(AtlasCasingBlock.PART) != AtlasCasingBlock.Part.NONE,
                        "Crown casing at (" + dx + ",3," + dz + ") must remain a dressed Atlas Casing");
            }
        }
        helper.succeed();
    }
}
