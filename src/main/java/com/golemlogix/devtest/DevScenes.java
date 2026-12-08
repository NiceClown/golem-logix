package com.golemlogix.devtest;

import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.CopperDriveBayBlockEntity;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.system.AtlasBlueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Scene builders for the screenshot rig (development only, not part of the release jar). */
final class DevScenes {
    private DevScenes() {
    }

    private static ItemStack card(com.golemlogix.data.PatternData data) {
        return com.golemlogix.items.CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), data);
    }

    private static BlockPos pos(String[] a, int i) {
        return new BlockPos(Integer.parseInt(a[i]), Integer.parseInt(a[i + 1]), Integer.parseInt(a[i + 2]));
    }

    static void run(String name, String[] a, ServerLevel level, ServerPlayer player, Consumer<String> log) {
        switch (name) {
            case "array" -> {
                BlockPos base = pos(a, 0);
                for (AtlasBlueprint.Cell c : AtlasBlueprint.cells(AtlasBlueprint.Variant.FULL)) {
                    level.setBlock(base.offset(c.dx(), c.dy(), c.dz()), c.state(), 3);
                }
                level.setBlock(base.below(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                refresh(level, base.above(3));
                log.accept("array built, core " + base.above(3));
            }
            case "time" -> log.accept("gameTime=" + level.getGameTime());
            case "rig" -> {
                // rig x y z : array + a pipe line to the east; terminal, calculator and provider with patterns on the side, a cabinet with one disk at the end
                BlockPos b = pos(a, 0);
                for (AtlasBlueprint.Cell c : AtlasBlueprint.cells(AtlasBlueprint.Variant.FULL)) {
                    level.setBlock(b.offset(c.dx(), c.dy(), c.dz()), c.state(), 3);
                }
                level.setBlock(b.below(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                for (int x = 2; x <= 10; x++) {
                    level.setBlock(b.offset(x, 0, -1), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                }
                level.setBlock(b.offset(4, 0, -2), ModBlocks.ANALOG_TERMINAL.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.AnalogTerminalBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
                level.setBlock(b.offset(6, 0, -2), ModBlocks.CRYO_CALCULATOR.get().defaultBlockState(), 3);
                level.setBlock(b.offset(8, 0, -2), ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
                com.golemlogix.blocks.CopperDriveBayBlock.place(level, b.offset(12, 0, -1), net.minecraft.core.Direction.NORTH);
                if (level.getBlockEntity(b.offset(12, 0, -1)) instanceof CopperDriveBayBlockEntity bay) {
                    bay.getContainer().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));
                    bay.getContainer().setItem(1, new ItemStack(ModItems.FLUID_DISK_16K.get()));
                }
                if (level.getBlockEntity(b.offset(8, 0, -2)) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov) {
                    java.util.List<ItemStack> logGrid = new java.util.ArrayList<>();
                    java.util.List<ItemStack> stickGrid = new java.util.ArrayList<>();
                    for (int i = 0; i < 9; i++) {
                        logGrid.add(i == 0 ? new ItemStack(Items.OAK_LOG) : ItemStack.EMPTY);
                        stickGrid.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
                    }
                    prov.getContainer().setItem(0, card(new com.golemlogix.data.PatternData(true, logGrid, java.util.List.of(new ItemStack(Items.OAK_PLANKS, 4)))));
                    prov.getContainer().setItem(1, card(new com.golemlogix.data.PatternData(true, stickGrid, java.util.List.of(new ItemStack(Items.STICK, 4)))));
                }
                refresh(level, b.above(3));
                log.accept("rig built at " + b);
            }
            case "netput" -> {
                // netput x y z <item> <count>: put into the network (next to the block)
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                ItemStack rest = network.insertItem(new ItemStack(item, Integer.parseInt(a[4])), false);
                log.accept("netput " + a[3] + " x" + a[4] + " -> rest " + rest.getCount());
            }
            case "netcheck" -> {
                // netcheck x y z <item> <expected count>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                long actual = network.itemCountOf(com.golemlogix.system.ItemKey.of(new ItemStack(item)));
                log.accept((actual == Long.parseLong(a[4]) ? "OK" : "ERR") + " netcheck " + a[3] + " = " + actual + " (expected " + a[4] + ")");
            }
            case "baycheck" -> {
                // baycheck x y z <slot> <item|empty>
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                if (!(be instanceof CopperDriveBayBlockEntity bay)) {
                    throw new IllegalStateException("no cabinet");
                }
                ItemStack in = bay.getDisks().get(Integer.parseInt(a[3]));
                String actual = in.isEmpty() ? "empty" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(in.getItem()).toString();
                log.accept((actual.equals(a[4]) ? "OK" : "ERR") + " baycheck slot " + a[3] + " = " + actual + " (expected " + a[4] + ")");
            }
            case "netfluidput" -> {
                // netfluidput x y z <fluid> <mB>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                int filled = network.insertFluid(new net.neoforged.neoforge.fluids.FluidStack(fluid, Integer.parseInt(a[4])), false);
                log.accept("netfluidput " + a[3] + " -> " + filled);
            }
            case "carry" -> {
                // carry <item> <count>: an item on the cursor of the open window (synced)
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[0]));
                player.containerMenu.setCarried(new ItemStack(item, Integer.parseInt(a[1])));
                player.containerMenu.broadcastChanges();
            }
            case "netfluid" -> {
                // netfluid x y z <fluid> <expected mB>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                long actual = 0;
                for (var f : network.listFluids()) {
                    if (f.getFluid() == fluid) {
                        actual += f.getAmount();
                    }
                }
                log.accept((actual == Long.parseLong(a[4]) ? "OK" : "ERR") + " netfluid " + a[3] + " = " + actual + " (expected " + a[4] + ")");
            }
            case "buscheck" -> {
                // buscheck x y z <filter slot> <item|empty>
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                if (!(be instanceof com.golemlogix.blockentity.BusBlockEntity bus)) {
                    throw new IllegalStateException("no bus");
                }
                ItemStack in = bus.getFilters().getItem(Integer.parseInt(a[3]));
                String actual = in.isEmpty() ? "empty" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(in.getItem()).toString();
                log.accept((actual.equals(a[4]) ? "OK" : "ERR") + " buscheck slot " + a[3] + " = " + actual + " (expected " + a[4] + ")");
            }
            case "give" -> {
                // give <item> <count> [slot]
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[0]));
                player.getInventory().setItem(a.length > 2 ? Integer.parseInt(a[2]) : 0, new ItemStack(item, Integer.parseInt(a[1])));
            }
            case "fillnet" -> {
                // fillnet x y z: puts various items and fluids into the network (next to the block) for terminal windows
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                Item[] items = {Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND,
                        Items.EMERALD, Items.COPPER_INGOT, Items.REDSTONE,
                        Items.OAK_LOG, Items.COBBLESTONE, Items.STONE,
                        Items.SAND, Items.GLASS, Items.COAL,
                        Items.LAPIS_LAZULI, Items.QUARTZ, Items.AMETHYST_SHARD,
                        Items.ENDER_PEARL, Items.BLAZE_ROD, Items.OBSIDIAN,
                        Items.SNOWBALL, Items.PACKED_ICE, Items.CRAFTING_TABLE,
                        Items.CHEST, Items.BARREL, Items.PURPUR_BLOCK,
                        Items.END_ROD, Items.IRON_BLOCK, Items.COPPER_BLOCK};
                for (int i = 0; i < items.length; i++) {
                    network.insertItem(new ItemStack(items[i], 8 + (i * 37) % 600), false);
                }
                network.insertFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 7500), false);
                network.insertFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 2500), false);
                log.accept("network filled: " + network.listItems().size() + " item types, " + network.listFluids().size() + " fluids");
            }
            case "mode" -> {
                player.setGameMode("survival".equals(a[0]) ? net.minecraft.world.level.GameType.SURVIVAL : net.minecraft.world.level.GameType.CREATIVE);
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }
            case "giveall" -> {
                // giveall <offset>: 36 mod items into the inventory, starting from number <offset>
                int offset = a.length > 0 ? Integer.parseInt(a[0]) : 0;
                player.getInventory().clearContent();
                var entries = new java.util.ArrayList<>(com.golemlogix.init.ModItems.ITEMS.getEntries());
                for (int i = 0; i < 36 && offset + i < entries.size(); i++) {
                    player.getInventory().setItem(i, new ItemStack(entries.get(offset + i).get()));
                }
                log.accept("items total " + entries.size());
            }
            case "refresh" -> refresh(level, pos(a, 0));
            case "stock" -> stock(level, pos(a, 0));
            case "bay" -> {
                // bay x y z facing [stock]: a 2x2 cabinet, the main part at (x, y, z)
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                com.golemlogix.blocks.CopperDriveBayBlock.place(level, at, facing);
                if (a.length > 4) {
                    stock(level, at);
                }
            }
            case "saturator" -> {
                // saturator x y z facing [jar]: all machine blocks around the owner at (x, y, z); jar = a Source jar on the side
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                for (int i = 0; i < com.golemlogix.system.SaturatorStructure.CELLS; i++) {
                    BlockPos p = com.golemlogix.system.SaturatorStructure.cellPos(at, facing, i);
                    BlockState s = com.golemlogix.system.SaturatorStructure.required(i).defaultBlockState();
                    if (i == com.golemlogix.system.SaturatorStructure.CONTROLLER) {
                        s = s.setValue(com.golemlogix.blocks.ManaSaturatorBlock.FACING, facing);
                    }
                    level.setBlock(p, s, 3);
                }
                if (a.length > 4 && a[4].equals("jar")) {
                    BlockPos side = com.golemlogix.system.SaturatorStructure.cellPos(at, facing, com.golemlogix.system.SaturatorStructure.index(0, 0, 0))
                            .relative(com.golemlogix.system.SaturatorStructure.right(facing).getOpposite());
                    level.setBlock(side, ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                }
                log.accept("saturator built at " + at + " facing " + facing);
            }
            case "telegraph" -> {
                // telegraph x y z facing: a whole Cryo-Source Telegraph, the main cell at (x, y, z)
                BlockPos at = pos(a, 0);
                com.golemlogix.blocks.TelegraphBlock.place(level, at, net.minecraft.core.Direction.byName(a[3]));
                log.accept("telegraph built at " + at);
            }
            case "telegraphlink" -> {
                // telegraphlink ax ay az bx by bz [range]: a card written at telegraph A goes into B's Memory; range 1/2 = a range card in A
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.TelegraphBlockEntity ta)
                        || !(level.getBlockEntity(pos(a, 3)) instanceof com.golemlogix.blockentity.TelegraphBlockEntity tb)) {
                    throw new IllegalStateException("no telegraph");
                }
                ta.slots().setItem(com.golemlogix.blockentity.TelegraphBlockEntity.SLOT_WRITE, new ItemStack(ModItems.AETHERIAL_LINKAGE.get()));
                ItemStack card = ta.slots().removeItem(com.golemlogix.blockentity.TelegraphBlockEntity.SLOT_WRITE, 1);
                tb.slots().setItem(com.golemlogix.blockentity.TelegraphBlockEntity.SLOT_MEMORY, card);
                if (a.length > 6) {
                    ta.slots().setItem(com.golemlogix.blockentity.TelegraphBlockEntity.SLOT_RANGE,
                            new ItemStack(a[6].equals("2") ? ModItems.VOID_GLASS_PRISM.get() : ModItems.AETHER_RESONANCE_CORE.get()));
                }
                log.accept("telegraph link " + com.golemlogix.system.TelegraphLinks.status(tb));
            }
            case "mainframe" -> {
                // mainframe x y z facing [calculators] [coprocessors]: the cabinet, glass, casings, atlants; contents inside
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                level.setBlock(at, ModBlocks.CRYO_MAINFRAME.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoMainframeBlock.FACING, facing), 3);
                // in cell order: for atlants the lower half is placed before the upper one
                for (int i = 0; i < com.golemlogix.system.MainframeStructure.CELLS.length; i++) {
                    level.setBlock(com.golemlogix.system.MainframeStructure.cellPos(at, facing, i),
                            com.golemlogix.system.MainframeStructure.originalState(i, facing), 3);
                }
                com.golemlogix.system.MainframeStructure.form(level, at, facing);
                if (level.getBlockEntity(at) instanceof com.golemlogix.blockentity.CryoMainframeBlockEntity mf) {
                    int calcs = a.length > 4 ? Integer.parseInt(a[4]) : 0, cops = a.length > 5 ? Integer.parseInt(a[5]) : 0;
                    for (int i = 0; i < calcs; i++) {
                        mf.getCalculators().setItem(i, new ItemStack(ModBlocks.CRYO_CALCULATOR.get()));
                    }
                    for (int i = 0; i < cops; i++) {
                        mf.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                    }
                    mf.setChanged();
                }
                log.accept("mainframe built at " + at + " facing " + facing);
            }
            case "bayopen" -> {
                // bayopen x y z 1|0: open or close the drive cabinet door, as if the window were open
                BlockState bs = level.getBlockState(pos(a, 0));
                CopperDriveBayBlockEntity bay = bs.getBlock() instanceof com.golemlogix.blocks.CopperDriveBayBlock
                        ? com.golemlogix.blocks.CopperDriveBayBlock.entityOf(level, pos(a, 0), bs) : null;
                if (bay == null) {
                    throw new IllegalStateException("no drive bay at " + pos(a, 0));
                }
                if (a[3].equals("1")) {
                    bay.getContainer().startOpen(player);
                } else {
                    bay.getContainer().stopOpen(player);
                }
                log.accept("bay at " + bay.getBlockPos() + " viewers " + bay.viewers());
            }
            case "catalog" -> {
                // catalog x y z facing [cards] [providers]: shelves, copper, statues (the right one oxidized); cards with crafting recipes inside
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                level.setBlock(at, ModBlocks.CARD_CATALOG.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CardCatalogBlock.FACING, facing), 3);
                for (int i = 0; i < com.golemlogix.system.CatalogStructure.CELLS.length; i++) {
                    BlockState s = com.golemlogix.system.CatalogStructure.fallback(i).defaultBlockState();
                    if (i == 14) {
                        s = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                                net.minecraft.resources.ResourceLocation.withDefaultNamespace("oxidized_copper_golem_statue")).defaultBlockState();
                    } else if (i == 13) {
                        s = net.minecraft.world.level.block.Blocks.OXIDIZED_COPPER.defaultBlockState();
                    }
                    if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
                        s = s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                    }
                    level.setBlock(com.golemlogix.system.CatalogStructure.cellPos(at, facing, i), s, 3);
                }
                com.golemlogix.system.CatalogStructure.form(level, at, facing);
                if (level.getBlockEntity(at) instanceof com.golemlogix.blockentity.CardCatalogBlockEntity cat) {
                    int cards = a.length > 4 ? Integer.parseInt(a[4]) : 0, provs = a.length > 5 ? Integer.parseInt(a[5]) : 2;
                    cat.getProviders().setItem(0, new ItemStack(ModBlocks.PATTERN_PROVIDER.get(), provs));
                    Item[][] recipes = {
                            {Items.OAK_LOG, null, null, null, null, null, null, null, null},                                                  // oak_planks
                            {Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null},                                   // stick
                            {Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS,
                                    Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS},                                                    // chest
                            {Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null},           // crafting_table
                            {Items.COAL, null, null, Items.STICK, null, null, null, null, null},                                              // torch
                            {Items.STICK, null, Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.STICK, null, Items.STICK},          // ladder
                            {Items.OAK_PLANKS, null, Items.OAK_PLANKS, null, Items.OAK_PLANKS, null, null, null, null},                       // bowl
                            {Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null},                       // oak_slab
                            {Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null,
                                    Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS},                                                    // oak_stairs
                            {Items.OAK_PLANKS, Items.STICK, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.STICK, Items.OAK_PLANKS,
                                    null, null, null},                                                                                        // oak_fence
                            {Items.OAK_PLANKS, Items.OAK_SLAB, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS,
                                    Items.OAK_PLANKS, Items.OAK_SLAB, Items.OAK_PLANKS},                                                      // barrel
                            {Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                                    Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT},                                                    // iron_block
                            {Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT,
                                    Items.GOLD_INGOT, Items.GOLD_INGOT, Items.GOLD_INGOT},                                                    // gold_block
                            {Items.IRON_INGOT, null, Items.IRON_INGOT, Items.IRON_INGOT, Items.CHEST, Items.IRON_INGOT,
                                    null, Items.IRON_INGOT, null}                                                                             // hopper
                    };
                    for (int i = 0; i < Math.min(cards, cat.capacity()); i++) {
                        Item[] r = recipes[i % recipes.length];
                        java.util.List<ItemStack> grid = new java.util.ArrayList<>(9);
                        for (int k = 0; k < 9; k++) {
                            grid.add(r[k] != null ? new ItemStack(r[k]) : ItemStack.EMPTY);
                        }
                        java.util.List<ItemStack> out = com.golemlogix.crafting.CraftingJob.craftResult(level, grid);
                        if (out == null || out.isEmpty()) {
                            throw new IllegalStateException("catalog recipe " + (i % recipes.length) + " has no crafting result");
                        }
                        cat.getCards().setItem(i, card(new com.golemlogix.data.PatternData(true, grid, out)));
                    }
                    cat.syncNow();
                }
                log.accept("catalog built at " + at + " facing " + facing);
            }
            case "catalogopen" -> {
                // catalogopen x y z 1|0: slide the drawers out or in, as if the window were open
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.CardCatalogBlockEntity cat) {
                    if (a[3].equals("1")) {
                        cat.startOpen();
                    } else {
                        cat.stopOpen();
                    }
                }
            }
            case "concentratoropen" -> {
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.SchematicConcentratorBlockEntity c) {
                    if (a[3].equals("1")) {
                        c.startOpen();
                    } else {
                        c.stopOpen();
                    }
                }
            }
            case "provfill" -> {
                // provfill x y z smelt|craft|mix: punch cards into a provider (ore smelting, crafting table ones, or Create mixing:
                // a block + 250 mB of Liquid Cryo-Source -> a torn mind)
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov && a[3].equals("wood")) {
                    // wood: a log into planks, planks into sticks (a long real order for the calculator's crews)
                    java.util.List<ItemStack> logGrid = new java.util.ArrayList<>();
                    java.util.List<ItemStack> stickGrid = new java.util.ArrayList<>();
                    for (int i = 0; i < 9; i++) {
                        logGrid.add(i == 0 ? new ItemStack(Items.OAK_LOG) : ItemStack.EMPTY);
                        stickGrid.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
                    }
                    prov.getContainer().setItem(0, card(new com.golemlogix.data.PatternData(true, logGrid, java.util.List.of(new ItemStack(Items.OAK_PLANKS, 4)))));
                    prov.getContainer().setItem(1, card(new com.golemlogix.data.PatternData(true, stickGrid, java.util.List.of(new ItemStack(Items.STICK, 4)))));
                } else if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov && a[3].equals("mix")) {
                    Item[][] mix = {{Items.COPPER_BLOCK, com.golemlogix.init.ModItems.TORN_COPPER_MIND.get()},
                            {Items.IRON_BLOCK, com.golemlogix.init.ModItems.TORN_IRON_MIND.get()},
                            {Items.PACKED_ICE, com.golemlogix.init.ModItems.TORN_SNOW_MIND.get()}};
                    for (int i = 0; i < mix.length; i++) {
                        prov.getContainer().setItem(i, card(new com.golemlogix.data.PatternData(false,
                                java.util.List.of(new ItemStack(mix[i][0]), com.golemlogix.items.FluidGhostItem.of(com.golemlogix.system.CryoSource.stack(250))),
                                java.util.List.of(new ItemStack(mix[i][1])))));
                    }
                } else if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov) {
                    Item[][] smelt = {{Items.IRON_ORE, Items.IRON_INGOT}, {Items.GOLD_ORE, Items.GOLD_INGOT}, {Items.COPPER_ORE, Items.COPPER_INGOT},
                            {Items.SAND, Items.GLASS}, {Items.COBBLESTONE, Items.STONE}};
                    Item[] craft = {Items.CHEST, Items.TORCH, Items.LADDER, Items.BOWL};
                    boolean isSmelt = a[3].equals("smelt");
                    int n = isSmelt ? smelt.length : craft.length;
                    for (int i = 0; i < n; i++) {
                        com.golemlogix.data.PatternData d;
                        if (isSmelt) {
                            d = new com.golemlogix.data.PatternData(false, java.util.List.of(new ItemStack(smelt[i][0])), java.util.List.of(new ItemStack(smelt[i][1])));
                        } else {
                            java.util.List<ItemStack> grid = new java.util.ArrayList<>();
                            for (int k = 0; k < 9; k++) {
                                grid.add(k < 2 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
                            }
                            d = new com.golemlogix.data.PatternData(true, grid, java.util.List.of(new ItemStack(craft[i])));
                        }
                        prov.getContainer().setItem(i, card(d));
                    }
                }
            }
            case "anvilput" -> {
                // anvilput x y z <item>: put a blank on the anvil of an unassembled saturator
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.ManaSaturatorBlockEntity sat) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                    sat.placeOnAnvil(new ItemStack(item));
                }
            }
            case "anvilstrike" -> {
                // anvilstrike x y z: one strike of forging by hand (as a Forge Hammer left-click)
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.ManaSaturatorBlockEntity sat) {
                    ItemStack hammer = new ItemStack(com.golemlogix.init.ModItems.FORGE_HAMMER.get());
                    com.golemlogix.items.ForgeHammerItem.setCharge(hammer, com.golemlogix.items.ForgeHammerItem.MAX_CHARGE);
                    log.accept("strike -> " + sat.strike(level, pos(a, 0), player, hammer) + " hits " + sat.manualHits());
                }
            }
            case "mainframeopen" -> {
                // mainframeopen x y z 1|0: open or close the doors, as if the window were open
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.CryoMainframeBlockEntity mf) {
                    if (a[3].equals("1")) {
                        mf.startOpen();
                    } else {
                        mf.stopOpen();
                    }
                }
            }
            case "mainframework" -> {
                // mainframework x y z 1|0 [item1] [item2]: turn the cabinet's visual work on or off
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.CryoMainframeBlockEntity mf) {
                    mf.setVisualWorkForDev(a[3].equals("1"), a.length > 4 ? a[4] : null, a.length > 5 ? a[5] : null);
                }
            }
            case "calcwork" -> {
                // calcwork x y z 1|0 [item]: turn the calculator's visual work on or off
                if (level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.CryoCalculatorBlockEntity calc) {
                    calc.setVisualWorkForDev(a[3].equals("1"), a.length > 4 ? a[4] : null);
                }
            }
            case "saturatorput" -> {
                // saturatorput x y z <item>: put an item on the anvil (as a right-click with the item)
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                if (!(be instanceof com.golemlogix.blockentity.ManaSaturatorBlockEntity sat)) {
                    throw new IllegalStateException("no saturator");
                }
                // a blank goes to the left deck (the golems will carry it), minecraft:air clears the anvil and the decks
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                ItemStack stack = new ItemStack(item, a.length > 4 ? Integer.parseInt(a[4]) : 1);
                if (stack.isEmpty()) {
                    sat.setHeldItem(ItemStack.EMPTY);
                    sat.takeFromDecks();
                    sat.takeFromDecks();
                } else if (com.golemlogix.blockentity.ManaSaturatorBlockEntity.isInput(level, stack)) {
                    sat.addToDeck(stack.copyWithCount(Math.min(stack.getCount(), sat.roomInDeck(stack))));
                } else {
                    sat.setHeldItem(stack);
                }
            }
            case "saturatorheld" -> {
                // saturatorheld x y z <item> <count>: what lies on the anvil and how much Source is in the columns
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                if (!(be instanceof com.golemlogix.blockentity.ManaSaturatorBlockEntity sat)) {
                    throw new IllegalStateException("no saturator");
                }
                ItemStack held = sat.getHeldItem();
                String actual = held.isEmpty() ? "empty" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()) + " x" + held.getCount();
                String expected = a[3] + (a.length > 4 ? " x" + a[4] : "");
                log.accept((actual.equals(expected) ? "OK" : "ERR") + " saturatorheld = " + actual + " (expected " + expected + "), source " + sat.getSource());
            }
            case "saturatorcheck" -> {
                // saturatorcheck x y z formed|unformed
                BlockState s = level.getBlockState(pos(a, 0));
                String actual = s.getBlock() instanceof com.golemlogix.blocks.ManaSaturatorBlock
                        ? (s.getValue(com.golemlogix.blocks.ManaSaturatorBlock.FORMED) ? "formed" : "unformed") : "missing";
                log.accept((actual.equals(a[3]) ? "OK" : "ERR") + " saturatorcheck = " + actual + " (expected " + a[3] + ")");
            }
            case "plug" -> {
                BlockPos p = pos(a, 0);
                net.minecraft.core.Direction side = net.minecraft.core.Direction.byName(a[3]);
                if (level.getBlockEntity(p) instanceof com.golemlogix.blockentity.PipeBlockEntity be) {
                    be.setPlugged(side, true);
                    if (level.getBlockState(p).getBlock() instanceof com.golemlogix.blocks.SnowPipeBlock pipe) {
                        level.setBlock(p, pipe.relink(level.getBlockState(p), level, p), 3);
                    }
                    log.accept("plugged " + p + " " + side);
                }
            }
            case "tower" -> {
                // tower x y z [full]: the starter tower (or the whole array) without a Source source; the core at (x, y+3, z) / (x, y+3, z) for the array
                BlockPos base = pos(a, 0);
                var variant = a.length > 3 && a[3].equals("full") ? AtlasBlueprint.Variant.FULL : AtlasBlueprint.Variant.TOWER;
                for (AtlasBlueprint.Cell c : AtlasBlueprint.cells(variant)) {
                    level.setBlock(base.offset(c.dx(), c.dy(), c.dz()), c.state(), 3);
                }
                log.accept(variant + " built at " + base);
            }
            case "corecheck" -> {
                // corecheck x y z on|off: whether the core is powered
                BlockPos at = pos(a, 0);
                refresh(level, at);
                String actual = level.getBlockEntity(at) instanceof AtlasCoreBlockEntity c ? (c.isPowered() ? "on" : "off") : "missing";
                String extra = level.getBlockEntity(at) instanceof AtlasCoreBlockEntity c
                        ? " channels " + c.getChannelsUsed() + "/" + c.getChannelCapacity() + " source/s " + c.getSourcePerSecond() + (c.isInfiniteSource() ? " (infinite)" : "")
                        : "";
                log.accept((actual.equals(a[3]) ? "OK" : "ERR") + " corecheck = " + actual + " (expected " + a[3] + ")" + extra);
            }
            case "sourcecheck" -> {
                // sourcecheck x y z <gt|lt|eq> <n>: how much Source the provider (an Ars Nouveau jar and the like) at the point gives
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                var s = be == null ? null : com.golemlogix.system.SourceHelper.asSupplier(be);
                long actual = s == null ? -1 : s.available();
                long n = Long.parseLong(a[4]);
                boolean ok = switch (a[3]) {
                    case "gt" -> actual > n;
                    case "lt" -> actual >= 0 && actual < n;
                    default -> actual == n;
                };
                log.accept((ok ? "OK" : "ERR") + " sourcecheck " + (be == null ? "no block entity" : be.getType().builtInRegistryHolder().key().location())
                        + " = " + actual + " (expected " + a[3] + " " + n + ")");
            }
            case "itemnear" -> {
                // itemnear x y z r <item> <expected count>: dropped items near the point
                BlockPos at = pos(a, 0);
                double r = Double.parseDouble(a[3]);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[4]));
                int n = 0;
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(r))) {
                    if (e.getItem().is(item)) {
                        n += e.getItem().getCount();
                    }
                }
                log.accept((n == Integer.parseInt(a[5]) ? "OK" : "ERR") + " itemnear " + a[4] + " = " + n + " (expected " + a[5] + ")");
            }
            case "mobcheck" -> {
                // mobcheck x y z r <entity> <expected count> [hp]: living mobs nearby (and their health)
                BlockPos at = pos(a, 0);
                double r = Double.parseDouble(a[3]);
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse(a[4]));
                var list = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at).inflate(r), e -> e.getType() == type && e.isAlive());
                StringBuilder hp = new StringBuilder();
                for (var e : list) {
                    hp.append(' ').append(String.format(java.util.Locale.ROOT, "%.1f/%.1f", e.getHealth(), e.getMaxHealth()));
                }
                log.accept((list.size() == Integer.parseInt(a[5]) ? "OK" : "ERR") + " mobcheck " + a[4] + " = " + list.size() + " (expected " + a[5] + ")" + hp);
            }
            case "coolers" -> {
                // coolers x y z n: Cooling Co-Processors on the first n roof grilles of the Saturator (owner at x y z)
                BlockPos at = pos(a, 0);
                var facing = level.getBlockState(at).getValue(com.golemlogix.blocks.ManaSaturatorBlock.FACING);
                int n = Integer.parseInt(a[3]);
                int[] vents = com.golemlogix.system.SaturatorStructure.VENTS;
                for (int i = 0; i < vents.length; i++) {
                    BlockPos p = com.golemlogix.system.SaturatorStructure.cellPos(at, facing, vents[i]);
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof com.golemlogix.blocks.SaturatorPartBlock) {
                        level.setBlock(p, s.setValue(com.golemlogix.blocks.SaturatorPartBlock.COOLER, i < n), 3);
                    }
                }
                log.accept("coolers on the roof: " + n);
            }
            case "craft" -> {
                // craft x y z <item> <count>: an autocraft order on behalf of the player (a notification comes when it is ready)
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                java.util.Map<com.golemlogix.system.ItemKey, Long> targets = new java.util.LinkedHashMap<>();
                targets.put(com.golemlogix.system.ItemKey.of(new ItemStack(item)), Long.parseLong(a[4]));
                var r = network.startCrafting(targets, player.getUUID(), null);
                log.accept((r.type() == com.golemlogix.system.GolemNetwork.StartType.STARTED ? "OK" : "ERR") + " craft " + a[3] + " x" + a[4] + " -> " + r.type());
            }
            case "netfluidcheck" -> {
                // netfluidcheck x y z <fluid> <minimum mB>: how much fluid is in the network
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                var network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                int n = network.extractFluid(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1), Integer.MAX_VALUE, true).getAmount();
                log.accept((n >= Integer.parseInt(a[4]) ? "OK" : "ERR") + " netfluidcheck " + a[3] + " = " + n + " (at least " + a[4] + ")");
            }
            case "nbt" -> {
                // nbt x y z: block entity data (for setting up other mods' blocks in scenarios)
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                log.accept("nbt " + (be == null ? "none" : be.saveWithoutMetadata(level.registryAccess()).toString()));
            }
            case "fillfluid" -> {
                // fillfluid x y z <fluid> <mB>: pour fluid into a block (another mod's tank) through its fluid handler
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos(a, 0),
                        net.minecraft.core.Direction.UP);
                int n = h == null ? -1 : h.fill(new net.neoforged.neoforge.fluids.FluidStack(fluid, Integer.parseInt(a[4])),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                log.accept("fillfluid " + a[3] + " -> " + n);
            }
            case "insertitem" -> {
                // insertitem x y z <item> <count>: put items into a block (another mod's machine) through its item handler
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos(a, 0),
                        net.minecraft.core.Direction.UP);
                ItemStack rest = h == null ? new ItemStack(item, Integer.parseInt(a[4]))
                        : net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(h, new ItemStack(item, Integer.parseInt(a[4])), false);
                log.accept("insertitem " + a[3] + " rest " + rest.getCount());
            }
            case "busfilter" -> {
                // busfilter x y z <slot> <item | fluid:<fluid id>> [mB]: a bus filter slot (a fluid becomes a fluid ghost)
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.BusBlockEntity bus)) {
                    throw new IllegalStateException("no bus at " + pos(a, 0));
                }
                ItemStack ghost;
                if (a[4].startsWith("fluid:")) {
                    var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[4].substring(6)));
                    ghost = com.golemlogix.items.FluidGhostItem.of(new net.neoforged.neoforge.fluids.FluidStack(fluid, a.length > 5 ? Integer.parseInt(a[5]) : 250));
                } else {
                    ghost = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[4])));
                }
                bus.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                log.accept("busfilter slot " + a[3] + " = " + a[4]);
            }
            case "fluidcheck" -> {
                // fluidcheck x y z <fluid> <minimum mB>: how much of this fluid is in the block (in all its tanks)
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos(a, 0), null);
                int total = 0;
                for (int t = 0; h != null && t < h.getTanks(); t++) {
                    if (h.getFluidInTank(t).is(fluid)) {
                        total += h.getFluidInTank(t).getAmount();
                    }
                }
                log.accept((total >= Integer.parseInt(a[4]) ? "OK" : "ERR") + " fluidcheck " + a[3] + " = " + total + " (at least " + a[4] + ")");
            }
            case "iface" -> {
                // iface x y z <slot> <item> <how many to keep>: Interface stock setting
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.InterfaceBlockEntity be)) {
                    throw new IllegalStateException("no interface at " + pos(a, 0));
                }
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[4]));
                be.getConfig().setItem(Integer.parseInt(a[3]), new ItemStack(item, Integer.parseInt(a[5])));
                log.accept("iface slot " + a[3] + " keeps " + a[5] + " " + a[4]);
            }
            case "ifacecheck" -> {
                // ifacecheck x y z <slot> <expected stock count>
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.InterfaceBlockEntity be)) {
                    throw new IllegalStateException("no interface at " + pos(a, 0));
                }
                int actual = be.getStock().getItem(Integer.parseInt(a[3])).getCount();
                log.accept((actual == Integer.parseInt(a[4]) ? "OK" : "ERR") + " ifacecheck slot " + a[3] + " = " + actual + " (expected " + a[4] + ")");
            }
            case "upgrades" -> {
                // upgrades x y z <item>...: upgrades into the machine slots (bus, periscope, provider, calculator) in order
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                com.golemlogix.upgrade.UpgradeContainer c;
                if (be instanceof com.golemlogix.blockentity.BusBlockEntity b) {
                    c = b.getUpgrades();
                } else if (be instanceof com.golemlogix.blockentity.PeriscopeBlockEntity p) {
                    c = p.getUpgrades();
                } else if (be instanceof com.golemlogix.blockentity.PatternProviderBlockEntity p) {
                    c = p.getUpgrades();
                } else if (be instanceof com.golemlogix.blockentity.CryoCalculatorBlockEntity p) {
                    c = p.getUpgrades();
                } else if (be instanceof com.golemlogix.blockentity.InterfaceBlockEntity p) {
                    c = p.getUpgrades();
                } else if (be instanceof com.golemlogix.blockentity.DistillationTowerBlockEntity p) {
                    c = p.getUpgrades();
                } else {
                    throw new IllegalStateException("no machine with upgrades at " + pos(a, 0));
                }
                for (int i = 3; i < a.length && i - 3 < c.getContainerSize(); i++) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[i]));
                    c.setItem(i - 3, new ItemStack(item));
                }
                log.accept("upgrades set: " + (a.length - 3));
            }
            case "light" -> {
                // light x y z <n>: light from blocks at the point and the block's own emission there (pipes glow but give no light)
                BlockPos at = pos(a, 0);
                int actual = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at);
                log.accept((actual == Integer.parseInt(a[3]) ? "OK" : "ERR") + " light at " + at.toShortString() + " = " + actual
                        + " (expected " + a[3] + "), block emits " + level.getBlockState(at).getLightEmission(level, at));
            }
            case "chrono" -> {
                // chrono x y z [charge]: a Chronometer bound to the core at x y z, into the hand
                ItemStack c = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
                c.set(com.golemlogix.init.ModDataComponents.BOUND_CORE.get(), net.minecraft.core.GlobalPos.of(level.dimension(), pos(a, 0)));
                if (a.length > 3) {
                    com.golemlogix.items.PortableChronometerItem.setCharge(c, Integer.parseInt(a[3]));
                }
                player.getInventory().setItem(player.getInventory().selected, c);
            }
            case "encoderfill" -> {
                // encoderfill x y z mode(0 crafting, 1 processing, 2 stonecutting, 3 smithing) fuzzy(0|1) item[*n][#tag] ...
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                if (!(be instanceof com.golemlogix.blockentity.PatternEncoderBlockEntity enc)) {
                    throw new IllegalStateException("no encoder at " + pos(a, 0));
                }
                int mode = Integer.parseInt(a[3]);
                int fuzzy = Integer.parseInt(a[4]);
                for (int i = 0; i < 12; i++) {
                    enc.getItems().setItem(i, ItemStack.EMPTY);
                }
                enc.data().set(0, mode);
                enc.data().set(1, fuzzy);
                java.util.List<ItemStack> ins = new java.util.ArrayList<>();
                java.util.List<ItemStack> outs = new java.util.ArrayList<>();
                for (int i = 5; i < a.length && i - 5 < 12; i++) {
                    ItemStack s = ghostSpec(a[i]);
                    enc.getItems().setItem(i - 5, s);
                    if (i - 5 < 9) {
                        ins.add(s);
                    } else if (!s.isEmpty()) {
                        outs.add(s);
                    }
                }
                enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_IN,
                        new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 16));
                if (!outs.isEmpty()) {
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_OUT,
                            card(new com.golemlogix.data.PatternData(com.golemlogix.data.PatternData.Mode.byOrdinal(mode), ins, outs)));
                } else {
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_OUT, ItemStack.EMPTY);
                }
            }
            case "filterset" -> {
                // filterset x y z slot item[*n][#tag] : a bus filter or an interface config slot
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                ItemStack ghost = ghostSpec(a[4]);
                if (be instanceof com.golemlogix.blockentity.BusBlockEntity bus) {
                    bus.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                } else if (be instanceof com.golemlogix.blockentity.InterfaceBlockEntity itf) {
                    itf.getConfig().setItem(Integer.parseInt(a[3]), ghost);
                } else {
                    throw new IllegalStateException("no bus or interface at " + pos(a, 0));
                }
            }
            case "upgradeset" -> {
                // upgradeset x y z slot item : an upgrade into a bus or an interface
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                ItemStack up = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(a[4])));
                if (be instanceof com.golemlogix.blockentity.BusBlockEntity bus) {
                    bus.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else if (be instanceof com.golemlogix.blockentity.InterfaceBlockEntity itf) {
                    itf.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else {
                    throw new IllegalStateException("no bus or interface at " + pos(a, 0));
                }
            }
            case "wearchrono" -> {
                // wearchrono: the Chronometer in the hand goes into the Curios Chronometer slot (Curios only)
                ItemStack c = player.getInventory().getSelected().copy();
                if (!com.golemlogix.items.Chronometers.CURIOS || !com.golemlogix.items.Chronometers.is(c)
                        || !com.golemlogix.integration.curios.CuriosCompat.wear(player, c)) {
                    throw new IllegalStateException("no Curios Chronometer slot or no Chronometer in the hand");
                }
                player.getInventory().setItem(player.getInventory().selected, ItemStack.EMPTY);
                log.accept("chronometer worn in the Curios slot");
            }
            case "flat" -> {
                // platform: dark floor and a backdrop wall
                BlockPos from = pos(a, 0), to = pos(a, 3);
                for (BlockPos p : BlockPos.betweenClosed(from, to)) {
                    level.setBlock(p, p.getY() == from.getY() ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
            }
            case "biome" -> {
                // biome <id> [x z]: the nearest such biome (scouting a generated world)
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                        net.minecraft.resources.ResourceLocation.parse(a[0]));
                BlockPos from = a.length > 2 ? new BlockPos(Integer.parseInt(a[1]), 64, Integer.parseInt(a[2])) : player.blockPosition();
                var found = level.findClosestBiome3d(h -> h.is(key), from, 6400, 32, 64);
                log.accept(found == null ? "biome " + a[0] + ": none" : "biome " + a[0] + " at " + found.getFirst().toShortString());
            }
            case "createbelt" -> {
                // createbelt x1 y1 z1 x2 y2 z2: a Create belt between two shafts, as the belt connector makes it (by reflection: Create
                // is only in the -Pcreate dev runs)
                try {
                    Class<?> c = Class.forName("com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem");
                    boolean ok = (boolean) c.getMethod("canConnect", net.minecraft.world.level.Level.class, BlockPos.class, BlockPos.class)
                            .invoke(null, level, pos(a, 0), pos(a, 3));
                    if (ok) {
                        c.getMethod("createBelts", net.minecraft.world.level.Level.class, BlockPos.class, BlockPos.class)
                                .invoke(null, level, pos(a, 0), pos(a, 3));
                    }
                    log.accept("createbelt " + (ok ? "made" : "cannot connect"));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("no Create belts", e);
                }
            }
            case "mapcsv" -> {
                // mapcsv x0 z0 w h step: heights, top blocks and biomes of an area into map_x0_z0.csv (scouting)
                int x0 = Integer.parseInt(a[0]), z0 = Integer.parseInt(a[1]), w = Integer.parseInt(a[2]), h = Integer.parseInt(a[3]);
                int step = Integer.parseInt(a[4]);
                StringBuilder sb = new StringBuilder("x,z,y,block,biome\n");
                for (int z = z0; z < z0 + h; z += step) {
                    for (int x = x0; x < x0 + w; x += step) {
                        var chunk = level.getChunk(x >> 4, z >> 4);
                        int y = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                        BlockPos top = new BlockPos(x, y, z);
                        sb.append(x).append(',').append(z).append(',').append(y).append(',')
                                .append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(top).getBlock()).getPath())
                                .append(',').append(level.getBiome(top).unwrapKey().map(k -> k.location().getPath()).orElse("?")).append('\n');
                    }
                }
                java.nio.file.Path out = level.getServer().getServerDirectory().resolve("map_" + x0 + "_" + z0 + ".csv");
                try {
                    java.nio.file.Files.writeString(out, sb);
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
                log.accept("map written: " + out.toAbsolutePath());
            }
            case "qolwave2" -> {
                // qolwave2: Deepslate workshop with powered Atlas Core, Copper Reel Cabinet, Eternal Frost Resonator,
                // Stamping Gateway + Blast Furnace, Glow Item Frame showcase wall for Diamond-Dusted Punch Card (1B)
                // and Aetherial Aspirator (3B), plus configured hotbar items for Wave 2 parity screenshots.
                int ox = 80, oy = -60, oz = 40;
                for (int x = ox - 10; x <= ox + 10; x++) {
                    for (int z = oz - 10; z <= oz + 10; z++) {
                        boolean border = ((x + z) & 1) == 0;
                        level.setBlock(new BlockPos(x, oy - 1, z),
                                (border ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE).defaultBlockState(), 3);
                        for (int y = oy; y <= oy + 8; y++) {
                            level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
                // Back workshop wall at z = oz - 5 (North of player at (ox, oy, oz))
                for (int x = ox - 9; x <= ox + 9; x++) {
                    for (int y = oy; y <= oy + 6; y++) {
                        boolean trim = (y == oy || y == oy + 6 || x == ox - 9 || x == ox + 9 || x == ox - 3 || x == ox + 3);
                        level.setBlock(new BlockPos(x, y, oz - 5),
                                (trim ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS).defaultBlockState(), 3);
                    }
                }
                // Warm workshop lighting along back wall + floor accent lamps
                for (int lx : new int[]{ox - 6, ox - 3, ox + 3, ox + 6}) {
                    level.setBlock(new BlockPos(lx, oy + 4, oz - 4), Blocks.LANTERN.defaultBlockState(), 3);
                    level.setBlock(new BlockPos(lx, oy + 5, oz - 4), Blocks.DARK_OAK_FENCE.defaultBlockState(), 3);
                }
                level.setBlock(new BlockPos(ox - 5, oy - 1, oz + 2), Blocks.SHROOMLIGHT.defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox + 5, oy - 1, oz + 2), Blocks.SHROOMLIGHT.defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox, oy - 1, oz + 3), Blocks.SHROOMLIGHT.defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox, oy - 1, oz - 2), Blocks.SHROOMLIGHT.defaultBlockState(), 3);

                // Powered Atlas Core Tower at (ox - 4, oy, oz - 3)
                BlockPos bushing = new BlockPos(ox - 4, oy, oz - 3);
                level.setBlock(bushing, ModBlocks.CABLE_BUSHING.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(1), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(2), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                BlockPos corePos = bushing.above(3);
                level.setBlock(corePos, ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
                level.setBlock(corePos.west(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                level.setBlock(bushing.east(), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(bushing.east(2), ModBlocks.ETERNAL_FROST_RESONATOR.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);

                // Copper Reel Cabinet (2x2) at (ox + 3, oy, oz - 3) piped cleanly under seamless floor (oy - 2)
                for (int x = ox - 4; x <= ox + 6; x++) {
                    level.setBlock(new BlockPos(x, oy - 2, oz - 3), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                }
                level.setBlock(new BlockPos(ox - 4, oy - 1, oz - 3), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox + 3, oy - 1, oz - 3), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox + 6, oy - 1, oz - 3), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                BlockPos bayPos = new BlockPos(ox + 3, oy, oz - 3);
                com.golemlogix.blocks.CopperDriveBayBlock.place(level, bayPos, net.minecraft.core.Direction.SOUTH);
                stock(level, bayPos);
                if (level.getBlockEntity(bayPos) instanceof CopperDriveBayBlockEntity bay) {
                    ItemStack d = bay.getContainer().getItem(5); // 256K item disk
                    if (com.golemlogix.system.DiskStorage.isItemDisk(d)) {
                        for (ItemStack s : List.of(
                                new ItemStack(Items.RAW_IRON, 512),
                                new ItemStack(Items.RAW_GOLD, 256),
                                new ItemStack(Items.RAW_COPPER, 1024),
                                new ItemStack(Items.IRON_INGOT, 384),
                                new ItemStack(Items.GOLD_INGOT, 192),
                                new ItemStack(Items.COPPER_INGOT, 768),
                                new ItemStack(Items.DIAMOND, 128),
                                new ItemStack(Items.EMERALD, 96),
                                new ItemStack(Items.COAL, 640),
                                new ItemStack(Items.REDSTONE, 512),
                                new ItemStack(Items.LAPIS_LAZULI, 320),
                                new ItemStack(Items.AMETHYST_SHARD, 256),
                                new ItemStack(Items.COBBLED_DEEPSLATE, 2048),
                                new ItemStack(Items.OAK_LOG, 256),
                                new ItemStack(ModItems.FLATTENED_COPPER_MATRIX.get(), 64),
                                new ItemStack(ModItems.FLATTENED_CRYO_SUBSTRATE.get(), 64),
                                new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 48),
                                new ItemStack(ModItems.DIAMOND_PUNCH_CARD.get(), 16))) {
                            com.golemlogix.system.DiskStorage.insertItem(d, s, false);
                        }
                    }
                    bay.setChanged();
                }

                // Stamping Gateway + Blast Furnace at (ox + 6, oy, oz - 3)
                BlockPos provPos = new BlockPos(ox + 6, oy, oz - 3);
                level.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox + 7, oy, oz - 3), Blocks.BLAST_FURNACE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);

                refresh(level, corePos);

                // Item showcase alcove at z = oz - 5 with 2 side-by-side Glow Item Frames at (ox - 1, oy + 1) and (ox, oy + 1)
                for (var frame : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,
                        new net.minecraft.world.phys.AABB(ox - 10, oy - 1, oz - 10, ox + 10, oy + 8, oz + 10))) {
                    frame.discard();
                }
                for (int sx = ox - 2; sx <= ox + 1; sx++) {
                    for (int sy = oy; sy <= oy + 3; sy++) {
                        boolean frameEdge = (sx == ox - 2 || sx == ox + 1 || sy == oy || sy == oy + 3);
                        level.setBlock(new BlockPos(sx, sy, oz - 5),
                                (frameEdge ? Blocks.CHISELED_COPPER : Blocks.POLISHED_DEEPSLATE).defaultBlockState(), 3);
                    }
                }
                level.setBlock(new BlockPos(ox - 2, oy + 3, oz - 4), Blocks.LANTERN.defaultBlockState(), 3);
                level.setBlock(new BlockPos(ox + 1, oy + 3, oz - 4), Blocks.LANTERN.defaultBlockState(), 3);
                var cardFrame = new net.minecraft.world.entity.decoration.GlowItemFrame(
                        level, new BlockPos(ox - 1, oy + 1, oz - 4), net.minecraft.core.Direction.SOUTH);
                cardFrame.setItem(new ItemStack(ModItems.DIAMOND_PUNCH_CARD.get()), false);
                level.addFreshEntity(cardFrame);
                var aspFrame = new net.minecraft.world.entity.decoration.GlowItemFrame(
                        level, new BlockPos(ox, oy + 1, oz - 4), net.minecraft.core.Direction.SOUTH);
                aspFrame.setItem(new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()), false);
                level.addFreshEntity(aspFrame);

                var blastPattern = new com.golemlogix.data.PatternData(
                        com.golemlogix.data.PatternData.Mode.PROCESSING,
                        List.of(new ItemStack(Items.RAW_IRON, 8), new ItemStack(Items.COAL, 1)),
                        List.of(new ItemStack(Items.IRON_INGOT, 8)),
                        List.of(),
                        List.of("up", "north"));
                ItemStack encodedDiamondCard = com.golemlogix.items.CopperPunchCardItem.written(
                        ModItems.DIAMOND_PUNCH_CARD.get(), blastPattern);

                List<ItemStack> filterSlots = new java.util.ArrayList<>(com.golemlogix.data.AspiratorConfigData.SLOTS);
                for (int i = 0; i < com.golemlogix.data.AspiratorConfigData.SLOTS; i++) {
                    filterSlots.add(ItemStack.EMPTY);
                }
                filterSlots.set(0, com.golemlogix.system.Fuzzy.withTag(new ItemStack(Items.RAW_IRON),
                        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                                net.minecraft.resources.ResourceLocation.parse("c:raw_materials"))));
                filterSlots.set(1, new ItemStack(Items.DIAMOND));
                filterSlots.set(2, new ItemStack(Items.EMERALD));
                filterSlots.set(3, new ItemStack(Items.RAW_GOLD));
                filterSlots.set(4, new ItemStack(Items.RAW_COPPER));
                filterSlots.set(5, new ItemStack(Items.COAL));
                filterSlots.set(6, new ItemStack(Items.REDSTONE));
                filterSlots.set(7, new ItemStack(Items.LAPIS_LAZULI));
                filterSlots.set(8, new ItemStack(Items.AMETHYST_SHARD));
                filterSlots.set(9, com.golemlogix.system.Fuzzy.withTag(new ItemStack(Items.OAK_LOG),
                        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                                net.minecraft.resources.ResourceLocation.parse("minecraft:logs"))));
                filterSlots.set(10, new ItemStack(Items.QUARTZ));
                filterSlots.set(11, new ItemStack(Items.ANCIENT_DEBRIS));
                filterSlots.set(12, new ItemStack(Items.ENDER_PEARL));
                filterSlots.set(13, new ItemStack(Items.BLAZE_ROD));
                ItemStack aspiratorMod = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
                com.golemlogix.items.AetherialAspiratorItem.setConfig(aspiratorMod,
                        new com.golemlogix.data.AspiratorConfigData(filterSlots, false, true, true, 11, true));

                ItemStack chrono = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
                chrono.set(com.golemlogix.init.ModDataComponents.BOUND_CORE.get(),
                        net.minecraft.core.GlobalPos.of(level.dimension(), corePos));
                chrono.set(com.golemlogix.init.ModDataComponents.WIRELESS_TIER.get(), 2);
                com.golemlogix.items.PortableChronometerItem.setCharge(chrono, com.golemlogix.items.PortableChronometerItem.MAX_CHARGE);
                com.golemlogix.items.PortableChronometerItem.setResonator(chrono, true);
                com.golemlogix.items.PortableChronometerItem.setAspirator(chrono, aspiratorMod);

                player.getInventory().clearContent();
                player.getInventory().setItem(0, encodedDiamondCard);
                player.getInventory().setItem(1, chrono);
                player.getInventory().setItem(2, aspiratorMod.copy());
                player.getInventory().setItem(3, new ItemStack(ModItems.DIAMOND_PUNCH_CARD.get(), 16));
                player.getInventory().setItem(4, new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 24));
                player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 32));
                player.getInventory().setItem(6, new ItemStack(Items.RAW_IRON, 64));
                player.getInventory().setItem(7, new ItemStack(ModItems.GUIDE_BOOK.get()));
                player.getInventory().setItem(8, ItemStack.EMPTY);
                player.getInventory().selected = 0;
                player.inventoryMenu.broadcastChanges();
                log.accept("qolwave2 built at (" + ox + "," + oy + "," + oz + ")");
            }
            case "qol2_select_slot" -> {
                int slot = Integer.parseInt(a[0]);
                player.getInventory().selected = slot;
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
                log.accept("qol2_select_slot " + slot);
            }
            case "qol2_open_diamond_card" -> {
                ItemStack cardStack = player.getInventory().getItem(0);
                var data = cardStack.get(com.golemlogix.init.ModDataComponents.PATTERN.get());
                if (data == null) {
                    throw new IllegalStateException("slot 0 has no encoded Diamond-Dusted Punch Card");
                }
                player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, p) -> new com.golemlogix.menu.DiamondCardMenu(id, inv, 0, data),
                        net.minecraft.network.chat.Component.translatable("gui.golem_logix.diamond_card.title")),
                        buf -> {
                            buf.writeVarInt(0);
                            com.golemlogix.data.PatternData.STREAM_CODEC.encode(buf, data);
                        });
                log.accept("qol2_open_diamond_card opened");
            }
            case "qol2_open_chronometer" -> {
                ItemStack chrono = player.getInventory().getItem(1);
                boolean ok = com.golemlogix.items.PortableChronometerItem.open(player, chrono, 1);
                if (!ok) {
                    throw new IllegalStateException("failed to open Portable Chronometer in slot 1");
                }
                log.accept("qol2_open_chronometer opened");
            }
            case "qol2_open_aspirator_from_chrono" -> {
                com.golemlogix.items.AetherialAspiratorItem.openForChronometer(player, 1);
                log.accept("qol2_open_aspirator_from_chrono opened");
            }
            case "surface" -> {
                // surface x z [x z ...]: the height and the block on top
                for (int i = 0; i + 1 < a.length; i += 2) {
                    int x = Integer.parseInt(a[i]), z = Integer.parseInt(a[i + 1]);
                    int y = level.getChunk(x >> 4, z >> 4).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            x & 15, z & 15);
                    log.accept("surface " + x + " " + z + ": y=" + y + " " + level.getBlockState(new BlockPos(x, y, z)).getBlock()
                            + " biome " + level.getBiome(new BlockPos(x, y, z)).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
                }
            }
            case "botania_showcase" -> {
                BlockPos o = pos(a, 0);
                // Clean dark deepslate-brick studio floor & backdrop matching Concept 4 mood
                for (int dx = -4; dx <= 34; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        level.setBlock(o.offset(dx, -1, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), 3);
                        for (int dy = 0; dy <= 7; dy++) {
                            level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                    for (int dy = 0; dy <= 6; dy++) {
                        level.setBlock(o.offset(dx, dy, -5), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                    }
                    if (Math.floorMod(dx, 6) == 0) {
                        level.setBlock(o.offset(dx, 3, -4), Blocks.LANTERN.defaultBlockState(), 3);
                    }
                }

                // Station 1 (o + (0,0,0)): Overgrown Atlas Core beside Pure Daisy + original Atlas Core for comparison
                for (int gx = -2; gx <= 2; gx++) {
                    for (int gz = -2; gz <= 2; gz++) {
                        level.setBlock(o.offset(gx, -1, gz), Blocks.MOSS_BLOCK.defaultBlockState(), 3);
                    }
                }
                level.setBlock(o.offset(-1, 0, 0), ModBlocks.OVERGROWN_ATLAS_CORE.get().defaultBlockState(), 3);
                level.setBlock(o.offset(1, 0, 0), ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
                level.setBlock(o.offset(0, 0, -1), ModBlocks.OVERGROWN_ATLAS_CORE.get().defaultBlockState(), 3);

                // Station 2 (o + (14,0,0)): Logical Mana Receiver receiving live Mana Spreader beam into Cryo-Source Jar
                BlockPos r2 = o.offset(14, 0, 0);
                com.golemlogix.blocks.LogicalManaReceiverBlock.place(level, r2, net.minecraft.core.Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
                BlockPos j2 = r2.east();
                level.setBlock(j2, ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                level.setBlock(j2.above(), ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                if (level.getBlockEntity(j2) instanceof com.golemlogix.blockentity.CryoJarBlockEntity jar2) {
                    jar2.fill(4500, false);
                }
                if (level.getBlockEntity(r2) instanceof com.golemlogix.blockentity.LogicalManaReceiverBlockEntity be2) {
                    be2.receiveMana(4800);
                }

                // Station 3 (o + (28,0,0)): Logical Mana Receiver WITH attached Mana Spark + orbital rings + upgrades + Cryo-Source Jar
                BlockPos r3 = o.offset(28, 0, 0);
                com.golemlogix.blocks.LogicalManaReceiverBlock.place(level, r3, net.minecraft.core.Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
                BlockPos j3 = r3.east();
                level.setBlock(j3, ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                level.setBlock(j3.above(), ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                if (level.getBlockEntity(j3) instanceof com.golemlogix.blockentity.CryoJarBlockEntity jar3) {
                    jar3.fill(6200, false);
                }
                if (level.getBlockEntity(r3) instanceof com.golemlogix.blockentity.LogicalManaReceiverBlockEntity be3) {
                    for (int i = 0; i < 4; i++) {
                        be3.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                    }
                    be3.getUpgrades().setItem(4, new ItemStack(ModItems.REDSTONE_MODULE.get()));
                    be3.setRedstoneMode(com.golemlogix.upgrade.RedstoneMode.LOW);
                    be3.receiveMana(6500);
                }

                if (com.golemlogix.integration.botania.BotaniaCompat.isLoaded()) {
                    BotaniaSceneHelper.populate(level, player, o, r2, r3);
                }
                log.accept("botania_showcase built at " + o);
            }
            case "polish2_extras" -> {
                // Builds 4 extra polish stations starting at o:
                // 1) o + (0,0,0): Logical Mana Receiver elevated 1 block with bottom Dense Frost Pipe docked + rejected side pipe
                // 2) o + (12,0,0): Active Cryo-Arithmometer + Concept 2 Cryo-Accelerator (Walking-Beam Forge Bellows)
                // 3) o + (24,0,0): 2x2 Giga Cryo-Source Jar (filled 70%) for Station Inspector catwalk close-up
                // 4) o + (36,0,0): Channel Counter booth on a live Frost Pipe + puts Channel Counter in hotbar slot 0
                BlockPos o = pos(a, 0);
                for (int dx = -4; dx <= 42; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        level.setBlock(o.offset(dx, -1, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), 3);
                        for (int dy = 0; dy <= 8; dy++) {
                            level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                    for (int dy = 0; dy <= 6; dy++) {
                        level.setBlock(o.offset(dx, dy, -5), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                    }
                }

                // Station A: Bottom-face Frost Pipe docking vs rejected side pipe
                BlockPos recvBase = o.offset(0, 1, 0);
                com.golemlogix.blocks.LogicalManaReceiverBlock.place(level, recvBase, net.minecraft.core.Direction.SOUTH, ModBlocks.LOGICAL_MANA_RECEIVER.get());
                BlockPos pipeUnder = recvBase.below();
                BlockPos pipeEast = pipeUnder.east();
                BlockPos pipeEast2 = pipeEast.east();
                BlockPos remoteJar = pipeEast2.east();
                BlockPos sidePipe = recvBase.west();
                level.setBlock(remoteJar, ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                level.setBlock(remoteJar.above(), ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                for (BlockPos pp : new BlockPos[]{pipeUnder, pipeEast, pipeEast2}) {
                    level.setBlock(pp, ModBlocks.DENSE_FROST_PIPE.get().relink(ModBlocks.DENSE_FROST_PIPE.get().defaultBlockState(), level, pp), 3);
                }
                level.setBlock(sidePipe, ModBlocks.BASIC_SNOW_PIPE.get().relink(ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), level, sidePipe), 3);
                if (level.getBlockEntity(recvBase) instanceof com.golemlogix.blockentity.LogicalManaReceiverBlockEntity rbe) {
                    rbe.receiveMana(5500);
                }

                // Station B: Active Cryo-Arithmometer + Concept 2 Cryo-Accelerator
                BlockPos calcPos = o.offset(13, 0, 0);
                BlockPos accelPos = o.offset(12, 0, 0);
                level.setBlock(calcPos, ModBlocks.CRYO_CALCULATOR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.GolemProperties.ACTIVE, true), 3);
                level.setBlock(accelPos, ModBlocks.COOLING_COPROCESSOR.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CoolingCoprocessorBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
                if (level.getBlockEntity(calcPos) instanceof com.golemlogix.blockentity.CryoCalculatorBlockEntity cbe) {
                    cbe.visualWorkTimer = 400;
                }

                // Station C: 2x2 Giga Cryo-Source Jar (facing SOUTH so right-side ladder/catwalk is on +X or -X!)
                BlockPos gigaOrigin = o.offset(24, 0, 0);
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        BlockPos gp = gigaOrigin.offset(dx, 0, dz);
                        level.setBlock(gp, ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                                .setValue(com.golemlogix.blocks.CryoJarBlock.FACING, net.minecraft.core.Direction.NORTH)
                                .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                        level.setBlock(gp.above(), ModBlocks.CRYO_SOURCE_JAR.get().defaultBlockState()
                                .setValue(com.golemlogix.blocks.CryoJarBlock.FACING, net.minecraft.core.Direction.NORTH)
                                .setValue(com.golemlogix.blocks.CryoJarBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                    }
                }
                com.golemlogix.system.JarMerge.scan(level, gigaOrigin);
                if (level.getBlockEntity(gigaOrigin) instanceof com.golemlogix.blockentity.CryoJarBlockEntity jbe) {
                    jbe.owner().fill(35000, false);
                }

                // Station D: Channel Counter on live pipe + hotbar item
                BlockPos ccPipe = o.offset(36, 0, 0);
                level.setBlock(ccPipe, ModBlocks.DENSE_FROST_PIPE.get().defaultBlockState(), 3);
                level.setBlock(ccPipe.above(), ModBlocks.CHANNEL_COUNTER.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.ChannelCounterBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
                if (player != null) {
                    player.getInventory().setItem(0, new ItemStack(ModBlocks.CHANNEL_COUNTER.get()));
                    player.getInventory().setItem(1, new ItemStack(ModBlocks.COOLING_COPROCESSOR.get()));
                    player.getInventory().setItem(2, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                }
                log.accept("polish2_extras built at " + o + " gameTime=" + level.getGameTime());
            }
            default -> throw new IllegalArgumentException("unknown hook " + name);
        }
    }

    /** "minecraft:glass*2#c:glass_blocks": an item ghost with a count and a fuzzy tag. */
    private static ItemStack ghostSpec(String spec) {
        if ("-".equals(spec) || "empty".equals(spec)) {
            return ItemStack.EMPTY;
        }
        String tag = null;
        int hash = spec.indexOf('#');
        if (hash >= 0) {
            tag = spec.substring(hash + 1);
            spec = spec.substring(0, hash);
        }
        int count = 1;
        int star = spec.indexOf('*');
        if (star >= 0) {
            count = Integer.parseInt(spec.substring(star + 1));
            spec = spec.substring(0, star);
        }
        ItemStack s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(spec)), count);
        return tag == null ? s : com.golemlogix.system.Fuzzy.withTag(s,
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.parse(tag)));
    }

    private static void refresh(ServerLevel level, BlockPos core) {
        BlockEntity be = level.getBlockEntity(core);
        if (be instanceof AtlasCoreBlockEntity c) {
            c.refresh(level, core);
        }
    }

    /** Puts a set of different disks into the cabinet. */
    private static void stock(ServerLevel level, BlockPos at) {
        BlockEntity be = level.getBlockEntity(at);
        if (!(be instanceof CopperDriveBayBlockEntity bay)) {
            throw new IllegalStateException("no cabinet at " + at);
        }
        List<Supplier<? extends Item>> disks = List.of(ModItems.COPPER_DISK_1K, ModItems.COPPER_DISK_4K, ModItems.FLUID_DISK_16K,
                ModItems.COPPER_DISK_64K, ModItems.FLUID_DISK_1K, ModItems.COPPER_DISK_256K, ModItems.FLUID_DISK_256K,
                ModItems.COPPER_DISK_16K, ModItems.FLUID_DISK_4K, ModItems.FLUID_DISK_64K);
        for (int i = 0; i < CopperDriveBayBlockEntity.SLOTS && i < disks.size(); i++) {
            bay.getContainer().setItem(i, new ItemStack(disks.get(i).get()));
        }
    }

    @SuppressWarnings("unused")
    private static BlockState state(Block b) {
        return b.defaultBlockState();
    }

    /** Isolated Botania scene population (only loaded when Botania is present). */
    private static final class BotaniaSceneHelper {
        private static void populate(ServerLevel level, ServerPlayer player, BlockPos o, BlockPos r2, BlockPos r3) {
            Block pureDaisy = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("botania", "pure_daisy"));
            Block manaPool = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("botania", "mana_pool"));
            Block spreaderBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("botania", "elven_spreader"));
            if (spreaderBlock == Blocks.AIR) {
                spreaderBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("botania", "mana_spreader"));
            }

            // Station 1: Pure Daisy in center
            level.setBlock(o, pureDaisy.defaultBlockState(), 3);

            // Station 2: Mana Pool + Spreader aimed directly at Logical Mana Receiver
            BlockPos spreaderPos = r2.west(3);
            BlockPos pool2Pos = r2.west(4);
            level.setBlock(pool2Pos, manaPool.defaultBlockState(), 3);
            level.setBlock(spreaderPos, spreaderBlock.defaultBlockState(), 3);
            if (level.getBlockEntity(pool2Pos) instanceof org.violetmoon.botania.common.block.entity.mana.ManaPoolBlockEntity p2) {
                p2.receiveMana(500000);
            }
            if (level.getBlockEntity(spreaderPos) instanceof org.violetmoon.botania.common.block.entity.mana.ManaSpreaderBlockEntity sp) {
                sp.bindTo(player, ItemStack.EMPTY, r2, net.minecraft.core.Direction.WEST);
                sp.receiveMana(1000);
                sp.checkForReceiver();
            }

            // Station 3: Mana Pool with Spark + Receiver with Spark attached dead-center inside Winter Rune & orbital rings
            BlockPos pool3Pos = r3.west(3);
            level.setBlock(pool3Pos, manaPool.defaultBlockState(), 3);
            if (level.getBlockEntity(pool3Pos) instanceof org.violetmoon.botania.common.block.entity.mana.ManaPoolBlockEntity p3) {
                p3.receiveMana(750000);
            }
            org.violetmoon.botania.common.item.ManaSparkItem.attachSpark(
                    level, pool3Pos, new ItemStack(org.violetmoon.botania.common.item.BotaniaItems.MANA_SPARK), ItemStack.EMPTY);
            org.violetmoon.botania.common.item.ManaSparkItem.attachSpark(
                    level, r3, new ItemStack(org.violetmoon.botania.common.item.BotaniaItems.MANA_SPARK), ItemStack.EMPTY);
        }
    }
}
