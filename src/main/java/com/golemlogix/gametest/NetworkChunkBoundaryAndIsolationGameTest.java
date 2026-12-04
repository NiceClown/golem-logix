package com.golemlogix.gametest;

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
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;

import static com.golemlogix.gametest.GolemGameTests.put;

/**
 * Wave 2 P0-4 test: verifies per-network cache invalidation isolation, cross-dimension Telegraph caching,
 * ChunkEvent.Unload immediate invalidation + stale core protection, and ChunkEvent.Load 1-tick recovery.
 */
public final class NetworkChunkBoundaryAndIsolationGameTest {
    private NetworkChunkBoundaryAndIsolationGameTest() {
    }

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
        BlockPos absPipeA = helper.absolutePos(pipeARel);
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
            helper.runBeforeTestEnd(() -> {
                for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                    nether.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, false);
            });
            for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                nether.setBlock(p, p.getY() == remoteTelePos.getY() - 1
                        ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            TelegraphBlock.place(nether, remoteTelePos, Direction.SOUTH);
        }

        helper.runAfterDelay(25, () -> {
            if (nether != null) {
                TelegraphBlockEntity localTele = helper.getBlockEntity(teleARel, TelegraphBlockEntity.class);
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
            CopperDriveBayBlockEntity bayA = helper.getBlockEntity(bayARel, CopperDriveBayBlockEntity.class);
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
            AtlasCoreBlockEntity coreBE = helper.getBlockEntity(coreARel, AtlasCoreBlockEntity.class);
            GolemNetwork cachedBeforeRemove = GolemNetwork.get(level, absCoreA);
            helper.assertTrue(cachedBeforeRemove.isOnline(), "cached network online before core removal");
            coreBE.setRemoved();
            helper.assertTrue(!cachedBeforeRemove.isOnline(),
                    "isOnline() must immediately return false when AtlasCore BE is removed (zero stale BE refs)");
            helper.succeed();
        });
    }

    /**
     * Verifies:
     * (a) A pipe run crossing an actual chunk border ((absX &amp; 15) == 15 to (absX &amp; 15) == 0):
     *     breaking the border pipe drops the remote side offline immediately, restoring recovers immediately,
     *     ChunkEvent.Unload invalidates immediately, and ChunkEvent.Load on a neighbor chunk with no nodes
     *     in byChunk invalidates immediately via borderNeighbors.
     * (b) Cross-dimension Telegraph (Overworld &lt;-&gt; Nether): breaking a pipe on either side and firing
     *     ChunkEvent.Unload on the remote Nether chunk immediately invalidates the OTHER dimension's
     *     cached GolemNetwork via the shared InvalidationFlag, and recovers when restored.
     */
    public static void chunkBorderAndCrossDimInvalidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);

        // Compute an actual chunk border (absX & 15 == 15 -> 0) at y = 200 to stay clear of all ground test boxes
        BlockPos base = helper.absolutePos(BlockPos.ZERO);
        int cx = base.getX() >> 4;
        int cz = base.getZ() >> 4;
        int borderX = (cx << 4) + 15;
        int nextX = borderX + 1;
        int y = 200;
        int z = (cz << 4) + 8;

        helper.assertTrue((borderX & 15) == 15 && (nextX & 15) == 0 && (borderX >> 4) != (nextX >> 4),
                "computed coordinates must straddle an actual chunk border: " + borderX + " -> " + nextX);

        BlockPos corePos = new BlockPos(borderX - 2, y + 1, z);
        BlockPos hubPos = new BlockPos(borderX - 2, y, z);
        BlockPos jarPos = new BlockPos(borderX - 2, y - 1, z);
        BlockPos pipe1Pos = new BlockPos(borderX - 1, y, z);
        BlockPos borderPipePos = new BlockPos(borderX, y, z);
        BlockPos eastPipePos = new BlockPos(nextX, y, z);
        BlockPos remotePipePos = new BlockPos(nextX + 1, y, z);
        BlockPos owTelePipePos = new BlockPos(borderX - 3, y, z);
        BlockPos localTelePos = new BlockPos(borderX - 4, y, z);
        BlockPos remoteTelePos = new BlockPos(borderX, 110, z);
        BlockPos netherPipePos = remoteTelePos.south();

        level.setChunkForced(cx, cz, true);
        level.setChunkForced(cx + 1, cz, true);
        if (nether != null) {
            nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, true);
        }
        helper.runBeforeTestEnd(() -> {
            for (BlockPos p : BlockPos.betweenClosed(
                    new BlockPos(borderX - 6, y - 2, z - 3), new BlockPos(nextX + 2, y + 4, z + 3))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setChunkForced(cx, cz, false);
            level.setChunkForced(cx + 1, cz, false);
            if (nether != null) {
                for (BlockPos p : BlockPos.betweenClosed(
                        remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                    nether.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, false);
            }
        });

        // Build chunk-border network in Overworld
        level.setBlock(jarPos, ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
        level.setBlock(hubPos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(corePos, ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
        level.setBlock(pipe1Pos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(borderPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(eastPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(remotePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);

        if (nether != null) {
            level.setBlock(owTelePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
            TelegraphBlock.place(level, localTelePos, Direction.EAST);
            for (BlockPos p : BlockPos.betweenClosed(
                    remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 3))) {
                nether.setBlock(p, p.getY() == remoteTelePos.getY() - 1
                        ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            TelegraphBlock.place(nether, remoteTelePos, Direction.SOUTH);
            nether.setBlock(netherPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        }

        helper.runAfterDelay(25, () -> {
            if (nether != null) {
                TelegraphBlockEntity localTele = (TelegraphBlockEntity) level.getBlockEntity(localTelePos);
                TelegraphBlockEntity remoteTele = (TelegraphBlockEntity) nether.getBlockEntity(remoteTelePos);
                helper.assertTrue(localTele != null && remoteTele != null, "both cross-dim telegraphs must exist");
                localTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
                ItemStack card = localTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
                remoteTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, card);
                localTele.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));
            }

            // (a) Chunk-border pipe break, restore, ChunkEvent.Unload, and borderNeighbors ChunkEvent.Load
            GolemNetwork full0 = GolemNetwork.refresh(level, corePos);
            GolemNetwork remote0 = GolemNetwork.get(level, remotePipePos);
            helper.assertTrue(full0.isOnline() && remote0.isOnline() && remote0.contains(corePos),
                    "(a) chunk-border network must span both chunks online");

            // Break pipe directly on the chunk border ((absX & 15) == 15)
            level.setBlock(borderPipePos, Blocks.AIR.defaultBlockState(), 3);
            GolemNetwork remoteAfterBreak = GolemNetwork.get(level, remotePipePos);
            helper.assertTrue(!remoteAfterBreak.isOnline() && !remoteAfterBreak.hasCore(),
                    "(a) breaking chunk-border pipe must drop remote side offline immediately");

            // Restore border pipe -> immediate recovery
            level.setBlock(borderPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
            GolemNetwork remoteRestored = GolemNetwork.get(level, remotePipePos);
            helper.assertTrue(remoteRestored.isOnline() && remoteRestored.contains(corePos),
                    "(a) restoring chunk-border pipe must recover remote side immediately");

            // ChunkEvent.Unload on neighboring chunk (cx + 1, cz) invalidates cached network immediately
            GolemNetwork beforeUnload = GolemNetwork.get(level, corePos);
            LevelChunk neighborChunk = level.getChunk(cx + 1, cz);
            NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(neighborChunk));
            GolemNetwork afterUnload = GolemNetwork.get(level, corePos);
            helper.assertTrue(afterUnload != beforeUnload && afterUnload.isOnline(),
                    "(a) ChunkEvent.Unload on neighboring chunk must invalidate cached network immediately");

            // Remove nodes in (cx + 1, cz) so the network ends at (absX & 15) == 15 -> ONLY borderNeighbors tracks (cx + 1, cz)
            level.setBlock(eastPipePos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(remotePipePos, Blocks.AIR.defaultBlockState(), 3);
            GolemNetwork borderOnly = GolemNetwork.get(level, corePos);
            helper.assertTrue(borderOnly.isOnline() && !borderOnly.contains(eastPipePos),
                    "(a) border-only network must be online with no nodes in neighbor chunk");
            long scansBeforeBorderLoad = GolemNetwork.scanCountFor(level, corePos);
            NeoForge.EVENT_BUS.post(new ChunkEvent.Load(neighborChunk, false));
            GolemNetwork afterBorderLoad = GolemNetwork.get(level, corePos);
            helper.assertTrue(afterBorderLoad != borderOnly
                            && GolemNetwork.scanCountFor(level, corePos) > scansBeforeBorderLoad
                            && afterBorderLoad.isOnline(),
                    "(a) ChunkEvent.Load on empty neighbor chunk must invalidate via borderNeighbors immediately");

            // Restore east pipes and verify full recovery
            level.setBlock(eastPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
            level.setBlock(remotePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
            helper.assertTrue(GolemNetwork.get(level, remotePipePos).isOnline(),
                    "(a) network across chunk border must recover after restoring east pipes");

            // (b) Cross-dimension Telegraph (Overworld <-> Nether) shared InvalidationFlag checks
            if (nether != null) {
                GolemNetwork ow0 = GolemNetwork.refresh(level, corePos);
                GolemNetwork ne0 = GolemNetwork.get(nether, remoteTelePos);
                helper.assertTrue(ow0.isOnline() && ne0.isOnline()
                                && ow0.contains(nether, netherPipePos) && ne0.contains(level, corePos),
                        "(b) cross-dimension Telegraph network must be online in both Overworld and Nether");

                // Break pipe in Nether -> Overworld cached GolemNetwork must invalidate immediately
                nether.setBlock(netherPipePos, Blocks.AIR.defaultBlockState(), 3);
                GolemNetwork owAfterNetherBreak = GolemNetwork.get(level, corePos);
                helper.assertTrue(owAfterNetherBreak != ow0 && !owAfterNetherBreak.contains(nether, netherPipePos),
                        "(b) breaking Nether pipe must immediately invalidate Overworld cached GolemNetwork");

                // Restore pipe in Nether -> Overworld recovers immediately
                nether.setBlock(netherPipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                GolemNetwork owRestored = GolemNetwork.get(level, corePos);
                helper.assertTrue(owRestored != owAfterNetherBreak && owRestored.isOnline()
                                && owRestored.contains(nether, netherPipePos),
                        "(b) restoring Nether pipe must recover Overworld view immediately");

                // Break pipe in Overworld -> Nether cached GolemNetwork must invalidate immediately & drop offline
                GolemNetwork neBeforeOwBreak = GolemNetwork.get(nether, remoteTelePos);
                level.setBlock(owTelePipePos, Blocks.AIR.defaultBlockState(), 3);
                GolemNetwork neAfterOwBreak = GolemNetwork.get(nether, remoteTelePos);
                helper.assertTrue(neAfterOwBreak != neBeforeOwBreak && !neAfterOwBreak.isOnline(),
                        "(b) breaking Overworld telegraph pipe must immediately invalidate Nether cached GolemNetwork");

                // Restore Overworld pipe -> Nether recovers immediately
                level.setBlock(owTelePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                GolemNetwork neRestored = GolemNetwork.get(nether, remoteTelePos);
                helper.assertTrue(neRestored.isOnline() && neRestored.contains(level, corePos),
                        "(b) restoring Overworld pipe must recover Nether view immediately");

                // Fire ChunkEvent.Unload on remote Nether chunk -> Overworld cached GolemNetwork must invalidate immediately
                GolemNetwork owBeforeNetherUnload = GolemNetwork.get(level, corePos);
                LevelChunk netherChunk = nether.getChunkAt(remoteTelePos);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(netherChunk));
                GolemNetwork owAfterNetherUnload = GolemNetwork.get(level, corePos);
                helper.assertTrue(owAfterNetherUnload != owBeforeNetherUnload && owAfterNetherUnload.isOnline(),
                        "(b) ChunkEvent.Unload on remote Nether chunk must immediately invalidate Overworld cache via shared InvalidationFlag");

                // Fire ChunkEvent.Load on remote Nether chunk -> Overworld & Nether recover cleanly
                NeoForge.EVENT_BUS.post(new ChunkEvent.Load(netherChunk, false));
                GolemNetwork owAfterNetherLoad = GolemNetwork.get(level, corePos);
                GolemNetwork neAfterNetherLoad = GolemNetwork.get(nether, remoteTelePos);
                helper.assertTrue(owAfterNetherLoad != owAfterNetherUnload && owAfterNetherLoad.isOnline()
                                && neAfterNetherLoad.isOnline(),
                        "(b) ChunkEvent.Load on remote Nether chunk must recover both dimensions cleanly");
            }
            helper.succeed();
        });
    }
}
