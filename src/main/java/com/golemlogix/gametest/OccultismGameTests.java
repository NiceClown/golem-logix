package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.OuijaBoardBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blockentity.PeriscopeBlockEntity;
import com.golemlogix.blockentity.PrometheusCageBlockEntity;
import com.golemlogix.blockentity.TelegraphBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.OuijaBoardBlock;
import com.golemlogix.blocks.PrometheusCageBlock;
import com.golemlogix.blocks.SnowPipeBlock;
import com.golemlogix.blocks.TelegraphBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.occultism.OccultismCompat;
import com.golemlogix.items.PipePlugItem;
import com.golemlogix.items.SpiritGemItem;
import com.golemlogix.recipe.SourceProviderCondition;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.Recipes;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.system.TelegraphLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * End-to-end NeoForge GameTests for the Occultism integration:
 * ritual recipes &amp; config condition, Periscope StorageController + StableWormhole dedup (same-dim &amp; cross-dim),
 * Ouija Board Spirit-Fire automation, and Prometheus Cage Spirit Gem generation.
 *
 * <p>Direct references to {@code com.klikli_dev.occultism.*} are isolated inside {@link OccultismApi}, which is only
 * touched when {@link OccultismCompat#isLoaded()} is {@code true}, so {@code -PnoOccultism runGameTestServer}
 * passes cleanly without any {@link NoClassDefFoundError}.
 */
public final class OccultismGameTests {
    private static final List<String> RITUAL_RECIPE_PATHS = List.of(
            "occultism/prometheus_cage",
            "occultism/foliot_spirit_gem",
            "occultism/ouija_board",
            "occultism/djinni_spirit_gem",
            "occultism/afrit_spirit_gem",
            "occultism/marid_spirit_gem"
    );

    private OccultismGameTests() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    private static Item occultismItem(String path) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(OccultismCompat.MOD_ID, path));
    }

    private static Block occultismBlock(String path) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(OccultismCompat.MOD_ID, path));
    }

    private static void periscope(GameTestHelper helper, BlockPos rel, Direction facing) {
        helper.setBlock(rel, ModBlocks.PERISCOPE_STORAGE_BUS.get().defaultBlockState()
                .setValue(DirectionalBlock.FACING, facing));
    }

    /**
     * Dual-mode smoke test (runs WITH and WITHOUT Occultism):
     * - With Occultism: all 6 golem_logix:occultism/* occultism:ritual recipes loaded, SourceProviderCondition("occultism") works,
     *   SpiritFire bridge finds occultism:otherstone from andesite.
     * - Without Occultism: conditional recipes absent, SourceProviderCondition("occultism") false, compat fallbacks safe,
     *   Prometheus Cage and Ouija Board tick into STATUS_NO_OCCULTISM without throwing.
     */
    public static void occultismRecipesAndConditions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        boolean loaded = OccultismCompat.isLoaded();
        helper.assertTrue(loaded == SourceHelper.occultismLoaded(),
                "OccultismCompat.isLoaded must match SourceHelper.occultismLoaded");

        BlockPos cagePos = new BlockPos(3, 1, 3);
        BlockPos ouijaPos = new BlockPos(6, 1, 3);
        PrometheusCageBlock.place(level, helper.absolutePos(cagePos), Direction.SOUTH, ModBlocks.PROMETHEUS_CAGE.get());
        OuijaBoardBlock.place(level, helper.absolutePos(ouijaPos), Direction.SOUTH, ModBlocks.OUIJA_BOARD.get());

        if (!loaded) {
            for (String path : RITUAL_RECIPE_PATHS) {
                helper.assertTrue(server.getRecipeManager().byKey(Recipes.key(id(path))).isEmpty(),
                        "conditional recipe " + path + " must be absent without Occultism");
            }
            helper.assertTrue(!new SourceProviderCondition("occultism").test(ICondition.IContext.EMPTY),
                    "SourceProviderCondition(occultism) must be false without Occultism");
            helper.assertTrue(!SourceHelper.occultismSourceEnabled(),
                    "occultismSourceEnabled must be false without Occultism");
            helper.assertTrue(OccultismCompat.findSpiritFireResult(level, new ItemStack(Items.ANDESITE)).isEmpty(),
                    "findSpiritFireResult fallback returns empty");
            helper.assertTrue(OccultismCompat.allSpiritFireRecipes(level).isEmpty(),
                    "allSpiritFireRecipes fallback returns empty");
            helper.assertTrue(OccultismCompat.canonicalStorageTarget(level, helper.absolutePos(ouijaPos)) == null,
                    "canonicalStorageTarget fallback returns null");

            helper.runAfterDelay(5, () -> {
                PrometheusCageBlockEntity cage = helper.getBlockEntity(cagePos, PrometheusCageBlockEntity.class);
                OuijaBoardBlockEntity ouija = helper.getBlockEntity(ouijaPos, OuijaBoardBlockEntity.class);
                helper.assertTrue(cage.status() == PrometheusCageBlockEntity.STATUS_NO_OCCULTISM,
                        "Prometheus Cage enters STATUS_NO_OCCULTISM, got " + cage.status());
                helper.assertTrue(ouija.status() == OuijaBoardBlockEntity.STATUS_NO_OCCULTISM,
                        "Ouija Board enters STATUS_NO_OCCULTISM, got " + ouija.status());
                helper.succeed();
            });
            return;
        }

        for (String path : RITUAL_RECIPE_PATHS) {
            var holderOpt = server.getRecipeManager().byKey(Recipes.key(id(path)));
            helper.assertTrue(holderOpt.isPresent(), "Occultism ritual recipe must be loaded: " + path);
            OccultismApi.assertRitualRecipe(helper, path, holderOpt.get().value());
        }

        boolean oldOcc = GolemConfig.SOURCE_OCCULTISM.get();
        try {
            GolemConfig.SOURCE_OCCULTISM.set(true);
            helper.assertTrue(new SourceProviderCondition("occultism").test(ICondition.IContext.EMPTY),
                    "SourceProviderCondition(occultism) true when config=true");
            GolemConfig.SOURCE_OCCULTISM.set(false);
            helper.assertTrue(!new SourceProviderCondition("occultism").test(ICondition.IContext.EMPTY),
                    "SourceProviderCondition(occultism) false when config=false");
        } finally {
            GolemConfig.SOURCE_OCCULTISM.set(oldOcc);
        }

        ItemStack spiritFireOut = OccultismCompat.findSpiritFireResult(level, new ItemStack(Items.ANDESITE));
        helper.assertTrue(spiritFireOut.is(occultismItem("otherstone")),
                "Spirit Fire recipe for andesite must yield occultism:otherstone, got " + spiritFireOut);
        helper.assertTrue(!OccultismCompat.allSpiritFireRecipes(level).isEmpty(),
                "allSpiritFireRecipes must be non-empty when Occultism is loaded");

        helper.succeed();
    }

    /**
     * Periscope + real Occultism StorageController + StableWormhole:
     * - Same-dimension dedup (500 items >64 stack counted once, insert/extract through network)
     * - Cross-dimension dedup (Overworld StorageController + Nether StableWormhole via Telegraph)
     * - Matrix / StorageController removal doesn't crash or duplicate via orphaned StableWormhole.
     */
    public static void occultismPeriscopeDedupAndCrossDim(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);

        BlockPos ctrlRel = new BlockPos(8, 1, 6);
        BlockPos periCtrlRel = new BlockPos(7, 1, 6);
        BlockPos wormRel = new BlockPos(4, 1, 8);
        BlockPos periWormRel = new BlockPos(4, 1, 7);

        periscope(helper, periCtrlRel, Direction.EAST);
        periscope(helper, periWormRel, Direction.SOUTH);
        helper.setBlock(ctrlRel, occultismBlock("storage_controller").defaultBlockState());
        helper.setBlock(wormRel, occultismBlock("stable_wormhole").defaultBlockState());

        BlockPos absOrigin = helper.absolutePos(GolemGameTests.ORIGIN);
        BlockPos absCtrl = helper.absolutePos(ctrlRel);
        BlockPos absWorm = helper.absolutePos(wormRel);

        OccultismApi.linkWormhole(level, absWorm, level, absCtrl);
        OccultismApi.insertItems(level, absCtrl, Items.IRON_INGOT, 500);

        ItemKey ironKey = ItemKey.of(new ItemStack(Items.IRON_INGOT));
        ItemKey goldKey = ItemKey.of(new ItemStack(Items.GOLD_INGOT));
        ItemKey copperKey = ItemKey.of(new ItemStack(Items.COPPER_INGOT));

        helper.runAfterDelay(20, () -> {
            GolemNetwork n = GolemNetwork.refresh(level, absOrigin);
            helper.assertTrue(n.isOnline(), "base network online");
            helper.assertTrue(n.isDeviceActive(helper.absolutePos(periCtrlRel))
                            && n.isDeviceActive(helper.absolutePos(periWormRel)),
                    "both StorageController and StableWormhole Periscopes are active on network");
            helper.assertTrue(n.itemCountOf(ironKey) == 500L,
                    "same-dim StorageController + StableWormhole must NOT double-count 500 iron, got " + n.itemCountOf(ironKey));
            helper.assertTrue(n.listItems().getOrDefault(ironKey, 0L) == 500L,
                    "listItems must report 500 iron, got " + n.listItems().getOrDefault(ironKey, 0L));

            // Insert 100 (>64) gold ingots through the network
            ItemStack remGold = n.insertItem(new ItemStack(Items.GOLD_INGOT, 100), false);
            helper.assertTrue(remGold.isEmpty(), "network accepted all 100 gold ingots, left " + remGold);
            helper.assertTrue(n.itemCountOf(goldKey) == 100L,
                    "network reports 100 gold without double-count, got " + n.itemCountOf(goldKey));

            // Over-extract simulation & real extract >64
            ItemStack simOver = n.extractItem(new ItemStack(Items.IRON_INGOT), 600, true);
            helper.assertTrue(simOver.getCount() == 500,
                    "simulated extract(600) must return 500 (not 1000!), got " + simOver.getCount());
            ItemStack extracted = n.extractItem(new ItemStack(Items.IRON_INGOT), 200, false);
            helper.assertTrue(extracted.is(Items.IRON_INGOT) && extracted.getCount() == 200,
                    "extracted 200 iron, got " + extracted.getCount());
            helper.assertTrue(n.itemCountOf(ironKey) == 300L,
                    "300 iron remain after extracting 200, got " + n.itemCountOf(ironKey));

            // Cross-dimension dedup: StorageController in Overworld + StableWormhole in Nether via Telegraph
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            if (nether == null) {
                // Fallback Matrix removal check without Nether
                level.setBlock(absCtrl, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                GolemNetwork afterBreak = GolemNetwork.refresh(level, absOrigin);
                helper.assertTrue(afterBreak.itemCountOf(ironKey) == 0L,
                        "removing StorageController leaves 0 iron via orphaned wormhole");
                helper.assertTrue(afterBreak.extractItem(new ItemStack(Items.IRON_INGOT), 10, false).isEmpty(),
                        "extract from orphaned wormhole returns empty without crashing");
                helper.succeed();
                return;
            }

            // Tear down Overworld wormhole & its periscope so the 2nd Periscope is exclusively in the Nether
            helper.setBlock(wormRel, Blocks.AIR.defaultBlockState());
            helper.setBlock(periWormRel, Blocks.AIR.defaultBlockState());

            BlockPos teleBaseRel = new BlockPos(7, 1, 4); // adjacent to corner bushing (6,1,4)
            TelegraphBlock.place(level, helper.absolutePos(teleBaseRel), Direction.SOUTH);
            TelegraphBlockEntity baseTele = helper.getBlockEntity(teleBaseRel, TelegraphBlockEntity.class);
            baseTele.slots().setItem(TelegraphBlockEntity.SLOT_RANGE, new ItemStack(ModItems.VOID_GLASS_PRISM.get()));
            baseTele.slots().setItem(TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
            ItemStack linkCard = baseTele.slots().removeItem(TelegraphBlockEntity.SLOT_WRITE, 1);

            BlockPos netherTelePos = new BlockPos(absOrigin.getX(), 100, absOrigin.getZ());
            BlockPos netherPeriPos = netherTelePos.west();
            BlockPos netherWormPos = netherPeriPos.west();
            nether.setChunkForced(netherTelePos.getX() >> 4, netherTelePos.getZ() >> 4, true);
            helper.runBeforeTestEnd(() -> {
                for (BlockPos p : BlockPos.betweenClosed(netherTelePos.offset(-3, -1, -2), netherTelePos.offset(2, 3, 2))) {
                    nether.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                nether.setChunkForced(netherTelePos.getX() >> 4, netherTelePos.getZ() >> 4, false);
            });
            for (BlockPos p : BlockPos.betweenClosed(netherTelePos.offset(-3, -1, -2), netherTelePos.offset(2, 3, 2))) {
                nether.setBlock(p, p.getY() == netherTelePos.getY() - 1
                        ? Blocks.STONE.defaultBlockState()
                        : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }

            TelegraphBlock.place(nether, netherTelePos, Direction.SOUTH);
            nether.setBlock(netherPeriPos, ModBlocks.PERISCOPE_STORAGE_BUS.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
            nether.setBlock(netherWormPos, occultismBlock("stable_wormhole").defaultBlockState(), Block.UPDATE_ALL);

            TelegraphBlockEntity netherTele = (TelegraphBlockEntity) nether.getBlockEntity(netherTelePos);
            helper.assertTrue(netherTele != null, "Nether Telegraph placed");
            netherTele.slots().setItem(TelegraphBlockEntity.SLOT_MEMORY, linkCard);
            helper.assertTrue(TelegraphLinks.status(netherTele) == TelegraphLinks.Status.LINKED,
                    "Nether Telegraph linked to Overworld base, got " + TelegraphLinks.status(netherTele));

            OccultismApi.linkWormhole(nether, netherWormPos, level, absCtrl);

            GolemNetwork cross = GolemNetwork.refresh(level, absOrigin);
            helper.assertTrue(cross.isDeviceActive(level, helper.absolutePos(periCtrlRel))
                            && cross.isDeviceActive(nether, netherPeriPos),
                    "cross-dim network activates Overworld StorageController Periscope + Nether StableWormhole Periscope");
            helper.assertTrue(cross.itemCountOf(ironKey) == 300L,
                    "cross-dim StorageController + Nether Wormhole must NOT double-count 300 iron, got " + cross.itemCountOf(ironKey));
            helper.assertTrue(cross.itemCountOf(goldKey) == 100L,
                    "cross-dim network must NOT double-count 100 gold, got " + cross.itemCountOf(goldKey));

            // Insert & extract through cross-dimension network
            ItemStack remCopper = cross.insertItem(new ItemStack(Items.COPPER_INGOT, 150), false);
            helper.assertTrue(remCopper.isEmpty() && cross.itemCountOf(copperKey) == 150L,
                    "cross-dim insert 150 copper counted once, got " + cross.itemCountOf(copperKey));
            ItemStack crossExt = cross.extractItem(new ItemStack(Items.IRON_INGOT), 100, false);
            helper.assertTrue(crossExt.getCount() == 100 && cross.itemCountOf(ironKey) == 200L,
                    "cross-dim extract 100 leaves 200 iron, got " + cross.itemCountOf(ironKey));

            // StorageController / Matrix removal must not crash or duplicate via Nether StableWormhole
            level.setBlock(absCtrl, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            GolemNetwork afterBreak = GolemNetwork.refresh(level, absOrigin);
            helper.assertTrue(afterBreak.itemCountOf(ironKey) == 0L && afterBreak.listItems().isEmpty(),
                    "removing StorageController leaves 0 items across Nether StableWormhole without crashing");
            helper.assertTrue(afterBreak.extractItem(new ItemStack(Items.IRON_INGOT), 10, false).isEmpty(),
                    "extract after StorageController removal returns empty");
            helper.succeed();
        });
    }

    /**
     * Ouija Board automation:
     * - Strict ResourceHandler slot routing (igniter -> 0, datura -> 1, input -> 2, extract only from 3)
     * - 1 Flint & Steel durability = 16 Fire Bar charges, 1 datura consumed, 200 Source drained
     * - Base 100 ticks vs 4 Compressed Co-Processors 20 ticks
     * - Native occultism:spirit_fire (andesite -> occultism:otherstone) & all 3 Cryo-Shackle recipes.
     */
    public static void occultismOuijaSlotRoutingAndRecipes(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();
        BlockPos ouijaPos = new BlockPos(4, 1, 4);
        BlockPos jarPos = ouijaPos.east();
        OuijaBoardBlock.place(level, helper.absolutePos(ouijaPos), Direction.SOUTH, ModBlocks.OUIJA_BOARD.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        BlockPos absOuija = helper.absolutePos(ouijaPos);
        OuijaBoardBlockEntity ouija = helper.getBlockEntity(ouijaPos, OuijaBoardBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        jar.fill(2000, false);

        Item datura = occultismItem("datura");
        Item otherstone = occultismItem("otherstone");

        // 1. Strict ResourceHandler slot routing
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, absOuija, Direction.UP);
        helper.assertTrue(handler != null, "Ouija Board exposes Item ResourceHandler capability");
        try (Transaction sim = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_IGNITER, ItemResource.of(Items.FLINT_AND_STEEL), 1, sim) == 1,
                    "slot 0 accepts Flint & Steel");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_IGNITER, ItemResource.of(datura), 1, sim) == 0,
                    "slot 0 rejects datura");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_CATALYST, ItemResource.of(datura), 1, sim) == 1,
                    "slot 1 accepts occultism:datura");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_CATALYST, ItemResource.of(Items.ANDESITE), 1, sim) == 0,
                    "slot 1 rejects andesite");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_INPUT, ItemResource.of(Items.ANDESITE), 4, sim) == 4,
                    "slot 2 accepts valid Spirit Fire input (andesite)");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_INPUT, ItemResource.of(Items.COBBLESTONE), 4, sim) == 0,
                    "slot 2 rejects invalid input (cobblestone)");
            helper.assertTrue(handler.insert(OuijaBoardBlockEntity.SLOT_OUTPUT, ItemResource.of(otherstone), 1, sim) == 0,
                    "slot 3 rejects all inserts");
        }

        // Unslotted insert routes each item type to its dedicated slot, and extract only pulls from slot 3
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(ItemResource.of(Items.FLINT_AND_STEEL), 1, tx) == 1,
                    "unslotted insert routes Flint & Steel to slot 0");
            helper.assertTrue(handler.insert(ItemResource.of(datura), 6, tx) == 6,
                    "unslotted insert routes datura to slot 1");
            helper.assertTrue(handler.insert(ItemResource.of(Items.ANDESITE), 2, tx) == 2,
                    "unslotted insert routes andesite to slot 2");
            helper.assertTrue(handler.extract(OuijaBoardBlockEntity.SLOT_IGNITER, ItemResource.of(Items.FLINT_AND_STEEL), 1, tx) == 0,
                    "slot 0 cannot be extracted");
            helper.assertTrue(handler.extract(OuijaBoardBlockEntity.SLOT_CATALYST, ItemResource.of(datura), 1, tx) == 0,
                    "slot 1 cannot be extracted");
            helper.assertTrue(handler.extract(OuijaBoardBlockEntity.SLOT_INPUT, ItemResource.of(Items.ANDESITE), 1, tx) == 0,
                    "slot 2 cannot be extracted");
            tx.commit();
        }
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).is(Items.FLINT_AND_STEEL),
                "Flint & Steel landed in slot 0");
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_CATALYST).getCount() == 6,
                "6 datura landed in slot 1");
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_INPUT).getCount() == 2,
                "2 andesite landed in slot 2");
        helper.assertTrue(ouija.ticksPerCraft() == 100, "base craft duration is 100 ticks");

        // 2. Drive exact 100-tick base craft synchronously after inspecting initial tick:
        // Tick 1 consumes 1 datura -> 16 Fire Bar charges (igniter durability stays 0 until craft finishes) and reaches progress=1
        ouija.serverTick();
        helper.assertTrue(ouija.fireCharges() == 16 && ouija.progress() == 1,
                "tick 1 consumes 1 datura -> 16 Fire Bar charges and sets progress=1, got fire=" + ouija.fireCharges() + ", prog=" + ouija.progress());
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_CATALYST).getCount() == 5,
                "reloading 16 charges consumed 1 datura (5 remain)");
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == 0,
                "tick 1 igniter durability stays 0 until craft completes");

        // Ticks 2..99: still crafting, output still empty
        for (int t = 2; t < 100; t++) {
            ouija.serverTick();
        }
        helper.assertTrue(ouija.progress() == 99
                        && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT).isEmpty(),
                "at tick 99 craft is not finished yet, progress=" + ouija.progress());

        // Tick 100 completes native Spirit Fire craft (andesite -> occultism:otherstone) & drains 1 igniter durability
        ouija.serverTick();
        ItemStack out1 = ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT);
        helper.assertTrue(out1.is(otherstone) && out1.getCount() == 1,
                "tick 100 produces 1x occultism:otherstone, got " + out1);
        helper.assertTrue(ouija.fireCharges() == 15, "15 Fire Bar charges remain after 1st craft, got " + ouija.fireCharges());
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == 1,
                "completing 1st craft consumed 1 Flint & Steel durability");
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_CATALYST).getCount() == 5,
                "still 5 datura left after 1st craft");
        helper.assertTrue(jar.available() == 1800,
                "200 Source drained from jar (1800 remain), got " + jar.available());

        // Extract output via ResourceHandler (slot 3 extractable)
        try (Transaction tx = Transaction.openRoot()) {
            int got = handler.extract(ItemResource.of(otherstone), 1, tx);
            helper.assertTrue(got == 1, "unslotted extract pulls from output slot 3");
            tx.commit();
        }

        // 3. Add 4 Compressed Co-Processors -> 20 ticks per craft + crafts continue with empty catalyst while fireCharges > 0
        for (int s = 0; s < 4; s++) {
            ouija.getUpgrades().setItem(s, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }
        helper.assertTrue(ouija.ticksPerCraft() == 20, "4 Compressed Co-Processors speed up Ouija to 20 ticks");

        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_CATALYST, ItemStack.EMPTY);
        for (int t = 0; t < 20; t++) {
            ouija.serverTick();
        }
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT).is(otherstone),
                "2nd andesite finished in 20 ticks with empty catalyst while fireCharges > 0");
        helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == 2
                        && ouija.fireCharges() == 14,
                "2nd craft consumed 1 igniter durability (dmg=2) and 1 Fire Bar charge (14 remain)");
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);

        // Test all 3 Cryo-Shackle recipes in 20 ticks each (using fire charges + igniter durability)
        List<Item[]> shacklePairs = List.of(
                new Item[]{ModItems.FLATTENED_CRYO_SUBSTRATE.get(), ModItems.DJINNI_CRYO_SHACKLE.get()},
                new Item[]{ModItems.AETHER_RESONANCE_CORE.get(), ModItems.AFRIT_CRYO_SHACKLE.get()},
                new Item[]{ModItems.COMPRESSED_COPROCESSOR.get(), ModItems.MARID_CRYO_SHACKLE.get()}
        );
        int expectedSource = 1600;
        int expectedCharges = 14;
        int expectedDmg = 2;
        for (Item[] pair : shacklePairs) {
            ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_INPUT, new ItemStack(pair[0]));
            for (int t = 0; t < 20; t++) {
                ouija.serverTick();
            }
            ItemStack shackleOut = ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT);
            helper.assertTrue(shackleOut.is(pair[1]) && shackleOut.getCount() == 1,
                    "Ouija Cryo-Shackle recipe " + pair[0] + " -> " + pair[1] + ", got " + shackleOut);
            expectedSource -= 200;
            expectedCharges--;
            expectedDmg++;
            helper.assertTrue(jar.available() == expectedSource
                            && ouija.fireCharges() == expectedCharges
                            && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == expectedDmg,
                    "each shackle craft drains 200 Source, 1 Fire Bar charge & 1 igniter durability");
            ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        }

        // Verify Fire Bar reloads again on 17th craft using 2nd datura (after draining remaining 11 charges)
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_CATALYST, new ItemStack(datura, 16));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_INPUT, new ItemStack(Items.ANDESITE, 16));
        jar.fill(4000, false);
        for (int craft = 0; craft < 11; craft++) {
            for (int t = 0; t < 20; t++) {
                ouija.serverTick();
            }
            ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        }
        helper.assertTrue(ouija.fireCharges() == 0
                        && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_CATALYST).getCount() == 16
                        && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == 16,
                "after 16 crafts, fireCharges=0, datura still 16, and igniter damage=16");
        ouija.serverTick(); // 17th craft tick 1 triggers reload from datura
        helper.assertTrue(ouija.fireCharges() == 16
                        && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_CATALYST).getCount() == 15
                        && ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_IGNITER).getDamageValue() == 16,
                "17th craft reloads 16 charges from 2nd datura (15 remain)");

        helper.succeed();
    }

    /**
     * Prometheus Cage placement, 4 Spirit tiers, durability shatter & same-tick queue rollover:
     * - 1x2x1 placement (LOWER/UPPER) & paired break cleanup
     * - All 4 spirit tiers (20 / 50 / 120 / 250 Source/s)
     * - Durability shatter (100 Source / dur) with NO empty shell left over
     * - Active + queue slot same-tick rollover (zero Source gap).
     */
    public static void occultismPrometheusPlacementAndTiers(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();

        // 1. 1x2x1 placement (LOWER/UPPER) & paired break cleanup on scratch position
        BlockPos scratchPos = new BlockPos(10, 1, 10);
        PrometheusCageBlock.place(level, helper.absolutePos(scratchPos), Direction.SOUTH, ModBlocks.PROMETHEUS_CAGE.get());
        BlockState lowerState = helper.getBlockState(scratchPos);
        BlockState upperState = helper.getBlockState(scratchPos.above());
        helper.assertTrue(lowerState.is(ModBlocks.PROMETHEUS_CAGE.get())
                        && lowerState.getValue(PrometheusCageBlock.HALF) == DoubleBlockHalf.LOWER,
                "lower cell has LOWER half");
        helper.assertTrue(upperState.is(ModBlocks.PROMETHEUS_CAGE.get())
                        && upperState.getValue(PrometheusCageBlock.HALF) == DoubleBlockHalf.UPPER,
                "upper cell has UPPER half");
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(scratchPos)) instanceof PrometheusCageBlockEntity,
                "LOWER owns PrometheusCageBlockEntity");
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(scratchPos.above())) == null,
                "UPPER has no separate BlockEntity");

        // Both halves expose insert-only Spirit Gem capability
        ResourceHandler<ItemResource> upperCap = level.getCapability(
                Capabilities.Item.BLOCK, helper.absolutePos(scratchPos.above()), Direction.NORTH);
        helper.assertTrue(upperCap != null, "UPPER half exposes item capability");
        try (Transaction sim = Transaction.openRoot()) {
            helper.assertTrue(upperCap.insert(ItemResource.of(Items.DIAMOND), 1, sim) == 0,
                    "cage capability rejects non-Spirit-Gem");
            helper.assertTrue(upperCap.insert(ItemResource.of(ModItems.FOLIOT_SPIRIT_GEM.get()), 1, sim) == 1,
                    "cage capability accepts Spirit Gem");
        }

        // Breaking UPPER cleans up LOWER cleanly
        level.destroyBlock(helper.absolutePos(scratchPos.above()), false);
        helper.assertBlockNotPresent(ModBlocks.PROMETHEUS_CAGE.get(), scratchPos);
        helper.assertBlockNotPresent(ModBlocks.PROMETHEUS_CAGE.get(), scratchPos.above());

        // 2. Main cage + Cryo-Source Jar for tier output & shatter rollover tests
        BlockPos cagePos = new BlockPos(4, 1, 4);
        BlockPos jarPos = cagePos.east();
        PrometheusCageBlock.place(level, helper.absolutePos(cagePos), Direction.SOUTH, ModBlocks.PROMETHEUS_CAGE.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        PrometheusCageBlockEntity cage = helper.getBlockEntity(cagePos, PrometheusCageBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);

        List<Object[]> tiers = List.of(
                new Object[]{ModItems.FOLIOT_SPIRIT_GEM.get(), 20},
                new Object[]{ModItems.DJINNI_SPIRIT_GEM.get(), 50},
                new Object[]{ModItems.AFRIT_SPIRIT_GEM.get(), 120},
                new Object[]{ModItems.MARID_SPIRIT_GEM.get(), 250}
        );
        for (Object[] entry : tiers) {
            Item gemItem = (Item) entry[0];
            int expectedRate = (int) entry[1];
            jar.takeAll();
            cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, new ItemStack(gemItem));
            for (int t = 0; t < 20; t++) {
                cage.serverTick();
            }
            helper.assertTrue(jar.available() == expectedRate,
                    gemItem + " must generate " + expectedRate + " Source in 20 ticks (1s), got " + jar.available());
        }

        // 3. Durability shatter (100 Source / dur) with NO empty shell + active/queue same-tick rollover (zero Source gap)
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, ItemStack.EMPTY);
        cage.serverTick(); // reset producedTowardsDurability accumulator from tier loop
        jar.takeAll();
        ItemStack nearlySpentFoliot = new ItemStack(ModItems.FOLIOT_SPIRIT_GEM.get());
        nearlySpentFoliot.setDamageValue(nearlySpentFoliot.getMaxDamage() - 1); // 1 durability left = 100 Source
        ItemStack queuedDjinni = new ItemStack(ModItems.DJINNI_SPIRIT_GEM.get());

        // Add 4 Compressed Co-Processors -> Foliot generates 20 * 5 = 100 Source/s (5 Source/tick -> shatters on tick 20!)
        cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4));
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, nearlySpentFoliot);
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_QUEUE, queuedDjinni);

        for (int t = 1; t <= 19; t++) {
            cage.serverTick();
            helper.assertTrue(cage.getGems().getItem(PrometheusCageBlockEntity.SLOT_ACTIVE).is(ModItems.FOLIOT_SPIRIT_GEM.get()),
                    "Foliot still active before 100 Source drained (tick " + t + ")");
        }
        // Tick 20: reaches 100 Source -> shatters Foliot (NO empty shell!) & promotes Djinni in SAME tick
        cage.serverTick();
        helper.assertTrue(jar.available() == 100,
                "20 ticks at 100 Source/s delivered exactly 100 Source, got " + jar.available());
        helper.assertTrue(cage.getGems().getItem(PrometheusCageBlockEntity.SLOT_ACTIVE).is(ModItems.DJINNI_SPIRIT_GEM.get())
                        && cage.getGems().getItem(PrometheusCageBlockEntity.SLOT_QUEUE).isEmpty(),
                "Foliot shattered cleanly and Djinni promoted in the same tick");

        // Tick 21: zero Source gap! Djinni + 4 co-processors = 50 * 5 = 250 Source/s = 12.5 Source/tick (12 whole on tick 21, 13 on tick 22)
        cage.serverTick();
        helper.assertTrue(jar.available() == 112 && cage.isWorking(),
                "zero Source gap on rollover tick 21 (100 + 12 = 112 Source), got " + jar.available());

        // Verify shatter with empty queue leaves SLOT_ACTIVE completely empty (NO empty shell)
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_QUEUE, ItemStack.EMPTY);
        ItemStack lastDur = new ItemStack(ModItems.FOLIOT_SPIRIT_GEM.get());
        lastDur.setDamageValue(lastDur.getMaxDamage() - 1);
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, lastDur);
        jar.takeAll();
        for (int t = 0; t < 20; t++) {
            cage.serverTick();
        }
        helper.assertTrue(cage.getGems().getItem(PrometheusCageBlockEntity.SLOT_ACTIVE).isEmpty(),
                "shattered gem with empty queue leaves SLOT_ACTIVE empty (no empty shell)");
        cage.serverTick();
        helper.assertTrue(cage.status() == PrometheusCageBlockEntity.STATUS_NO_GEM && !cage.isWorking(),
                "cage transitions to STATUS_NO_GEM after shatter, got " + cage.status());

        helper.succeed();
    }

    /**
     * Prometheus Cage co-processors proportional drain, Unbreaking III, Mending/anvil repair block,
     * and [source_providers].occultism = false behavior (stops Prometheus Cage while Ouija Board still runs).
     */
    public static void occultismPrometheusUpgradesEnchantsAndConfig(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();
        BlockPos cagePos = new BlockPos(4, 1, 4);
        BlockPos jarPos = cagePos.east();
        BlockPos ouijaPos = new BlockPos(7, 1, 4);
        BlockPos ouijaJarPos = ouijaPos.east();

        PrometheusCageBlock.place(level, helper.absolutePos(cagePos), Direction.SOUTH, ModBlocks.PROMETHEUS_CAGE.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
        OuijaBoardBlock.place(level, helper.absolutePos(ouijaPos), Direction.SOUTH, ModBlocks.OUIJA_BOARD.get());
        CryoJarBlock.place(level, helper.absolutePos(ouijaJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        PrometheusCageBlockEntity cage = helper.getBlockEntity(cagePos, PrometheusCageBlockEntity.class);
        CryoJarBlockEntity cageJar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        OuijaBoardBlockEntity ouija = helper.getBlockEntity(ouijaPos, OuijaBoardBlockEntity.class);
        CryoJarBlockEntity ouijaJar = helper.getBlockEntity(ouijaJarPos, CryoJarBlockEntity.class);

        // 1. Compressed Co-Processors scale BOTH Source/s AND durability drain proportionally
        ItemStack djinniBase = new ItemStack(ModItems.DJINNI_SPIRIT_GEM.get());
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, djinniBase);
        for (int t = 0; t < 40; t++) { // 2 seconds at 50 Source/s = 100 Source = 1 durability
            cage.serverTick();
        }
        helper.assertTrue(cageJar.available() == 100 && djinniBase.getDamageValue() == 1,
                "base Djinni in 40t produces 100 Source & drains 1 dur, got source="
                        + cageJar.available() + ", dmg=" + djinniBase.getDamageValue());

        cageJar.takeAll();
        ItemStack djinniBoosted = new ItemStack(ModItems.DJINNI_SPIRIT_GEM.get());
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, djinniBoosted);
        cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4)); // 5x rate -> 250 Source/s
        for (int t = 0; t < 40; t++) { // 2 seconds at 250 Source/s = 500 Source = 5 durability
            cage.serverTick();
        }
        helper.assertTrue(cageJar.available() == 500 && djinniBoosted.getDamageValue() == 5,
                "4 Co-Processors scale BOTH Source/s (500) and durability drain (5) proportionally, got source="
                        + cageJar.available() + ", dmg=" + djinniBoosted.getDamageValue());

        // 2. Enchantment & repair policy + Unbreaking III extends lifetime
        var enchLookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> unbreaking = enchLookup.getOrThrow(Enchantments.UNBREAKING);
        Holder<Enchantment> mending = enchLookup.getOrThrow(Enchantments.MENDING);

        SpiritGemItem foliotGem = (SpiritGemItem) ModItems.FOLIOT_SPIRIT_GEM.get();
        ItemStack gemA = new ItemStack(foliotGem);
        gemA.setDamageValue(50);
        ItemStack gemB = new ItemStack(foliotGem);
        gemB.setDamageValue(50);

        helper.assertTrue(foliotGem.supportsEnchantment(gemA, unbreaking) && foliotGem.isPrimaryItemFor(gemA, unbreaking),
                "SpiritGem supports Unbreaking");
        helper.assertTrue(!foliotGem.supportsEnchantment(gemA, mending) && !foliotGem.isPrimaryItemFor(gemA, mending),
                "SpiritGem blocks Mending");
        helper.assertTrue(!foliotGem.isCombineRepairable(gemA) && !foliotGem.canGrindstoneRepair(gemA),
                "SpiritGem blocks combine & grindstone repair");

        ItemStack mendingBook = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable mendMut = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        mendMut.set(mending, 1);
        mendingBook.set(DataComponents.STORED_ENCHANTMENTS, mendMut.toImmutable());

        ItemStack unbreakingBook = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable unbMut = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        unbMut.set(unbreaking, 3);
        unbreakingBook.set(DataComponents.STORED_ENCHANTMENTS, unbMut.toImmutable());

        helper.assertTrue(SpiritGemItem.shouldCancelAnvilUpdate(gemA, gemB),
                "shouldCancelAnvilUpdate blocks SpiritGem + SpiritGem merge repair");
        helper.assertTrue(SpiritGemItem.shouldCancelAnvilUpdate(gemA, mendingBook),
                "shouldCancelAnvilUpdate blocks SpiritGem + Mending book");
        helper.assertTrue(!SpiritGemItem.shouldCancelAnvilUpdate(gemA, unbreakingBook),
                "shouldCancelAnvilUpdate allows SpiritGem + Unbreaking book");

        // Verify live NeoForge AnvilUpdateEvent cancellation
        ServerPlayer player = GolemGameTests.testPlayer(helper);
        AnvilUpdateEvent mergeEvent = new AnvilUpdateEvent(gemA, gemB, "test", ItemStack.EMPTY, 1, 0, player);
        NeoForge.EVENT_BUS.post(mergeEvent);
        helper.assertTrue(mergeEvent.isCanceled(), "AnvilUpdateEvent canceled for SpiritGem merge repair");

        AnvilUpdateEvent mendEvent = new AnvilUpdateEvent(gemA, mendingBook, "test", ItemStack.EMPTY, 1, 0, player);
        NeoForge.EVENT_BUS.post(mendEvent);
        helper.assertTrue(mendEvent.isCanceled(), "AnvilUpdateEvent canceled for Mending book on SpiritGem");

        // Unbreaking III on Afrit + 16 Co-Processors (120 * 17 = 2040 Source/s -> 4080 Source = 40 drain units in 40 ticks)
        cageJar.takeAll();
        ItemStack unbAfrit = new ItemStack(ModItems.AFRIT_SPIRIT_GEM.get());
        unbAfrit.enchant(unbreaking, 3);
        cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 16));
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, unbAfrit);
        for (int t = 0; t < 40; t++) {
            cage.serverTick();
        }
        helper.assertTrue(cageJar.available() == 4080,
                "Unbreaking III Afrit still outputs full 4080 Source in 40t, got " + cageJar.available());
        helper.assertTrue(unbAfrit.getDamageValue() < 40,
                "Unbreaking III must save durability across 40 drain units (<40), got " + unbAfrit.getDamageValue());

        // 3. [source_providers].occultism = false stops Prometheus Cage while Ouija Board still runs!
        ouijaJar.fill(1000, false);
        for (int s = 0; s < 4; s++) {
            ouija.getUpgrades().setItem(s, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_IGNITER, new ItemStack(Items.FLINT_AND_STEEL));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_CATALYST, new ItemStack(occultismItem("datura"), 2));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_INPUT, new ItemStack(Items.ANDESITE, 2));

        boolean oldOcc = GolemConfig.SOURCE_OCCULTISM.get();
        try {
            GolemConfig.SOURCE_OCCULTISM.set(false);
            int beforeJar = cageJar.available();
            for (int t = 0; t < 20; t++) {
                cage.serverTick();
                ouija.serverTick();
            }
            helper.assertTrue(cage.status() == PrometheusCageBlockEntity.STATUS_DISABLED_BY_CONFIG
                            && !cage.isWorking()
                            && cageJar.available() == beforeJar,
                    "occultism=false stops Prometheus Cage generation, status=" + cage.status());
            helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT).is(occultismItem("otherstone")),
                    "Ouija Board still runs & completes crafts even when [source_providers].occultism=false");
        } finally {
            GolemConfig.SOURCE_OCCULTISM.set(oldOcc);
        }

        helper.succeed();
    }

    /** Ouija Board auto-output: pushes to an adjacent Pattern Provider first, then a chest, and holds output when toggled off. */
    public static void occultismOuijaAutoOutput(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();
        BlockPos ouijaPos = new BlockPos(4, 1, 4);
        BlockPos jarPos = ouijaPos.south();
        BlockPos chestPos = ouijaPos.west();
        BlockPos provPos = ouijaPos.north();

        OuijaBoardBlock.place(level, helper.absolutePos(ouijaPos), Direction.SOUTH, ModBlocks.OUIJA_BOARD.get());
        CryoJarBlock.place(level, helper.absolutePos(jarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState());

        OuijaBoardBlockEntity ouija = helper.getBlockEntity(ouijaPos, OuijaBoardBlockEntity.class);
        CryoJarBlockEntity jar = helper.getBlockEntity(jarPos, CryoJarBlockEntity.class);
        Container chest = (Container) helper.getBlockEntity(chestPos, BlockEntity.class);
        PatternProviderBlockEntity provider = helper.getBlockEntity(provPos, PatternProviderBlockEntity.class);

        helper.assertTrue(ouija.autoOutput(), "Ouija Board auto-output is on by default");
        jar.fill(4000, false);
        for (int s = 0; s < 4; s++) {
            ouija.getUpgrades().setItem(s, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_IGNITER, new ItemStack(Items.FLINT_AND_STEEL));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_CATALYST, new ItemStack(occultismItem("datura"), 64));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_INPUT, new ItemStack(ModItems.FLATTENED_CRYO_SUBSTRATE.get(), 64));

        Item shackle = ModItems.DJINNI_CRYO_SHACKLE.get();
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(GolemGameTests.count(provider.getReturns(), shackle) >= 1,
                    "Ouija auto-output pushes to Pattern Provider first, got " + GolemGameTests.count(provider.getReturns(), shackle));
            helper.assertTrue(chest.isEmpty(), "chest stays empty while Pattern Provider accepts output");
            helper.setBlock(provPos, Blocks.AIR);
        });
        helper.runAfterDelay(95, () -> {
            helper.assertTrue(GolemGameTests.count(chest, shackle) >= 1,
                    "without Pattern Provider, Ouija auto-output pushes to adjacent chest, got " + GolemGameTests.count(chest, shackle));
            ouija.menuData().set(10, 0);
        });
        helper.runAfterDelay(105, () -> {
            int inChest = GolemGameTests.count(chest, shackle);
            helper.runAfterDelay(55, () -> {
                helper.assertTrue(!ouija.autoOutput() && GolemGameTests.count(chest, shackle) == inChest,
                        "with auto-output off, nothing else is pushed to chest");
                helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT).getCount() >= 2,
                        "crafted items stay in Ouija output slot when auto-output is off");
                helper.succeed();
            });
        });
    }

    /**
     * Unbreaking III on Flint & Steel + Snow Pipe network Source drain (Ouija) & push (Prometheus Cage)
     * with Link.DEVICE sleeve attachment and pipe-plug isolation.
     */
    public static void occultismOuijaUnbreakingAndPipeSourceFlow(GameTestHelper helper) {
        if (!OccultismCompat.isLoaded()) {
            helper.succeed();
            return;
        }

        ServerLevel level = helper.getLevel();
        SnowPipeBlock pipeBlock = (SnowPipeBlock) ModBlocks.BASIC_SNOW_PIPE.get();

        // 1. Ouija Board (west) -> 3 Snow Pipes -> Cryo-Source Jar (east), NO adjacent jar next to Ouija
        BlockPos ouijaPos = new BlockPos(2, 1, 4);
        BlockPos p1 = new BlockPos(3, 1, 4);
        BlockPos p2 = new BlockPos(4, 1, 4);
        BlockPos p3 = new BlockPos(5, 1, 4);
        BlockPos ouijaJarPos = new BlockPos(6, 1, 4);

        OuijaBoardBlock.place(level, helper.absolutePos(ouijaPos), Direction.SOUTH, ModBlocks.OUIJA_BOARD.get());
        CryoJarBlock.place(level, helper.absolutePos(ouijaJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
        for (BlockPos rel : List.of(p1, p2, p3)) {
            BlockPos abs = helper.absolutePos(rel);
            level.setBlock(abs, pipeBlock.relink(pipeBlock.defaultBlockState(), level, abs), 3);
        }

        helper.assertTrue(SnowPipeBlock.link(level.getBlockState(helper.absolutePos(p1)), Direction.WEST) == SnowPipeBlock.Link.DEVICE,
                "Snow Pipe connects to Ouija Board with Link.DEVICE collar");
        helper.assertTrue(SnowPipeBlock.link(level.getBlockState(helper.absolutePos(p3)), Direction.EAST) == SnowPipeBlock.Link.DEVICE,
                "Snow Pipe connects to remote Cryo Jar with Link.DEVICE collar");

        OuijaBoardBlockEntity ouija = helper.getBlockEntity(ouijaPos, OuijaBoardBlockEntity.class);
        CryoJarBlockEntity ouijaJar = helper.getBlockEntity(ouijaJarPos, CryoJarBlockEntity.class);
        ouijaJar.fill(6000, false);
        for (int s = 0; s < 4; s++) {
            ouija.getUpgrades().setItem(s, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
        }

        Item datura = occultismItem("datura");
        Item otherstone = occultismItem("otherstone");
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_CATALYST, new ItemStack(datura, 4));
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_INPUT, new ItemStack(Items.ANDESITE, 30));

        // Missing igniter blocks start -> STATUS_NO_IGNITER
        ouija.serverTick();
        helper.assertTrue(ouija.status() == OuijaBoardBlockEntity.STATUS_NO_IGNITER && ouija.progress() == 0,
                "missing igniter sets STATUS_NO_IGNITER, got " + ouija.status());

        // Unbreaking III on Flint & Steel saves durability across 24 crafts while draining Source via Snow Pipes
        var enchLookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> unbreaking = enchLookup.getOrThrow(Enchantments.UNBREAKING);
        ItemStack unbFlint = new ItemStack(Items.FLINT_AND_STEEL);
        unbFlint.enchant(unbreaking, 3);
        ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_IGNITER, unbFlint);

        for (int craft = 0; craft < 24; craft++) {
            for (int t = 0; t < 20; t++) {
                ouija.serverTick();
            }
            helper.assertTrue(ouija.getInventory().getItem(OuijaBoardBlockEntity.SLOT_OUTPUT).is(otherstone),
                    "pipe-fed Ouija craft #" + (craft + 1) + " produced otherstone");
            ouija.getInventory().setItem(OuijaBoardBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        }
        helper.assertTrue(ouijaJar.available() == 1200,
                "24 crafts drained 4800 Source via Snow Pipes (1200 remain), got " + ouijaJar.available());
        helper.assertTrue(unbFlint.getDamageValue() < 24,
                "Unbreaking III must save Flint & Steel durability across 24 crafts (<24), got " + unbFlint.getDamageValue());

        // Plugging pipe blocks Ouija's pipe drain
        ouijaJar.fill(1000, false); // 2200
        PipePlugItem.toggle(level, helper.absolutePos(p1), Direction.EAST, true);
        for (int t = 0; t < 20; t++) {
            ouija.serverTick();
        }
        helper.assertTrue(ouijaJar.available() == 2200 && ouija.status() == OuijaBoardBlockEntity.STATUS_NO_SOURCE,
                "plugged Snow Pipe blocks Ouija pipe Source drain, jar=" + ouijaJar.available() + ", status=" + ouija.status());

        // 2. Prometheus Cage (west) -> 3 Snow Pipes -> single Cryo-Source Jar (east), NO adjacent jar next to Cage
        BlockPos cagePos = new BlockPos(2, 1, 7);
        BlockPos cp1 = new BlockPos(3, 1, 7);
        BlockPos cp2 = new BlockPos(4, 1, 7);
        BlockPos cp3 = new BlockPos(5, 1, 7);
        BlockPos cageJarPos = new BlockPos(6, 1, 7);

        PrometheusCageBlock.place(level, helper.absolutePos(cagePos), Direction.SOUTH, ModBlocks.PROMETHEUS_CAGE.get());
        CryoJarBlock.place(level, helper.absolutePos(cageJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
        for (BlockPos rel : List.of(cp1, cp2, cp3)) {
            BlockPos abs = helper.absolutePos(rel);
            level.setBlock(abs, pipeBlock.relink(pipeBlock.defaultBlockState(), level, abs), 3);
        }

        helper.assertTrue(SnowPipeBlock.link(level.getBlockState(helper.absolutePos(cp1)), Direction.WEST) == SnowPipeBlock.Link.DEVICE,
                "Snow Pipe connects to Prometheus Cage with Link.DEVICE collar");

        PrometheusCageBlockEntity cage = helper.getBlockEntity(cagePos, PrometheusCageBlockEntity.class);
        CryoJarBlockEntity cageJar = helper.getBlockEntity(cageJarPos, CryoJarBlockEntity.class);
        cage.getGems().setItem(PrometheusCageBlockEntity.SLOT_ACTIVE, new ItemStack(ModItems.AFRIT_SPIRIT_GEM.get()));

        for (int t = 0; t < 20; t++) { // 1 second of Afrit = 120 Source
            cage.serverTick();
        }
        helper.assertTrue(cageJar.available() == 120,
                "Prometheus Cage pushes 120 Source/s through 3 Snow Pipes to remote Cryo Jar, got " + cageJar.available());

        // Plugging pipe blocks Prometheus Cage push
        PipePlugItem.toggle(level, helper.absolutePos(cp1), Direction.EAST, true);
        for (int t = 0; t < 20; t++) {
            cage.serverTick();
        }
        helper.assertTrue(cageJar.available() == 120,
                "plugged Snow Pipe blocks Prometheus Cage pipe Source push, got " + cageJar.available());

        helper.succeed();
    }

    /**
     * Isolated inner class touching {@code com.klikli_dev.occultism.*} classes; loaded ONLY when Occultism is present.
     */
    private static final class OccultismApi {
        private OccultismApi() {
        }

        static void assertRitualRecipe(GameTestHelper helper, String path, Object recipe) {
            helper.assertTrue(recipe instanceof com.klikli_dev.occultism.crafting.recipe.RitualRecipe,
                    path + " must be occultism:ritual RitualRecipe, got " + recipe.getClass().getName());
        }

        static void linkWormhole(ServerLevel wormLevel, BlockPos wormPos, ServerLevel ctrlLevel, BlockPos ctrlPos) {
            BlockEntity be = wormLevel.getBlockEntity(wormPos);
            if (!(be instanceof com.klikli_dev.occultism.common.blockentity.StableWormholeBlockEntity wormhole)) {
                throw new IllegalStateException("Expected StableWormholeBlockEntity at " + wormPos + ", got " + be);
            }
            wormhole.setLinkedStorageControllerPosition(
                    new com.klikli_dev.occultism.api.common.data.GlobalBlockPos(ctrlPos, ctrlLevel.dimension()));
            wormhole.setChanged();
        }

        static void insertItems(ServerLevel level, BlockPos ctrlPos, Item item, int totalCount) {
            BlockEntity be = level.getBlockEntity(ctrlPos);
            if (!(be instanceof com.klikli_dev.occultism.api.common.blockentity.IStorageController sc)) {
                throw new IllegalStateException("Expected IStorageController at " + ctrlPos + ", got " + be);
            }
            int remaining = totalCount;
            while (remaining > 0) {
                int batch = Math.min(64, remaining);
                int leftover = sc.insertStack(new ItemStack(item, batch), false);
                int inserted = batch - leftover;
                if (inserted <= 0) {
                    throw new IllegalStateException("StorageController refused insert for " + item + " (remaining=" + remaining + ")");
                }
                remaining -= inserted;
            }
        }
    }
}
