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
            case "arraygrad" -> {
                // arraygrad x y z : full Atlas Array with mixed Ice Conduit / Blue Expander / Quantum Expander pillars for 2.2.2 smooth gradients
                BlockPos base = pos(a, 0);
                for (AtlasBlueprint.Cell c : AtlasBlueprint.cells(AtlasBlueprint.Variant.FULL)) {
                    level.setBlock(base.offset(c.dx(), c.dy(), c.dz()), c.state(), 3);
                }
                int[][] edges = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
                for (int[] e : edges) {
                    level.setBlock(base.offset(e[0], 0, e[1]), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                    level.setBlock(base.offset(e[0], 1, e[1]), ModBlocks.CHANNEL_EXPANDER.get().defaultBlockState(), 3);
                    level.setBlock(base.offset(e[0], 2, e[1]), ModBlocks.QUANTUM_CHANNEL_EXPANDER.get().defaultBlockState(), 3);
                }
                level.setBlock(base.below(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                com.golemlogix.system.AtlasStructure.dress(level, base.above(3), true);
                refresh(level, base.above(3));
                log.accept("arraygrad built, core " + base.above(3));
            }
            case "jar" -> {
                // jar x y z facing <1|2|3> [fill]: place Cryo-Source Jar (1), 2x2 Giga Jar (2), or 3x3 Antigravity Reactor (3)
                BlockPos base = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                int size = Integer.parseInt(a[4]);
                int fill = a.length > 5 ? Integer.parseInt(a[5]) : 25000;
                for (int dx = 0; dx < size; dx++) {
                    for (int dz = 0; dz < size; dz++) {
                        com.golemlogix.blocks.CryoJarBlock.place(level, base.offset(dx, 0, dz), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                    }
                }
                if (size > 1) {
                    com.golemlogix.system.JarMerge.scan(level, base);
                }
                if (level.getBlockEntity(base) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(fill, false);
                }
                log.accept("jar size=" + size + " at " + base + " facing " + facing);
            }
            case "distill" -> {
                // distill x y z facing [bloodMb]: place Cryo-Distillation Tower with coprocessors and Essentia Vitae
                BlockPos base = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                int blood = a.length > 4 ? Integer.parseInt(a[4]) : 8000;
                com.golemlogix.blocks.DistillationTowerBlock.place(level, base, facing, ModBlocks.CRYO_DISTILLATION_TOWER.get());
                if (level.getBlockEntity(base) instanceof com.golemlogix.blockentity.DistillationTowerBlockEntity te) {
                    for (int i = 0; i < te.getUpgrades().getContainerSize(); i++) {
                        te.getUpgrades().setItem(i, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                    }
                }
                var vitae = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse("neovitae:essentia_vitae_source"));
                var fh = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, base, net.minecraft.core.Direction.UP);
                if (fh != null && vitae != net.minecraft.world.level.material.Fluids.EMPTY) {
                    com.golemlogix.system.Transfers.insertFluid(fh, new net.neoforged.neoforge.fluids.FluidStack(vitae, blood), false);
                }
                log.accept("distill tower built at " + base);
            }
            case "mixer" -> {
                // mixer x y z facing: place Cryo-Mixer filled with water + Liquid Cryo-Source
                BlockPos base = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                com.golemlogix.blocks.CryoMixerBlock.place(level, base, facing, ModBlocks.CRYO_MIXER.get());
                var fh = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, base, net.minecraft.core.Direction.UP);
                if (fh != null) {
                    com.golemlogix.system.Transfers.insertFluid(fh, new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), false);
                    com.golemlogix.system.Transfers.insertFluid(fh, com.golemlogix.system.CryoSource.stack(4000), false);
                }
                log.accept("mixer built at " + base);
            }
            case "viscondenser" -> {
                // viscondenser x y z facing [thresholdPct]: place Vis Condenser with adjacent Cryo-Source Jar behind it
                BlockPos base = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                com.golemlogix.blocks.VisCondenserBlock.place(level, base, facing, ModBlocks.VIS_CONDENSER.get());
                if (level.getBlockEntity(base) instanceof com.golemlogix.blockentity.VisCondenserBlockEntity vc) {
                    if (a.length > 4) {
                        vc.setMode(com.golemlogix.blockentity.VisCondenserBlockEntity.MODE_PERCENT);
                        vc.setThreshold(Integer.parseInt(a[4]));
                    }
                }
                log.accept("viscondenser built at " + base + " facing " + facing);
            }
            case "cauldron" -> {
                // cauldron x y z facing [auram] [gelum] [blue|packed|ice|water]: place Essentia Cryo-Cauldron over cooling block
                BlockPos base = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                int auram = a.length > 4 ? Integer.parseInt(a[4]) : 48;
                int gelum = a.length > 5 ? Integer.parseInt(a[5]) : 48;
                String cool = a.length > 6 ? a[6] : "blue";
                BlockState below = switch (cool) {
                    case "packed" -> Blocks.PACKED_ICE.defaultBlockState();
                    case "ice" -> Blocks.ICE.defaultBlockState();
                    case "water" -> Blocks.WATER.defaultBlockState();
                    default -> Blocks.BLUE_ICE.defaultBlockState();
                };
                level.setBlock(base.below(), below, 3);
                com.golemlogix.blocks.EssentiaCauldronBlock.place(level, base, facing, ModBlocks.ESSENTIA_CAULDRON.get());
                if (level.getBlockEntity(base) instanceof com.golemlogix.blockentity.EssentiaCauldronBlockEntity ec) {
                    ec.addPrimary(auram, false);
                    ec.addCoolant(gelum, false);
                    ec.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4));
                }
                log.accept("cauldron built at " + base + " facing " + facing + " auram=" + auram + " gelum=" + gelum + " cool=" + cool);
            }
            case "thaumshowcase" -> {
                // thaumshowcase x y z: compact visual-QA showcase with active Vis Condenser, brewing Essentia Cryo-Cauldron
                // (Blue Ice below + Thaumaturge tubes on left/right + connected Cryo-Source Jars), and boil-off Cauldron!
                BlockPos o = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.NORTH;
                for (int dx = -4; dx <= 12; dx++) {
                    for (int dz = -4; dz <= 6; dz++) {
                        level.setBlock(o.offset(dx, -1, dz), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                        for (int dy = 0; dy <= 5; dy++) {
                            level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                // 1. Active Vis Condenser at o+(0,0,0) with Cryo-Source Jar to viewer's left at o+(1,0,0)
                com.golemlogix.blocks.VisCondenserBlock.place(level, o, facing, ModBlocks.VIS_CONDENSER.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, o.offset(1, 0, 0), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(o.offset(1, 0, 0)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(3800, false);
                }
                if (level.getBlockEntity(o) instanceof com.golemlogix.blockentity.VisCondenserBlockEntity vc) {
                    vc.setMode(com.golemlogix.blockentity.VisCondenserBlockEntity.MODE_PERCENT);
                    vc.setThreshold(25);
                }

                // 2. Actively brewing Essentia Cryo-Cauldron at o+(5,0,0) on Blue Ice, Cryo Jar behind (cleanly piped)
                BlockPos cp = o.offset(5, 0, 0);
                level.setBlock(cp.below(), Blocks.BLUE_ICE.defaultBlockState(), 3);
                com.golemlogix.blocks.EssentiaCauldronBlock.place(level, cp, facing, ModBlocks.ESSENTIA_CAULDRON.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, cp.offset(0, 0, 1), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(cp.offset(0, 0, 1)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(4200, false);
                }
                if (level.getBlockEntity(cp) instanceof com.golemlogix.blockentity.EssentiaCauldronBlockEntity ec) {
                    ec.addPrimary(64, false);
                    ec.addCoolant(64, false);
                    ec.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 2));
                }

                // 3. Boil-off Essentia Cryo-Cauldron at o+(9,0,0) over melted Water (Auram only -> Archmage panic!)
                BlockPos bp = o.offset(9, 0, 0);
                level.setBlock(bp.below(), Blocks.WATER.defaultBlockState(), 3);
                com.golemlogix.blocks.EssentiaCauldronBlock.place(level, bp, facing, ModBlocks.ESSENTIA_CAULDRON.get());
                if (level.getBlockEntity(bp) instanceof com.golemlogix.blockentity.EssentiaCauldronBlockEntity ec) {
                    ec.addPrimary(48, false);
                }
                log.accept("thaumshowcase built at " + o);
            }
            case "occultismshowcase" -> {
                // occultismshowcase x y z: Foliot + Marid Prometheus Cages & active Ouija Board with Cryo-Source Jars
                BlockPos o = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.NORTH;
                for (int dx = -3; dx <= 11; dx++) {
                    for (int dz = -3; dz <= 5; dz++) {
                        level.setBlock(o.offset(dx, -1, dz), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                        for (int dy = 0; dy <= 5; dy++) {
                            level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                // 1. Foliot Prometheus Cage at o+(0,0,0) with Jar behind at o+(0,0,1)
                com.golemlogix.blocks.PrometheusCageBlock.place(level, o, facing, ModBlocks.PROMETHEUS_CAGE.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, o.offset(0, 0, 1), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(o.offset(0, 0, 1)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(2400, false);
                }
                if (level.getBlockEntity(o) instanceof com.golemlogix.blockentity.PrometheusCageBlockEntity cage) {
                    ItemStack foliot = new ItemStack(ModItems.FOLIOT_SPIRIT_GEM.get());
                    foliot.setDamageValue(35);
                    cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_ACTIVE, foliot);
                    cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_QUEUE,
                            new ItemStack(ModItems.DJINNI_SPIRIT_GEM.get()));
                    cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 2));
                }

                // 2. Marid Prometheus Cage at o+(3,0,0) with Jar behind at o+(3,0,1)
                BlockPos mp = o.offset(3, 0, 0);
                com.golemlogix.blocks.PrometheusCageBlock.place(level, mp, facing, ModBlocks.PROMETHEUS_CAGE.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, mp.offset(0, 0, 1), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(mp.offset(0, 0, 1)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(3200, false);
                }
                if (level.getBlockEntity(mp) instanceof com.golemlogix.blockentity.PrometheusCageBlockEntity cage) {
                    ItemStack marid = new ItemStack(ModItems.MARID_SPIRIT_GEM.get());
                    marid.setDamageValue(450);
                    cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_ACTIVE, marid);
                    cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4));
                }

                // 3. Actively working Ouija Board at o+(7,0,0) with Jar behind at o+(7,0,1)
                BlockPos op = o.offset(7, 0, 0);
                com.golemlogix.blocks.OuijaBoardBlock.place(level, op, facing, ModBlocks.OUIJA_BOARD.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, op.offset(0, 0, 1), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(op.offset(0, 0, 1)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(18000, false);
                }
                if (level.getBlockEntity(op) instanceof com.golemlogix.blockentity.OuijaBoardBlockEntity ouija) {
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_IGNITER,
                            new ItemStack(Items.FLINT_AND_STEEL));
                    Item datura = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                            net.minecraft.resources.Identifier.parse("occultism:datura"));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_CATALYST,
                            new ItemStack(datura, 32));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_INPUT,
                            new ItemStack(Items.ANDESITE, 32));
                }
                log.accept("occultismshowcase built at " + o);
            }
            case "manometer" -> {
                // manometer x y z facing item threshold
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                level.setBlock(at, ModBlocks.STOCK_MANOMETER.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.StockManometerBlock.FACING, facing), 3);
                if (level.getBlockEntity(at) instanceof com.golemlogix.blockentity.StockManometerBlockEntity be) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4]));
                    be.getFilter().setItem(0, new ItemStack(item));
                    be.setThreshold(Integer.parseInt(a[5]));
                    be.setMode(com.golemlogix.blockentity.StockManometerBlockEntity.MODE_ABOVE);
                }
                log.accept("manometer at " + at);
            }
            case "requester" -> {
                // requester x y z facing item keepAmount
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                level.setBlock(at, ModBlocks.STOCK_REQUESTER.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing), 3);
                if (level.getBlockEntity(at) instanceof com.golemlogix.blockentity.StockRequesterBlockEntity be) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4]));
                    ItemStack ghost = new ItemStack(item);
                    ghost.set(com.golemlogix.init.ModDataComponents.KEEP_AMOUNT.get(), Integer.parseInt(a[5]));
                    be.getFilters().setItem(0, ghost);
                }
                log.accept("requester at " + at);
            }
            case "security" -> {
                // security x y z facing
                BlockPos at = pos(a, 0);
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(a[3]);
                level.setBlock(at, ModBlocks.SECURITY_TERMINAL.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing), 3);
                if (level.getBlockEntity(at) instanceof com.golemlogix.blockentity.SecurityTerminalBlockEntity be) {
                    be.setOwner(player);
                    be.getCards().setItem(0, com.golemlogix.items.IdentityPunchCardItem.of(
                            player.getUUID(), player.getScoreboardName(), com.golemlogix.security.SecurityPermission.ALL));
                }
                log.accept("security at " + at);
            }
            case "time" -> log.accept("gameTime=" + level.getGameTime());
            case "gearaudit" -> {
                for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                    ItemStack s = new ItemStack(item);
                    if (s.isDamageableItem() && s.getMaxStackSize() == 1) {
                        ItemStack w = s.copy(); w.setDamageValue(1);
                        var fl = com.golemlogix.system.Transfers.fluidOf(w);
                        if (!fl.isEmpty() || !com.golemlogix.system.Gear.is(w)) {
                            System.out.println("DBGGEAR " + item + " gear=" + com.golemlogix.system.Gear.is(w) + " fluid=" + fl);
                        }
                    } else if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath().contains("vengeance_pickaxe")) {
                        System.out.println("DBGGEAR " + item + " max=" + s.getMaxStackSize() + " damageable=" + s.isDamageableItem());
                    }
                }
            }
            case "gearfill" -> {
                com.golemlogix.system.GolemNetwork gn = com.golemlogix.system.GolemNetwork.get(level, pos(a, 0));
                ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD); sword.setDamageValue(7); gn.insertItem(sword, false);
                ItemStack plate = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE); plate.setDamageValue(3); gn.insertItem(plate, false);
                gn.insertItem(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD), false);
                gn.insertItem(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64), false);
                gn.insertItem(new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET), false);
            }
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
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                ItemStack rest = network.insertItem(new ItemStack(item, Integer.parseInt(a[4])), false);
                log.accept("netput " + a[3] + " x" + a[4] + " -> rest " + rest.getCount());
            }
            case "netcheck" -> {
                // netcheck x y z <item> <expected count>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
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
            case "saturatordecks" -> {
                // saturatordecks x y z [item count]: the input and output decks, the anvil, Source, whether a blank counts as input;
                // with an item: OK if the output deck holds that many of it (the taker golem carries results there from the anvil)
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.ManaSaturatorBlockEntity sat)) {
                    throw new IllegalStateException("no saturator");
                }
                String verdict = "";
                if (a.length > 4) {
                    ItemStack out = sat.outputDeck();
                    boolean ok = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(out.getItem()).toString().equals(a[3])
                            && out.getCount() == Integer.parseInt(a[4]);
                    verdict = (ok ? "OK" : "ERR") + " ";
                }
                log.accept(verdict + "saturatordecks in=" + sat.inputDeck() + " out=" + sat.outputDeck() + " anvil=" + sat.getHeldItem()
                        + " source=" + sat.getSource() + " ironIsInput=" + com.golemlogix.blockentity.ManaSaturatorBlockEntity.isInput(level,
                        new ItemStack(net.minecraft.world.item.Items.IRON_BLOCK)) + " recipes=" + com.golemlogix.system.Recipes.byType(level,
                        com.golemlogix.init.ModRecipes.SATURATOR_TYPE.get()).size());
            }
            case "diskstore" -> {
                // diskstore <uuid> <items> <fluid mB>: what the server's disk store holds for a disk (a world from 1.21.1 moves its old file)
                var disk = com.golemlogix.system.DiskStore.get(level.getServer()).getOrNull(java.util.UUID.fromString(a[0]));
                long items = disk == null ? -1 : disk.storedItems, fluids = disk == null ? -1 : disk.storedFluids;
                boolean ok = items == Long.parseLong(a[1]) && fluids == Long.parseLong(a[2]);
                log.accept((ok ? "OK" : "ERR") + " diskstore " + a[0] + ": " + items + " items, " + fluids + " mB (expected " + a[1] + ", " + a[2] + ")");
            }
            case "netfluidput" -> {
                // netfluidput x y z <fluid> <mB>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                int filled = network.insertFluid(new net.neoforged.neoforge.fluids.FluidStack(fluid, Integer.parseInt(a[4])), false);
                log.accept("netfluidput " + a[3] + " -> " + filled);
            }
            case "carry" -> {
                // carry <item> <count>: an item on the cursor of the open window (synced)
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[0]));
                player.containerMenu.setCarried(new ItemStack(item, Integer.parseInt(a[1])));
                player.containerMenu.broadcastChanges();
            }
            case "netfluid" -> {
                // netfluid x y z <fluid> <expected mB>
                com.golemlogix.system.GolemNetwork network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[3]));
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
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[0]));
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
                        s = net.minecraft.world.level.block.Blocks.OXIDIZED_COPPER_GOLEM_STATUE.defaultBlockState();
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
                    List<ItemStack> samples = sampleCatalogCards(level);
                    for (int i = 0; i < Math.min(cards, cat.capacity()); i++) {
                        cat.getCards().setItem(i, samples.get(i % samples.size()).copy());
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
            case "craftcard" -> {
                // craftcard x y z slot <result> <count> <9 grid cells, "-" = empty>: a crafting-table punch card into a provider
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov)) {
                    throw new IllegalStateException("no provider at " + pos(a, 0));
                }
                java.util.List<ItemStack> grid = new java.util.ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    String id = a[6 + i];
                    grid.add(id.equals("-") ? ItemStack.EMPTY
                            : new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id))));
                }
                ItemStack result;
                boolean isCrafting = !a[4].startsWith("fluid:");
                if (!isCrafting) {
                    var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[4].substring(6)));
                    result = com.golemlogix.items.FluidGhostItem.of(new net.neoforged.neoforge.fluids.FluidStack(fluid, Integer.parseInt(a[5])));
                } else {
                    result = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                            net.minecraft.resources.Identifier.parse(a[4])), Integer.parseInt(a[5]));
                }
                prov.getContainer().setItem(Integer.parseInt(a[3]), card(new com.golemlogix.data.PatternData(isCrafting, isCrafting ? grid : java.util.List.of(new ItemStack(Items.ICE)), java.util.List.of(result))));
                log.accept("craftcard " + a[4] + " in slot " + a[3]);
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
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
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
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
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
                log.accept((ok ? "OK" : "ERR") + " sourcecheck " + (be == null ? "no block entity" : be.getType().builtInRegistryHolder().key().identifier())
                        + " = " + actual + " (expected " + a[3] + " " + n + ")");
            }
            case "itemnear" -> {
                // itemnear x y z r <item> <expected count>: dropped items near the point
                BlockPos at = pos(a, 0);
                double r = Double.parseDouble(a[3]);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4]));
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
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(a[4]));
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
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                java.util.Map<com.golemlogix.system.ItemKey, Long> targets = new java.util.LinkedHashMap<>();
                targets.put(com.golemlogix.system.ItemKey.of(new ItemStack(item)), Long.parseLong(a[4]));
                var r = network.startCrafting(targets, player.getUUID(), null);
                log.accept((r.type() == com.golemlogix.system.GolemNetwork.StartType.STARTED ? "OK" : "ERR") + " craft " + a[3] + " x" + a[4] + " -> " + r.type());
            }
            case "netfluidcheck" -> {
                // netfluidcheck x y z <fluid> <minimum mB>: how much fluid is in the network
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                var network = com.golemlogix.system.GolemNetwork.scan(level, pos(a, 0));
                int n = network.extractFluid(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1), Integer.MAX_VALUE, true).getAmount();
                log.accept((n >= Integer.parseInt(a[4]) ? "OK" : "ERR") + " netfluidcheck " + a[3] + " = " + n + " (at least " + a[4] + ")");
            }
            case "lightdark" -> {
                // lightdark x y z: zero the saved light of one cell, as a chunk saved when a full cube stood there holds it
                BlockPos at = pos(a, 0);
                var engine = level.getChunkSource().getLightEngine();
                net.minecraft.core.SectionPos sec = net.minecraft.core.SectionPos.of(at);
                for (var layer : net.minecraft.world.level.LightLayer.values()) {
                    var data = engine.getLayerListener(layer).getDataLayerData(sec);
                    if (data != null) {
                        var copy = data.copy();
                        copy.set(at.getX() & 15, at.getY() & 15, at.getZ() & 15, 0);
                        engine.queueSectionData(layer, sec, copy);
                    } else {
                        log.accept("lightdark: no " + layer + " data");
                    }
                }
                log.accept("lightdark done");
            }
            case "lightdarkclient" -> {
                // the client's copy of one cell only: the server still holds the right value, so it never sends an update
                BlockPos at = pos(a, 0);
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                mc.execute(() -> {
                    var engine = mc.level.getLightEngine();
                    net.minecraft.core.SectionPos sec = net.minecraft.core.SectionPos.of(at);
                    for (var layer : net.minecraft.world.level.LightLayer.values()) {
                        var data = engine.getLayerListener(layer).getDataLayerData(sec);
                        if (data != null) {
                            var copy = data.copy();
                            copy.set(at.getX() & 15, at.getY() & 15, at.getZ() & 15, 0);
                            engine.queueSectionData(layer, sec, copy);
                        }
                    }
                    mc.level.setSectionDirtyWithNeighbors(sec.x(), sec.y(), sec.z());
                });
                log.accept("lightdarkclient queued");
            }
            case "lightlogclient" -> {
                BlockPos at = pos(a, 0);
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                mc.execute(() -> com.golemlogix.GolemLogixMod.LOGGER.info("[lightclient] {}: client sky {} server sky {}", a[3],
                        mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at),
                        level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at)));
            }
            case "lightlog" -> {
                BlockPos at = pos(a, 0);
                log.accept("light " + a[3] + ": sky " + level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at) + " block "
                        + level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at) + " state " + level.getBlockState(at).getBlock());
            }
            case "lightcheck" -> {
                BlockPos at = pos(a, 0);
                level.getChunkSource().getLightEngine().checkBlock(at);
                log.accept("lightcheck queued");
            }
            case "nbt" -> {
                // nbt x y z: block entity data (for setting up other mods' blocks in scenarios)
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                log.accept("nbt " + (be == null ? "none" : be.saveWithoutMetadata(level.registryAccess()).toString()));
            }
            case "fillfluid" -> {
                // fillfluid x y z <fluid> <mB>: pour fluid into a block (another mod's tank) through its fluid handler
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, pos(a, 0), net.minecraft.core.Direction.UP);
                int n = h == null ? -1 : com.golemlogix.system.Transfers.insertFluid(h,
                        new net.neoforged.neoforge.fluids.FluidStack(fluid, Integer.parseInt(a[4])), false);
                log.accept("fillfluid " + a[3] + " -> " + n);
            }
            case "insertitem" -> {
                // insertitem x y z <item> <count>: put items into a block (another mod's machine) through its item handler
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, pos(a, 0), net.minecraft.core.Direction.UP);
                ItemStack rest = h == null ? new ItemStack(item, Integer.parseInt(a[4]))
                        : com.golemlogix.system.Transfers.insertItem(h, new ItemStack(item, Integer.parseInt(a[4])), false, false);
                log.accept("insertitem " + a[3] + " rest " + rest.getCount());
            }
            case "busfilter" -> {
                // busfilter x y z <slot> <item | fluid:<fluid id>> [mB]: a bus filter slot (a fluid becomes a fluid ghost)
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.BusBlockEntity bus)) {
                    throw new IllegalStateException("no bus at " + pos(a, 0));
                }
                ItemStack ghost;
                if (a[4].startsWith("fluid:")) {
                    var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[4].substring(6)));
                    ghost = com.golemlogix.items.FluidGhostItem.of(new net.neoforged.neoforge.fluids.FluidStack(fluid, a.length > 5 ? Integer.parseInt(a[5]) : 250));
                } else {
                    ghost = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4])));
                }
                bus.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                log.accept("busfilter slot " + a[3] + " = " + a[4]);
            }
            case "fluidcheck" -> {
                // fluidcheck x y z <fluid> <minimum mB>: how much of this fluid is in the block (in all its tanks)
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(a[3]));
                var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, pos(a, 0), null);
                int total = 0;
                for (int t = 0; h != null && t < h.size(); t++) {
                    if (h.getResource(t).is(fluid)) {
                        total += h.getAmountAsInt(t);
                    }
                }
                log.accept((total >= Integer.parseInt(a[4]) ? "OK" : "ERR") + " fluidcheck " + a[3] + " = " + total + " (at least " + a[4] + ")");
            }
            case "iface" -> {
                // iface x y z <slot> <item> <how many to keep>: Interface stock setting
                if (!(level.getBlockEntity(pos(a, 0)) instanceof com.golemlogix.blockentity.InterfaceBlockEntity be)) {
                    throw new IllegalStateException("no interface at " + pos(a, 0));
                }
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4]));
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
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[i]));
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
                player.getInventory().setItem(player.getInventory().getSelectedSlot(), c);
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
                enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_OUT,
                        card(new com.golemlogix.data.PatternData(com.golemlogix.data.PatternData.Mode.byOrdinal(mode), ins, outs)));
            }
            case "filterset" -> {
                // filterset x y z slot item[*n][#tag] : a bus filter or an interface config slot
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                ItemStack ghost = ghostSpec(a[4]);
                if (be instanceof com.golemlogix.blockentity.BusBlockEntity bus) {
                    bus.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                } else if (be instanceof com.golemlogix.blockentity.PeriscopeBlockEntity peri) {
                    peri.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                } else if (be instanceof com.golemlogix.blockentity.FormationBusBlockEntity form) {
                    form.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                } else if (be instanceof com.golemlogix.blockentity.AnnihilationBusBlockEntity anni) {
                    anni.getFilters().setItem(Integer.parseInt(a[3]), ghost);
                } else if (be instanceof com.golemlogix.blockentity.InterfaceBlockEntity itf) {
                    itf.getConfig().setItem(Integer.parseInt(a[3]), ghost);
                } else {
                    throw new IllegalStateException("no bus or interface at " + pos(a, 0));
                }
            }
            case "upgradeset" -> {
                // upgradeset x y z slot item : an upgrade into a bus or an interface
                BlockEntity be = level.getBlockEntity(pos(a, 0));
                ItemStack up = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(a[4])));
                if (be instanceof com.golemlogix.blockentity.BusBlockEntity bus) {
                    bus.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else if (be instanceof com.golemlogix.blockentity.PeriscopeBlockEntity peri) {
                    peri.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else if (be instanceof com.golemlogix.blockentity.FormationBusBlockEntity form) {
                    form.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else if (be instanceof com.golemlogix.blockentity.AnnihilationBusBlockEntity anni) {
                    anni.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else if (be instanceof com.golemlogix.blockentity.InterfaceBlockEntity itf) {
                    itf.getUpgrades().setItem(Integer.parseInt(a[3]), up);
                } else {
                    throw new IllegalStateException("no bus or interface at " + pos(a, 0));
                }
            }
            case "wearchrono" -> {
                // wearchrono: the Chronometer in the hand goes into the Curios Chronometer slot (Curios only)
                ItemStack c = player.getInventory().getSelectedItem().copy();
                if (!com.golemlogix.items.Chronometers.CURIOS || !com.golemlogix.items.Chronometers.is(c)
                        || !com.golemlogix.integration.curios.CuriosCompat.wear(player, c)) {
                    throw new IllegalStateException("no Curios Chronometer slot or no Chronometer in the hand");
                }
                player.getInventory().setItem(player.getInventory().getSelectedSlot(), ItemStack.EMPTY);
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
                        net.minecraft.resources.Identifier.parse(a[0]));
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
                                .append(',').append(level.getBiome(top).unwrapKey().map(k -> k.identifier().getPath()).orElse("?")).append('\n');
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
            case "occpentacle" -> {
                // occpentacle x y z: builds the Occultism Djinni Craft Pentacle (13x13) + 5 bowls stocked for Djinni Spirit Gem
                BlockPos o = pos(a, 0);
                String[] pat = {
                        "_____________",
                        "__XLXLXLXLX__",
                        "_XL_2___2_LX_",
                        "_L__WXXXW__L_",
                        "_X2WS1_1SW2X_",
                        "_L_X1S_S1X_L_",
                        "_X_X__0__X_X_",
                        "_L_X1S_S1X_L_",
                        "_X2WS1_1SW2X_",
                        "_L__WXXXW__L_",
                        "_XL_2___2_LX_",
                        "__XLXLXLXLX__",
                        "_____________"
                };
                Block otherstone = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:otherstone"));
                Block otherrock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:otherrock"));
                Block goldenBowl = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:golden_sacrificial_bowl"));
                Block bowl = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:sacrificial_bowl"));
                Block glyphW = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:chalk_glyph_white"));
                Block glyphS = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:chalk_glyph_light_gray"));
                Block glyphX = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:chalk_glyph_purple"));
                Block glyphL = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                        net.minecraft.resources.Identifier.parse("occultism:chalk_glyph_lime"));
                var signProp = glyphW.getStateDefinition().getProperty("sign") instanceof net.minecraft.world.level.block.state.properties.IntegerProperty ip ? ip : null;
                var facingProp = glyphW.getStateDefinition().getProperty("facing") instanceof net.minecraft.world.level.block.state.properties.EnumProperty<?> ep ? ep : null;
                BlockState candleLit = Blocks.PURPLE_CANDLE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true);

                for (int dx = -10; dx <= 10; dx++) {
                    for (int dz = -10; dz <= 10; dz++) {
                        boolean inFloor = Math.abs(dx) <= 6 && Math.abs(dz) <= 6;
                        Block floor = inFloor ? (((dx + dz) & 1) == 0 ? otherstone : otherrock) : Blocks.DEEPSLATE_TILES;
                        level.setBlock(o.offset(dx, -1, dz), floor.defaultBlockState(), 2);
                        for (int dy = 0; dy <= 6; dy++) {
                            level.setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                for (int row = 0; row < 13; row++) {
                    int dz = row - 6;
                    for (int col = 0; col < 13; col++) {
                        int dx = col - 6;
                        char ch = pat[row].charAt(col);
                        BlockPos p = o.offset(dx, 0, dz);
                        // Occultism chalk signs 1..14 are flat chalk runes; sign=0 is the 3D Modonomicon "!" preview marker!
                        int glyphIdx = 1 + Math.floorMod(row * 5 + col * 3, 14);
                        BlockState bs = switch (ch) {
                            case '0' -> goldenBowl.defaultBlockState();
                            case '1' -> candleLit;
                            case '2' -> Blocks.SKELETON_SKULL.defaultBlockState();
                            case 'W' -> glyphW.defaultBlockState();
                            case 'S' -> glyphS.defaultBlockState();
                            case 'X' -> glyphX.defaultBlockState();
                            case 'L' -> glyphL.defaultBlockState();
                            default -> null;
                        };
                        if (bs != null && signProp != null && bs.hasProperty(signProp)) {
                            bs = bs.setValue(signProp, glyphIdx);
                        }
                        if (bs != null && facingProp != null && bs.hasProperty(facingProp)) {
                            @SuppressWarnings("unchecked")
                            var dirProp = (net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction>) facingProp;
                            bs = bs.setValue(dirProp, net.minecraft.core.Direction.Plane.HORIZONTAL.stream()
                                    .skip(Math.floorMod(row + col, 4)).findFirst().orElse(net.minecraft.core.Direction.NORTH));
                        }
                        if (bs != null) {
                            level.setBlock(p, bs, 3);
                        }
                    }
                }
                // Place 5 sacrificial bowls on empty cells with exact Djinni Spirit Gem ingredients
                int[][] bowlOffsets = {{0, -2}, {-2, 0}, {2, 0}, {0, 2}, {0, -1}};
                Item[] bowlItems = {
                        ModItems.DJINNI_CRYO_SHACKLE.get(),
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                                net.minecraft.resources.Identifier.parse("occultism:spirit_attuned_gem")),
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                                net.minecraft.resources.Identifier.parse("occultism:spirit_attuned_gem")),
                        Items.PACKED_ICE,
                        Items.GOLD_INGOT
                };
                for (int i = 0; i < bowlOffsets.length; i++) {
                    BlockPos bp = o.offset(bowlOffsets[i][0], 0, bowlOffsets[i][1]);
                    level.setBlock(bp, bowl.defaultBlockState(), 3);
                    var h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                            bp, net.minecraft.core.Direction.UP);
                    if (h != null) {
                        com.golemlogix.system.Transfers.insertItem(h, new ItemStack(bowlItems[i]), false, false);
                    }
                    BlockEntity bowlBe = level.getBlockEntity(bp);
                    if (bowlBe != null) {
                        bowlBe.setChanged();
                        try {
                            bowlBe.getClass().getMethod("markNetworkDirty").invoke(bowlBe);
                        } catch (ReflectiveOperationException ignored) {
                        }
                        BlockState bowlState = level.getBlockState(bp);
                        level.sendBlockUpdated(bp, bowlState, bowlState, 3);
                    }
                }
                log.accept("occpentacle built at " + o);
            }
            case "occpentacle_status" -> {
                // occpentacle_status x y z [setTime]
                BlockPos o = pos(a, 0);
                BlockEntity be = level.getBlockEntity(o);
                if (be == null) {
                    log.accept("occpentacle_status: no BE at " + o);
                    break;
                }
                try {
                    Class<?> cls = be.getClass();
                    boolean active = cls.getField("ritualActive").getBoolean(be);
                    int time = cls.getField("currentTime").getInt(be);
                    Object rem = cls.getField("remainingAdditionalIngredients").get(be);
                    int remSize = rem instanceof java.util.List<?> l ? l.size() : -1;
                    if (a.length > 3) {
                        int nextTime = Integer.parseInt(a[3]);
                        cls.getField("currentTime").setInt(be, nextTime);
                        be.setChanged();
                        try {
                            cls.getMethod("markNetworkDirty").invoke(be);
                        } catch (ReflectiveOperationException ignored) {
                        }
                        BlockState st = level.getBlockState(o);
                        level.sendBlockUpdated(o, st, st, 3);
                        time = nextTime;
                    }
                    log.accept("occpentacle_status active=" + active + " time=" + time + " rem=" + remSize);
                } catch (ReflectiveOperationException e) {
                    log.accept("occpentacle_status ERR: " + e.getMessage());
                }
            }
            case "occpentacle_flash" -> {
                // occpentacle_flash x y z [ignite|finish]: emits dramatic ritual particles on the center bowl and lifts forged gem into view
                BlockPos o = pos(a, 0);
                String mode = a.length > 3 ? a[3] : "ignite";
                double cx = o.getX() + 0.5, cy = o.getY() + 0.65, cz = o.getZ() + 0.5;
                if ("finish".equals(mode)) {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, cx, cy + 0.15, cz, 28, 0.25, 0.25, 0.25, 0.04);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, cx, cy + 0.25, cz, 20, 0.20, 0.30, 0.20, 0.05);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, cx, cy + 0.2, cz, 2, 0.05, 0.05, 0.05, 0.0);
                    for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(o).inflate(6.0),
                            e -> e.getItem().is(ModItems.DJINNI_SPIRIT_GEM.get()))) {
                        item.teleportTo(cx, o.getY() + 0.90, cz);
                        item.setDeltaMovement(0.0, 0.18, 0.0);
                        item.setPickUpDelay(300);
                        item.hurtMarked = true;
                    }
                } else {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 20, 0.18, 0.16, 0.18, 0.03);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, cx, cy + 0.05, cz, 12, 0.16, 0.12, 0.16, 0.02);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL, cx, cy + 0.2, cz, 24, 0.35, 0.25, 0.35, 0.15);
                }
            }
            case "occfilmsetup" -> {
                // occfilmsetup x y z: sets up 4 active Prometheus Cages (27..36) + active Ouija Board (56)
                net.minecraft.core.Direction facing = net.minecraft.core.Direction.NORTH;
                for (int dx = 22; dx <= 42; dx++) {
                    for (int dz = -10; dz <= 10; dz++) {
                        level.setBlock(new BlockPos(dx, -61, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
                        for (int dy = -60; dy <= -55; dy++) {
                            level.setBlock(new BlockPos(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                int[] cageXs = {27, 30, 33, 36};
                Item[] cageGems = {
                        ModItems.FOLIOT_SPIRIT_GEM.get(),
                        ModItems.DJINNI_SPIRIT_GEM.get(),
                        ModItems.AFRIT_SPIRIT_GEM.get(),
                        ModItems.MARID_SPIRIT_GEM.get()
                };
                int[] cageCoproc = {2, 2, 2, 4};
                for (int i = 0; i < cageXs.length; i++) {
                    BlockPos cp = new BlockPos(cageXs[i], -60, 0);
                    BlockPos jp = new BlockPos(cageXs[i], -60, 1);
                    com.golemlogix.blocks.PrometheusCageBlock.place(level, cp, facing, ModBlocks.PROMETHEUS_CAGE.get());
                    com.golemlogix.blocks.CryoJarBlock.place(level, jp, facing, ModBlocks.CRYO_SOURCE_JAR.get());
                    if (level.getBlockEntity(jp) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                        je.fill(1000, false);
                        level.sendBlockUpdated(jp, level.getBlockState(jp), level.getBlockState(jp), 3);
                    }
                    if (level.getBlockEntity(cp) instanceof com.golemlogix.blockentity.PrometheusCageBlockEntity cage) {
                        cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_ACTIVE,
                                new ItemStack(cageGems[i]));
                        cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), cageCoproc[i]));
                        cage.setChanged();
                        level.sendBlockUpdated(cp, level.getBlockState(cp), level.getBlockState(cp), 3);
                    }
                }
                for (int dx = 50; dx <= 64; dx++) {
                    for (int dz = -10; dz <= 10; dz++) {
                        level.setBlock(new BlockPos(dx, -61, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
                        for (int dy = -60; dy <= -55; dy++) {
                            level.setBlock(new BlockPos(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                BlockPos op = new BlockPos(56, -60, 0);
                com.golemlogix.blocks.OuijaBoardBlock.place(level, op, facing, ModBlocks.OUIJA_BOARD.get());
                com.golemlogix.blocks.CryoJarBlock.place(level, new BlockPos(56, -60, 1), facing, ModBlocks.CRYO_SOURCE_JAR.get());
                level.setBlock(new BlockPos(56, -60, 2), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                if (level.getBlockEntity(new BlockPos(56, -60, 1)) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(18000, false);
                    level.sendBlockUpdated(new BlockPos(56, -60, 1), level.getBlockState(new BlockPos(56, -60, 1)), level.getBlockState(new BlockPos(56, -60, 1)), 3);
                }
                if (level.getBlockEntity(op) instanceof com.golemlogix.blockentity.OuijaBoardBlockEntity ouija) {
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_IGNITER,
                            new ItemStack(Items.FLINT_AND_STEEL));
                    Item datura = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                            net.minecraft.resources.Identifier.parse("occultism:datura"));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_CATALYST,
                            new ItemStack(datura, 64));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_INPUT,
                            new ItemStack(ModItems.FLATTENED_CRYO_SUBSTRATE.get(), 64));
                    ouija.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 2));
                    ouija.setChanged();
                    level.sendBlockUpdated(op, level.getBlockState(op), level.getBlockState(op), 3);
                }
                log.accept("occfilmsetup complete");
            }
            case "occguirollover" -> {
                // occguirollover x y z: sets near-shatter Foliot + Unbreaking Djinni queue in Cage 1 & restocks Ouija w/ 3 Co-Processors
                BlockPos j1 = new BlockPos(27, -60, 1);
                com.golemlogix.blocks.CryoJarBlock.place(level, j1, net.minecraft.core.Direction.NORTH, ModBlocks.CRYO_SOURCE_JAR.get());
                if (level.getBlockEntity(j1) instanceof com.golemlogix.blockentity.CryoJarBlockEntity je) {
                    je.fill(500, false);
                    level.sendBlockUpdated(j1, level.getBlockState(j1), level.getBlockState(j1), 3);
                }
                BlockPos c1 = new BlockPos(27, -60, 0);
                if (level.getBlockEntity(c1) instanceof com.golemlogix.blockentity.PrometheusCageBlockEntity cage) {
                    ItemStack foliot = new ItemStack(ModItems.FOLIOT_SPIRIT_GEM.get());
                    foliot.setDamageValue(146);
                    ItemStack djinni = new ItemStack(ModItems.DJINNI_SPIRIT_GEM.get());
                    var enchReg = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                    djinni.enchant(enchReg.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 3);
                    cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_ACTIVE, foliot);
                    cage.getGems().setItem(com.golemlogix.blockentity.PrometheusCageBlockEntity.SLOT_QUEUE, djinni);
                    cage.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 4));
                    cage.setChanged();
                    level.sendBlockUpdated(c1, level.getBlockState(c1), level.getBlockState(c1), 3);
                }
                BlockPos op = new BlockPos(56, -60, 0);
                if (level.getBlockEntity(op) instanceof com.golemlogix.blockentity.OuijaBoardBlockEntity ouija) {
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_IGNITER,
                            new ItemStack(Items.FLINT_AND_STEEL));
                    Item datura = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                            net.minecraft.resources.Identifier.parse("occultism:datura"));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_CATALYST,
                            new ItemStack(datura, 64));
                    ouija.getInventory().setItem(com.golemlogix.blockentity.OuijaBoardBlockEntity.SLOT_INPUT,
                            new ItemStack(ModItems.FLATTENED_CRYO_SUBSTRATE.get(), 32));
                    for (int s = 0; s < 3; s++) {
                        ouija.getUpgrades().setItem(s, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get()));
                    }
                    ouija.setChanged();
                    level.sendBlockUpdated(op, level.getBlockState(op), level.getBlockState(op), 3);
                }
                log.accept("occguirollover complete");
            }
            case "v260stage" -> {
                // Builds a crisp workshop staging area for all 5 v2.6.0 1080p screenshots:
                // 1) Copper Reel Rewinder at (5, -60, 10) facing NORTH
                // 2) 2x2 Copper Drive Bay at (12, -60, 10) facing NORTH (occupies x=11..12, y=-60..-59, z=10)
                //    with Cryo-Void Relief Valve mounted flush at (10, -60, 10) facing WEST (viewer's right side)
                // 3) Display pedestal + Stamping Gateway at (17..19, -60, 10) with GlowItemFrame holding Brass Setting Caliper
                for (int x = 1; x <= 23; x++) {
                    for (int z = 3; z <= 17; z++) {
                        Block floor = ((x + z) & 1) == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
                        level.setBlock(new BlockPos(x, -61, z), floor.defaultBlockState(), 3);
                        for (int y = -60; y <= -54; y++) {
                            level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
                // Subtle deepslate brick backdrop wall far enough behind machines
                for (int x = 1; x <= 23; x++) {
                    for (int y = -60; y <= -56; y++) {
                        level.setBlock(new BlockPos(x, y, 16), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                    }
                }
                // Remove old item frames in staging zone
                for (var frame : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,
                        new net.minecraft.world.phys.AABB(1, -61, 3, 24, -54, 17))) {
                    frame.discard();
                }

                // Starter Atlas Tower at (14, -60, 13)
                BlockPos bushing = new BlockPos(14, -60, 13);
                level.setBlock(bushing, ModBlocks.CABLE_BUSHING.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(1), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(2), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(3), ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(3).south(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);

                // Snow Pipe network spine behind machines at z=13, branches to Rewinder (x=5) and Drive Bay (x=12)
                for (int x = 5; x <= 13; x++) {
                    level.setBlock(new BlockPos(x, -60, 13), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                }
                for (int z = 11; z <= 12; z++) {
                    level.setBlock(new BlockPos(5, -60, z), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                    level.setBlock(new BlockPos(12, -60, z), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                }

                // 1) Copper Reel Rewinder at (5, -60, 10) facing NORTH
                BlockPos rewPos = new BlockPos(5, -60, 10);
                level.setBlock(rewPos, ModBlocks.COPPER_REEL_REWINDER.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.ReelRewinderBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                if (level.getBlockEntity(rewPos) instanceof com.golemlogix.blockentity.ReelRewinderBlockEntity rew) {
                    rew.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 28));
                    rew.getUpgrades().setItem(1, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
                    rew.setDirectionMode(com.golemlogix.blockentity.ReelRewinderBlockEntity.REEL_TO_NETWORK);
                    rew.setCompletionPolicy(com.golemlogix.blockentity.ReelRewinderBlockEntity.WHEN_DONE);
                    ItemStack activeDisk = new ItemStack(ModItems.COPPER_DISK_256K.get());
                    com.golemlogix.system.DiskStorage.insertItem(activeDisk, new ItemStack(Items.COBBLESTONE, 140_000), false);
                    rew.getActive().setItem(0, activeDisk);
                    ItemStack in1 = new ItemStack(ModItems.COPPER_DISK_64K.get());
                    com.golemlogix.system.DiskStorage.insertItem(in1, new ItemStack(Items.IRON_INGOT, 16_000), false);
                    rew.getInput().setItem(0, in1);
                    ItemStack in2 = new ItemStack(ModItems.FLUID_DISK_64K.get());
                    com.golemlogix.system.DiskStorage.insertFluid(in2, new net.neoforged.neoforge.fluids.FluidStack(
                            net.minecraft.world.level.material.Fluids.WATER, 24_000), false);
                    rew.getInput().setItem(1, in2);
                    rew.getOutput().setItem(0, new ItemStack(ModItems.COPPER_DISK_4K.get()));
                    rew.setChanged();
                }

                // 2) 2x2 Copper Drive Bay at (12, -60, 10) facing NORTH (occupies x=11..12, y=-60..-59, z=10)
                BlockPos bayPos = new BlockPos(12, -60, 10);
                com.golemlogix.blocks.CopperDriveBayBlock.place(level, bayPos, net.minecraft.core.Direction.NORTH);
                stock(level, bayPos);
                if (level.getBlockEntity(bayPos) instanceof CopperDriveBayBlockEntity bay) {
                    // Fill item disks in cabinet nearly full so sight-tube fill gauges glow vividly and
                    // v260pulse leaves the Rewinder actively mid-rewind (~53%) instead of instantly emptying.
                    for (int i = 0; i < CopperDriveBayBlockEntity.SLOTS; i++) {
                        ItemStack d = bay.getContainer().getItem(i);
                        if (com.golemlogix.system.DiskStorage.isItemDisk(d)) {
                            int cap = com.golemlogix.system.DiskStorage.capacity(d);
                            com.golemlogix.system.DiskStorage.insertItem(d, new ItemStack(Items.IRON_INGOT, cap), false);
                        } else if (com.golemlogix.system.DiskStorage.isFluidDisk(d)) {
                            int cap = com.golemlogix.system.DiskStorage.capacity(d);
                            com.golemlogix.system.DiskStorage.insertFluid(d,
                                    new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, cap * 3 / 4), false);
                        }
                    }
                    bay.setChanged();
                }

                // Cryo-Void Relief Valve mounted flush on WEST wall of cabinet at (10, -60, 10) facing WEST
                BlockPos valvePos = new BlockPos(10, -60, 10);
                level.setBlock(valvePos, ModBlocks.CRYO_VOID_VALVE.get().defaultBlockState()
                        .setValue(com.golemlogix.blocks.CryoVoidValveBlock.FACING, net.minecraft.core.Direction.WEST)
                        .setValue(com.golemlogix.blocks.CryoVoidValveBlock.ATTACHED, true)
                        .setValue(com.golemlogix.blocks.GolemProperties.ACTIVE, true), 3);
                if (level.getBlockEntity(valvePos) instanceof com.golemlogix.blockentity.CryoVoidValveBlockEntity valve) {
                    ItemStack partDisk = new ItemStack(ModItems.COPPER_DISK_64K.get());
                    java.util.List<ItemStack> filters = new java.util.ArrayList<>(java.util.Collections.nCopies(
                            com.golemlogix.data.DiskPartitionData.SLOTS, ItemStack.EMPTY));
                    Item[] sampleItems = {
                            Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.NETHERRACK, Items.DIRT, Items.GRAVEL,
                            Items.SAND, Items.FLINT, Items.ROTTEN_FLESH, Items.BONE,
                            Items.STRING, Items.SPIDER_EYE, Items.ARROW, Items.GUNPOWDER, Items.COPPER_INGOT,
                            Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.DIAMOND
                    };
                    for (int i = 0; i < sampleItems.length; i++) {
                        filters.set(i, new ItemStack(sampleItems[i]));
                    }
                    filters.set(18, com.golemlogix.system.Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), net.minecraft.tags.ItemTags.PLANKS));
                    // Mark first 9 bulk farm items (slots 0..8) + slots 9..11 for Void Overflow (glowing purple-cyan border)
                    long voidMask = 0x0FFFL;
                    com.golemlogix.system.DiskStorage.setPartition(partDisk,
                            new com.golemlogix.data.DiskPartitionData(filters, voidMask, true));
                    valve.getDiskSlot().setItem(0, partDisk);
                    valve.onVoided(64);
                    valve.setChanged();
                }

                // 3) Caliper display pedestal at (18, -60, 10) + Stamping Gateway at (17, -60, 10)
                BlockPos provPos = new BlockPos(17, -60, 10);
                level.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
                if (level.getBlockEntity(provPos) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity prov) {
                    prov.setOutput(com.golemlogix.blocks.ProviderOutput.EAST);
                    prov.setBlocking(true);
                    prov.getUpgrades().setItem(0, new ItemStack(ModItems.REDSTONE_MODULE.get(), 1));
                    prov.menuData().set(1, com.golemlogix.upgrade.RedstoneMode.LOW.ordinal());
                }
                level.setBlock(new BlockPos(19, -60, 10), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                level.setBlock(new BlockPos(19, -59, 10), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);

                // Configure a Brass Setting Caliper with rich copied settings (Copper Reel Rewinder + 28x Accelerators + Redstone)
                ItemStack caliper = new ItemStack(ModItems.BRASS_SETTING_CALIPER.get());
                var rewTarget = com.golemlogix.system.CaliperTransfers.resolveTarget(level, rewPos);
                if (rewTarget != null && level.getBlockEntity(rewPos) instanceof com.golemlogix.blockentity.ReelRewinderBlockEntity rbe) {
                    rbe.redstone().setMode(com.golemlogix.upgrade.RedstoneMode.HIGH);
                    var snap = com.golemlogix.system.CaliperTransfers.capture(level, rewTarget);
                    caliper.set(com.golemlogix.init.ModDataComponents.CALIPER_SETTINGS.get(), snap);
                    rbe.redstone().setMode(com.golemlogix.upgrade.RedstoneMode.IGNORE);
                }
                // Also a second Caliper holding Stamping Gateway (ProviderOutput.EAST + RedstoneMode.LOW)
                ItemStack caliperProv = new ItemStack(ModItems.BRASS_SETTING_CALIPER.get());
                var provTarget = com.golemlogix.system.CaliperTransfers.resolveTarget(level, provPos);
                if (provTarget != null) {
                    caliperProv.set(com.golemlogix.init.ModDataComponents.CALIPER_SETTINGS.get(),
                            com.golemlogix.system.CaliperTransfers.capture(level, provTarget));
                }

                // Glow Item Frame on NORTH face of (19, -59, 10) at (19, -59, 9) showcasing crisp un-glinted 3D voxel caliper
                var frame = new net.minecraft.world.entity.decoration.GlowItemFrame(
                        level, new BlockPos(19, -59, 9), net.minecraft.core.Direction.NORTH);
                frame.setItem(new ItemStack(ModItems.BRASS_SETTING_CALIPER.get()), false);
                frame.setInvisible(true);
                level.addFreshEntity(frame);

                player.getInventory().clearContent();
                player.getInventory().setItem(0, caliper);
                player.getInventory().setItem(1, caliperProv);
                player.getInventory().setSelectedSlot(0);

                refresh(level, bushing.above(3));
                log.accept("v260stage built");
            }
            case "v260pulse" -> {
                // Keep rewinder visibly active (spinning reels + ~53% active disk) and valve venting right before screenshots
                BlockPos rewPos = new BlockPos(5, -60, 10);
                BlockPos bayPos = new BlockPos(12, -60, 10);
                BlockPos valvePos = new BlockPos(10, -60, 10);
                if (level.getBlockEntity(bayPos) instanceof CopperDriveBayBlockEntity bay) {
                    // Leave exactly 82,144 space on slot 5 so the 28-speed Rewinder transfers for 2 ticks
                    // (triggering full active spin + VISUAL_HOLD_TICKS) and settles with active disk at ~53% full!
                    ItemStack sink = new ItemStack(ModItems.COPPER_DISK_256K.get());
                    com.golemlogix.system.DiskStorage.insertItem(sink, new ItemStack(Items.COBBLESTONE, 180_000), false);
                    bay.getContainer().setItem(5, sink);
                    bay.setChanged();
                }
                if (level.getBlockEntity(rewPos) instanceof com.golemlogix.blockentity.ReelRewinderBlockEntity rew) {
                    ItemStack activeDisk = new ItemStack(ModItems.COPPER_DISK_256K.get());
                    com.golemlogix.system.DiskStorage.insertItem(activeDisk, new ItemStack(Items.COBBLESTONE, 220_000), false);
                    rew.getActive().setItem(0, activeDisk);
                    rew.getInput().setItem(0, new ItemStack(ModItems.COPPER_DISK_64K.get()));
                    rew.getInput().setItem(1, new ItemStack(ModItems.FLUID_DISK_64K.get()));
                    rew.getOutput().clearContent();
                    rew.getOutput().setItem(0, new ItemStack(ModItems.COPPER_DISK_4K.get()));
                    rew.wake();
                    rew.setChanged();
                }
                if (level.getBlockEntity(valvePos) instanceof com.golemlogix.blockentity.CryoVoidValveBlockEntity valve) {
                    valve.onVoided(64);
                }
                log.accept("v260pulse fired");
            }
            case "qolwave1" -> {
                // Clean showcase for QoL Wave 1 screenshots (Perforator x2/2, Gateway inline rename, Concentrator Mana Saturator + Ping, Through-wall Ping)
                for (int x = 32; x <= 56; x++) {
                    for (int z = 32; z <= 56; z++) {
                        level.setBlock(new BlockPos(x, -61, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                        for (int y = -60; y <= -52; y++) {
                            level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
                // Starter Atlas Tower at (42, -60, 44) powered by Creative Source Jar
                BlockPos bushing = new BlockPos(42, -60, 44);
                level.setBlock(bushing, ModBlocks.CABLE_BUSHING.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(1), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(2), ModBlocks.ATLAS_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(3), ModBlocks.ATLAS_CORE.get().defaultBlockState(), 3);
                level.setBlock(bushing.above(3).north(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(41, -60, 44), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(43, -60, 44), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(42, -60, 43), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);

                // 1. Copper Card Perforator at (40, -60, 44) with unpacked Processing batch recipe
                BlockPos encPos = new BlockPos(40, -60, 44);
                level.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                if (level.getBlockEntity(encPos) instanceof com.golemlogix.blockentity.PatternEncoderBlockEntity enc) {
                    enc.data().set(0, com.golemlogix.data.PatternData.Mode.PROCESSING.ordinal());
                    enc.data().set(1, 0);
                    enc.getItems().clearContent();
                    enc.getItems().setItem(0, new ItemStack(Items.RAW_IRON, 8));
                    enc.getItems().setItem(1, com.golemlogix.items.FluidGhostItem.of(
                            new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000)));
                    enc.getItems().setItem(2, new ItemStack(Items.COAL, 4));
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.OUT_START, new ItemStack(Items.IRON_INGOT, 16));
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.OUT_START + 1, new ItemStack(Items.COPPER_INGOT, 4));
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_IN,
                            new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 16));
                    enc.getItems().setItem(com.golemlogix.menu.PatternEncoderMenu.CARD_OUT,
                            card(new com.golemlogix.data.PatternData(
                                    com.golemlogix.data.PatternData.Mode.PROCESSING,
                                    List.of(new ItemStack(Items.RAW_IRON, 8),
                                            com.golemlogix.items.FluidGhostItem.of(
                                                    new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000)),
                                            new ItemStack(Items.COAL, 4)),
                                    List.of(new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.COPPER_INGOT, 4)),
                                    List.of())));
                    enc.setChanged();
                }

                // 2. Cryo Schematic Concentrator at (42, -60, 42)
                BlockPos concPos = new BlockPos(42, -60, 42);
                level.setBlock(concPos, ModBlocks.SCHEMATIC_CONCENTRATOR.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);

                // 3. Assembled Mana Saturator at controller (47, -58, 44) + Stamping Gateway against wing at (45, -59, 44)
                BlockPos satCtl = new BlockPos(47, -58, 44);
                for (int i = 0; i < com.golemlogix.system.SaturatorStructure.CELLS; i++) {
                    BlockState s = com.golemlogix.system.SaturatorStructure.required(i).defaultBlockState();
                    if (i == com.golemlogix.system.SaturatorStructure.CONTROLLER) {
                        s = s.setValue(com.golemlogix.blocks.ManaSaturatorBlock.FACING, net.minecraft.core.Direction.NORTH);
                    }
                    level.setBlock(com.golemlogix.system.SaturatorStructure.cellPos(satCtl, net.minecraft.core.Direction.NORTH, i), s, 3);
                }
                com.golemlogix.system.SaturatorStructure.form(level, satCtl, net.minecraft.core.Direction.NORTH);
                level.setBlock(new BlockPos(44, -60, 44), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(45, -60, 44), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                BlockPos satProvPos = new BlockPos(45, -59, 44);
                level.setBlock(satProvPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
                if (level.getBlockEntity(satProvPos) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity sp) {
                    sp.setCustomName(net.minecraft.network.chat.Component.literal("Plate Press #1"));
                    sp.getContainer().setItem(0, card(new com.golemlogix.data.PatternData(
                            false,
                            List.of(new ItemStack(Items.IRON_BLOCK)),
                            List.of(new ItemStack(ModItems.FLATTENED_IRON_CORE.get(), 2)))));
                    sp.getContainer().setItem(1, card(new com.golemlogix.data.PatternData(
                            false,
                            List.of(new ItemStack(Items.COPPER_BLOCK)),
                            List.of(new ItemStack(ModItems.FLATTENED_COPPER_MATRIX.get(), 2)))));
                    sp.setChanged();
                }

                // 4. Solid Deepslate Bricks wall at z=48 hiding a named Stamping Gateway + Blast Furnace behind it at (42, -60, 51)
                for (int x = 34; x <= 52; x++) {
                    for (int y = -60; y <= -54; y++) {
                        Block wallBlock = (y == -60 || y == -54 || x == 34 || x == 52 || x == 39 || x == 45)
                                ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS;
                        level.setBlock(new BlockPos(x, y, 48), wallBlock.defaultBlockState(), 3);
                    }
                }
                // Warm lanterns mounted along the viewer side of the deepslate wall for crisp depth readability
                level.setBlock(new BlockPos(39, -57, 47), Blocks.WALL_TORCH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                level.setBlock(new BlockPos(45, -57, 47), Blocks.WALL_TORCH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                // Subfloor Snow Pipe connecting the hidden gateway at (42, -60, 51) to the Atlas Tower without piercing the wall
                level.setBlock(new BlockPos(43, -61, 44), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                for (int z = 45; z <= 51; z++) {
                    level.setBlock(new BlockPos(43, -61, z), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                }
                level.setBlock(new BlockPos(42, -61, 51), ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState(), 3);
                BlockPos hiddenProvPos = new BlockPos(42, -60, 51);
                level.setBlock(hiddenProvPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(43, -60, 51), Blocks.BLAST_FURNACE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                if (level.getBlockEntity(hiddenProvPos) instanceof com.golemlogix.blockentity.PatternProviderBlockEntity hp) {
                    hp.setCustomName(net.minecraft.network.chat.Component.literal("Ore Smelter #1"));
                    hp.getContainer().setItem(0, card(new com.golemlogix.data.PatternData(
                            false, List.of(new ItemStack(Items.RAW_IRON, 8)), List.of(new ItemStack(Items.IRON_INGOT, 8)))));
                    hp.getContainer().setItem(1, card(new com.golemlogix.data.PatternData(
                            false, List.of(new ItemStack(Items.RAW_GOLD, 8)), List.of(new ItemStack(Items.GOLD_INGOT, 8)))));
                    hp.getContainer().setItem(2, card(new com.golemlogix.data.PatternData(
                            false, List.of(new ItemStack(Items.RAW_COPPER, 8)), List.of(new ItemStack(Items.COPPER_INGOT, 8)))));
                    hp.setChanged();
                }

                refresh(level, bushing.above(3));
                log.accept("qolwave1 built");
            }
            case "qolwave2" -> {
                // qolwave2: Deepslate workshop with powered Atlas Core, Copper Reel Cabinet, Eternal Frost Resonator,
                // Stamping Gateway + Blast Furnace, Glow Item Frame showcase wall for Diamond-Dusted Punch Card (1B)
                // and Aetherial Aspirator (3B), plus configured hotbar items for all 5 Wave 2 screenshots.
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
                // Seed storage disk in cabinet with rich workshop materials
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
                // Display both 32x32 items large side-by-side in Glow Item Frames facing South (+Z)
                var cardFrame = new net.minecraft.world.entity.decoration.GlowItemFrame(
                        level, new BlockPos(ox - 1, oy + 1, oz - 4), net.minecraft.core.Direction.SOUTH);
                cardFrame.setItem(new ItemStack(ModItems.DIAMOND_PUNCH_CARD.get()), false);
                level.addFreshEntity(cardFrame);
                var aspFrame = new net.minecraft.world.entity.decoration.GlowItemFrame(
                        level, new BlockPos(ox, oy + 1, oz - 4), net.minecraft.core.Direction.SOUTH);
                aspFrame.setItem(new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()), false);
                level.addFreshEntity(aspFrame);

                // Build encoded Diamond-Dusted Punch Card (Blast Furnace: Raw Iron x8 -> UP, Coal x1 -> NORTH -> Iron Ingot x8)
                var blastPattern = new com.golemlogix.data.PatternData(
                        com.golemlogix.data.PatternData.Mode.PROCESSING,
                        List.of(new ItemStack(Items.RAW_IRON, 8), new ItemStack(Items.COAL, 1)),
                        List.of(new ItemStack(Items.IRON_INGOT, 8)),
                        List.of(),
                        List.of("up", "north"));
                ItemStack encodedDiamondCard = com.golemlogix.items.CopperPunchCardItem.written(
                        ModItems.DIAMOND_PUNCH_CARD.get(), blastPattern);

                // Build configured Aetherial Aspirator (Active, Radius 11m, Golem ON, Allow, Fuzzy, populated 9x6 filters)
                List<ItemStack> filterSlots = new java.util.ArrayList<>(com.golemlogix.data.AspiratorConfigData.SLOTS);
                for (int i = 0; i < com.golemlogix.data.AspiratorConfigData.SLOTS; i++) {
                    filterSlots.add(ItemStack.EMPTY);
                }
                filterSlots.set(0, com.golemlogix.system.Fuzzy.withTag(new ItemStack(Items.RAW_IRON),
                        net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                                net.minecraft.resources.Identifier.parse("c:raw_materials"))));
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
                                net.minecraft.resources.Identifier.parse("minecraft:logs"))));
                filterSlots.set(10, new ItemStack(Items.QUARTZ));
                filterSlots.set(11, new ItemStack(Items.ANCIENT_DEBRIS));
                filterSlots.set(12, new ItemStack(Items.ENDER_PEARL));
                filterSlots.set(13, new ItemStack(Items.BLAZE_ROD));
                ItemStack aspiratorMod = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
                com.golemlogix.items.AetherialAspiratorItem.setConfig(aspiratorMod,
                        new com.golemlogix.data.AspiratorConfigData(filterSlots, false, true, true, 11, true));

                // Bind Portable Chronometer (Cross-Dimensional tier, full charge, Resonator linked) and slot Aspirator
                ItemStack chrono = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
                chrono.set(com.golemlogix.init.ModDataComponents.BOUND_CORE.get(),
                        net.minecraft.core.GlobalPos.of(level.dimension(), corePos));
                chrono.set(com.golemlogix.init.ModDataComponents.WIRELESS_TIER.get(), 2);
                com.golemlogix.items.PortableChronometerItem.setCharge(chrono, com.golemlogix.items.PortableChronometerItem.MAX_CHARGE);
                com.golemlogix.items.PortableChronometerItem.setResonator(chrono, true);
                com.golemlogix.items.PortableChronometerItem.setAspirator(chrono, aspiratorMod);

                // Populate player hotbar & inventory cleanly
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
                player.getInventory().setSelectedSlot(0);
                player.inventoryMenu.broadcastChanges();
                log.accept("qolwave2 built at (" + ox + "," + oy + "," + oz + ")");
            }
            case "qol2_select_slot" -> {
                int slot = Integer.parseInt(a[0]);
                player.getInventory().setSelectedSlot(slot);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(slot));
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
            case "ifacemagnet" -> {
                BlockPos ifacePos = pos(a, 0);
                for (int dx = -8; dx <= 6; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        Block floor = ((dx + dz) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
                        level.setBlock(ifacePos.offset(dx, -1, dz), floor.defaultBlockState(), 3);
                    }
                }
                BlockPos arrayBase = ifacePos.offset(-4, 0, -1);
                for (AtlasBlueprint.Cell c : AtlasBlueprint.cells(AtlasBlueprint.Variant.FULL)) {
                    level.setBlock(arrayBase.offset(c.dx(), c.dy(), c.dz()), c.state(), 3);
                }
                level.setBlock(arrayBase.below(), ModBlocks.CREATIVE_SOURCE_JAR.get().defaultBlockState(), 3);
                BlockPos bayPos = arrayBase.offset(-3, 0, 0);
                com.golemlogix.blocks.CopperDriveBayBlock.place(level, bayPos, net.minecraft.core.Direction.SOUTH);
                stock(level, bayPos);
                BlockPos p0 = arrayBase.offset(-2, 0, 0);
                BlockPos p1 = arrayBase.offset(2, 0, 1);
                BlockPos p2 = arrayBase.offset(3, 0, 1);
                var pipeBlock = ModBlocks.BASIC_SNOW_PIPE.get();
                level.setBlock(p0, pipeBlock.defaultBlockState(), 3);
                level.setBlock(p1, pipeBlock.defaultBlockState(), 3);
                level.setBlock(p2, pipeBlock.defaultBlockState(), 3);
                level.setBlock(ifacePos, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState(), 3);
                level.setBlock(p0, pipeBlock.relink(level.getBlockState(p0), level, p0), 3);
                level.setBlock(p1, pipeBlock.relink(level.getBlockState(p1), level, p1), 3);
                level.setBlock(p2, pipeBlock.relink(level.getBlockState(p2), level, p2), 3);
                refresh(level, arrayBase.above(3));
                if (level.getBlockEntity(ifacePos) instanceof com.golemlogix.blockentity.InterfaceBlockEntity ibe) {
                    ItemStack asp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
                    com.golemlogix.data.AspiratorConfigData cfg = new com.golemlogix.data.AspiratorConfigData(
                            List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.AMETHYST_SHARD)),
                            false, true, true, 7, true);
                    com.golemlogix.items.AetherialAspiratorItem.setConfig(asp, cfg);
                    ibe.getAspirator().setItem(0, asp);
                    ibe.getUpgrades().setItem(0, new ItemStack(ModItems.COMPRESSED_COPROCESSOR.get(), 2));
                    for (int s = 0; s < ibe.getUpgrades().getContainerSize(); s++) {
                        if (ibe.getUpgrades().canPlaceItem(s, new ItemStack(ModItems.REDSTONE_MODULE.get()))) {
                            ibe.getUpgrades().setItem(s, new ItemStack(ModItems.REDSTONE_MODULE.get()));
                            break;
                        }
                    }
                    ibe.menuData().set(0, com.golemlogix.upgrade.RedstoneMode.IGNORE.ordinal());
                }
                log.accept("ifacemagnet built at " + ifacePos);
            }
            case "ifacemagnet_drops" -> {
                BlockPos ifacePos = pos(a, 0);
                Item[] samples = {Items.DIAMOND, Items.GOLD_INGOT, Items.AMETHYST_SHARD, Items.DIAMOND, Items.GOLD_INGOT};
                double[][] offsets = {{1.8, 0.3, 1.4}, {2.4, 0.3, 0.8}, {1.5, 0.3, 2.0}, {2.1, 0.3, 1.6}, {1.2, 0.3, 1.2}};
                for (int i = 0; i < samples.length; i++) {
                    var ent = new net.minecraft.world.entity.item.ItemEntity(
                            level,
                            ifacePos.getX() + 0.5 + offsets[i][0],
                            ifacePos.getY() + offsets[i][1],
                            ifacePos.getZ() + 0.5 + offsets[i][2],
                            new ItemStack(samples[i], 4));
                    ent.setDeltaMovement(0, 0, 0);
                    ent.setNoPickUpDelay();
                    level.addFreshEntity(ent);
                }
                log.accept("ifacemagnet_drops spawned near " + ifacePos);
            }
            case "surface" -> {
                // surface x z [x z ...]: the height and the block on top
                for (int i = 0; i + 1 < a.length; i += 2) {
                    int x = Integer.parseInt(a[i]), z = Integer.parseInt(a[i + 1]);
                    int y = level.getChunk(x >> 4, z >> 4).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            x & 15, z & 15);
                    log.accept("surface " + x + " " + z + ": y=" + y + " " + level.getBlockState(new BlockPos(x, y, z)).getBlock()
                            + " biome " + level.getBiome(new BlockPos(x, y, z)).unwrapKey().map(k -> k.identifier().getPath()).orElse("?"));
                }
            }
            default -> throw new IllegalArgumentException("unknown hook " + name);
        }
    }

    /** "minecraft:glass*2#c:glass_blocks": an item ghost with a count and a fuzzy tag. */
    private static ItemStack ghostSpec(String spec) {
        if (spec.equals("-")) {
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
        ItemStack s;
        if (spec.startsWith("fluid:")) {
            var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(spec.substring(6)));
            s = com.golemlogix.items.FluidGhostItem.of(new net.neoforged.neoforge.fluids.FluidStack(fluid, count));
        } else {
            s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(spec)), count);
        }
        return tag == null ? s : com.golemlogix.system.Fuzzy.withTag(s,
                net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.parse(tag)));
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

    private static ItemStack craftingCard(ServerLevel level, Item... items) {
        java.util.List<ItemStack> grid = new java.util.ArrayList<>(9);
        for (int k = 0; k < 9; k++) {
            grid.add(k < items.length && items[k] != null ? new ItemStack(items[k]) : ItemStack.EMPTY);
        }
        List<ItemStack> out = com.golemlogix.crafting.CraftingJob.craftResult(level, grid);
        if (out == null || out.isEmpty()) {
            throw new IllegalStateException("DevScenes catalog sample is not a valid crafting recipe: " + java.util.Arrays.toString(items));
        }
        return card(new com.golemlogix.data.PatternData(true, grid, out));
    }

    private static List<ItemStack> sampleCatalogCards(ServerLevel level) {
        Item p = Items.OAK_PLANKS, o = Items.OBSIDIAN, s = Items.SHULKER_SHELL, c = Items.CHEST,
                rw = Items.RED_WOOL, ww = Items.WHITE_WOOL, st = Items.STICK, b = Items.BRICK,
                sl = Items.OAK_SLAB, i = Items.IRON_INGOT;
        return List.of(
                craftingCard(level, p, p, p, p, null, p, p, p, p),                           // Chest
                craftingCard(level, o, o, o, o, Items.ENDER_EYE, o, o, o, o),                // Ender Chest
                craftingCard(level, null, s, null, null, c, null, null, s, null),            // Shulker Box
                craftingCard(level, rw, rw, rw, p, p, p),                                    // Red Bed
                craftingCard(level, ww, ww, ww, ww, ww, ww, null, st, null),                 // White Banner
                craftingCard(level, null, b, null, b, null, b, null, b, null),               // Decorated Pot
                card(new com.golemlogix.data.PatternData(false,                              // Grass Block (tinted, processing)
                        List.of(new ItemStack(Items.DIRT)), List.of(new ItemStack(Items.GRASS_BLOCK)))),
                craftingCard(level, Items.OAK_LOG),                                          // Oak Planks
                craftingCard(level, p, sl, p, p, null, p, p, sl, p),                         // Barrel
                craftingCard(level, Items.COAL, null, null, st),                             // Torch
                craftingCard(level, p, null, null, p),                                       // Stick
                craftingCard(level, p, p, null, p, p),                                       // Crafting Table
                craftingCard(level, st, null, st, st, st, st, st, null, st),                 // Ladder
                craftingCard(level, i, i, i, i, i, i, i, i, i),                              // Iron Block
                craftingCard(level, i, null, i, i, c, i, null, i, null),                     // Hopper
                card(new com.golemlogix.data.PatternData(false,                              // Water fluid ghost (processing)
                        List.of(new ItemStack(Items.WATER_BUCKET)),
                        List.of(com.golemlogix.items.FluidGhostItem.of(
                                new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000)))))
        );
    }

    @SuppressWarnings("unused")
    private static BlockState state(Block b) {
        return b.defaultBlockState();
    }
}
