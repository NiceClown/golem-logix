package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blockentity.InterfaceBlockEntity;
import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.data.CaliperSettingsData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.integration.curios.CuriosCompat;
import com.golemlogix.items.AetherialAspiratorItem;
import com.golemlogix.items.Chronometers;
import com.golemlogix.items.PortableChronometerItem;
import com.golemlogix.menu.AetherialAspiratorMenu;
import com.golemlogix.menu.InterfaceMenu;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.system.AspiratorTicker;
import com.golemlogix.system.CaliperTransfers;
import com.golemlogix.system.Fuzzy;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import com.golemlogix.system.SourceHelper;
import com.golemlogix.upgrade.RedstoneMode;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * End-to-end GameTests for {@link AetherialAspiratorItem}, {@link AspiratorConfigData}, Chronometer slotting &amp;
 * menus ({@link TerminalMenu}, {@link AetherialAspiratorMenu}), and the server two-stage Gather -&gt; Suction engine
 * ({@link AspiratorTicker}).
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AetherialAspiratorGameTests {
    private static final String T = "empty";

    private AetherialAspiratorGameTests() {
    }

    private static ItemStack boundChronometer(GameTestHelper helper, BlockPos relCore, int charge) {
        BlockPos absCore = helper.absolutePos(relCore);
        ItemStack chrono = new ItemStack(ModItems.PORTABLE_CHRONOMETER.get());
        chrono.set(ModDataComponents.BOUND_CORE.get(), GlobalPos.of(helper.getLevel().dimension(), absCore));
        if (helper.getLevel().getBlockEntity(absCore) instanceof AtlasCoreBlockEntity core) {
            chrono.set(ModDataComponents.BOUND_CORE_ID.get(), core.id());
        }
        PortableChronometerItem.setCharge(chrono, charge);
        return chrono;
    }

    private static ItemEntity spawnDrop(GameTestHelper helper, double x, double y, double z, ItemStack stack, int pickupDelay) {
        ItemEntity ent = new ItemEntity(helper.getLevel(), x, y, z, stack.copy());
        ent.setDeltaMovement(0, 0, 0);
        if (pickupDelay == 0) {
            ent.setNoPickUpDelay();
        } else if (pickupDelay >= 32767) {
            ent.setNeverPickUp();
        } else {
            ent.setPickUpDelay(pickupDelay);
        }
        helper.getLevel().addFreshEntity(ent);
        return ent;
    }

    private static String diagDrop(GameTestHelper helper, BlockPos absIface, InterfaceBlockEntity iface,
                                   GolemNetwork net, ItemEntity drop) {
        GolemNetwork liveNet = GolemNetwork.get(helper.getLevel(), absIface);
        List<ItemEntity> near = helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, new AABB(absIface).inflate(iface.aspiratorConfig().radius()),
                AspiratorTicker::isEligibleItemEntity);
        return "alive=" + drop.isAlive()
                + ", inNearby=" + near.contains(drop)
                + ", allEntitiesInBox=" + helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absIface).inflate(5)).size()
                + ", entityTicking=" + helper.getLevel().isPositionEntityTicking(drop.blockPosition())
                + ", netOnline=" + liveNet.isOnline()
                + ", devActive=" + liveNet.isDeviceActive(absIface)
                + ", enabled=" + iface.aspiratorConfig().enabled()
                + ", allows=" + iface.aspiratorConfig().allows(drop.getItem())
                + ", simRem=" + liveNet.insertItem(drop.getItem(), true)
                + ", pos=" + drop.position()
                + ", iface=" + absIface
                + ", count=" + drop.getItem().getCount();
    }

    /**
     * Verifies AspiratorConfigData CODEC + STREAM_CODEC roundtrips, 1..11 radius clamping, 54-slot trimming,
     * empty-filter allow-all behavior, Allow/Deny modes, exact vs Fuzzy components, and #tag matching.
     */
    @GameTest(template = T, timeoutTicks = 100)
    public static void aspiratorConfigCodecFilterFuzzyAndTags(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();

        // 1. Default & empty filter allows every non-empty item (in both Allow and Deny modes)
        AspiratorConfigData def = AspiratorConfigData.DEFAULT;
        helper.assertTrue(def.isDefault(), "DEFAULT must report isDefault() == true");
        helper.assertTrue(def.enabled() && def.showGolem() && !def.blacklist() && !def.fuzzy() && def.radius() == 7,
                "DEFAULT fields must match spec (enabled=true, showGolem=true, blacklist=false, fuzzy=false, radius=7)");
        helper.assertTrue(def.allows(new ItemStack(Items.COBBLESTONE)),
                "Fresh unconfigured Aspirator (empty filters) must allow all items immediately");
        helper.assertTrue(def.withBlacklist(true).allows(new ItemStack(Items.DIAMOND)),
                "Empty blacklist filter list must also allow all items");
        helper.assertFalse(def.allows(ItemStack.EMPTY), "Empty ItemStack must never be allowed");

        // 2. Radius clamp 1..11 and 54-slot trimming
        List<ItemStack> oversized = new ArrayList<>(60);
        for (int i = 0; i < 60; i++) {
            oversized.add(i == 0 ? new ItemStack(Items.IRON_INGOT, 16)
                    : i == 53 ? new ItemStack(Items.GOLD_INGOT, 4)
                    : i == 55 ? new ItemStack(Items.DIAMOND)
                    : ItemStack.EMPTY);
        }
        AspiratorConfigData clampedLo = new AspiratorConfigData(oversized, false, false, true, -3, true);
        AspiratorConfigData clampedHi = new AspiratorConfigData(oversized, false, false, true, 99, false);
        helper.assertTrue(clampedLo.radius() == 1, "radius below 1 must clamp to 1");
        helper.assertTrue(clampedHi.radius() == 11, "radius above 11 must clamp to 11");
        helper.assertTrue(clampedLo.filters().size() == 54, "slot 53 non-empty keeps length 54 and drops slots >= 54");
        helper.assertTrue(clampedLo.filterCount() == 2, "exactly 2 non-empty filter slots expected");
        helper.assertTrue(clampedLo.filterAt(0).getCount() == 1, "filter stacks must normalize to count 1");
        helper.assertTrue(clampedLo.allows(new ItemStack(Items.GOLD_INGOT)), "slot 53 filter must match");
        helper.assertFalse(clampedLo.allows(new ItemStack(Items.DIAMOND)), "slot 55 beyond 54 must be dropped");

        // 3. Whitelist vs Blacklist, exact components vs Fuzzy components, and #tag matching
        ItemStack namedSword = new ItemStack(Items.IRON_SWORD);
        namedSword.set(DataComponents.CUSTOM_NAME, Component.literal("Excalibur"));
        ItemStack plainSword = new ItemStack(Items.IRON_SWORD);
        ItemStack taggedOak = Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS);

        AspiratorConfigData exactAllow = new AspiratorConfigData(List.of(plainSword, taggedOak), false, false, true, 5, true);
        helper.assertTrue(exactAllow.allows(plainSword), "Exact allow matches plain sword");
        helper.assertFalse(exactAllow.allows(namedSword), "Exact allow rejects differently named sword");
        helper.assertTrue(exactAllow.allows(new ItemStack(Items.OAK_PLANKS)), "Exact allow matches oak planks");
        helper.assertFalse(exactAllow.allows(new ItemStack(Items.SPRUCE_PLANKS)), "Exact allow ignores #tag when fuzzy=false");

        AspiratorConfigData fuzzyAllow = exactAllow.withFuzzy(true);
        helper.assertTrue(fuzzyAllow.allows(namedSword), "Fuzzy allow matches named sword ignoring components");
        helper.assertTrue(fuzzyAllow.allows(new ItemStack(Items.SPRUCE_PLANKS)), "Fuzzy allow matches spruce planks via #minecraft:planks");
        helper.assertFalse(fuzzyAllow.allows(new ItemStack(Items.COBBLESTONE)), "Fuzzy allow rejects unrelated item");

        AspiratorConfigData fuzzyDeny = fuzzyAllow.withBlacklist(true);
        helper.assertFalse(fuzzyDeny.allows(namedSword), "Fuzzy deny blocks named sword");
        helper.assertFalse(fuzzyDeny.allows(new ItemStack(Items.SPRUCE_PLANKS)), "Fuzzy deny blocks #minecraft:planks");
        helper.assertTrue(fuzzyDeny.allows(new ItemStack(Items.COBBLESTONE)), "Fuzzy deny allows unlisted item");

        // 4. CODEC (NBT) and STREAM_CODEC roundtrips preserve every field including FUZZY_TAG
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var encoded = AspiratorConfigData.CODEC.encodeStart(ops, fuzzyDeny).getOrThrow();
        AspiratorConfigData decodedNbt = AspiratorConfigData.CODEC.parse(ops, encoded).getOrThrow();
        helper.assertTrue(fuzzyDeny.equals(decodedNbt), "CODEC roundtrip must equal original AspiratorConfigData");
        helper.assertTrue(ItemTags.PLANKS.equals(Fuzzy.tag(decodedNbt.filterAt(1))), "FUZZY_TAG must survive CODEC roundtrip");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        AspiratorConfigData.STREAM_CODEC.encode(buf, fuzzyDeny);
        AspiratorConfigData decodedBuf = AspiratorConfigData.STREAM_CODEC.decode(buf);
        helper.assertTrue(fuzzyDeny.equals(decodedBuf), "STREAM_CODEC roundtrip must equal original AspiratorConfigData");

        helper.succeed();
    }

    /**
     * Verifies slotting Aetherial Aspirator into Portable Chronometer via TerminalMenu, configuring it via
     * AetherialAspiratorMenu, and Stage 1 -> Stage 2 gather &amp; ingestion with pickup-delay safety,
     * blacklist exclusion, radius bounds, and Source charge deduction vs Resonator free power.
     */
    @GameTest(template = T, timeoutTicks = 120)
    public static void aspiratorSlottingMenusAndGatherSuction(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);

        BlockPos coreRel = GolemGameTests.CORE;
        BlockPos absCore = helper.absolutePos(coreRel);

        helper.runAfterDelay(5, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(helper);
            player.moveTo(absCore.getX() + 0.5, absCore.getY() + 2.0, absCore.getZ() + 4.5, 0f, 0f);

            ItemStack chrono = boundChronometer(helper, coreRel, 50);
            ItemStack aspirator = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            player.getInventory().setItem(0, chrono);
            player.getInventory().setItem(1, aspirator);

            // 1. Slot Aspirator directly into Chronometer via wireless TerminalMenu
            TerminalMenu termMenu = new TerminalMenu(21, player.getInventory(), helper.getLevel(), absCore,
                    null, null, true, true, 0, 0);
            helper.assertTrue(termMenu.aspiratorMenuSlot() >= 0, "Wireless TerminalMenu must expose Aspirator slot");
            termMenu.getSlot(termMenu.aspiratorMenuSlot()).set(aspirator.copy());
            helper.assertTrue(!PortableChronometerItem.getAspirator(player.getInventory().getItem(0)).isEmpty(),
                    "Putting Aspirator into TerminalMenu slot must persist CHRONO_ASPIRATOR on live Chronometer");

            // 2. Quick toggle On/Off button on TerminalMenu tab
            helper.assertTrue(termMenu.clickMenuButton(player, TerminalMenu.BUTTON_TOGGLE_ASPIRATOR),
                    "Toggle button must succeed when Aspirator is installed");
            helper.assertFalse(AetherialAspiratorItem.getConfig(PortableChronometerItem.getAspirator(player.getInventory().getItem(0))).enabled(),
                    "First toggle must pause Aspirator");
            helper.assertTrue(termMenu.clickMenuButton(player, TerminalMenu.BUTTON_TOGGLE_ASPIRATOR),
                    "Second toggle must resume Aspirator");
            helper.assertTrue(AetherialAspiratorItem.getConfig(PortableChronometerItem.getAspirator(player.getInventory().getItem(0))).enabled(),
                    "Second toggle must re-enable Aspirator");

            // 3. Configure via AetherialAspiratorMenu (fromChronometer = true): set radius=5, Deny cobblestone
            AetherialAspiratorMenu aspMenu = new AetherialAspiratorMenu(22, player.getInventory(), 0, true);
            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_DEC); // 7 -> 6
            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_DEC); // 6 -> 5
            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_TOGGLE_MODE); // Allow -> Deny
            aspMenu.setGhost(player, AetherialAspiratorMenu.FILTER_START, new ItemStack(Items.COBBLESTONE));

            AspiratorConfigData saved = AetherialAspiratorItem.getConfig(PortableChronometerItem.getAspirator(player.getInventory().getItem(0)));
            helper.assertTrue(saved.radius() == 5 && saved.blacklist() && saved.filterCount() == 1,
                    "AetherialAspiratorMenu edits must persist onto Chronometer's installed Aspirator");

            // 4. Spawn test items around player:
            // - eligible diamond inside radius (2.5 blocks away)
            // - blacklisted cobblestone inside radius (1.5 blocks away) -> must be skipped
            // - INFINITE_PICKUP_DELAY emerald pedestal item -> must be skipped
            // - delayed gold ingot (pickupDelay=40) -> must be skipped
            // - out-of-range redstone (8 blocks away > radius 5) -> must be skipped
            double px = player.getX(), py = player.getY() + 0.2, pz = player.getZ();
            ItemEntity eligible = spawnDrop(helper, px + 2.5, py, pz, new ItemStack(Items.DIAMOND, 4), 0);
            ItemEntity denied = spawnDrop(helper, px - 1.5, py, pz, new ItemStack(Items.COBBLESTONE, 8), 0);
            ItemEntity pedestal = spawnDrop(helper, px + 1.0, py, pz + 1.0, new ItemStack(Items.EMERALD, 1), 32767);
            ItemEntity delayed = spawnDrop(helper, px - 1.0, py, pz + 1.0, new ItemStack(Items.GOLD_INGOT, 2), 40);
            ItemEntity farAway = spawnDrop(helper, px + 8.0, py, pz, new ItemStack(Items.REDSTONE, 5), 0);

            int chargeBefore = PortableChronometerItem.getCharge(player.getInventory().getItem(0));
            // Tick 1: Stage 1 pulls eligible diamond toward nozzle focal point
            AspiratorTicker.tickPlayer(player);
            helper.assertTrue(eligible.getDeltaMovement().lengthSqr() > 0.01 || !eligible.isAlive(),
                    "Stage 1 must accelerate eligible item toward nozzle focal point");

            // Run up to 12 ticks so Stage 2 completes even without physics ticking the mock entity
            for (int t = 0; t < 12; t++) {
                AspiratorTicker.tickPlayer(player);
            }

            GolemNetwork net = GolemNetwork.get(helper.getLevel(), absCore);
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND))) == 4,
                    "4 diamonds must be ingested into the bound GolemNetwork");
            helper.assertFalse(eligible.isAlive(), "Ingested diamond ItemEntity must be discarded");
            helper.assertTrue(denied.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.COBBLESTONE))) == 0,
                    "Blacklisted cobblestone must remain untouched on the ground");
            helper.assertTrue(pedestal.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.EMERALD))) == 0,
                    "INFINITE_PICKUP_DELAY pedestal item must never be picked up");
            helper.assertTrue(delayed.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 0,
                    "Item with active pickup delay must not be picked up");
            helper.assertTrue(farAway.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.REDSTONE))) == 0,
                    "Item outside configured radius (5m) must not be picked up");

            if (SourceHelper.sourceRequired()) {
                int chargeAfter = PortableChronometerItem.getCharge(player.getInventory().getItem(0));
                helper.assertTrue(chargeAfter == chargeBefore - 1,
                        "Ingesting 1 stack without Resonator must deduct exactly 1 Source charge (before="
                                + chargeBefore + ", after=" + chargeAfter + ")");

                // Zero charge pauses cleanly when no Resonator is present
                PortableChronometerItem.setCharge(player.getInventory().getItem(0), 0);
                ItemEntity freeItem = spawnDrop(helper, px + 1.0, py, pz, new ItemStack(Items.LAPIS_LAZULI, 3), 0);
                for (int t = 0; t < 12; t++) {
                    AspiratorTicker.tickPlayer(player);
                }
                helper.assertTrue(freeItem.isAlive(), "Uncharged Chronometer without Resonator must pause pickup");

                // Add Eternal Frost Resonator at PROV (adjacent to corner bushing) and verify ingestion becomes free
                helper.setBlock(GolemGameTests.PROV, ModBlocks.ETERNAL_FROST_RESONATOR.get().defaultBlockState());
                GolemNetwork.scan(helper.getLevel(), absCore);
                for (int t = 0; t < 12; t++) {
                    AspiratorTicker.tickPlayer(player);
                }
                helper.assertFalse(freeItem.isAlive(), "Lapis must be ingested with Resonator active");
                helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.LAPIS_LAZULI))) == 3,
                        "3 lapis must be stored via Resonator-powered Aspirator");
                helper.assertTrue(PortableChronometerItem.getCharge(player.getInventory().getItem(0)) == PortableChronometerItem.MAX_CHARGE,
                        "Resonator must keep Chronometer topped up to MAX_CHARGE");
            }

            helper.succeed();
        });
    }

    /**
     * Verifies offhand (and Curios when loaded) Chronometer paths, showGolem=false keeping collection active,
     * and 100% lossless partial/full network safety leaving excess items intact on the ground.
     */
    @GameTest(template = T, timeoutTicks = 120)
    public static void aspiratorOffhandCuriosFullNetworkZeroLoss(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);

        BlockPos coreRel = GolemGameTests.CORE;
        BlockPos absCore = helper.absolutePos(coreRel);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.scan(helper.getLevel(), absCore);
            // Pre-fill 990 of 1000 capacity so only 10 slots remain
            ItemStack fillerRem = net.insertItem(new ItemStack(Items.STONE, 990), false);
            helper.assertTrue(fillerRem.isEmpty(), "Pre-filling 990 stone into 1k disk must succeed");

            ServerPlayer player = GolemGameTests.testPlayer(helper);
            player.moveTo(absCore.getX() + 0.5, absCore.getY() + 2.0, absCore.getZ() + 4.5, 0f, 0f);

            // Install Aspirator with showGolem = false into Chronometer placed in OFFHAND
            ItemStack chrono = boundChronometer(helper, coreRel, 100);
            ItemStack aspirator = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(aspirator, AspiratorConfigData.DEFAULT.withShowGolem(false));
            PortableChronometerItem.setAspirator(chrono, aspirator);
            player.getInventory().setItem(Inventory.SLOT_OFFHAND, chrono);

            // Drop 32 cobblestone -> only 10 fit; 22 must remain safely on the ground!
            double px = player.getX(), py = player.getY() + 0.2, pz = player.getZ();
            ItemEntity partial = spawnDrop(helper, px + 1.0, py, pz, new ItemStack(Items.COBBLESTONE, 32), 0);
            for (int t = 0; t < 12; t++) {
                AspiratorTicker.tickPlayer(player);
            }
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.COBBLESTONE))) == 10,
                    "Exactly 10 cobblestone must fit into remaining 1k disk capacity (even with showGolem=false)");
            helper.assertTrue(partial.isAlive() && partial.getItem().getCount() == 22,
                    "Remaining 22 cobblestone must stay safely on the ground (got alive=" + partial.isAlive()
                            + ", count=" + partial.getItem().getCount() + ")");

            // Network is now 1000/1000 full: drop 16 iron ingots -> must remain completely untouched
            int chargeFullBefore = PortableChronometerItem.getCharge(chrono);
            ItemEntity overflow = spawnDrop(helper, px + 1.5, py, pz, new ItemStack(Items.IRON_INGOT, 16), 0);
            for (int t = 0; t < 12; t++) {
                AspiratorTicker.tickPlayer(player);
            }
            helper.assertTrue(overflow.isAlive() && overflow.getItem().getCount() == 16,
                    "When network disks are full, ground items must remain untouched");
            helper.assertTrue(PortableChronometerItem.getCharge(chrono) == chargeFullBefore,
                    "Full network must not spend any Source charge");

            // Free up space and verify Curios slot path when Curios is installed
            net.extractItem(new ItemStack(Items.STONE), 64, false);
            if (CuriosCompat.isLoaded()) {
                player.getInventory().setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
                if (CuriosCompat.wear(player, chrono)) {
                    ItemEntity curioDrop = spawnDrop(helper, px + 1.0, py, pz, new ItemStack(Items.GOLD_NUGGET, 5), 0);
                    for (int t = 0; t < 12; t++) {
                        AspiratorTicker.tickPlayer(player);
                    }
                    helper.assertFalse(curioDrop.isAlive(), "Curios-worn Chronometer with Aspirator must collect nearby items");
                    helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_NUGGET))) == 5,
                            "5 gold nuggets must be stored via Curios-worn Chronometer");
                }
            }

            helper.succeed();
        });
    }

    /**
     * Verifies that installing an Aetherial Aspirator into a Golem Interface disables Capabilities.ItemHandler.BLOCK and
     * Capabilities.FluidHandler.BLOCK, halts stock-keeping, flushes pre-existing stock and inbox back into the GolemNetwork,
     * and that removing the Aspirator restores capabilities and stock-keeping.
     */
    @GameTest(template = T, timeoutTicks = 120, batch = "aspirator_iface_1")
    public static void interfaceMagnetCapabilitiesSuspendFlushAndRestore(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);
        helper.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());

        BlockPos absCore = helper.absolutePos(GolemGameTests.CORE);
        BlockPos absIface = helper.absolutePos(GolemGameTests.TERM);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.scan(helper.getLevel(), absCore);
            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null, "InterfaceBlockEntity must exist");

            // 1. Normal mode: capabilities exposed and stock-keeping works across real world ticks
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, absIface, Direction.UP) != null,
                    "Normal Golem Interface must expose Item capability");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absIface, Direction.UP) != null,
                    "Normal Golem Interface must expose Fluid capability");

            net.insertItem(new ItemStack(Items.IRON_INGOT, 64), false);
            iface.setSlot(0, new ItemStack(Items.IRON_INGOT), 16);
            iface.wakeStock();
        });

        helper.runAfterDelay(32, () -> {
            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null && iface.getStock().getItem(0).getCount() == 16,
                    "Normal Interface must stock 16 iron ingots (got "
                            + (iface == null ? -1 : iface.getStock().getItem(0).getCount()) + ")");

            // Put 4 diamonds into inbox before installing the Aspirator
            iface.getInbox().setItem(0, new ItemStack(Items.DIAMOND, 4));
            helper.assertTrue(iface.hasRemainingInterfaceBuffer(), "Buffer must be non-empty before installing Aspirator");

            // 2. Install Aspirator: capabilities vanish immediately, pre-existing stock/inbox flush cleanly, no restocking
            iface.getAspirator().setItem(0, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            helper.assertTrue(iface.hasAspirator(), "Interface must report hasAspirator() == true");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, absIface, Direction.UP) == null,
                    "Magnet-Collector Interface must detach Item capability");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absIface, Direction.UP) == null,
                    "Magnet-Collector Interface must detach Fluid capability");
        });

        helper.runAfterDelay(45, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), absCore);
            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null, "InterfaceBlockEntity must exist");
            helper.assertTrue(iface.getStock().isEmpty(), "Pre-existing stock must flush back into network");
            helper.assertTrue(iface.getInbox().isEmpty(), "Pre-existing inbox must flush back into network");
            helper.assertFalse(iface.hasRemainingInterfaceBuffer(), "Remaining interface buffer must be clear");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT))) == 64,
                    "All 64 iron ingots must be returned to network and not re-stocked");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND))) == 4,
                    "All 4 inbox diamonds must flush into network");

            // 3. Remove Aspirator: capabilities and stock-keeping immediately resume
            iface.getAspirator().setItem(0, ItemStack.EMPTY);
            helper.assertFalse(iface.hasAspirator(), "Interface must report hasAspirator() == false after removal");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, absIface, Direction.UP) != null,
                    "Removing Aspirator must restore Item capability");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absIface, Direction.UP) != null,
                    "Removing Aspirator must restore Fluid capability");
            iface.wakeStock();
        });

        helper.runAfterDelay(75, () -> {
            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null && iface.getStock().getItem(0).getCount() == 16,
                    "Removing Aspirator must restore normal stock-keeping of 16 iron ingots (got "
                            + (iface == null ? -1 : iface.getStock().getItem(0).getCount()) + ")");
            helper.succeed();
        });
    }

    /**
     * Verifies stationary Magnet-Collector two-stage gather + suction on Golem Interface: Allow/Deny/Fuzzy/#tag
     * filters, Active/Paused toggle, Golem ON/OFF toggle, Redstone Module control, pickup-delay protection, and lossless overflow handling.
     */
    @GameTest(template = T, timeoutTicks = 120, batch = "aspirator_iface_2")
    public static void interfaceMagnetGatherFiltersRedstoneAndZeroLoss(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);
        helper.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());

        BlockPos absCore = helper.absolutePos(GolemGameTests.CORE);
        BlockPos absIface = helper.absolutePos(GolemGameTests.TERM);

        helper.runAfterDelay(5, () -> {
            GolemNetwork net = GolemNetwork.scan(helper.getLevel(), absCore);
            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null, "InterfaceBlockEntity must exist");

            // Verify fresh default Aspirator has showGolem == true by default
            ItemStack freshAspirator = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            helper.assertTrue(AetherialAspiratorItem.getConfig(freshAspirator).showGolem(),
                    "Freshly crafted Aetherial Aspirator must have showGolem enabled by default");

            // Configure Aspirator: radius 5, Allow mode, Fuzzy ON, filter = [plain Iron Ingot, #minecraft:planks]
            ItemStack aspirator = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            ItemStack taggedPlanks = Fuzzy.withTag(new ItemStack(Items.OAK_PLANKS), ItemTags.PLANKS);
            AspiratorConfigData cfg = new AspiratorConfigData(
                    List.of(new ItemStack(Items.IRON_INGOT), taggedPlanks), false, true, true, 5, true);
            AetherialAspiratorItem.setConfig(aspirator, cfg);
            iface.getAspirator().setItem(0, aspirator);
            helper.assertTrue(iface.aspiratorConfig().showGolem(),
                    "Installed Aspirator must keep showGolem enabled by default");

            double ix = absIface.getX() + 0.5;
            double iy = absIface.getY() + 1.2;
            double iz = absIface.getZ() + 0.5;

            ItemStack namedIngot = new ItemStack(Items.IRON_INGOT);
            namedIngot.set(DataComponents.CUSTOM_NAME, Component.literal("Stamped Ingot"));
            ItemEntity fuzzyIngot = spawnDrop(helper, ix + 2.5, iy, iz, namedIngot, 0);
            ItemEntity tagSpruce = spawnDrop(helper, ix - 2.0, iy, iz, new ItemStack(Items.SPRUCE_PLANKS, 6), 0);
            ItemEntity blockedCobble = spawnDrop(helper, ix + 1.5, iy, iz, new ItemStack(Items.COBBLESTONE, 8), 0);
            ItemEntity pedestal = spawnDrop(helper, ix + 1.0, iy, iz + 1.0, new ItemStack(Items.OAK_PLANKS, 1), 32767);
            ItemEntity delayed = spawnDrop(helper, ix - 1.0, iy, iz + 1.0, new ItemStack(Items.OAK_PLANKS, 2), 40);
            ItemEntity farAway = spawnDrop(helper, ix + 8.0, iy, iz, new ItemStack(Items.OAK_PLANKS, 5), 0);

            // Tick 1: Stage 1 pulls eligible items toward focal point
            InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            helper.assertTrue(fuzzyIngot.getDeltaMovement().lengthSqr() > 0.01 || !fuzzyIngot.isAlive(),
                    "Stage 1 must accelerate eligible item toward stationary golem focal point");

            // Tick 12 times so Stage 2 suction finishes
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }

            helper.assertTrue(AspiratorTicker.hasVisibleBlockPresence(helper.getLevel(), absIface),
                    "Active Magnet-Collector with default showGolem=true must broadcast visible Phantom Golem presence");
            helper.assertFalse(fuzzyIngot.isAlive(), "Fuzzy-matched named ingot must be ingested ("
                    + diagDrop(helper, absIface, iface, net, fuzzyIngot) + ")");
            helper.assertTrue(net.itemCountOf(ItemKey.of(namedIngot)) == 1, "Named ingot must be in network");
            helper.assertFalse(tagSpruce.isAlive(), "#minecraft:planks spruce planks must be ingested ("
                    + diagDrop(helper, absIface, iface, net, tagSpruce) + ")");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.SPRUCE_PLANKS))) == 6,
                    "6 spruce planks must be in network");
            helper.assertTrue(blockedCobble.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.COBBLESTONE))) == 0,
                    "Unlisted cobblestone must stay on the ground in Allow mode");
            helper.assertTrue(pedestal.isAlive(), "INFINITE_PICKUP_DELAY pedestal item must never be collected");
            helper.assertTrue(delayed.isAlive(), "Item with pickup delay must not be collected");
            helper.assertTrue(farAway.isAlive(), "Item outside radius (5m) must not be collected");

            // Paused toggle stops pickup; re-enabling resumes it
            iface.setAspiratorConfig(cfg.withEnabled(false));
            ItemEntity pausedDrop = spawnDrop(helper, ix + 1.2, iy, iz, new ItemStack(Items.BIRCH_PLANKS, 3), 0);
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertTrue(pausedDrop.isAlive(), "Paused Magnet-Collector must not pick up drops");

            iface.setAspiratorConfig(cfg.withEnabled(true));
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertFalse(pausedDrop.isAlive(), "Resumed Magnet-Collector must ingest birch planks ("
                    + diagDrop(helper, absIface, iface, net, pausedDrop) + ")");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.BIRCH_PLANKS))) == 3,
                    "3 birch planks must be stored after resuming");

            // Golem animation toggle OFF: hides 3D Phantom Golem immediately while STILL magnetically pulling & ingesting items!
            ServerPlayer togglePlayer = GolemGameTests.testPlayer(helper);
            InterfaceMenu toggleMenu = new InterfaceMenu(49, togglePlayer.getInventory(), iface.getConfig(),
                    iface.getStock(), iface.getInbox(), iface.getUpgrades(), iface.getAspirator(), iface.menuData(), iface);
            helper.assertTrue(toggleMenu.isAspiratorShowGolem(), "InterfaceMenu must report Golem: ON by default");
            helper.assertTrue(toggleMenu.clickMenuButton(togglePlayer, InterfaceMenu.BUTTON_TOGGLE_ASPIRATOR_GOLEM),
                    "BUTTON_TOGGLE_ASPIRATOR_GOLEM must toggle showGolem OFF");
            helper.assertFalse(iface.aspiratorConfig().showGolem() || toggleMenu.isAspiratorShowGolem(),
                    "showGolem must be false after toggling Golem: OFF");
            helper.assertFalse(AspiratorTicker.hasVisibleBlockPresence(helper.getLevel(), absIface),
                    "Toggling Golem: OFF must immediately clear visible Phantom Golem presence");

            ItemEntity hiddenGolemDrop = spawnDrop(helper, ix + 1.8, iy, iz, new ItemStack(Items.OAK_PLANKS, 5), 0);
            InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            helper.assertFalse(AspiratorTicker.hasVisibleBlockPresence(helper.getLevel(), absIface),
                    "Hidden Golem mode must never broadcast visible Phantom Golem presence while pulling");
            helper.assertTrue(hiddenGolemDrop.getDeltaMovement().lengthSqr() > 0.01 && hiddenGolemDrop.getDeltaMovement().x < 0.0,
                    "Hidden Golem mode must still magnetically pull items directly toward the Golem Interface block");
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertFalse(hiddenGolemDrop.isAlive(), "Hidden Golem mode must ingest pulled items into network ("
                    + diagDrop(helper, absIface, iface, net, hiddenGolemDrop) + ")");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_PLANKS))) == 5,
                    "5 oak planks must be stored while Golem animation is turned OFF");

            // Toggle Golem animation back ON and verify presence resumes
            helper.assertTrue(toggleMenu.clickMenuButton(togglePlayer, InterfaceMenu.BUTTON_TOGGLE_ASPIRATOR_GOLEM),
                    "Second click on BUTTON_TOGGLE_ASPIRATOR_GOLEM must restore Golem: ON");
            helper.assertTrue(iface.aspiratorConfig().showGolem() && toggleMenu.isAspiratorShowGolem(),
                    "showGolem must be true again after toggling back ON");
            InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            helper.assertTrue(AspiratorTicker.hasVisibleBlockPresence(helper.getLevel(), absIface),
                    "Re-enabling Golem: ON must restore visible Phantom Golem presence");

            // Redstone Module pause (HIGH mode with no signal pauses; redstone block resumes)
            int rsSlot = -1;
            for (int s = 0; s < iface.getUpgrades().getContainerSize(); s++) {
                if (iface.getUpgrades().canPlaceItem(s, new ItemStack(ModItems.REDSTONE_MODULE.get()))) {
                    rsSlot = s;
                    break;
                }
            }
            helper.assertTrue(rsSlot >= 0, "Interface must have a Redstone Module upgrade slot");
            iface.getUpgrades().setItem(rsSlot, new ItemStack(ModItems.REDSTONE_MODULE.get()));
            iface.menuData().set(0, RedstoneMode.HIGH.ordinal());

            ItemEntity redstoneDrop = spawnDrop(helper, ix + 1.2, iy, iz, new ItemStack(Items.JUNGLE_PLANKS, 4), 0);
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertTrue(redstoneDrop.isAlive(), "Unpowered Redstone HIGH mode must pause Magnet-Collector");

            BlockPos redstoneRel = GolemGameTests.TERM.west();
            helper.setBlock(redstoneRel, Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertFalse(redstoneDrop.isAlive(), "Powered Redstone HIGH mode must collect jungle planks ("
                    + diagDrop(helper, absIface, iface, net, redstoneDrop) + ")");
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.JUNGLE_PLANKS))) == 4,
                    "4 jungle planks must be stored while redstone-powered");

            // Zero overflow loss when disks are nearly full / full (1k disk holds 1000 items total)
            long used = net.itemCountOf(ItemKey.of(namedIngot))
                    + net.itemCountOf(ItemKey.of(new ItemStack(Items.SPRUCE_PLANKS)))
                    + net.itemCountOf(ItemKey.of(new ItemStack(Items.BIRCH_PLANKS)))
                    + net.itemCountOf(ItemKey.of(new ItemStack(Items.OAK_PLANKS)))
                    + net.itemCountOf(ItemKey.of(new ItemStack(Items.JUNGLE_PLANKS)));
            int toFill = (int) (1000 - used - 10);
            ItemStack fillRem = net.insertItem(new ItemStack(Items.STONE, toFill), false);
            helper.assertTrue(fillRem.isEmpty(), "Filling disk to leave 10 free slots must succeed");

            ItemEntity partialDrop = spawnDrop(helper, ix + 1.2, iy, iz, new ItemStack(Items.ACACIA_PLANKS, 25), 0);
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(Items.ACACIA_PLANKS))) == 10,
                    "Exactly 10 acacia planks must fit in remaining disk room");
            helper.assertTrue(partialDrop.isAlive() && partialDrop.getItem().getCount() == 15,
                    "Remaining 15 acacia planks must stay intact on ground (got alive=" + partialDrop.isAlive()
                            + ", count=" + partialDrop.getItem().getCount() + ")");

            ItemEntity fullDrop = spawnDrop(helper, ix + 1.4, iy, iz, new ItemStack(Items.DARK_OAK_PLANKS, 12), 0);
            for (int t = 0; t < 12; t++) {
                InterfaceBlockEntity.serverTick(helper.getLevel(), absIface, iface.getBlockState(), iface);
            }
            helper.assertTrue(fullDrop.isAlive() && fullDrop.getItem().getCount() == 12,
                    "Full network must leave all 12 dark oak planks untouched on ground");

            helper.succeed();
        });
    }

    /**
     * Verifies InterfaceMenu shift-click Aspirator installation, disabled normal slots, BUTTON_OPEN_ASPIRATOR ->
     * AetherialAspiratorMenu editing -> BUTTON_BACK returning to InterfaceMenu, Caliper transfer between Interfaces,
     * and block removal dropping the configured Aetherial Aspirator intact.
     */
    @GameTest(template = T, timeoutTicks = 120, batch = "aspirator_iface_3")
    public static void interfaceMagnetMenuWorkflowCaliperAndDrop(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);
        helper.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());
        helper.setBlock(GolemGameTests.PROV, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());

        BlockPos absIface = helper.absolutePos(GolemGameTests.TERM);
        BlockPos absTarget = helper.absolutePos(GolemGameTests.PROV);

        helper.runAfterDelay(5, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(helper);
            player.moveTo(absIface.getX() + 0.5, absIface.getY() + 1.0, absIface.getZ() + 1.5, 0f, 0f);

            InterfaceBlockEntity iface = helper.getLevel().getBlockEntity(absIface) instanceof InterfaceBlockEntity be ? be : null;
            InterfaceBlockEntity targetIface = helper.getLevel().getBlockEntity(absTarget) instanceof InterfaceBlockEntity be ? be : null;
            helper.assertTrue(iface != null && targetIface != null, "Both InterfaceBlockEntities must exist");

            player.getInventory().setItem(0, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 8));

            InterfaceMenu menu = new InterfaceMenu(41, player.getInventory(), iface.getConfig(), iface.getStock(),
                    iface.getInbox(), iface.getUpgrades(), iface.getAspirator(), iface.menuData(), iface);

            // Locate player hotbar slots 0 & 1 inside the menu
            int hotbar0 = -1;
            int hotbar1 = -1;
            for (int i = 0; i < menu.slots.size(); i++) {
                Slot s = menu.slots.get(i);
                if (s.container == player.getInventory()) {
                    if (s.getContainerSlot() == 0) {
                        hotbar0 = i;
                    } else if (s.getContainerSlot() == 1) {
                        hotbar1 = i;
                    }
                }
            }
            helper.assertTrue(hotbar0 >= 0 && hotbar1 >= 0, "Hotbar slots must be present in InterfaceMenu");

            // 1. Shift-click Aspirator from player inventory -> installs into Aspirator slot
            menu.quickMoveStack(player, hotbar0);
            helper.assertTrue(iface.hasAspirator() && menu.hasAspirator(),
                    "Shift-clicking Aspirator must install it into Interface");
            helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "Hotbar slot 0 must be emptied");

            // 2. All 27 normal slots must be inactive and regular shift-click must not enter disabled inbox
            for (int i = 0; i < InterfaceBlockEntity.SLOTS * 3; i++) {
                helper.assertFalse(menu.slots.get(i).isActive(), "Normal Interface slot " + i + " must be inactive in Magnet mode");
            }
            ItemStack moved = menu.quickMoveStack(player, hotbar1);
            helper.assertTrue(moved.isEmpty() && iface.getInbox().isEmpty(),
                    "Shift-clicking regular items in Magnet mode must not enter disabled inbox");

            // 3. Ghost edits and mode toggle are no-ops in Magnet mode
            menu.setGhost(player, 0, new ItemStack(Items.IRON_INGOT));
            helper.assertTrue(iface.getConfig().getItem(0).isEmpty(), "setGhost must be a no-op in Magnet mode");
            helper.assertFalse(menu.clickMenuButton(player, InterfaceMenu.BUTTON_MODE),
                    "BUTTON_MODE must be rejected in Magnet mode");

            // 4. Open AetherialAspiratorMenu via BUTTON_OPEN_ASPIRATOR (note: FakePlayer.openMenu is a no-op, so also construct & decode directly)
            helper.assertTrue(menu.clickMenuButton(player, InterfaceMenu.BUTTON_OPEN_ASPIRATOR),
                    "BUTTON_OPEN_ASPIRATOR must succeed");
            RegistryFriendlyByteBuf openBuf = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            openBuf.writeVarInt(-1);
            openBuf.writeBoolean(false);
            openBuf.writeBoolean(true);
            openBuf.writeBlockPos(absIface);
            AetherialAspiratorMenu clientDecoded = AetherialAspiratorMenu.fromNetwork(42, player.getInventory(), openBuf);
            helper.assertTrue(clientDecoded.fromInterface() && clientDecoded.hasBackButton()
                            && absIface.equals(clientDecoded.interfacePos),
                    "AetherialAspiratorMenu.fromNetwork must decode interfacePos and enable Back button");

            AetherialAspiratorMenu aspMenu = new AetherialAspiratorMenu(42, player.getInventory(), absIface);
            helper.assertTrue(aspMenu.fromInterface() && aspMenu.hasBackButton() && aspMenu.stillValid(player),
                    "AetherialAspiratorMenu must be bound to Interface with Back button");

            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_DEC); // 7 -> 6
            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_RADIUS_DEC); // 6 -> 5
            aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_TOGGLE_MODE); // Allow -> Deny
            aspMenu.setGhost(player, AetherialAspiratorMenu.FILTER_START, new ItemStack(Items.DIRT));

            AspiratorConfigData saved = iface.aspiratorConfig();
            helper.assertTrue(saved.radius() == 5 && saved.blacklist() && saved.filterCount() == 1
                            && saved.filterAt(0).is(Items.DIRT),
                    "AetherialAspiratorMenu edits must persist directly onto InterfaceBlockEntity");

            helper.assertTrue(aspMenu.clickMenuButton(player, AetherialAspiratorMenu.BUTTON_BACK),
                    "BUTTON_BACK must succeed when returning to InterfaceMenu");

            // 5. Caliper copy/apply transfers Magnet-Collector state & AspiratorConfigData using player's spare Aspirator
            player.getInventory().setItem(2, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            CaliperTransfers.Target srcTarget = CaliperTransfers.resolveTarget(helper.getLevel(), absIface);
            CaliperTransfers.Target dstTarget = CaliperTransfers.resolveTarget(helper.getLevel(), absTarget);
            helper.assertTrue(srcTarget != null && dstTarget != null, "Caliper targets must resolve");
            CaliperSettingsData snap = CaliperTransfers.capture(helper.getLevel(), srcTarget);
            CaliperTransfers.ApplyResult res = CaliperTransfers.apply(helper.getLevel(), dstTarget, snap, player);
            helper.assertTrue(res.applied() && res.installedUpgrades() >= 1 && targetIface.hasAspirator(),
                    "Caliper apply must install spare Aspirator onto target Interface");
            helper.assertTrue(targetIface.aspiratorConfig().equals(saved),
                    "Caliper apply must copy exact AspiratorConfigData onto target Interface");

            // 6. Breaking the Interface drops the configured Aetherial Aspirator intact
            helper.setBlock(GolemGameTests.TERM, Blocks.AIR.defaultBlockState());
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(absIface).inflate(2.5),
                    e -> e.getItem().getItem() instanceof AetherialAspiratorItem);
            helper.assertTrue(!drops.isEmpty(), "Breaking Interface must drop its installed Aetherial Aspirator");
            AspiratorConfigData droppedCfg = AetherialAspiratorItem.getConfig(drops.get(0).getItem());
            helper.assertTrue(droppedCfg.equals(saved),
                    "Dropped Aetherial Aspirator must retain its full configured filters and radius");

            helper.succeed();
        });
    }

    /**
     * Verifies across real world ticks that dropping a batch of distinct blocks/items simultaneously around an
     * Aspirator lifts and pulls ALL of them smoothly at the same time (zero instant tick-1 teleport disappearance),
     * and smoothly guides every item all the way into the scoop for 100% lossless ingestion.
     */
    @GameTest(template = T, timeoutTicks = 100, batch = "aspirator_glide_isolated")
    public static void aspiratorSimultaneousSmoothGlideNoMidairTeleport(GameTestHelper helper) {
        GolemGameTests.baseNetwork(helper);
        helper.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());

        BlockPos absCore = helper.absolutePos(GolemGameTests.CORE);
        BlockPos absIface = helper.absolutePos(GolemGameTests.TERM);
        List<ItemEntity> wave = new ArrayList<>();
        net.minecraft.world.item.Item[] samples = {
                Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT,
                Items.COPPER_INGOT, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI, Items.REDSTONE
        };

        helper.runAfterDelay(5, () -> {
            GolemNetwork.scan(helper.getLevel(), absCore);
            InterfaceBlockEntity iface = helper.getBlockEntity(GolemGameTests.TERM);
            helper.assertTrue(iface != null, "InterfaceBlockEntity must exist");
            iface.getAspirator().setItem(0, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));

            double cx = absIface.getX() + 0.5;
            double cy = absIface.getY() + 1.15;
            double cz = absIface.getZ() + 0.5;
            for (int i = 0; i < samples.length; i++) {
                double ang = i * (Math.PI * 2.0 / samples.length);
                double r = 2.4 + (i % 3) * 0.8;
                wave.add(spawnDrop(helper, cx + Math.cos(ang) * r, cy, cz + Math.sin(ang) * r,
                        new ItemStack(samples[i], 2), 0));
            }
        });

        helper.runAfterDelay(7, () -> {
            int gliding = 0;
            for (ItemEntity ent : wave) {
                helper.assertTrue(ent.isAlive(),
                        "Item spawned 2.4-4.0m away must glide visibly and NOT vanish/teleport on first 2 ticks: " + ent.getItem());
                double spd = ent.getDeltaMovement().length();
                if (spd > 0.02 && spd <= 0.55) {
                    gliding++;
                }
            }
            helper.assertTrue(gliding == samples.length,
                    "All " + samples.length + " items must accelerate smoothly and simultaneously (got " + gliding + ")");
        });

        helper.runAfterDelay(45, () -> {
            GolemNetwork net = GolemNetwork.get(helper.getLevel(), absCore);
            for (int i = 0; i < samples.length; i++) {
                ItemEntity ent = wave.get(i);
                helper.assertFalse(ent.isAlive(), "Item must finish smooth flight and be ingested: " + samples[i]);
                helper.assertTrue(net.itemCountOf(ItemKey.of(new ItemStack(samples[i]))) == 2,
                        "Network must contain both ingested items of " + samples[i]);
            }
            helper.succeed();
        });
    }

    /**
     * R01 reproduction (from audit): worn Curio Chronometer (no Aspirator) + spare inventory Chronometer (with Aspirator).
     * Opening via Curio must read/write ONLY the worn Chronometer and conserve total Aspirator count == 1.
     */
    @GameTest(template = T, timeoutTicks = 70)
    public static void auditCurioSelection(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        h.runAfterDelay(8, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 4.5, 0f, 0f);
            ItemStack spare = boundChronometer(h, GolemGameTests.CORE, 60);
            PortableChronometerItem.setAspirator(spare, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            player.getInventory().setItem(12, spare);

            if (!CuriosCompat.isLoaded()) {
                TerminalMenu menu = new TerminalMenu(21, player.getInventory(), h.getLevel(), core,
                        null, null, true, true, 0, Chronometers.CURIO);
                h.assertFalse(menu.stillValid(player), "CURIO terminal without Curios must not fall back to spare Chronometer");
                h.assertFalse(menu.getSlot(menu.aspiratorMenuSlot()).hasItem(),
                        "CURIO terminal without worn Chronometer must not expose spare's Aspirator");
                h.succeed();
                return;
            }

            ItemStack worn = boundChronometer(h, GolemGameTests.CORE, 50);
            h.assertTrue(CuriosCompat.wear(player, worn), "Curios wear failed");
            Chronometers.Found found = Chronometers.find(player);
            h.assertTrue(found != null && found.slot() == Chronometers.CURIO, "hotkey selected curio");
            TerminalMenu menu = new TerminalMenu(21, player.getInventory(), h.getLevel(), core,
                    null, null, true, true, 0, Chronometers.CURIO);
            boolean shows = menu.getSlot(menu.aspiratorMenuSlot()).hasItem();
            boolean wornHas = !PortableChronometerItem.getAspirator(Chronometers.worn(player)).isEmpty();
            int slot = -1;
            for (Slot entry : menu.slots) {
                if (entry.container == player.getInventory() && entry.getContainerSlot() == 12) {
                    slot = entry.index;
                }
            }
            h.assertTrue(slot >= 0 && menu.stillValid(player), "valid terminal");
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            menu.clicked(1, 0, ClickType.PICKUP, player);
            h.assertTrue(menu.stillValid(player) && menu.getCarried().isEmpty() && menu.getSlot(1).hasItem(),
                    "spare now on crafting grid");
            menu.clicked(menu.aspiratorMenuSlot(), 0, ClickType.PICKUP, player);
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            menu.clicked(1, 0, ClickType.PICKUP, player);
            int secondSlot = slot + 1;
            menu.clicked(secondSlot, 0, ClickType.PICKUP, player);
            menu.removed(player);
            int loose = player.getInventory().countItem(ModItems.AETHERIAL_ASPIRATOR.get());
            int installed = PortableChronometerItem.getAspirator(player.getInventory().getItem(13)).getCount();
            int equipped = PortableChronometerItem.getAspirator(Chronometers.worn(player)).getCount();
            h.assertTrue(loose + installed + equipped == 1,
                    "started with 1 module, after clicks: loose=" + loose + " installed in spare=" + installed
                            + " equipped=" + equipped);
            h.assertTrue(shows == wornHas, "terminal shows module=" + shows + " actual worn module=" + wornHas);
            h.succeed();
        });
    }

    /**
     * R01 edge cases: Curio unequip/replacement mid-open (no dupe or cross-write), Shift-click Aspirator in/out
     * with spare Chronometer present, offhand binding + swap lock + replacement, and inventory slot replacement.
     */
    @GameTest(template = T, timeoutTicks = 70)
    public static void auditCurioAndOffhandBindingEdges(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        h.runAfterDelay(8, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 4.5, 0f, 0f);
            Inventory inv = player.getInventory();

            // 1. Offhand binding + swap lock + unequip/replacement invalidation (with spare in slot 12)
            ItemStack offChrono = boundChronometer(h, GolemGameTests.CORE, 80);
            PortableChronometerItem.setAspirator(offChrono, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            ItemStack spare = boundChronometer(h, GolemGameTests.CORE, 60);
            inv.setItem(Inventory.SLOT_OFFHAND, offChrono);
            inv.setItem(12, spare);
            inv.setItem(1, new ItemStack(Items.DIRT, 4));

            TerminalMenu offMenu = new TerminalMenu(25, inv, h.getLevel(), core,
                    null, null, true, true, 0, Inventory.SLOT_OFFHAND);
            h.assertTrue(offMenu.stillValid(player), "offhand terminal must be valid");
            h.assertTrue(offMenu.getSlot(offMenu.aspiratorMenuSlot()).hasItem(),
                    "offhand terminal must display offhand Chronometer's Aspirator");

            int dirtMenuSlot = -1;
            for (Slot s : offMenu.slots) {
                if (s.container == inv && s.getContainerSlot() == 1) {
                    dirtMenuSlot = s.index;
                }
            }
            h.assertTrue(dirtMenuSlot >= 0, "dirt slot must exist");
            offMenu.clicked(dirtMenuSlot, Inventory.SLOT_OFFHAND, ClickType.SWAP, player);
            h.assertTrue(player.getOffhandItem() == offChrono && inv.getItem(1).is(Items.DIRT),
                    "SWAP with offhand button must not swap offhand Chronometer");
            offMenu.clicked(offMenu.aspiratorMenuSlot(), Inventory.SLOT_OFFHAND, ClickType.SWAP, player);
            h.assertTrue(player.getOffhandItem() == offChrono,
                    "SWAP on aspirator slot with offhand button must not move offhand Chronometer");

            // Normal in-place charge drain keeps offhand menu valid
            PortableChronometerItem.setCharge(offChrono, 65);
            h.assertTrue(offMenu.stillValid(player), "in-place charge drain must keep offhand terminal valid");

            // Replacing offhand with a different Chronometer invalidates menu and blocks extraction/cross-write
            ItemStack offReplacement = boundChronometer(h, GolemGameTests.CORE, 90);
            inv.setItem(Inventory.SLOT_OFFHAND, offReplacement);
            h.assertFalse(offMenu.stillValid(player), "replacing offhand Chronometer must invalidate terminal");
            offMenu.clicked(offMenu.aspiratorMenuSlot(), 0, ClickType.PICKUP, player);
            h.assertTrue(offMenu.getCarried().isEmpty(),
                    "clicking aspirator slot after offhand replacement must not duplicate Aspirator onto cursor");
            h.assertTrue(PortableChronometerItem.getAspirator(offReplacement).isEmpty(),
                    "replacement offhand Chronometer must never be cross-written");
            h.assertTrue(PortableChronometerItem.getAspirator(spare).isEmpty(),
                    "spare Chronometer must remain untouched");
            h.assertTrue(!PortableChronometerItem.getAspirator(offChrono).isEmpty(),
                    "original offhand Chronometer must keep its single Aspirator");

            // Clearing offhand must not fall back to spare in slot 12
            inv.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
            h.assertFalse(offMenu.stillValid(player), "cleared offhand must not fall back to spare Chronometer");

            // 2. Inventory slot replacement invalidation
            ItemStack invChrono = boundChronometer(h, GolemGameTests.CORE, 70);
            inv.setItem(0, invChrono);
            TerminalMenu invMenu = new TerminalMenu(26, inv, h.getLevel(), core,
                    null, null, true, true, 0, 0);
            h.assertTrue(invMenu.stillValid(player), "inventory-slot terminal must be valid");
            inv.setItem(0, boundChronometer(h, GolemGameTests.CORE, 70));
            h.assertFalse(invMenu.stillValid(player), "replacing inventory Chronometer instance must invalidate terminal");

            // 3. Curios edges: normal drain/toggle valid, Shift-click in/out with spare, unequip & replace mid-open
            if (CuriosCompat.isLoaded()) {
                inv.clearContent();
                ItemStack worn = boundChronometer(h, GolemGameTests.CORE, 80);
                ItemStack spareWithAsp = boundChronometer(h, GolemGameTests.CORE, 60);
                PortableChronometerItem.setAspirator(spareWithAsp, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
                inv.setItem(12, spareWithAsp);
                inv.setItem(5, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
                h.assertTrue(CuriosCompat.wear(player, worn), "Curios wear failed");

                TerminalMenu curioMenu = new TerminalMenu(27, inv, h.getLevel(), core,
                        null, null, true, true, 0, Chronometers.CURIO);
                h.assertTrue(curioMenu.stillValid(player), "Curio terminal must be valid");
                h.assertFalse(curioMenu.getSlot(curioMenu.aspiratorMenuSlot()).hasItem(),
                        "Curio terminal must start empty when worn has no Aspirator");

                int looseAspMenuSlot = -1;
                for (Slot s : curioMenu.slots) {
                    if (s.container == inv && s.getContainerSlot() == 5) {
                        looseAspMenuSlot = s.index;
                    }
                }
                h.assertTrue(looseAspMenuSlot >= 0, "loose aspirator slot must exist");

                // Shift-click loose Aspirator into worn Curio (with spare in slot 12)
                curioMenu.quickMoveStack(player, looseAspMenuSlot);
                h.assertTrue(inv.getItem(5).isEmpty(), "Shift-click must move loose Aspirator out of slot 5");
                h.assertTrue(!PortableChronometerItem.getAspirator(Chronometers.worn(player)).isEmpty(),
                        "Shift-click in must persist Aspirator onto worn Curio");
                h.assertTrue(!PortableChronometerItem.getAspirator(inv.getItem(12)).isEmpty(),
                        "Shift-click in must not disturb spare Chronometer");

                // Charge drain + toggle button keep Curio menu valid
                PortableChronometerItem.setCharge(Chronometers.worn(player), 42);
                h.assertTrue(curioMenu.stillValid(player), "charge drain on Curio must keep terminal valid");
                h.assertTrue(curioMenu.clickMenuButton(player, TerminalMenu.BUTTON_TOGGLE_ASPIRATOR),
                        "toggle button must work on Curio Chronometer");
                h.assertTrue(curioMenu.stillValid(player), "toggling Aspirator on Curio must keep terminal valid");

                // Shift-click Aspirator back out of worn Curio
                curioMenu.quickMoveStack(player, curioMenu.aspiratorMenuSlot());
                h.assertTrue(PortableChronometerItem.getAspirator(Chronometers.worn(player)).isEmpty(),
                        "Shift-click out must clear Aspirator on worn Curio");
                h.assertTrue(inv.countItem(ModItems.AETHERIAL_ASPIRATOR.get()) == 1,
                        "exactly 1 loose Aspirator must return to inventory");
                h.assertTrue(!PortableChronometerItem.getAspirator(inv.getItem(12)).isEmpty(),
                        "spare Chronometer must still hold its own Aspirator");

                // Re-slot into worn, then unequip Curio mid-open: must invalidate and refuse extraction
                int restoredSlot = -1;
                for (Slot s : curioMenu.slots) {
                    if (s.container == inv && s.getItem().is(ModItems.AETHERIAL_ASPIRATOR.get())) {
                        restoredSlot = s.index;
                        break;
                    }
                }
                h.assertTrue(restoredSlot >= 0, "returned aspirator must be in inventory");
                curioMenu.quickMoveStack(player, restoredSlot);
                ItemStack liveWorn = Chronometers.worn(player);
                h.assertTrue(!PortableChronometerItem.getAspirator(liveWorn).isEmpty(), "worn must hold Aspirator");

                CuriosCompat.wear(player, ItemStack.EMPTY);
                h.assertFalse(curioMenu.stillValid(player), "unequipping Curio mid-open must invalidate terminal");
                curioMenu.clicked(curioMenu.aspiratorMenuSlot(), 0, ClickType.PICKUP, player);
                curioMenu.quickMoveStack(player, curioMenu.aspiratorMenuSlot());
                h.assertTrue(curioMenu.getCarried().isEmpty() && inv.countItem(ModItems.AETHERIAL_ASPIRATOR.get()) == 0,
                        "unequipped Curio terminal must not duplicate Aspirator on click or quickMove");

                // Replace worn with a different Chronometer mid-open: must invalidate and never cross-write
                ItemStack worn2 = boundChronometer(h, GolemGameTests.CORE, 70);
                PortableChronometerItem.setAspirator(worn2, new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
                CuriosCompat.wear(player, worn2);
                TerminalMenu curioMenu2 = new TerminalMenu(28, inv, h.getLevel(), core,
                        null, null, true, true, 0, Chronometers.CURIO);
                h.assertTrue(curioMenu2.stillValid(player), "second Curio terminal must be valid");
                ItemStack swappedCurio = boundChronometer(h, GolemGameTests.CORE, 70);
                CuriosCompat.wear(player, swappedCurio);
                h.assertFalse(curioMenu2.stillValid(player), "replacing Curio stack must invalidate terminal");
                curioMenu2.clicked(curioMenu2.aspiratorMenuSlot(), 0, ClickType.PICKUP, player);
                h.assertTrue(curioMenu2.getCarried().isEmpty(),
                        "replaced Curio terminal must block taking Aspirator");
                h.assertTrue(PortableChronometerItem.getAspirator(Chronometers.worn(player)).isEmpty(),
                        "replaced Curio Chronometer must never receive cross-written Aspirator");
            }
            h.succeed();
        });
    }

    /**
     * R03 reproduction (verbatim from audit): portable Aspirator must skip drops targeted to a different player UUID.
     */
    @GameTest(template = T, timeoutTicks = 80)
    public static void auditTargetedDrop(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        h.runAfterDelay(8, () -> {
            ServerPlayer player = GolemGameTests.testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 4.5, 0f, 0f);
            ItemStack chrono = boundChronometer(h, GolemGameTests.CORE, 50);
            player.getInventory().setItem(0, chrono);
            TerminalMenu menu = new TerminalMenu(21, player.getInventory(), h.getLevel(), core,
                    null, null, true, true, 0, 0);
            menu.getSlot(menu.aspiratorMenuSlot()).set(new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get()));
            ItemEntity drop = spawnDrop(h, player.getX() + 1, player.getY() + 0.2, player.getZ(),
                    new ItemStack(Items.DIAMOND, 4), 0);
            drop.setTarget(UUID.randomUUID());
            for (int t = 0; t < 45; t++) {
                AspiratorTicker.tickPlayer(player);
            }
            long count = GolemNetwork.get(h.getLevel(), core).itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND)));
            h.assertTrue(drop.isAlive() && count == 0,
                    "reserved for a different player: alive=" + drop.isAlive() + " in network=" + count);
            h.succeed();
        });
    }

    /**
     * R03 edge cases: portable Aspirator collects own-UUID targeted drops while skipping other-UUID drops,
     * and stationary Interface Magnet-Collector skips ALL targeted drops (including the local player's UUID)
     * both before pull and if targeted mid-flight.
     */
    @GameTest(template = T, timeoutTicks = 80)
    public static void auditTargetedDropOwnAndStationary(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        h.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get().defaultBlockState());
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        BlockPos absIface = h.absolutePos(GolemGameTests.TERM);
        h.runAfterDelay(8, () -> {
            GolemNetwork net = GolemNetwork.scan(h.getLevel(), core);
            ServerPlayer player = GolemGameTests.testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 6.5, 0f, 0f);

            // 1. Stationary Interface Magnet-Collector skips ANY targeted drop (even player's own UUID), takes untargeted
            InterfaceBlockEntity iface = (InterfaceBlockEntity) h.getBlockEntity(GolemGameTests.TERM);
            h.assertTrue(iface != null, "InterfaceBlockEntity must exist");
            ItemStack ifaceAsp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(ifaceAsp, new AspiratorConfigData(List.of(), false, false, true, 4, true));
            iface.getAspirator().setItem(0, ifaceAsp);

            double ix = absIface.getX() + 0.5, iy = absIface.getY() + 1.2, iz = absIface.getZ() + 0.5;
            ItemEntity ifaceTargeted = spawnDrop(h, ix + 1.0, iy, iz, new ItemStack(Items.EMERALD, 3), 0);
            ifaceTargeted.setTarget(player.getUUID());
            ItemEntity ifaceFree = spawnDrop(h, ix - 1.0, iy, iz, new ItemStack(Items.GOLD_INGOT, 2), 0);
            for (int t = 0; t < 20; t++) {
                InterfaceBlockEntity.serverTick(h.getLevel(), absIface, iface.getBlockState(), iface);
            }
            h.assertTrue(ifaceTargeted.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.EMERALD))) == 0,
                    "stationary Interface must skip targeted drop (alive=" + ifaceTargeted.isAlive() + ")");
            h.assertTrue(!ifaceFree.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.GOLD_INGOT))) == 2,
                    "stationary Interface must still collect untargeted drop");
            iface.getAspirator().setItem(0, ItemStack.EMPTY);

            // 2. Portable Aspirator collects own-UUID drop and skips other-UUID drop
            ItemStack chrono = boundChronometer(h, GolemGameTests.CORE, 50);
            ItemStack portableAsp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(portableAsp, new AspiratorConfigData(List.of(), false, false, true, 4, true));
            PortableChronometerItem.setAspirator(chrono, portableAsp);
            player.getInventory().setItem(0, chrono);

            ItemEntity ownDrop = spawnDrop(h, player.getX() + 1.0, player.getY() + 0.2, player.getZ(),
                    new ItemStack(Items.AMETHYST_SHARD, 5), 0);
            ownDrop.setTarget(player.getUUID());
            ItemEntity otherDrop = spawnDrop(h, player.getX() - 1.0, player.getY() + 0.2, player.getZ(),
                    new ItemStack(Items.LAPIS_LAZULI, 6), 0);
            otherDrop.setTarget(UUID.randomUUID());

            for (int t = 0; t < 20; t++) {
                AspiratorTicker.tickPlayer(player);
            }
            h.assertTrue(!ownDrop.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.AMETHYST_SHARD))) == 5,
                    "portable Aspirator must collect drop targeted to its own player");
            h.assertTrue(otherDrop.isAlive() && net.itemCountOf(ItemKey.of(new ItemStack(Items.LAPIS_LAZULI))) == 0,
                    "portable Aspirator must skip drop targeted to another player");
            h.succeed();
        });
    }

    /**
     * R07 reproduction (verbatim from audit): 192 disallowed cobblestone stacks before 1 allowed diamond stack
     * must not starve diamond collection on stationary Interface Magnet-Collector.
     */
    @GameTest(template = T, timeoutTicks = 120)
    public static void auditFilterStarvation(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        h.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get());
        BlockPos at = h.absolutePos(GolemGameTests.TERM);
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        h.runAfterDelay(6, () -> {
            GolemNetwork.scan(h.getLevel(), core);
            InterfaceBlockEntity iface = (InterfaceBlockEntity) h.getBlockEntity(GolemGameTests.TERM);
            ItemStack asp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(asp,
                    new AspiratorConfigData(List.of(new ItemStack(Items.DIAMOND)), false, false, true, 5, false));
            iface.getAspirator().setItem(0, asp);
            for (int i = 0; i < 193; i++) {
                ItemEntity item = spawnDrop(h, at.getX() - 0.7, at.getY() + 1.3, at.getZ() + 0.5,
                        new ItemStack(i == 192 ? Items.DIAMOND : Items.COBBLESTONE, 64), 0);
                item.setNoGravity(true);
            }
        });
        h.runAfterDelay(95, () -> {
            GolemNetwork n = GolemNetwork.get(h.getLevel(), core);
            long diamonds = n.itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND)));
            List<ItemEntity> left = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(5),
                    AspiratorTicker::isEligibleItemEntity);
            h.assertTrue(diamonds == 64,
                    "diamonds after 89 ticks=" + diamonds + " eligible entities still in radius=" + left.size());
            h.succeed();
        });
    }

    /**
     * R07 edge cases: continuous disallowed drop stream (>192 and >1024) on stationary Interface + portable Aspirator
     * with 220 disallowed drops before an allowed diamond must still make progress with zero starvation.
     */
    @GameTest(template = T, timeoutTicks = 120)
    public static void auditFilterStarvationContinuousAndPortable(GameTestHelper h) {
        GolemGameTests.baseNetwork(h);
        h.setBlock(GolemGameTests.TERM, ModBlocks.GOLEM_INTERFACE.get());
        BlockPos at = h.absolutePos(GolemGameTests.TERM);
        BlockPos core = h.absolutePos(GolemGameTests.CORE);
        h.runAfterDelay(6, () -> {
            GolemNetwork net = GolemNetwork.scan(h.getLevel(), core);
            InterfaceBlockEntity iface = (InterfaceBlockEntity) h.getBlockEntity(GolemGameTests.TERM);
            h.assertTrue(iface != null, "InterfaceBlockEntity must exist");
            ItemStack asp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(asp,
                    new AspiratorConfigData(List.of(new ItemStack(Items.DIAMOND)), false, false, true, 5, false));
            iface.getAspirator().setItem(0, asp);

            // Seed 1,100 disallowed cobblestone entities (> 1024 per-tick scan cap) + 1 diamond at the tail
            for (int i = 0; i < 1100; i++) {
                ItemEntity junk = spawnDrop(h, at.getX() - 0.7, at.getY() + 1.3, at.getZ() + 0.5,
                        new ItemStack(Items.COBBLESTONE, 64), 0);
                junk.setNoGravity(true);
            }
            ItemEntity firstDiamond = spawnDrop(h, at.getX() + 0.5, at.getY() + 1.3, at.getZ() + 0.5,
                    new ItemStack(Items.DIAMOND, 4), 0);
            firstDiamond.setNoGravity(true);

            // Tick 30 times while continuously adding disallowed drops every 2 ticks and a second diamond mid-stream
            ItemEntity secondDiamond = null;
            for (int t = 0; t < 30; t++) {
                if (t % 2 == 0) {
                    ItemEntity streamJunk = spawnDrop(h, at.getX() - 0.7, at.getY() + 1.3, at.getZ() + 0.5,
                            new ItemStack(Items.COBBLESTONE, 64), 0);
                    streamJunk.setNoGravity(true);
                }
                if (t == 8) {
                    secondDiamond = spawnDrop(h, at.getX() + 0.5, at.getY() + 1.3, at.getZ() + 0.5,
                            new ItemStack(Items.DIAMOND, 3), 0);
                    secondDiamond.setNoGravity(true);
                }
                InterfaceBlockEntity.serverTick(h.getLevel(), at, iface.getBlockState(), iface);
            }
            long ifaceDiamonds = net.itemCountOf(ItemKey.of(new ItemStack(Items.DIAMOND)));
            h.assertTrue(ifaceDiamonds == 7 && !firstDiamond.isAlive() && secondDiamond != null && !secondDiamond.isAlive(),
                    "stationary round-robin must collect all 7 diamonds despite 1,100+ continuous disallowed drops (got "
                            + ifaceDiamonds + ")");

            // Disable stationary Interface and discard junk before testing portable Aspirator with 220 disallowed drops
            iface.getAspirator().setItem(0, ItemStack.EMPTY);
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6))) {
                e.discard();
            }

            ServerPlayer player = GolemGameTests.testPlayer(h);
            player.moveTo(core.getX() + 0.5, core.getY() + 2.0, core.getZ() + 4.5, 0f, 0f);
            ItemStack chrono = boundChronometer(h, GolemGameTests.CORE, 50);
            ItemStack portableAsp = new ItemStack(ModItems.AETHERIAL_ASPIRATOR.get());
            AetherialAspiratorItem.setConfig(portableAsp,
                    new AspiratorConfigData(List.of(new ItemStack(Items.EMERALD)), false, false, true, 5, false));
            PortableChronometerItem.setAspirator(chrono, portableAsp);
            player.getInventory().setItem(0, chrono);

            for (int i = 0; i < 220; i++) {
                ItemEntity junk = spawnDrop(h, player.getX() + 1.0, player.getY() + 0.2, player.getZ(),
                        new ItemStack(Items.COBBLESTONE, 64), 0);
                junk.setNoGravity(true);
            }
            ItemEntity portableEmerald = spawnDrop(h, player.getX() + 1.0, player.getY() + 0.2, player.getZ(),
                    new ItemStack(Items.EMERALD, 5), 0);
            portableEmerald.setNoGravity(true);

            for (int t = 0; t < 20; t++) {
                AspiratorTicker.tickPlayer(player);
            }
            long emeralds = net.itemCountOf(ItemKey.of(new ItemStack(Items.EMERALD)));
            h.assertTrue(emeralds == 5 && !portableEmerald.isAlive(),
                    "portable Aspirator must collect 5 emeralds past 220 disallowed cobblestone stacks (got " + emeralds + ")");
            h.succeed();
        });
    }
}
