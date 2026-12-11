package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoJarBlockEntity;
import com.golemlogix.blockentity.CryoPumpBlockEntity;
import com.golemlogix.blocks.CryoJarBlock;
import com.golemlogix.blocks.CryoPumpBlock;
import com.golemlogix.blocks.JarForm;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModItems;
import com.golemlogix.menu.CryoPumpMenu;
import com.golemlogix.system.CryoPumpMath;
import com.golemlogix.system.SourceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * GameTests for Free Mode removal, standalone Cryo-Pump ({@code golem_logix:cryo_pump}),
 * and conditional Chilled Copper Golem ({@code golem_logix:chilled_copper_golem}) anvil crushing.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CryoPumpGameTests {
    private static final String T = "empty";

    private CryoPumpGameTests() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }

    private static <E extends BlockEntity> E be(GameTestHelper helper, BlockPos pos, Class<E> cls) {
        BlockEntity raw = helper.getBlockEntity(pos);
        helper.assertTrue(cls.isInstance(raw), "expected " + cls.getSimpleName() + " at " + pos + ", got " + raw);
        return cls.cast(raw);
    }

    private static void buildWaterBasin(GameTestHelper helper, BlockPos pumpPos) {
        // Pump faces SOUTH; intake is NORTH (pumpPos.north()), center of a 1x3 stone-contained infinite pool
        BlockPos mid = pumpPos.north();
        for (int dx = -1; dx <= 1; dx++) {
            helper.setBlock(mid.offset(dx, -1, 0), Blocks.STONE);
            helper.setBlock(mid.offset(dx, 0, -1), Blocks.STONE);
        }
        helper.setBlock(mid.west(2), Blocks.STONE);
        helper.setBlock(mid.east(2), Blocks.STONE);
        helper.setBlock(pumpPos.west(), Blocks.STONE);
        helper.setBlock(pumpPos.east(), Blocks.STONE);
        helper.setBlock(pumpPos, ModBlocks.CRYO_PUMP.get().defaultBlockState().setValue(CryoPumpBlock.FACING, Direction.SOUTH));
        for (int dx = -1; dx <= 1; dx++) {
            helper.setBlock(mid.offset(dx, 0, 0), Blocks.WATER);
        }
    }

    private static void assertPoolAlive(GameTestHelper helper, BlockPos pumpPos, String label) {
        BlockPos mid = pumpPos.north();
        for (int dx = -1; dx <= 1; dx++) {
            var fs = helper.getLevel().getFluidState(helper.absolutePos(mid.offset(dx, 0, 0)));
            helper.assertTrue(fs.isSource() && Fluids.WATER.isSame(fs.getType()),
                    label + ": 1x3 infinite water pool broken at dx=" + dx);
        }
    }

    @GameTest(template = T, timeoutTicks = 300)
    public static void cryopumpstandalone(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();

        // Always: Source is required whenever requireSource config is true (no automatic Free Mode!)
        helper.assertTrue(SourceHelper.sourceRequired() == GolemConfig.REQUIRE_SOURCE.get(),
                "SourceHelper.sourceRequired() must equal GolemConfig.REQUIRE_SOURCE");
        helper.assertTrue(SourceHelper.sourceRequired(),
                "default config must require Source even without magic mods");
        helper.assertTrue(SourceHelper.cryoPumpEnabled() == !SourceHelper.hasSourceProviderMod(),
                "cryoPumpEnabled() must be the exact inverse of hasSourceProviderMod()");

        // Verify live Minecraft ItemStack catalyst yields and anti-exploit inequality against Cryo-Mixer config
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.SNOWBALL)) == 5, "snowball = 5");
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.SNOW_BLOCK)) == 20, "snow block = 20");
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.ICE)) == 80, "ice = 80");
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.PACKED_ICE)) == 720, "packed ice = 720");
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.BLUE_ICE)) == 6480, "blue ice = 6480");
        helper.assertTrue(CryoPumpMath.catalystSource(new ItemStack(Items.COBBLESTONE)) == 0, "cobblestone = 0");
        helper.assertTrue(CryoPumpMath.SNOW_BLOCK_SOURCE < GolemConfig.MIXER_SNOW_CRYO.get(),
                "Snow Block Cryo-Pump yield must stay strictly below Cryo-Mixer cost");
        helper.assertTrue(CryoPumpMath.ICE_SOURCE < GolemConfig.MIXER_ICE_CRYO.get(),
                "Ice Cryo-Pump yield must stay strictly below Cryo-Mixer cost");

        boolean recipePresent = server.getRecipeManager().byKey(id("cryo_pump")).isPresent();
        helper.assertTrue(recipePresent == SourceHelper.cryoPumpEnabled(),
                "golem_logix:cryo_pump recipe presence (" + recipePresent + ") must match cryoPumpEnabled (" + SourceHelper.cryoPumpEnabled() + ")");

        BlockPos pumpPos = new BlockPos(4, 2, 4);
        BlockPos adjJarPos = new BlockPos(4, 2, 5);
        BlockPos redstonePos = pumpPos.below();
        buildWaterBasin(helper, pumpPos);
        CryoJarBlock.place(level, helper.absolutePos(adjJarPos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());

        // Verify item & fluid capabilities (insert-only, strict validation) on a scratch pump
        BlockPos capPos = new BlockPos(11, 2, 10);
        helper.setBlock(capPos, ModBlocks.CRYO_PUMP.get().defaultBlockState().setValue(CryoPumpBlock.FACING, Direction.SOUTH));
        BlockPos absCap = helper.absolutePos(capPos);
        IItemHandler itemCap = level.getCapability(Capabilities.ItemHandler.BLOCK, absCap, Direction.UP);
        IFluidHandler fluidCap = level.getCapability(Capabilities.FluidHandler.BLOCK, absCap, Direction.UP);
        helper.assertTrue(itemCap != null && fluidCap != null, "Cryo-Pump exposes item and fluid capabilities");
        helper.assertTrue(ItemHandlerHelper.insertItem(itemCap, new ItemStack(Items.COBBLESTONE, 4), false).getCount() == 4,
                "catalyst cap rejects non-catalyst items");
        helper.assertTrue(ItemHandlerHelper.insertItem(itemCap, new ItemStack(Items.SNOWBALL, 4), false).isEmpty(),
                "catalyst cap accepts snowballs");
        helper.assertTrue(itemCap.extractItem(0, 1, false).isEmpty(), "catalyst cap is insert-only");
        helper.assertTrue(fluidCap.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0,
                "fluid cap rejects lava");
        helper.assertTrue(fluidCap.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000,
                "fluid cap accepts water");
        helper.assertTrue(fluidCap.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                "fluid cap is insert-only");

        // Verify water bucket interaction (survival returns empty bucket & fills 1000 mB) and menu slot validation
        CryoPumpBlockEntity capBe = be(helper, capPos, CryoPumpBlockEntity.class);
        ServerPlayer player = GolemGameTests.testPlayer(helper);
        player.getAbilities().instabuild = false;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absCap), Direction.UP, absCap, false);
        var bucketRes = helper.getBlockState(capPos).useItemOn(
                player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(bucketRes.consumesAction(), "water bucket right-click consumed");
        helper.assertTrue(capBe.waterAmount() == 2000, "water bucket added 1000 mB (total 2000), got " + capBe.waterAmount());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "survival water bucket returned empty bucket");

        CryoPumpMenu menu = new CryoPumpMenu(1, player.getInventory(), capBe.getCatalyst(), capBe.menuData(),
                ContainerLevelAccess.create(level, absCap));
        helper.assertTrue(menu.slots.get(0).mayPlace(new ItemStack(Items.BLUE_ICE)), "menu slot 0 accepts Blue Ice");
        helper.assertTrue(!menu.slots.get(0).mayPlace(new ItemStack(Items.COBBLESTONE)), "menu slot 0 rejects Cobblestone");
        helper.assertTrue(menu.water() == 2000 && menu.waterCapacity() == CryoPumpBlockEntity.WATER_CAPACITY
                && menu.ratePerSecond() == GolemConfig.CRYO_PUMP_RATE.get(), "menu ContainerData exposes live telemetry");

        // Verify save/load round-trip on the scratch pump
        var registries = level.registryAccess();
        CompoundTag saved = capBe.saveWithoutMetadata(registries);
        CryoPumpBlockEntity copy = new CryoPumpBlockEntity(absCap, helper.getBlockState(capPos));
        copy.loadWithComponents(saved, registries);
        helper.assertTrue(copy.waterAmount() == 2000 && copy.getCatalyst().getItem(0).is(Items.SNOWBALL)
                && copy.getCatalyst().getItem(0).getCount() == 4, "Cryo-Pump save/load preserves water and catalyst");

        // Synchronous live [source_providers] & [pump] config toggle verification (restored immediately in finally)
        com.golemlogix.system.SourceProviderPolicy.CryoPumpMode oldPumpMode = GolemConfig.SOURCE_CRYO_PUMP.get();
        boolean oldForceOn = GolemConfig.CRYO_PUMP_FORCE_ON.get();
        boolean oldArs = GolemConfig.SOURCE_ARS_NOUVEAU.get();
        boolean oldDistill = GolemConfig.SOURCE_DISTILLATION.get();
        boolean oldThaum = GolemConfig.SOURCE_THAUMATURGE.get();
        try {
            var emptyCtx = net.neoforged.neoforge.common.conditions.ICondition.IContext.EMPTY;
            GolemConfig.CRYO_PUMP_FORCE_ON.set(false);
            GolemConfig.SOURCE_CRYO_PUMP.set(com.golemlogix.system.SourceProviderPolicy.CryoPumpMode.NEVER);
            capBe.serverTick();
            helper.assertTrue(capBe.status() == CryoPumpBlockEntity.STATUS_DISABLED_BY_CONFIG && !capBe.isWorking(),
                    "cryoPump=NEVER sets STATUS_DISABLED_BY_CONFIG, got " + capBe.status());
            helper.assertTrue(!new com.golemlogix.recipe.SourceProviderCondition("cryo_pump").test(emptyCtx),
                    "cryo_pump recipe condition must be false when cryoPump=NEVER");

            // [pump].cryoPumpForceOn = true overrides NEVER and AUTO (even alongside magic mods)
            GolemConfig.CRYO_PUMP_FORCE_ON.set(true);
            helper.assertTrue(SourceHelper.cryoPumpEnabled()
                            && new com.golemlogix.recipe.SourceProviderCondition("cryo_pump").test(emptyCtx)
                            && new com.golemlogix.recipe.SourceProviderCondition("cryo_source_jar").test(emptyCtx),
                    "cryoPumpForceOn=true enables Cryo-Pump and Cryo-Source Jar over NEVER/AUTO");
            GolemConfig.SOURCE_CRYO_PUMP.set(com.golemlogix.system.SourceProviderPolicy.CryoPumpMode.AUTO);
            helper.assertTrue(SourceHelper.cryoPumpEnabled(),
                    "cryoPumpForceOn=true keeps Cryo-Pump enabled in AUTO regardless of installed magic mods");
            GolemConfig.CRYO_PUMP_FORCE_ON.set(false);

            helper.assertTrue(SourceHelper.resolveCryoSourceJarEnabled(true, false, false, false, false, false),
                    "Ars Nouveau alone enables Cryo-Source Jar crafting for Giga Jar / Reactor siphoning");

            GolemConfig.SOURCE_CRYO_PUMP.set(com.golemlogix.system.SourceProviderPolicy.CryoPumpMode.ALWAYS);
            helper.assertTrue(SourceHelper.cryoPumpEnabled()
                            && new com.golemlogix.recipe.SourceProviderCondition("cryo_pump").test(emptyCtx)
                            && new com.golemlogix.recipe.SourceProviderCondition("cryo_source_jar").test(emptyCtx),
                    "cryoPump=ALWAYS enables Cryo-Pump and Cryo-Source Jar conditions");

            GolemConfig.SOURCE_DISTILLATION.set(false);
            var scratchTower = new com.golemlogix.blockentity.DistillationTowerBlockEntity(absCap, ModBlocks.CRYO_DISTILLATION_TOWER.get().defaultBlockState());
            helper.assertTrue(scratchTower.status() == com.golemlogix.blockentity.DistillationTowerBlockEntity.STATUS_DISABLED_BY_CONFIG
                            && !new com.golemlogix.recipe.SourceProviderCondition("distillation").test(emptyCtx),
                    "distillation=false disables Distillation Tower and its recipe condition");

            GolemConfig.SOURCE_THAUMATURGE.set(false);
            helper.assertTrue(!SourceHelper.thaumaturgeSourceEnabled()
                            && !new com.golemlogix.recipe.SourceProviderCondition("thaumaturge").test(emptyCtx),
                    "thaumaturge=false disables Thaumaturge Source generators and recipe condition");

            GolemConfig.SOURCE_ARS_NOUVEAU.set(false);
            helper.assertTrue(!SourceHelper.arsNouveauEnabled(),
                    "arsNouveau=false disables Ars Nouveau Source integration");
        } finally {
            GolemConfig.CRYO_PUMP_FORCE_ON.set(oldForceOn);
            GolemConfig.SOURCE_CRYO_PUMP.set(oldPumpMode);
            GolemConfig.SOURCE_ARS_NOUVEAU.set(oldArs);
            GolemConfig.SOURCE_DISTILLATION.set(oldDistill);
            GolemConfig.SOURCE_THAUMATURGE.set(oldThaum);
        }
        helper.setBlock(capPos, Blocks.AIR);

        // --- Branch A: Magic mod installed (Cryo-Pump completely disabled) ---
        if (SourceHelper.hasSourceProviderMod()) {
            CryoPumpBlockEntity pump = be(helper, pumpPos, CryoPumpBlockEntity.class);
            pump.getCatalyst().setItem(0, new ItemStack(Items.SNOW_BLOCK, 4));
            helper.runAfterDelay(25, () -> {
                CryoPumpBlockEntity p = be(helper, pumpPos, CryoPumpBlockEntity.class);
                CryoJarBlockEntity jar = be(helper, adjJarPos, CryoJarBlockEntity.class);
                helper.assertTrue(p.status() == CryoPumpBlockEntity.STATUS_MAGIC_MOD_PRESENT,
                        "with magic mod installed, pump must enter STATUS_MAGIC_MOD_PRESENT, got " + p.status());
                helper.assertTrue(!p.isWorking(), "disabled pump must not be working");
                helper.assertTrue(p.waterAmount() == 0, "disabled pump must not suck water, got " + p.waterAmount());
                helper.assertTrue(p.getCatalyst().getItem(0).getCount() == 4 && p.catalystCharge() == 0,
                        "disabled pump must not consume catalysts");
                helper.assertTrue(jar.available() == 0, "disabled pump must not generate Source, got " + jar.available());
                assertPoolAlive(helper, pumpPos, "disabled pump");
                helper.succeed();
            });
            return;
        }

        // --- Branch B: Standalone mode (no magic mods installed) ---
        helper.assertTrue(server.getRecipeManager().byKey(id("cryo_source_jar")).isPresent(),
                "standalone mode must load cryo_source_jar recipe");

        // Pipe from pumpPos.above() to a 2x2 network-joined Giga Jar at (8..9, 1..2, 4..5)
        for (int x = 4; x <= 8; x++) {
            helper.setBlock(new BlockPos(x, 3, 4), ModBlocks.BASIC_SNOW_PIPE.get());
        }
        BlockPos gigaCorner = new BlockPos(8, 1, 4);
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                CryoJarBlock.place(level, helper.absolutePos(gigaCorner.offset(dx, 0, dz)), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
            }
        }

        // Second pump for Blue Ice + exact 10 mB/Source water-depletion verification (piped 1000 mB water, no pool)
        BlockPos pump2Pos = new BlockPos(12, 2, 4);
        BlockPos jar2Pos = new BlockPos(12, 2, 5);
        helper.setBlock(pump2Pos, ModBlocks.CRYO_PUMP.get().defaultBlockState().setValue(CryoPumpBlock.FACING, Direction.SOUTH));
        CryoJarBlock.place(level, helper.absolutePos(jar2Pos), Direction.SOUTH, ModBlocks.CRYO_SOURCE_JAR.get());
        IFluidHandler pump2Fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pump2Pos), Direction.UP);
        helper.assertTrue(pump2Fluid != null && pump2Fluid.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000,
                "piped 1000 mB water into pump 2");
        be(helper, pump2Pos, CryoPumpBlockEntity.class).getCatalyst().setItem(0, new ItemStack(Items.BLUE_ICE, 1));

        int[] gigaAtPause = {0};
        int[] chargeAtPause = {0};
        int[] waterAtPause = {0};

        // t=5: verify Giga Jar formed and feed 1x Snow Block (20 Source) to pump 1
        helper.runAfterDelay(5, () -> {
            CryoJarBlockEntity giga = be(helper, gigaCorner, CryoJarBlockEntity.class);
            helper.assertTrue(giga.form() == JarForm.GIGA, "network Giga Jar formed");
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            p1.getCatalyst().setItem(0, new ItemStack(Items.SNOW_BLOCK, 1));
        });

        // t=45: Snow Block (20 Source) finished cleanly into adjacent jar; infinite pool regenerating -> feed 1x Ice (80 Source) with overflow to Giga Jar
        helper.runAfterDelay(45, () -> {
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            CryoJarBlockEntity adj = be(helper, adjJarPos, CryoJarBlockEntity.class);
            helper.assertTrue(adj.available() == 20, "1x Snow Block must produce exact 20 Source, got " + adj.available());
            helper.assertTrue(p1.catalystCharge() == 0 && p1.getCatalyst().getItem(0).isEmpty(),
                    "Snow Block fully consumed with 0 leftover charge");
            helper.assertTrue(p1.status() == CryoPumpBlockEntity.STATUS_NO_CATALYST,
                    "pump enters STATUS_NO_CATALYST after catalyst exhausted, got " + p1.status());
            helper.assertTrue(p1.waterAmount() >= 2800 && p1.comparatorSignal() > 0,
                    "pump sucked multiple buckets from 1x3 infinite pool, water=" + p1.waterAmount());

            // Leave exact 30 room in adjacent jar so 1x Ice (80 Source) overflows exact 50 Source into network Giga Jar!
            int fillNeeded = adj.capacity() - adj.available() - 30;
            helper.assertTrue(adj.fill(fillNeeded, false) == fillNeeded, "pre-filled adjacent jar leaving 30 room");
            p1.getCatalyst().setItem(0, new ItemStack(Items.ICE, 1));
        });

        // t=145: Ice (80 Source) finished (30 -> adjJar, 50 -> network Giga Jar); pump 2 Blue Ice drained 1000 mB -> exact 100 Source!
        helper.runAfterDelay(145, () -> {
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            CryoJarBlockEntity adj = be(helper, adjJarPos, CryoJarBlockEntity.class);
            CryoJarBlockEntity giga = be(helper, gigaCorner, CryoJarBlockEntity.class);
            helper.assertTrue(adj.available() == adj.capacity(), "adjacent jar filled to capacity");
            helper.assertTrue(giga.available() == 50,
                    "1x Ice overflow must deliver exact 50 Source to network Giga Jar, got " + giga.available());
            helper.assertTrue(p1.catalystCharge() == 0, "Ice fully consumed");
            helper.assertTrue(p1.waterAmount() >= 6000, "infinite pool kept tank topped up, water=" + p1.waterAmount());

            // Verify pump 2: 1000 mB water at 10 mB/Source + 1x Blue Ice (6480) => exact 100 Source, 6380 charge left, STATUS_NO_WATER
            CryoPumpBlockEntity p2 = be(helper, pump2Pos, CryoPumpBlockEntity.class);
            CryoJarBlockEntity jar2 = be(helper, jar2Pos, CryoJarBlockEntity.class);
            helper.assertTrue(jar2.available() == 100,
                    "pump 2 with 1000 mB water + Blue Ice must produce exact 100 Source, got " + jar2.available());
            helper.assertTrue(p2.waterAmount() == 0, "pump 2 water drained to 0, got " + p2.waterAmount());
            helper.assertTrue(p2.catalystMax() == CryoPumpMath.BLUE_ICE_SOURCE && p2.catalystCharge() == 6380,
                    "pump 2 preserves exact 6380/6480 Blue Ice charge, got " + p2.catalystCharge() + "/" + p2.catalystMax());
            helper.assertTrue(p2.status() == CryoPumpBlockEntity.STATUS_NO_WATER,
                    "pump 2 enters STATUS_NO_WATER when tank empties, got " + p2.status());

            // Now feed 1x Packed Ice (720 Source) into pump 1
            p1.getCatalyst().setItem(0, new ItemStack(Items.PACKED_ICE, 1));
        });

        // t=175: Packed Ice actively running -> apply Redstone signal
        helper.runAfterDelay(175, () -> {
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            CryoJarBlockEntity giga = be(helper, gigaCorner, CryoJarBlockEntity.class);
            int madeFromPacked = giga.available() - 50;
            helper.assertTrue(madeFromPacked > 0 && p1.status() == CryoPumpBlockEntity.STATUS_WORKING && p1.isWorking(),
                    "pump 1 actively running on Packed Ice, made=" + madeFromPacked + " status=" + p1.status());
            helper.assertTrue(p1.catalystMax() == CryoPumpMath.PACKED_ICE_SOURCE
                            && p1.catalystCharge() + madeFromPacked == CryoPumpMath.PACKED_ICE_SOURCE,
                    "exact Packed Ice conservation: charge=" + p1.catalystCharge() + " made=" + madeFromPacked);

            helper.setBlock(redstonePos, Blocks.REDSTONE_BLOCK);
            gigaAtPause[0] = giga.available();
            chargeAtPause[0] = p1.catalystCharge();
            waterAtPause[0] = p1.waterAmount();
        });

        // t=210: Verify Redstone paused cleanly; then fill Giga Jar to 100% and verify full-jar zero-waste!
        helper.runAfterDelay(210, () -> {
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            CryoJarBlockEntity giga = be(helper, gigaCorner, CryoJarBlockEntity.class);
            helper.assertTrue(p1.status() == CryoPumpBlockEntity.STATUS_REDSTONE && !p1.isWorking(),
                    "pump 1 paused on Redstone, status=" + p1.status());
            helper.assertTrue(giga.available() == gigaAtPause[0]
                            && p1.catalystCharge() == chargeAtPause[0]
                            && p1.waterAmount() == waterAtPause[0],
                    "Redstone pause freezes Source, catalyst, and water intake");
            assertPoolAlive(helper, pumpPos, "after infinite pool suction + Redstone settle");

            // Top off Giga Jar so all reachable jars are full, place 2x Snowballs in slot 0, then release Redstone
            giga.fill(giga.capacity() - giga.available(), false);
            p1.getCatalyst().setItem(0, new ItemStack(Items.SNOWBALL, 2));
            helper.setBlock(redstonePos, Blocks.AIR);
        });

        // t=245: Verify full jars enter STATUS_NO_JAR without wasting catalyst items or buffered charge!
        helper.runAfterDelay(245, () -> {
            CryoPumpBlockEntity p1 = be(helper, pumpPos, CryoPumpBlockEntity.class);
            helper.assertTrue(p1.status() == CryoPumpBlockEntity.STATUS_NO_JAR && !p1.isWorking(),
                    "full jars must set STATUS_NO_JAR, got " + p1.status());
            helper.assertTrue(p1.catalystCharge() == chargeAtPause[0],
                    "full jars must not burn buffered catalyst charge");
            helper.assertTrue(p1.getCatalyst().getItem(0).is(Items.SNOWBALL) && p1.getCatalyst().getItem(0).getCount() == 2,
                    "full jars must not consume catalyst items from slot 0");
            helper.succeed();
        });
    }

    @GameTest(template = T, timeoutTicks = 120)
    public static void chilledcoppergolemanvilcrush(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        boolean hasGolemMod = SourceHelper.hasCopperGolemMod();
        boolean recipePresent = server.getRecipeManager().byKey(id("chilled_copper_golem")).isPresent();
        helper.assertTrue(recipePresent == !hasGolemMod,
                "golem_logix:chilled_copper_golem recipe presence (" + recipePresent + ") must match !hasCopperGolemMod (" + !hasGolemMod + ")");

        BlockPos pos = new BlockPos(4, 1, 4);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, ModBlocks.CHILLED_COPPER_GOLEM.get().defaultBlockState());
        helper.setBlock(pos.above(2), Blocks.ANVIL);

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(!helper.getBlockState(pos).is(ModBlocks.CHILLED_COPPER_GOLEM.get()),
                    "falling anvil must crush and remove Chilled Copper Golem block");
            helper.assertTrue(helper.getBlockState(pos).is(net.minecraft.tags.BlockTags.ANVIL),
                    "falling anvil must land on crushed statue pos, got " + helper.getBlockState(pos).getBlock());
            helper.assertItemEntityPresent(ModItems.FLATTENED_COPPER_MATRIX.get(), pos, 5.0);
            helper.succeed();
        });
    }
}
