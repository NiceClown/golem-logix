package com.golemlogix.gametest;

import com.golemlogix.blockentity.CardCatalogBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.blockentity.CryoVoidValveBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.blocks.CardCatalogBlock;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.ConcentratorMenu;
import com.golemlogix.menu.CryoVoidValveMenu;
import com.golemlogix.menu.GolemMenu;
import com.golemlogix.menu.PatternProviderMenu;
import com.golemlogix.menu.RecipeMonitorMenu;
import com.golemlogix.network.ConcentratorLayoutPayload;
import com.golemlogix.network.MonitorPayload;
import com.golemlogix.network.RenameMenuTargetPayload;
import com.golemlogix.system.CatalogStructure;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.Map;

/**
 * GameTests for inline Brass Nameplate renaming (Stamping Gateway &amp; Cryo-Void Relief Valve),
 * Concentrator custom-name search/display &amp; Ping target positions, and Recipe Monitor Ping targets.
 */
public final class RenameAndPingGameTests {
    private RenameAndPingGameTests() {
    }

    private static ItemStack card(PatternData data) {
        ItemStack stack = new ItemStack(ModItems.COPPER_PUNCH_CARD.get());
        stack.set(ModDataComponents.PATTERN.get(), data);
        return stack;
    }

    private static void buildCatalog(GameTestHelper helper, BlockPos ctl) {
        helper.setBlock(ctl, ModBlocks.CARD_CATALOG.get().defaultBlockState().setValue(CardCatalogBlock.FACING, Direction.NORTH));
        BlockPos abs = helper.absolutePos(ctl);
        Block statue = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("copper_golem_statue"));
        for (int i = 0; i < CatalogStructure.CELLS.length; i++) {
            BlockPos p = CatalogStructure.cellPos(abs, Direction.NORTH, i);
            Block b = CatalogStructure.isShelf(i) ? Blocks.BOOKSHELF
                    : CatalogStructure.isStatueCell(i) ? statue
                    : Blocks.COPPER_BLOCK;
            helper.getLevel().setBlock(p, b.defaultBlockState(), 3);
        }
    }

    /**
     * Verifies Stamping Gateway &amp; Cassette inline renaming via menus: sanitization, 32-char cap,
     * NBT save/load persistence, component transfer, clearing on empty string, and Concentrator search by custom name.
     */
    public static void renameProviderAndCassettePersistenceAndSearch(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);

        BlockPos provPos = GolemGameTests.PROV;
        BlockPos furnacePos = provPos.east();
        BlockPos concPos = new BlockPos(6, 1, 7);
        BlockPos valvePos = new BlockPos(2, 1, 7);

        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState());
        helper.setBlock(furnacePos, Blocks.FURNACE);
        helper.setBlock(concPos, ModBlocks.SCHEMATIC_CONCENTRATOR.get().defaultBlockState());
        helper.setBlock(valvePos, ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState());

        PatternProviderBlockEntity provider = helper.getBlockEntity(provPos, PatternProviderBlockEntity.class);
        ItemStack smeltCard = card(new PatternData(false, List.of(new ItemStack(Items.IRON_ORE)), List.of(new ItemStack(Items.IRON_INGOT))));
        provider.getContainer().setItem(0, smeltCard);

        CryoVoidValveBlockEntity valve = helper.getBlockEntity(valvePos, CryoVoidValveBlockEntity.class);
        ItemStack disk = new ItemStack(ModItems.COPPER_DISK_4K.get());
        valve.getDiskSlot().setItem(0, disk);

        helper.runAfterDelay(5, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(helper);
            BlockPos absProv = helper.absolutePos(provPos);
            player.snapTo(absProv.getX() + 0.5, absProv.getY() + 1.0, absProv.getZ() + 0.5, 0f, 0f);

            // 1. Rename Stamping Gateway via PatternProviderMenu: trims, strips control chars, bumps pattern epoch
            int epochBefore = GolemNetwork.patternEpoch();
            PatternProviderMenu provMenu = new PatternProviderMenu(11, player.getInventory(), provider);
            provMenu.renameTarget(player, "  \u0007Плавка руд #1\n\t  ");
            helper.assertTrue(provider.hasCustomName(), "provider must have custom name after rename");
            helper.assertTrue("Плавка руд #1".equals(provider.getCustomName().getString()),
                    "provider custom name must be sanitized, got: " + provider.getCustomName().getString());
            helper.assertTrue("Плавка руд #1".equals(provider.getDisplayName().getString()),
                    "provider display name must reflect custom name");
            helper.assertTrue(GolemNetwork.patternEpoch() > epochBefore,
                    "renaming provider must bump GolemNetwork.patternEpoch() for open Concentrators");

            // 2. Save/load persistence of CustomName via NBT ValueOutput/ValueInput
            var registries = helper.getLevel().registryAccess();
            CompoundTag savedProv = provider.saveWithoutMetadata(registries);
            PatternProviderBlockEntity reloadedProv = new PatternProviderBlockEntity(absProv, provider.getBlockState());
            reloadedProv.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, savedProv));
            helper.assertTrue(reloadedProv.hasCustomName() && "Плавка руд #1".equals(reloadedProv.getCustomName().getString()),
                    "provider custom name must survive NBT save/load");

            // 3. Implicit DataComponents round-trip (block drop copy_components -> place item back)
            ItemStack droppedProv = new ItemStack(ModBlocks.PATTERN_PROVIDER.get());
            droppedProv.applyComponents(provider.collectComponents());
            helper.assertTrue(droppedProv.has(DataComponents.CUSTOM_NAME)
                            && "Плавка руд #1".equals(droppedProv.get(DataComponents.CUSTOM_NAME).getString()),
                    "collectComponents must export minecraft:custom_name for loot table copy_components");
            PatternProviderBlockEntity placedProv = new PatternProviderBlockEntity(absProv, provider.getBlockState());
            placedProv.applyComponentsFromItemStack(droppedProv);
            helper.assertTrue(placedProv.hasCustomName() && "Плавка руд #1".equals(placedProv.getCustomName().getString()),
                    "placing a named PatternProvider item must apply custom name to BlockEntity");

            // 4. ConcentratorMenu search matches provider custom name AND machine category
            ConcentratorMenu concMenu = new ConcentratorMenu(12, player.getInventory(), helper.getLevel(), helper.absolutePos(concPos));
            concMenu.view(0, "плавка");
            helper.assertTrue(concMenu.totalRows() == 2,
                    "searching by custom name 'плавка' must find the renamed provider row, got rows=" + concMenu.totalRows());
            ConcentratorMenu.RowInfo foundRow = concMenu.serverRows().get(1);
            helper.assertTrue("Плавка руд #1".equals(foundRow.customName()), "row customName must match");
            helper.assertTrue(absProv.equals(foundRow.targetPos()), "row targetPos must equal provider BlockPos");

            concMenu.view(0, "furnace");
            helper.assertTrue(concMenu.totalRows() == 2,
                    "searching by machine category 'furnace' must match furnace provider row, got rows=" + concMenu.totalRows());

            // 5. Overlong input capped at 32 chars; empty input clears custom name
            provMenu.renameTarget(player, "12345678901234567890123456789012_OVERFLOW");
            helper.assertTrue(provider.getCustomName() != null
                            && provider.getCustomName().getString().length() == GolemMenu.MAX_CUSTOM_NAME,
                    "provider custom name must cap at 32 chars");
            provMenu.renameTarget(player, "   ");
            helper.assertTrue(!provider.hasCustomName() && provider.getCustomName() == null,
                    "blank rename must clear provider custom name");

            // 6. CryoVoidValveMenu inline cassette rename, save/load, and clear
            BlockPos absValve = helper.absolutePos(valvePos);
            player.snapTo(absValve.getX() + 0.5, absValve.getY() + 1.0, absValve.getZ() + 0.5, 0f, 0f);
            CryoVoidValveMenu valveMenu = new CryoVoidValveMenu(13, player.getInventory(), valve);
            valveMenu.renameTarget(player, " \tРудная кассета #2\u0000 ");
            ItemStack renamedDisk = valve.getDiskSlot().getItem(0);
            helper.assertTrue(renamedDisk.has(DataComponents.CUSTOM_NAME)
                            && "Рудная кассета #2".equals(renamedDisk.get(DataComponents.CUSTOM_NAME).getString()),
                    "cassette in slot 0 must receive sanitized CUSTOM_NAME");
            helper.assertTrue("Рудная кассета #2".equals(valveMenu.currentDiskCustomName()),
                    "valveMenu.currentDiskCustomName() must return renamed disk label");

            CompoundTag savedValve = valve.saveWithoutMetadata(registries);
            CryoVoidValveBlockEntity reloadedValve = new CryoVoidValveBlockEntity(absValve, valve.getBlockState());
            reloadedValve.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, savedValve));
            ItemStack reloadedDisk = reloadedValve.getDiskSlot().getItem(0);
            helper.assertTrue(reloadedDisk.has(DataComponents.CUSTOM_NAME)
                            && "Рудная кассета #2".equals(reloadedDisk.get(DataComponents.CUSTOM_NAME).getString()),
                    "renamed cassette CUSTOM_NAME must survive valve save/load");

            valveMenu.renameTarget(player, "");
            helper.assertTrue(!valve.getDiskSlot().getItem(0).has(DataComponents.CUSTOM_NAME),
                    "empty rename must remove CUSTOM_NAME from cassette");

            // 7. RenameMenuTargetPayload codec round-trip
            RegistryFriendlyByteBuf rbuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
            RenameMenuTargetPayload.STREAM_CODEC.encode(rbuf, new RenameMenuTargetPayload(11, "Smelter #1"));
            RenameMenuTargetPayload decoded = RenameMenuTargetPayload.STREAM_CODEC.decode(rbuf);
            helper.assertTrue(decoded.containerId() == 11 && "Smelter #1".equals(decoded.name()) && rbuf.readableBytes() == 0,
                    "RenameMenuTargetPayload must round-trip cleanly");

            concMenu.removed(player);
            provMenu.removed(player);
            valveMenu.removed(player);
            helper.succeed();
        });
    }

    /**
     * Verifies ConcentratorMenu row metadata carries accurate BlockPos for providers &amp; catalogs,
     * and RecipeMonitorMenu exposes accurate BlockPos &amp; labels for active/waiting crafting jobs (and codec round-trips).
     */
    public static void concentratorAndRecipeMonitorPingTargets(GameTestHelper helper) {
        GolemGameTests.buildArray(helper, 0, 0);
        GolemGameTests.powered(helper);
        GolemGameTests.putBay(helper, GolemGameTests.BAY);

        BlockPos provPos = GolemGameTests.PROV;
        BlockPos machinePos = provPos.east();
        BlockPos cpuPos = GolemGameTests.BUS_OUT;
        BlockPos concPos = new BlockPos(6, 1, 7);
        BlockPos monitorPos = new BlockPos(5, 1, 7);
        BlockPos catalogPos = new BlockPos(5, 1, 1);

        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState());
        helper.setBlock(machinePos, Blocks.CHEST);
        helper.setBlock(cpuPos, ModBlocks.CRYO_CALCULATOR.get().defaultBlockState());
        helper.setBlock(concPos, ModBlocks.SCHEMATIC_CONCENTRATOR.get().defaultBlockState());
        helper.setBlock(monitorPos, ModBlocks.RECIPE_MONITOR.get().defaultBlockState());
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState());
        buildCatalog(helper, catalogPos);

        CopperDriveBayBlockEntity bay = helper.getBlockEntity(GolemGameTests.BAY, CopperDriveBayBlockEntity.class);
        bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_4K.get()));

        PatternProviderBlockEntity provider = helper.getBlockEntity(provPos, PatternProviderBlockEntity.class);
        provider.setCustomName(Component.literal("Smelter Bay A"));
        ItemStack smeltCard = card(new PatternData(false, List.of(new ItemStack(Items.IRON_ORE)), List.of(new ItemStack(Items.IRON_INGOT))));
        provider.getContainer().setItem(0, smeltCard);

        helper.runAfterDelay(35, () -> {
            BlockPos absCore = helper.absolutePos(GolemGameTests.CORE);
            BlockPos absProv = helper.absolutePos(provPos);
            BlockPos absCpu = helper.absolutePos(cpuPos);
            BlockPos absConc = helper.absolutePos(concPos);
            BlockPos absMon = helper.absolutePos(monitorPos);
            BlockPos absCat = helper.absolutePos(catalogPos);

            CardCatalogBlockEntity catBe = helper.getBlockEntity(catalogPos, CardCatalogBlockEntity.class);
            helper.assertTrue(catBe != null && catBe.formed(), "CardCatalog must assemble for ping test");
            catBe.getProviders().setItem(0, new ItemStack(ModBlocks.PATTERN_PROVIDER.get(), 1));

            GolemNetwork net = GolemNetwork.refresh(helper.getLevel(), absCore);
            net.insertItem(new ItemStack(Items.IRON_ORE, 4), false);

            ServerPlayer player = GolemGameTests.testPlayer(helper);

            // 1. ConcentratorMenu row metadata: provider & catalog carry exact BlockPos, headers carry null
            ConcentratorMenu concMenu = new ConcentratorMenu(21, player.getInventory(), helper.getLevel(), absConc);
            List<ConcentratorMenu.RowInfo> rows = concMenu.serverRows();
            boolean sawProviderRow = false;
            boolean sawCatalogRow = false;
            for (ConcentratorMenu.RowInfo r : rows) {
                if (r.header()) {
                    helper.assertTrue(r.targetPos() == null, "header row must have null targetPos");
                } else {
                    helper.assertTrue(r.targetPos() != null, "non-header row must carry targetPos");
                    if (absProv.equals(r.targetPos())) {
                        sawProviderRow = true;
                        helper.assertTrue("Smelter Bay A".equals(r.pingLabel().getString()),
                                "renamed provider row pingLabel must equal custom name, got: " + r.pingLabel().getString());
                    }
                    if (absCat.equals(r.targetPos())) {
                        sawCatalogRow = true;
                    }
                }
            }
            helper.assertTrue(sawProviderRow, "ConcentratorMenu must expose provider BlockPos in RowInfo");
            helper.assertTrue(sawCatalogRow, "ConcentratorMenu must expose formed CardCatalog BlockPos in RowInfo");

            // Round-trip ConcentratorLayoutPayload
            var registries = helper.getLevel().registryAccess();
            RegistryFriendlyByteBuf cbuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
            ConcentratorLayoutPayload.STREAM_CODEC.encode(cbuf, new ConcentratorLayoutPayload(21, rows));
            ConcentratorLayoutPayload decodedConc = ConcentratorLayoutPayload.STREAM_CODEC.decode(cbuf);
            helper.assertTrue(decodedConc.rows().size() == rows.size() && cbuf.readableBytes() == 0,
                    "ConcentratorLayoutPayload with targetPos/pingLabel/customName must round-trip cleanly");

            // 2. Start smelting job so furnace holds ore (no fuel -> job waits on Smelter Bay A)
            GolemNetwork.StartResult started = net.startCrafting(
                    Map.of(ItemKey.of(new ItemStack(Items.IRON_INGOT)), 1L), null, null);
            helper.assertTrue(started.type() == GolemNetwork.StartType.STARTED, "smelting order must start: " + started);

            concMenu.removed(player);
        });

        helper.runAfterDelay(55, () -> {
            BlockPos absProv = helper.absolutePos(provPos);
            BlockPos absCpu = helper.absolutePos(cpuPos);
            BlockPos absMon = helper.absolutePos(monitorPos);

            ServerPlayer player = GolemGameTests.testPlayer(helper);
            RecipeMonitorMenu monitorMenu = new RecipeMonitorMenu(
                    22, player.getInventory(), helper.getLevel(), absMon,
                    ContainerLevelAccess.create(helper.getLevel(), absMon));
            MonitorPayload snap = monitorMenu.buildSnapshot();
            helper.assertTrue(snap != null && !snap.cpus().isEmpty(), "RecipeMonitor snapshot must contain the CPU");

            MonitorPayload.Cpu busy = snap.cpus().get(0);
            helper.assertTrue(absCpu.equals(busy.pos()) && busy.cpuInDim(),
                    "MonitorPayload.Cpu must expose exact CPU BlockPos and cpuInDim=true");
            helper.assertTrue(busy.state() >= 0, "CPU must be active/waiting on furnace");
            helper.assertTrue(absProv.equals(busy.focusPos()),
                    "busy CPU focusPos must point to waiting Stamping Gateway, got: " + busy.focusPos());
            helper.assertTrue("Smelter Bay A".equals(busy.focusLabel().getString()),
                    "busy CPU focusLabel must carry gateway custom name, got: " + busy.focusLabel().getString());
            helper.assertTrue(!busy.waiting().isEmpty()
                            && absProv.equals(busy.waiting().get(0).providerPos())
                            && "Smelter Bay A".equals(busy.waiting().get(0).providerLabel().getString()),
                    "waiting Step must carry exact providerPos and providerLabel");

            // Round-trip MonitorPayload codec with focusPos/focusLabel/waiting providerPos
            var registries = helper.getLevel().registryAccess();
            RegistryFriendlyByteBuf mbuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
            MonitorPayload.STREAM_CODEC.encode(mbuf, snap);
            MonitorPayload decodedMon = MonitorPayload.STREAM_CODEC.decode(mbuf);
            helper.assertTrue(decodedMon.cpus().size() == snap.cpus().size() && mbuf.readableBytes() == 0,
                    "MonitorPayload with focusPos & waiting providerPos must round-trip cleanly");
            MonitorPayload.Cpu decCpu = decodedMon.cpus().get(0);
            helper.assertTrue(absProv.equals(decCpu.focusPos())
                            && "Smelter Bay A".equals(decCpu.focusLabel().getString())
                            && !decCpu.waiting().isEmpty()
                            && absProv.equals(decCpu.waiting().get(0).providerPos()),
                    "decoded MonitorPayload must preserve focusPos, focusLabel, and waiting providerPos");

            helper.succeed();
        });
    }
}
