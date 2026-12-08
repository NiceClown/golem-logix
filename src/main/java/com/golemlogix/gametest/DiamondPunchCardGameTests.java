package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.blockentity.CryoCalculatorBlockEntity;
import com.golemlogix.blockentity.PatternEncoderBlockEntity;
import com.golemlogix.blockentity.PatternProviderBlockEntity;
import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModBlocks;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModItems;
import com.golemlogix.items.CopperPunchCardItem;
import com.golemlogix.menu.DiamondCardMenu;
import com.golemlogix.menu.PatternEncoderMenu;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.ItemKey;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.Optional;

/**
 * GameTests for the Diamond-Dusted Punch Card:
 * 1) Shapeless blank &amp; encoded Copper Punch Card + Diamond upgrade recipes (strict non-shadowing guard) + PatternData codec round-trip.
 * 2) DiamondCardMenu side-routing cycling, locked slot safety, Clear Pattern wipe, and PatternEncoderMenu preservation.
 * 3) Real vanilla Blast Furnace autocrafting from ONE Stamping Gateway with per-input UP (ore) and NORTH (fuel) routing.
 */
@GameTestHolder(GolemLogixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiamondPunchCardGameTests {
    private static final String T = "empty";

    private DiamondPunchCardGameTests() {
    }

    /**
     * Proves blank AND encoded Copper Punch Cards upgrade cleanly with one Diamond without recipe shadowing or
     * losing encoded PatternData, Diamond Punch Cards cannot be upgraded twice, and PatternData inputFaces
     * round-trips through NBT &amp; StreamCodec.
     */
    @GameTest(template = T, timeoutTicks = 100)
    public static void diamondCardUpgradeAndRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();

        ResourceLocation blankId = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "diamond_punch_card");
        ResourceLocation upgradeId = ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "diamond_card_upgrade");
        helper.assertTrue(recipes.byKey(blankId).isPresent(), "diamond_punch_card recipe must load");
        helper.assertTrue(recipes.byKey(upgradeId).isPresent(), "diamond_card_upgrade recipe must load");

        // 1. Blank Copper Punch Card + Diamond -> blank stackable Diamond-Dusted Punch Card
        CraftingInput blankIn = CraftingInput.of(2, 1, List.of(
                new ItemStack(ModItems.COPPER_PUNCH_CARD.get()), new ItemStack(Items.DIAMOND)));
        Optional<RecipeHolder<CraftingRecipe>> blankMatch = recipes.getRecipeFor(RecipeType.CRAFTING, blankIn, level);
        helper.assertTrue(blankMatch.isPresent(), "blank copper card + diamond must match a crafting recipe");
        helper.assertTrue(blankMatch.get().id().equals(blankId),
                "blank copper card + diamond must match diamond_punch_card, got " + blankMatch.get().id());
        ItemStack blankResult = blankMatch.get().value().assemble(blankIn, level.registryAccess());
        helper.assertTrue(blankResult.is(ModItems.DIAMOND_PUNCH_CARD.get()) && blankResult.getCount() == 1,
                "blank craft result must be 1x diamond_punch_card");
        helper.assertTrue(!CopperPunchCardItem.hasPattern(blankResult) && blankResult.getMaxStackSize() == 64,
                "blank diamond card must be stackable and have no pattern");

        // 2. Encoded Copper Punch Card + Diamond -> encoded Diamond-Dusted Punch Card preserving PatternData & maxStack=1
        PatternData original = new PatternData(PatternData.Mode.PROCESSING,
                List.of(new ItemStack(Items.RAW_IRON, 1), new ItemStack(Items.COAL, 1)),
                List.of(new ItemStack(Items.IRON_INGOT, 1)));
        ItemStack encodedCopper = CopperPunchCardItem.written(ModItems.COPPER_PUNCH_CARD.get(), original);
        CraftingInput encodedIn = CraftingInput.of(2, 1, List.of(encodedCopper, new ItemStack(Items.DIAMOND)));
        Optional<RecipeHolder<CraftingRecipe>> encodedMatch = recipes.getRecipeFor(RecipeType.CRAFTING, encodedIn, level);
        helper.assertTrue(encodedMatch.isPresent(), "encoded copper card + diamond must match a crafting recipe");
        helper.assertTrue(encodedMatch.get().id().equals(upgradeId),
                "encoded copper card + diamond must match diamond_card_upgrade (not blank recipe), got "
                        + encodedMatch.get().id());
        ItemStack upgraded = encodedMatch.get().value().assemble(encodedIn, level.registryAccess());
        helper.assertTrue(upgraded.is(ModItems.DIAMOND_PUNCH_CARD.get()) && upgraded.getCount() == 1,
                "upgraded card must be 1x diamond_punch_card");
        helper.assertTrue(upgraded.getMaxStackSize() == 1, "upgraded encoded diamond card must have MAX_STACK_SIZE = 1");
        helper.assertTrue(original.equals(upgraded.get(ModDataComponents.PATTERN.get())),
                "upgraded diamond card must preserve encoded PatternData verbatim");

        // 3. Diamond-Dusted Punch Card (blank or encoded) + Diamond must NOT match either recipe
        CraftingInput alreadyDiamondBlank = CraftingInput.of(2, 1, List.of(
                new ItemStack(ModItems.DIAMOND_PUNCH_CARD.get()), new ItemStack(Items.DIAMOND)));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, alreadyDiamondBlank, level).isEmpty(),
                "blank diamond card + diamond must not match");
        CraftingInput alreadyDiamondEncoded = CraftingInput.of(2, 1, List.of(upgraded, new ItemStack(Items.DIAMOND)));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, alreadyDiamondEncoded, level).isEmpty(),
                "encoded diamond card + diamond must not match");

        // 4. PatternData CODEC & STREAM_CODEC round-trip with inputFaces + backward compat without input_faces
        PatternData routed = original.withInputFace(0, Direction.UP).withInputFace(1, Direction.NORTH);
        helper.assertTrue(routed.hasInputFaces()
                && routed.inputFace(0) == Direction.UP && routed.inputFace(1) == Direction.NORTH,
                "routed pattern must report UP and NORTH faces");
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var encodedTag = PatternData.CODEC.encodeStart(ops, routed).getOrThrow();
        PatternData fromNbt = PatternData.CODEC.parse(ops, encodedTag).getOrThrow();
        helper.assertTrue(routed.equals(fromNbt), "PatternData with inputFaces must round-trip via CODEC");

        // Strip input_faces to simulate pre-v2.6.0 legacy NBT
        if (encodedTag instanceof CompoundTag compound) {
            CompoundTag legacy = compound.copy();
            legacy.remove("input_faces");
            PatternData fromLegacy = PatternData.CODEC.parse(ops, legacy).getOrThrow();
            helper.assertTrue(!fromLegacy.hasInputFaces() && original.equals(fromLegacy),
                    "legacy NBT without input_faces must deserialize with empty inputFaces");
        }

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        PatternData.STREAM_CODEC.encode(buf, routed);
        PatternData fromNet = PatternData.STREAM_CODEC.decode(buf);
        helper.assertTrue(routed.equals(fromNet) && buf.readableBytes() == 0,
                "PatternData with inputFaces must round-trip via STREAM_CODEC");

        helper.succeed();
    }

    /**
     * Proves DiamondCardMenu locks its held card slot, cycles/resets per-slot inputFaces onto the held card,
     * clears the pattern back to a blank stackable card on BUTTON_CLEAR_PATTERN, and PatternEncoderMenu preserves
     * faces when re-stamping a Diamond card while stripping them when stamping a plain Copper card.
     */
    @GameTest(template = T, timeoutTicks = 100)
    public static void diamondCardMenuAndEncoderFaces(GameTestHelper helper) {
        ServerPlayer player = GolemGameTests.testPlayer(helper);
        Inventory inv = player.getInventory();

        PatternData base = new PatternData(PatternData.Mode.PROCESSING,
                List.of(new ItemStack(Items.RAW_IRON, 1), new ItemStack(Items.COAL, 1)),
                List.of(new ItemStack(Items.IRON_INGOT, 1)));
        ItemStack held = CopperPunchCardItem.written(ModItems.DIAMOND_PUNCH_CARD.get(), base);
        inv.setItem(0, held);
        inv.setItem(1, new ItemStack(Items.DIRT, 4));

        DiamondCardMenu menu = new DiamondCardMenu(41, inv, 0, base);
        int locked = menu.lockedMenuSlot();
        helper.assertTrue(locked >= 0, "diamond card hotbar slot must be locked");
        helper.assertTrue(menu.stillValid(player), "menu must be valid while holding encoded diamond card");

        // Locked slot refuses pickup/throw/quick-move/swap
        for (ClickType type : new ClickType[]{
                ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW, ClickType.PICKUP_ALL}) {
            menu.clicked(locked, 0, type, player);
            helper.assertTrue(inv.getItem(0).is(ModItems.DIAMOND_PUNCH_CARD.get()) && menu.getCarried().isEmpty(),
                    "locked diamond card must not move on " + type);
        }
        menu.clicked(locked == 0 ? 1 : 0, 0, ClickType.SWAP, player);
        helper.assertTrue(inv.getItem(0).is(ModItems.DIAMOND_PUNCH_CARD.get()),
                "hotbar SWAP must not swap locked diamond card");

        // Cycle slot 0 forward: Default -> UP -> DOWN, then backward -> UP
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 0);
        helper.assertTrue(inv.getItem(0).get(ModDataComponents.PATTERN.get()).inputFace(0) == Direction.UP,
                "first next click on slot 0 must set UP");
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 0);
        helper.assertTrue(inv.getItem(0).get(ModDataComponents.PATTERN.get()).inputFace(0) == Direction.DOWN,
                "second next click on slot 0 must set DOWN");
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_PREV_BASE + 0);
        helper.assertTrue(inv.getItem(0).get(ModDataComponents.PATTERN.get()).inputFace(0) == Direction.UP,
                "prev click on slot 0 must return to UP");

        // Cycle slot 1 backward from Default -> WEST -> EAST, then middle-click reset -> Default
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_PREV_BASE + 1);
        helper.assertTrue(inv.getItem(0).get(ModDataComponents.PATTERN.get()).inputFace(1) == Direction.WEST,
                "prev click from Default on slot 1 must wrap to WEST");
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_RESET_SLOT_BASE + 1);
        helper.assertTrue(inv.getItem(0).get(ModDataComponents.PATTERN.get()).inputFace(1) == null,
                "middle-click reset on slot 1 must clear to Default");

        // Set slot 1 to NORTH and verify PatternEncoderMenu preservation vs Copper reset
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 1); // UP
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 1); // DOWN
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 1); // NORTH
        ItemStack configuredDiamond = inv.getItem(0).copy();
        PatternData cfgData = configuredDiamond.get(ModDataComponents.PATTERN.get());
        helper.assertTrue(cfgData.inputFace(0) == Direction.UP && cfgData.inputFace(1) == Direction.NORTH,
                "diamond card must hold UP on slot 0 and NORTH on slot 1");

        // Test PatternEncoderMenu preserving faces on Diamond re-stamp (including after x2!) and resetting on Copper
        BlockPos encPos = new BlockPos(2, 1, 2);
        helper.setBlock(encPos, ModBlocks.PATTERN_ENCODER.get());
        PatternEncoderBlockEntity encoder = (PatternEncoderBlockEntity) helper.getBlockEntity(encPos);
        PatternEncoderMenu encMenu = new PatternEncoderMenu(42, inv, encoder.getItems(), encoder.data(), ContainerLevelAccess.NULL);
        encMenu.getSlot(PatternEncoderMenu.CARD_OUT).setByPlayer(configuredDiamond.copy(), ItemStack.EMPTY);
        // Double counts (x2) and re-stamp onto the same Diamond card: faces must be preserved!
        encMenu.clickMenuButton(player, PatternEncoderMenu.BUTTON_MULTIPLY_2);
        encMenu.clickMenuButton(player, PatternEncoderMenu.BUTTON_ENCODE);
        PatternData restampedDiamond = encMenu.getContainer().getItem(PatternEncoderMenu.CARD_OUT).get(ModDataComponents.PATTERN.get());
        helper.assertTrue(restampedDiamond != null
                        && restampedDiamond.inputs().get(0).getCount() == 2
                        && restampedDiamond.inputFace(0) == Direction.UP
                        && restampedDiamond.inputFace(1) == Direction.NORTH,
                "re-stamping onto Diamond card after count edit must preserve per-slot inputFaces");

        // Stamp the same grid onto a plain Copper Punch Card: inputFaces must reset to empty!
        encMenu.getContainer().setItem(PatternEncoderMenu.CARD_OUT, ItemStack.EMPTY);
        encMenu.getContainer().setItem(PatternEncoderMenu.CARD_IN, new ItemStack(ModItems.COPPER_PUNCH_CARD.get(), 1));
        encMenu.clickMenuButton(player, PatternEncoderMenu.BUTTON_ENCODE);
        PatternData stampedCopper = encMenu.getContainer().getItem(PatternEncoderMenu.CARD_OUT).get(ModDataComponents.PATTERN.get());
        helper.assertTrue(stampedCopper != null && !stampedCopper.hasInputFaces(),
                "stamping onto a plain Copper Punch Card must strip inputFaces");
        encMenu.removed(player);

        // Reset Sides button clears all faces back to Default
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_RESET_ALL);
        helper.assertTrue(!inv.getItem(0).get(ModDataComponents.PATTERN.get()).hasInputFaces(),
                "BUTTON_RESET_ALL must clear all face overrides");

        // Clear Pattern button erases PATTERN & MAX_STACK_SIZE, returning blank stackable Diamond card
        menu.clickMenuButton(player, DiamondCardMenu.BUTTON_CLEAR_PATTERN);
        ItemStack afterClear = inv.getItem(0);
        helper.assertTrue(afterClear.is(ModItems.DIAMOND_PUNCH_CARD.get())
                        && !CopperPunchCardItem.hasPattern(afterClear)
                        && afterClear.getMaxStackSize() == 64,
                "BUTTON_CLEAR_PATTERN must return a blank stackable Diamond-Dusted Punch Card");
        helper.assertTrue(!menu.stillValid(player), "menu must no longer be valid after clearing pattern");

        // Also test OFF_HAND clear flow
        inv.setItem(Inventory.SLOT_OFFHAND, configuredDiamond.copy());
        DiamondCardMenu offMenu = new DiamondCardMenu(43, inv, Inventory.SLOT_OFFHAND, cfgData);
        offMenu.clickMenuButton(player, DiamondCardMenu.BUTTON_CYCLE_NEXT_BASE + 0); // UP -> DOWN
        helper.assertTrue(inv.getItem(Inventory.SLOT_OFFHAND).get(ModDataComponents.PATTERN.get()).inputFace(0) == Direction.DOWN,
                "offhand DiamondCardMenu must update offhand card");
        offMenu.clickMenuButton(player, DiamondCardMenu.BUTTON_CLEAR_PATTERN);
        helper.assertTrue(inv.getItem(Inventory.SLOT_OFFHAND).is(ModItems.DIAMOND_PUNCH_CARD.get())
                        && !CopperPunchCardItem.hasPattern(inv.getItem(Inventory.SLOT_OFFHAND)),
                "offhand BUTTON_CLEAR_PATTERN must clear offhand diamond card");

        helper.succeed();
    }

    /**
     * Real vanilla Blast Furnace autocrafting from ONE single Stamping Gateway positioned on the WEST side of
     * the Blast Furnace:
     * - Diamond-Dusted Punch Card routes Raw Iron -> UP (smelting slot 0) and Coal -> NORTH (fuel slot 1).
     * - Verifies atomic rollback when fuel slot cannot accept Coal (no stray Raw Iron left in slot 0).
     * - Verifies same-face multi-slot atomicity (two Raw Iron stacks exceeding single-slot capacity roll back cleanly).
     * - Verifies real autocrafting pushes both ingredients into their exact slots, smelts Iron Ingot, and
     *   returns the finished ingot back through the Gateway into network storage.
     */
    @GameTest(template = T, timeoutTicks = 280)
    public static void diamondCardBlastFurnaceSidedAutocraft(GameTestHelper helper) {
        BlockPos bay = GolemGameTests.baseNetwork(helper);
        helper.setBlock(GolemGameTests.CPU, ModBlocks.CRYO_CALCULATOR.get().defaultBlockState());

        // Single Stamping Gateway on the WEST side of a vanilla Blast Furnace (elevated 1 block so a Vacuum Import Bus sits beneath)
        BlockPos provPos = GolemGameTests.PROV.above();
        BlockPos pipeBelow = GolemGameTests.PROV;
        BlockPos furnacePos = provPos.east();
        BlockPos importBusPos = furnacePos.below();

        helper.setBlock(pipeBelow, ModBlocks.BASIC_SNOW_PIPE.get().defaultBlockState());
        helper.setBlock(provPos, ModBlocks.PATTERN_PROVIDER.get().defaultBlockState());
        helper.setBlock(furnacePos, Blocks.BLAST_FURNACE.defaultBlockState());
        helper.setBlock(importBusPos, ModBlocks.VACUUM_IMPORT_BUS.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, Direction.UP));

        PatternProviderBlockEntity provider = (PatternProviderBlockEntity) helper.getBlockEntity(provPos);
        BlastFurnaceBlockEntity furnace = (BlastFurnaceBlockEntity) helper.getBlockEntity(furnacePos);

        PatternData sidedSmelt = new PatternData(
                PatternData.Mode.PROCESSING,
                List.of(new ItemStack(Items.RAW_IRON, 1), new ItemStack(Items.COAL, 1)),
                List.of(new ItemStack(Items.IRON_INGOT, 1)),
                List.of(),
                List.of(Direction.UP.getSerializedName(), Direction.NORTH.getSerializedName()));
        ItemStack diamondCard = CopperPunchCardItem.written(ModItems.DIAMOND_PUNCH_CARD.get(), sidedSmelt);
        provider.getContainer().setItem(0, diamondCard);

        // Step 1 (tick 5): Verify cross-face & same-face atomic rollback, then clear and start real autocraft job
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(provider.hasMachine(), "gateway must detect Blast Furnace via sided capabilities");

            // 1a. Fill fuel slot (1) to capacity so Coal cannot fit -> Raw Iron MUST roll back atomically!
            furnace.setItem(1, new ItemStack(Items.COAL, 64));
            PatternProviderBlockEntity.PushOutcome blocked = provider.tryPushDetailed(sidedSmelt, sidedSmelt.inputs());
            helper.assertTrue(blocked == PatternProviderBlockEntity.PushOutcome.BUSY,
                    "push must return BUSY when fuel slot is full, got " + blocked);
            helper.assertTrue(furnace.getItem(0).isEmpty(),
                    "atomic rollback must leave Blast Furnace smelting slot 0 empty, got " + furnace.getItem(0));
            furnace.clearContent();

            // 1b. Two inputs targeting the SAME face (UP) whose sum exceeds the single smelting slot (40 + 40 > 64) must roll back atomically!
            PatternData sameFaceOverflow = new PatternData(
                    PatternData.Mode.PROCESSING,
                    List.of(new ItemStack(Items.RAW_IRON, 40), new ItemStack(Items.RAW_IRON, 40), new ItemStack(Items.COAL, 1)),
                    List.of(new ItemStack(Items.IRON_INGOT, 64)),
                    List.of(),
                    List.of(Direction.UP.getSerializedName(), Direction.UP.getSerializedName(), Direction.NORTH.getSerializedName()));
            PatternProviderBlockEntity.PushOutcome sameFaceBlocked = provider.tryPushDetailed(sameFaceOverflow, sameFaceOverflow.inputs());
            helper.assertTrue(sameFaceBlocked == PatternProviderBlockEntity.PushOutcome.BUSY,
                    "same-face overflow push must return BUSY, got " + sameFaceBlocked);
            helper.assertTrue(furnace.getItem(0).isEmpty() && furnace.getItem(1).isEmpty(),
                    "same-face overflow rollback must leave both furnace slots empty");

            // Now insert ingredients into the network and order 1x Iron Ingot via autocrafting!
            GolemNetwork net = GolemGameTests.net(helper, bay);
            net.insertItem(new ItemStack(Items.RAW_IRON, 2), false);
            net.insertItem(new ItemStack(Items.COAL, 2), false);
            GolemNetwork.StartResult start = net.startCrafting(ItemKey.of(new ItemStack(Items.IRON_INGOT)), 1);
            helper.assertTrue(start.type() == GolemNetwork.StartType.STARTED,
                    "sided blast furnace autocraft must start, got " + start.type());
        });

        // Step 2 (tick 35): Verify the single WEST gateway routed Raw Iron into slot 0 (UP) and Coal into slot 1 (NORTH)
        helper.runAfterDelay(35, () -> {
            boolean rawInSlot0 = furnace.getItem(0).is(Items.RAW_IRON);
            boolean burning = helper.getBlockState(furnacePos).getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT);
            helper.assertTrue(rawInSlot0, "Blast Furnace slot 0 must hold Raw Iron pushed via UP face, got " + furnace.getItem(0));
            helper.assertTrue(burning, "Blast Furnace must be lit from Coal pushed via NORTH face into fuel slot 1");
        });

        // Step 3 (tick 220): Blast Furnace takes 100 ticks to smelt -> Vacuum Import Bus returns Iron Ingot -> job DONE!
        helper.runAfterDelay(220, () -> {
            GolemNetwork net = GolemGameTests.net(helper, bay);
            long ingots = net.itemCountOf(ItemKey.of(new ItemStack(Items.IRON_INGOT)));
            helper.assertTrue(ingots == 1, "expected 1 smelted Iron Ingot in network storage, got " + ingots);
            CryoCalculatorBlockEntity cpu = (CryoCalculatorBlockEntity) helper.getBlockEntity(GolemGameTests.CPU);
            helper.assertTrue(cpu.isIdle(), "Cryo-Calculator must be idle after sided blast furnace autocraft completes");
            helper.succeed();
        });
    }
}
