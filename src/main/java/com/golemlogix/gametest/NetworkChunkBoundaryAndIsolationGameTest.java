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

    /**
     * Verifies:
     * (a) Real chunk-border pipe run ((absX & 15) == 15 -> (absX & 15) == 0): breaking border pipe drops remote side
     *     offline immediately, restoring recovers, and ChunkEvent.Unload/Load on the neighboring chunk invalidates
     *     via borderNeighbors and recovers immediately.
     * (b) Cross-dimension Telegraph (Overworld <-> Nether): breaking a pipe/node on either side and firing
     *     ChunkEvent.Unload on the remote Nether chunk immediately invalidates the OTHER dimension's cached
     *     GolemNetwork and recovers cleanly when restored.
     */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void chunkBorderAndCrossDimTelegraphInvalidation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(BlockPos.ZERO);

        // (a) Place pipe run crossing an actual chunk border (borderX & 15 == 15 -> nextX & 15 == 0) high above test pad
        int cx = base.getX() >> 4;
        int cz = base.getZ() >> 4;
        int borderX = (cx << 4) + 15;
        int nextX = borderX + 1;
        int y = Math.min(level.getMaxBuildHeight() - 10, base.getY() + 80);
        int z = base.getZ() + 4;

        level.setChunkForced(cx, cz, true);
        level.setChunkForced(cx + 1, cz, true);

        BlockPos bJarPos = new BlockPos(borderX - 2, y - 1, z);
        BlockPos bHubPos = new BlockPos(borderX - 2, y, z);
        BlockPos bCorePos = new BlockPos(borderX - 2, y + 1, z);
        BlockPos bPipeMid = new BlockPos(borderX - 1, y, z);
        BlockPos bPipeBorder = new BlockPos(borderX, y, z);
        BlockPos bPipeNext = new BlockPos(nextX, y, z);
        BlockPos bRemoteTerm = new BlockPos(nextX + 1, y, z);
        BlockPos[] borderBlocks = {bJarPos, bHubPos, bCorePos, bPipeMid, bPipeBorder, bPipeNext, bRemoteTerm};

        level.setBlock(bJarPos, ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
        level.setBlock(bHubPos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(bCorePos, ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
        level.setBlock(bPipeMid, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(bPipeBorder, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(bPipeNext, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
        level.setBlock(bRemoteTerm, ModBlocks.ANALOG_TERMINAL.get().defaultBlockState(), 3);

        // (b) Cross-dimension Telegraph (Overworld <-> Nether)
        BlockPos owJarRel = new BlockPos(2, 1, 3);
        BlockPos owHubRel = new BlockPos(2, 2, 3);
        BlockPos owCoreRel = new BlockPos(2, 3, 3);
        BlockPos owPipe1Rel = new BlockPos(2, 2, 4);
        BlockPos owPipe2Rel = new BlockPos(2, 2, 5);
        BlockPos owTeleRel = new BlockPos(2, 2, 6);
        put(helper, owJarRel, ModBlocks.CREATIVE_SOURCE_JAR.get());
        put(helper, owHubRel, ModBlocks.BASIC_SNOW_PIPE.get());
        put(helper, owCoreRel, ModBlocks.ATLAS_CORE.get());
        put(helper, owPipe1Rel, ModBlocks.BASIC_SNOW_PIPE.get());
        put(helper, owPipe2Rel, ModBlocks.BASIC_SNOW_PIPE.get());
        TelegraphBlock.place(level, helper.absolutePos(owTeleRel), Direction.NORTH);

        BlockPos absOwCore = helper.absolutePos(owCoreRel);
        GlobalPos gBorderCore = GlobalPos.of(level.dimension(), bCorePos);
        GlobalPos gOwCore = GlobalPos.of(level.dimension(), absOwCore);

        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        BlockPos remoteTelePos = new BlockPos(absOwCore.getX() + 32, 100, absOwCore.getZ() + 32);
        BlockPos remotePipePos = remoteTelePos.south(1);
        BlockPos remoteTermPos = remoteTelePos.south(2);
        if (nether != null) {
            nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, true);
            nether.setChunkForced(remoteTermPos.getX() >> 4, remoteTermPos.getZ() >> 4, true);
            for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 4))) {
                nether.setBlock(p, p.getY() == remoteTelePos.getY() - 1
                        ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            TelegraphBlock.place(nether, remoteTelePos, Direction.SOUTH);
            nether.setBlock(remotePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
            nether.setBlock(remoteTermPos, ModBlocks.ANALOG_TERMINAL.get().defaultBlockState(), 3);
        }

        helper.runAfterDelay(25, () -> {
            try {
                // ---------------- Part (a): Real chunk-border pipe run ----------------
                helper.assertTrue((bPipeBorder.getX() & 15) == 15 && (bPipeNext.getX() & 15) == 0,
                        "pipes must straddle a real chunk border");
                helper.assertTrue((bPipeBorder.getX() >> 4) != (bPipeNext.getX() >> 4),
                        "border pipe and next pipe must be in distinct chunks");

                GolemNetwork borderNet0 = GolemNetwork.get(level, bCorePos);
                GolemNetwork remoteNet0 = GolemNetwork.get(level, bRemoteTerm);
                helper.assertTrue(borderNet0.isOnline() && remoteNet0.isOnline() && remoteNet0.isDeviceActive(bRemoteTerm),
                        "chunk-border network and remote terminal must start online");

                // Break pipe right on the chunk border -> remote side drops offline immediately
                level.setBlock(bPipeBorder, Blocks.AIR.defaultBlockState(), 3);
                GolemNetwork remoteBroken = GolemNetwork.get(level, bRemoteTerm);
                GolemNetwork coreBroken = GolemNetwork.get(level, bCorePos);
                helper.assertTrue(!remoteBroken.isOnline(),
                        "breaking chunk-border pipe must immediately drop remote side offline");
                helper.assertTrue(coreBroken != borderNet0,
                        "breaking chunk-border pipe must immediately invalidate core-side cache");

                // Restore pipe on border -> recovers immediately
                level.setBlock(bPipeBorder, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                GolemNetwork remoteRestored = GolemNetwork.get(level, bRemoteTerm);
                helper.assertTrue(remoteRestored.isOnline() && remoteRestored.isDeviceActive(bRemoteTerm),
                        "restoring chunk-border pipe must recover remote side immediately");

                // ChunkEvent.Unload on neighboring chunk (cx + 1, cz) -> invalidates core cache immediately
                LevelChunk nextChunk = level.getChunk(cx + 1, cz);
                GolemNetwork beforeNextUnload = GolemNetwork.get(level, bCorePos);
                long scansBeforeNextUnload = GolemNetwork.scanCountFor(gBorderCore);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(nextChunk));
                GolemNetwork afterNextUnload = GolemNetwork.get(level, bCorePos);
                helper.assertTrue(afterNextUnload != beforeNextUnload,
                        "ChunkEvent.Unload on neighboring chunk must immediately invalidate cached network");
                helper.assertTrue(GolemNetwork.scanCountFor(gBorderCore) > scansBeforeNextUnload,
                        "scan count must increment after neighboring chunk unload");

                // Isolate borderNeighbors: remove bPipeNext so the network stops at bPipeBorder (lx == 15) with ZERO nodes in cx+1
                level.setBlock(bPipeNext, Blocks.AIR.defaultBlockState(), 3);
                GolemNetwork borderOnlyNet = GolemNetwork.get(level, bCorePos);
                long scansBeforeBorderLoad = GolemNetwork.scanCountFor(gBorderCore);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Load(nextChunk, false));
                GolemNetwork afterBorderLoad = GolemNetwork.get(level, bCorePos);
                helper.assertTrue(afterBorderLoad != borderOnlyNet,
                        "ChunkEvent.Load on neighboring chunk must immediately invalidate via borderNeighbors");
                helper.assertTrue(GolemNetwork.scanCountFor(gBorderCore) > scansBeforeBorderLoad,
                        "borderNeighbors invalidation must trigger a fresh rescan");

                // Restore bPipeNext + fire ChunkEvent.Load -> remote side recovers immediately
                level.setBlock(bPipeNext, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Load(nextChunk, false));
                GolemNetwork afterFullLoad = GolemNetwork.get(level, bRemoteTerm);
                helper.assertTrue(afterFullLoad.isOnline() && afterFullLoad.isDeviceActive(bRemoteTerm),
                        "ChunkEvent.Load recovery must bring remote chunk terminal online immediately");

                // ---------------- Part (b): Cross-dimension Telegraph (Overworld <-> Nether) ----------------
                helper.assertTrue(nether != null, "Nether dimension must be present for cross-dimension Telegraph test");
                TelegraphBlockEntity localTele = (TelegraphBlockEntity) helper.getBlockEntity(owTeleRel);
                TelegraphBlockEntity remoteTele = (TelegraphBlockEntity) nether.getBlockEntity(remoteTelePos);
                helper.assertTrue(localTele != null && remoteTele != null, "both cross-dim telegraphs must exist");
                localTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
                ItemStack card = localTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);
                remoteTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, card);
                localTele.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));

                GolemNetwork ow0 = GolemNetwork.get(level, absOwCore);
                GolemNetwork ne0 = GolemNetwork.get(nether, remoteTermPos);
                helper.assertTrue(ow0.isOnline() && ne0.isOnline() && ne0.isDeviceActive(remoteTermPos),
                        "cross-dimension Telegraph network must be online in both Overworld and Nether");

                // Break pipe in Nether -> Overworld's cached GolemNetwork must invalidate IMMEDIATELY
                long owScansBeforeNeBreak = GolemNetwork.scanCountFor(gOwCore);
                nether.setBlock(remotePipePos, Blocks.AIR.defaultBlockState(), 3);
                GolemNetwork owAfterNeBreak = GolemNetwork.get(level, absOwCore);
                helper.assertTrue(owAfterNeBreak != ow0,
                        "breaking a pipe in Nether must immediately invalidate Overworld's cached GolemNetwork");
                helper.assertTrue(GolemNetwork.scanCountFor(gOwCore) > owScansBeforeNeBreak,
                        "Overworld scan count must increment after Nether pipe break");
                helper.assertTrue(!GolemNetwork.get(nether, remoteTermPos).isOnline(),
                        "Nether terminal must drop offline when Nether pipe breaks");

                // Restore Nether pipe -> both dimensions recover immediately
                nether.setBlock(remotePipePos, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                GolemNetwork owAfterNeRestore = GolemNetwork.get(level, absOwCore);
                GolemNetwork neAfterNeRestore = GolemNetwork.get(nether, remoteTermPos);
                helper.assertTrue(owAfterNeRestore != owAfterNeBreak && owAfterNeRestore.isOnline(),
                        "Overworld network must rescan and stay online after Nether pipe restore");
                helper.assertTrue(neAfterNeRestore.isOnline() && neAfterNeRestore.isDeviceActive(remoteTermPos),
                        "Nether terminal must recover online immediately after Nether pipe restore");

                // Break pipe in Overworld -> Nether's cached GolemNetwork must invalidate IMMEDIATELY
                put(helper, owPipe2Rel, Blocks.AIR);
                GolemNetwork neAfterOwBreak = GolemNetwork.get(nether, remoteTermPos);
                helper.assertTrue(neAfterOwBreak != neAfterNeRestore && !neAfterOwBreak.isOnline(),
                        "breaking a pipe in Overworld must immediately invalidate Nether's cached GolemNetwork");

                // Restore Overworld pipe -> Nether recovers immediately
                put(helper, owPipe2Rel, ModBlocks.BASIC_SNOW_PIPE.get());
                GolemNetwork neAfterOwRestore = GolemNetwork.get(nether, remoteTermPos);
                helper.assertTrue(neAfterOwRestore != neAfterOwBreak && neAfterOwRestore.isOnline()
                        && neAfterOwRestore.isDeviceActive(remoteTermPos),
                        "Nether side must recover immediately after Overworld pipe restore");

                // Fire ChunkEvent.Unload on remote Nether chunk -> Overworld's cached GolemNetwork must invalidate IMMEDIATELY
                GolemNetwork owBeforeNeUnload = GolemNetwork.get(level, absOwCore);
                long owScansBeforeNeUnload = GolemNetwork.scanCountFor(gOwCore);
                LevelChunk netherChunk = nether.getChunkAt(remoteTelePos);
                NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(netherChunk));
                GolemNetwork owAfterNeUnload = GolemNetwork.get(level, absOwCore);
                helper.assertTrue(owAfterNeUnload != owBeforeNeUnload,
                        "ChunkEvent.Unload on remote Nether chunk must immediately invalidate Overworld's cached GolemNetwork");
                helper.assertTrue(GolemNetwork.scanCountFor(gOwCore) > owScansBeforeNeUnload,
                        "Overworld must rescan immediately after remote Nether chunk unload");

                // Fire ChunkEvent.Load on remote Nether chunk -> recovers cleanly
                NeoForge.EVENT_BUS.post(new ChunkEvent.Load(netherChunk, false));
                GolemNetwork owAfterNeLoad = GolemNetwork.get(level, absOwCore);
                GolemNetwork neAfterNeLoad = GolemNetwork.get(nether, remoteTermPos);
                helper.assertTrue(owAfterNeLoad != owAfterNeUnload && owAfterNeLoad.isOnline(),
                        "Overworld must recover cleanly after remote Nether ChunkEvent.Load");
                helper.assertTrue(neAfterNeLoad.isOnline() && neAfterNeLoad.isDeviceActive(remoteTermPos),
                        "Nether terminal must be online after ChunkEvent.Load recovery");

                helper.succeed();
            } finally {
                for (BlockPos p : borderBlocks) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                level.setChunkForced(cx, cz, false);
                level.setChunkForced(cx + 1, cz, false);
                if (nether != null) {
                    for (BlockPos p : BlockPos.betweenClosed(remoteTelePos.offset(-2, -1, -2), remoteTelePos.offset(3, 4, 4))) {
                        nether.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                    nether.setChunkForced(remoteTelePos.getX() >> 4, remoteTelePos.getZ() >> 4, false);
                    nether.setChunkForced(remoteTermPos.getX() >> 4, remoteTermPos.getZ() >> 4, false);
                }
            }
        });
    }
}
