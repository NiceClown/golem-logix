package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.CopperDriveBayBlock;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.GolemNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.golemlogix.gametest.GolemGameTests.put;

/**
 * Wave 2 P0-4 test: verifies per-network cache invalidation isolation, cross-dimension Telegraph caching,
 * ChunkEvent.Unload immediate invalidation + stale core protection, and ChunkEvent.Load 1-tick recovery.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NetworkChunkBoundaryAndIsolationGameTest {
    private NetworkChunkBoundaryAndIsolationGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void networkChunkBoundaryAndIsolation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Network A: bare core links DOWN through (2,2,3) pipe to jar, bay, pipe stub, and Telegraph
        BlockPos coreARel = new BlockPos(2, 3, 3);
        BlockPos hubARel = new BlockPos(2, 2, 3);
        BlockPos jarARel = new BlockPos(2, 1, 3);
        BlockPos bayARel = new BlockPos(3, 2, 3); // 2x2: x=3..4, y=2..3, z=3
        BlockPos pipeARel = new BlockPos(1, 2, 3);
        put(helper, jarARel, ModBlocks.CREATIVE_SOURCE_JAR.get());
        put(helper, hubARel, ModBlocks.BASIC_SNOW_PIPE.get());
        put(helper, coreARel, ModBlocks.ATLAS_CORE.get());
        CopperDriveBayBlock.place(level, helper.absolutePos(bayARel), Direction.SOUTH);
        put(helper, pipeARel, ModBlocks.BASIC_SNOW_PIPE.get());

        // Network B: completely isolated bare core links DOWN through (8,2,3) pipe to jar and bay (separated by air)
        BlockPos coreBRel = new BlockPos(8, 3, 3);
        BlockPos hubBRel = new BlockPos(8, 2, 3);
        BlockPos jarBRel = new BlockPos(8, 1, 3);
        BlockPos bayBRel = new BlockPos(9, 2, 3); // 2x2: x=9..10, y=2..3, z=3
        put(helper, jarBRel, ModBlocks.CREATIVE_SOURCE_JAR.get());
        put(helper, hubBRel, ModBlocks.BASIC_SNOW_PIPE.get());
        put(helper, coreBRel, ModBlocks.ATLAS_CORE.get());
        CopperDriveBayBlock.place(level, helper.absolutePos(bayBRel), Direction.SOUTH);

        BlockPos absCoreA = helper.absolutePos(coreARel);
        BlockPos absCoreB = helper.absolutePos(coreBRel);
        BlockPos absBayA = helper.absolutePos(bayARel);
        GlobalPos gCoreA = GlobalPos.of(level.dimension(), absCoreA);
        GlobalPos gCoreB = GlobalPos.of(level.dimension(), absCoreB);

        // Optional cross-dimension Telegraph link on Network A (if Nether exists)
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos teleARel = new BlockPos(1, 2, 7);
        BlockPos remoteTelePos = new BlockPos(absCoreA.getX(), 100, absCoreA.getZ());
        if (nether != null) {
            put(helper, new BlockPos(1, 2, 4), ModBlocks.BASIC_SNOW_PIPE.get());
            put(helper, new BlockPos(1, 2, 5), ModBlocks.BASIC_SNOW_PIPE.get());
            put(helper, new BlockPos(1, 2, 6), ModBlocks.BASIC_SNOW_PIPE.get());
            TelegraphBlock.place(level, helper.absolutePos(teleARel), Direction.NORTH);
            nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, true);
            for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                nether.setBlock(p, p.getY() == remoteTelePos.getY() - 1
                        ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            TelegraphBlock.place(nether, remoteTelePos, Direction.SOUTH);
        }

        helper.runAfterDelay(25, () -> {
            try {
                if (nether != null) {
                    TelegraphBlockEntity localTele = (TelegraphBlockEntity) helper.getBlockEntity(teleARel);
                    TelegraphBlockEntity remoteTele = (TelegraphBlockEntity) nether.getBlockEntity(remoteTelePos);
                    helper.assertTrue(localTele != null && remoteTele != null, "both telegraphs must exist");
                    localTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
                    ItemStack card = localTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
                    remoteTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, card);
                    localTele.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));
                }
                // Prime caches for both networks
                GolemNetwork netA0 = GolemNetwork.get(level, absCoreA);
                GolemNetwork netB0 = GolemNetwork.get(level, absCoreB);
                helper.assertTrue(netA0.isOnline() && netB0.isOnline(), "both networks A and B must be online");

                long scansB0 = GolemNetwork.scanCountFor(gCoreB);
                long scansA0 = GolemNetwork.scanCountFor(gCoreA);

                // Mutate Network A: insert disk, change priority, break & replace pipe
                CopperDriveBayBlockEntity bayA = (CopperDriveBayBlockEntity) helper.getBlockEntity(bayARel);
                bayA.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_1K.get()));
                bayA.setPriority(5);
                put(helper, pipeARel, Blocks.AIR);
                put(helper, pipeARel, ModBlocks.BASIC_SNOW_PIPE.get());

                GolemNetwork netA1 = GolemNetwork.get(level, absCoreA);
                GolemNetwork netB1 = GolemNetwork.get(level, absCoreB);
                helper.assertTrue(netA1 != netA0, "Network A must rescan after its own mutations");
                helper.assertTrue(netB1 == netB0, "Network B must remain cached (same instance) when only Network A mutates");
                helper.assertTrue(GolemNetwork.scanCountFor(gCoreA) > scansA0, "Network A scan count must increment");
                helper.assertTrue(GolemNetwork.scanCountFor(gCoreB) == scansB0,
                        "Network B scan count must NOT increment on Network A edits (before=" + scansB0
                                + ", after=" + GolemNetwork.scanCountFor(gCoreB) + ")");

                // Verify cross-dimension Telegraph view was cached cleanly and shares epoch with Network A
                if (nether != null) {
                    GolemNetwork remoteNet = GolemNetwork.get(nether, remoteTelePos);
                    helper.assertTrue(remoteNet.isOnline(), "cross-dimension Telegraph view must be online");
                    netA1.insertItem(new ItemStack(Items.COBBLESTONE, 4), false);
                    helper.assertTrue(remoteNet.networkEpoch() == netA1.networkEpoch(),
                            "cross-dimension Telegraph view must share networkEpoch");
                }

                // Fire ChunkEvent.Unload on Network A's bay chunk -> must immediately invalidate cached entry
                LevelChunk bayChunk = level.getChunkAt(absBayA);
                long scansABeforeUnload = GolemNetwork.scanCountFor(gCoreA);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(bayChunk));
                GolemNetwork netAAfterUnload = GolemNetwork.get(level, absCoreA);
                helper.assertTrue(netAAfterUnload != netA1,
                        "ChunkEvent.Unload must immediately invalidate Network A's cache entry");
                helper.assertTrue(GolemNetwork.scanCountFor(gCoreA) > scansABeforeUnload,
                        "subsequent lookup after ChunkEvent.Unload must trigger fresh scan");

                // Fire ChunkEvent.Load -> must immediately invalidate/recover without waiting for CACHE_TTL
                long scansABeforeLoad = GolemNetwork.scanCountFor(gCoreA);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Load(bayChunk, false));
                GolemNetwork netAAfterLoad = GolemNetwork.get(level, absCoreA);
                helper.assertTrue(netAAfterLoad != netAAfterUnload && netAAfterLoad.isOnline(),
                        "ChunkEvent.Load must trigger immediate 1-tick recovery without waiting for CACHE_TTL");
                helper.assertTrue(GolemNetwork.scanCountFor(gCoreA) > scansABeforeLoad,
                        "ChunkEvent.Load must allow fresh rescan");

                // Verify stale-core protection: removing the AtlasCore BE immediately makes cached net.isOnline() false
                AtlasCoreBlockEntity coreBE = (AtlasCoreBlockEntity) helper.getBlockEntity(coreARel);
                GolemNetwork cachedBeforeRemove = GolemNetwork.get(level, absCoreA);
                helper.assertTrue(cachedBeforeRemove.isOnline(), "cached network online before core removal");
                coreBE.setRemoved();
                helper.assertTrue(!cachedBeforeRemove.isOnline(),
                        "isOnline() must immediately return false when AtlasCore BE is removed (zero stale BE refs)");
                helper.succeed();
            } finally {
                if (nether != null) {
                    for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                        nether.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                    nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, false);
                }
            }
        });
    }
}
