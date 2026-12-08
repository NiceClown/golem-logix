package com.golemlogix.items;

import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import com.golemlogix.blocks.AtlasCoreBlock;
import com.golemlogix.config.GolemConfig;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModTriggers;
import com.golemlogix.menu.TerminalMenu;
import com.golemlogix.security.SecurityPermission;
import com.golemlogix.system.GolemNetwork;
import com.golemlogix.system.SourceHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Portable Chronometer: a wireless crafting terminal (with a crafting grid) built into a pocket watch.
 * Bound to an Atlas Core (Shift + right-click on the core). Range: local / within the dimension /
 * interdimensional (upgraded with the Interdimensional Occult Matrix). With Ars Nouveau it spends Source from its own charge, which is
 * refilled from a jar (right-click on the jar), and an Eternal Frost Resonator next to the network powers the Chronometer remotely.
 */
public class PortableChronometerItem extends Item {
    public static final int MAX_CHARGE = 10_000;
    public static final int OPEN_COST = 20;
    public static final int DRAIN_PER_SECOND = 2;

    public PortableChronometerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public enum RangeTier {
        LOCAL("local"),
        DIMENSIONAL("dimensional"),
        CROSS_DIMENSIONAL("cross_dimensional");

        private static final RangeTier[] VALUES = values();
        private final String key;

        RangeTier(String key) {
            this.key = key;
        }

        public String getKey() {
            return key;
        }
    }

    public record TargetCore(Level level, BlockPos pos) {
    }

    /** Returns a copy of the installed Aetherial Aspirator module on this Chronometer, or EMPTY if none is slotted. */
    public static ItemStack getAspirator(ItemStack chrono) {
        if (chrono.isEmpty() || !(chrono.getItem() instanceof PortableChronometerItem)) {
            return ItemStack.EMPTY;
        }
        com.golemlogix.data.AspiratorSlotData slot = chrono.get(ModDataComponents.CHRONO_ASPIRATOR.get());
        if (slot == null || slot.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack mod = slot.copyStack();
        return (!mod.isEmpty() && mod.getItem() instanceof AetherialAspiratorItem) ? mod : ItemStack.EMPTY;
    }

    /** Installs or removes an Aetherial Aspirator module on this Chronometer (omits component when empty). */
    public static void setAspirator(ItemStack chrono, ItemStack module) {
        if (chrono.isEmpty() || !(chrono.getItem() instanceof PortableChronometerItem)) {
            return;
        }
        if (module == null || module.isEmpty() || !(module.getItem() instanceof AetherialAspiratorItem)) {
            chrono.remove(ModDataComponents.CHRONO_ASPIRATOR.get());
        } else {
            chrono.set(ModDataComponents.CHRONO_ASPIRATOR.get(), com.golemlogix.data.AspiratorSlotData.of(module));
        }
    }

    public static RangeTier getTier(ItemStack stack) {
        int t = stack.getOrDefault(ModDataComponents.WIRELESS_TIER.get(), 0);
        return RangeTier.VALUES[Math.max(0, Math.min(2, t))];
    }

    @Nullable
    public static GlobalPos getBound(ItemStack stack) {
        return stack.get(ModDataComponents.BOUND_CORE.get());
    }

    @Nullable
    public static UUID getBoundId(ItemStack stack) {
        return stack.get(ModDataComponents.BOUND_CORE_ID.get());
    }

    public static int getCharge(ItemStack stack) {
        return SourceChargeHelper.get(stack);
    }

    public static void setCharge(ItemStack stack, int charge) {
        SourceChargeHelper.set(stack, charge, MAX_CHARGE);
    }

    public static void setResonator(ItemStack stack, boolean linked) {
        if (stack.getOrDefault(ModDataComponents.RESONATOR_LINK.get(), false) != linked) {
            stack.set(ModDataComponents.RESONATOR_LINK.get(), linked);
        }
    }

    public static boolean inRange(int tier, Player player, Level netLevel, BlockPos anchor) {
        return inRange(tier, player, netLevel, anchor, GolemConfig.LOCAL_WIRELESS_RANGE.get());
    }

    public static boolean inRange(int tier, Player player, Level netLevel, BlockPos anchor, double localRange) {
        if (tier >= 2) {
            return true;
        }
        if (player.level().dimension() != netLevel.dimension()) {
            return false;
        }
        if (tier == 1) {
            return true;
        }
        // Entity#distanceToSqr (not Vec3#distanceToSqr) lets sub-level mods like Sable project coordinates automatically
        return player.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= localRange * localRange;
    }

    public static boolean inRange(int tier, Level playerLevel, Vec3 playerPos, Level netLevel, BlockPos anchor) {
        return inRange(tier, playerLevel, playerPos, netLevel, anchor, GolemConfig.LOCAL_WIRELESS_RANGE.get());
    }

    public static boolean inRange(int tier, Level playerLevel, Vec3 playerPos, Level netLevel, BlockPos anchor, double localRange) {
        if (tier >= 2) {
            return true;
        }
        if (playerLevel.dimension() != netLevel.dimension()) {
            return false;
        }
        if (tier == 1) {
            return true;
        }
        return playerPos.distanceToSqr(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5) <= localRange * localRange;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown() && level.getBlockState(context.getClickedPos()).getBlock() instanceof AtlasCoreBlock) {
            if (!level.isClientSide()) {
                ItemStack hand = context.getItemInHand();
                hand.set(ModDataComponents.BOUND_CORE.get(), GlobalPos.of(level.dimension(), context.getClickedPos()));
                if (level.getBlockEntity(context.getClickedPos()) instanceof AtlasCoreBlockEntity core) {
                    hand.set(ModDataComponents.BOUND_CORE_ID.get(), core.id());
                }
                player.displayClientMessage(Component.translatable("message.golem_logix.chronometer.bound")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (SourceChargeHelper.tryChargeFromBlock(context, MAX_CHARGE,
                "message.golem_logix.chronometer.charged", "message.golem_logix.chronometer.nothing_to_charge", 1.6f)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        // the slot the Chronometer lies in is locked while the window is open (40 = offhand)
        int locked = hand == InteractionHand.MAIN_HAND ? sp.getInventory().selected : Inventory.SLOT_OFFHAND;
        return open(sp, stack, locked) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    /**
     * Opens the terminal of the network this Chronometer is bound to: by a click with it, or by the hotkey for a Chronometer
     * anywhere on the player (Chronometers.find). locked = its inventory slot (40 = offhand), locked while the window is open,
     * or Chronometers.CURIO for one worn in the Curios slot. Returns false (with a message to the player) if it cannot.
     */
    public static boolean open(ServerPlayer sp, ItemStack stack, int locked) {
        int tier = getTier(stack).ordinal();
        TargetCore target = resolveTargetCore(sp, stack, tier);
        if (target == null) {
            return false;
        }
        GolemNetwork net = GolemNetwork.scan(target.level(), target.pos());
        String err = net.accessError(null);
        if (err != null) {
            sp.displayClientMessage(Component.translatable(err), true);
            return false;
        }
        if (!hasTerminalAccess(net, sp)) {
            sp.displayClientMessage(Component.translatable("message.golem_logix.security_denied"), true);
            return false;
        }
        if (!consumeOpenPower(sp, stack, net)) {
            return false;
        }
        sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.accessing")
                .withStyle(ChatFormatting.AQUA), true);
        // the Chronometer always has a crafting grid
        sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new TerminalMenu(id, inv, target.level(), target.pos(), null, null, true, true, tier, locked),
                        Component.translatable("container.golem_logix.chronometer")),
                buf -> {
                    buf.writeBoolean(true);
                    buf.writeBoolean(true);
                    buf.writeVarInt(locked);
                });
        return true;
    }

    /** Quietly resolves a Chronometer's live Atlas Core for background ticks without sending chat/overlay messages. */
    @Nullable
    public static TargetCore resolveLiveCore(ServerPlayer sp, ItemStack stack) {
        return resolveTargetCore(sp, stack, getTier(stack).ordinal(), true);
    }

    @Nullable
    private static TargetCore resolveTargetCore(ServerPlayer sp, ItemStack stack, int tier) {
        return resolveTargetCore(sp, stack, tier, false);
    }

    @Nullable
    private static TargetCore resolveTargetCore(ServerPlayer sp, ItemStack stack, int tier, boolean quiet) {
        Level level = sp.level();
        UUID boundId = getBoundId(stack);
        GlobalPos bound = getBound(stack);
        if (boundId == null && bound == null) {
            if (!quiet) {
                sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.unbound").withStyle(ChatFormatting.RED), true);
            }
            return null;
        }
        Level netLevel = null;
        BlockPos corePos = null;
        if (boundId != null) {
            AtlasCoreBlockEntity live = AtlasCoreBlockEntity.findLive(boundId);
            if (live != null && live.getLevel() != null && !live.getLevel().isClientSide()
                    && live.getLevel().isLoaded(live.getBlockPos())
                    && live.getLevel().getBlockState(live.getBlockPos()).getBlock() instanceof AtlasCoreBlock) {
                netLevel = live.getLevel();
                corePos = live.getBlockPos();
            }
        }
        if (netLevel == null && bound != null) {
            // trying to reach the core from another dimension is one of the secret recipe trials
            if (!quiet && level.dimension() != bound.dimension()) {
                ModTriggers.CHRONOMETER_DIMENSION.get().trigger(sp);
            }
            if (tier < 2 && level.dimension() != bound.dimension()) {
                if (!quiet) {
                    sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.other_dimension").withStyle(ChatFormatting.RED), true);
                }
                return null;
            }
            ServerLevel candidate = sp.server.getLevel(bound.dimension());
            if (candidate != null && candidate.isLoaded(bound.pos())
                    && candidate.getBlockState(bound.pos()).getBlock() instanceof AtlasCoreBlock
                    && (boundId == null || (candidate.getBlockEntity(bound.pos()) instanceof AtlasCoreBlockEntity c && boundId.equals(c.id())))) {
                netLevel = candidate;
                corePos = bound.pos();
            }
        }
        if (netLevel == null || corePos == null) {
            if (!quiet) {
                sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.lost").withStyle(ChatFormatting.RED), true);
            }
            return null;
        }
        // trying to reach the core from another dimension is one of the secret recipe trials
        if (!quiet && level.dimension() != netLevel.dimension()) {
            ModTriggers.CHRONOMETER_DIMENSION.get().trigger(sp);
        }
        if (tier < 2 && level.dimension() != netLevel.dimension()) {
            if (!quiet) {
                sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.other_dimension").withStyle(ChatFormatting.RED), true);
            }
            return null;
        }
        if (!inRange(tier, sp, netLevel, corePos)) {
            if (!quiet) {
                sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.out_of_range").withStyle(ChatFormatting.RED), true);
            }
            return null;
        }
        return new TargetCore(netLevel, corePos);
    }

    private static boolean hasTerminalAccess(GolemNetwork net, ServerPlayer player) {
        return net.hasPermission(player, SecurityPermission.INSERT)
                || net.hasPermission(player, SecurityPermission.EXTRACT)
                || net.hasPermission(player, SecurityPermission.CRAFT);
    }

    /** Power check: a Resonator on the network powers the Chronometer remotely; otherwise spend own Source charge. */
    private static boolean consumeOpenPower(ServerPlayer sp, ItemStack stack, GolemNetwork net) {
        if (!SourceHelper.sourceRequired()) {
            return true;
        }
        boolean resonator = net.hasResonator();
        setResonator(stack, resonator);
        if (resonator) {
            setCharge(stack, MAX_CHARGE);
            return true;
        }
        int charge = getCharge(stack);
        if (charge < OPEN_COST) {
            sp.displayClientMessage(Component.translatable("message.golem_logix.chronometer.empty").withStyle(ChatFormatting.RED), true);
            return false;
        }
        setCharge(stack, charge - OPEN_COST);
        return true;
    }

    /**
     * The charge changes every second while the window is open, and when charging: the hand must not "re-grab" the item every time
     * (lower and raise it again), it is the same chronometer, just with another number.
     */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(newStack.getItem());
    }

    // ------------------------------------------------------------------ charge bar

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return SourceChargeHelper.isBarVisible(stack, MAX_CHARGE);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return SourceChargeHelper.barWidth(stack, MAX_CHARGE);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return SourceChargeHelper.BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        RangeTier tier = getTier(stack);
        tooltipComponents.add(Component.translatable("tooltip.golem_logix.chronometer.tier." + tier.getKey())
                .withStyle(ChatFormatting.DARK_AQUA));

        GlobalPos bound = getBound(stack);
        if (bound != null) {
            BlockPos p = bound.pos();
            tooltipComponents.add(Component.translatable("tooltip.golem_logix.chronometer.bound", p.getX(), p.getY(), p.getZ(),
                    bound.dimension().location().toString()).withStyle(ChatFormatting.GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.golem_logix.chronometer.unbound_hint")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        if (SourceHelper.sourceRequired()) {
            if (stack.getOrDefault(ModDataComponents.RESONATOR_LINK.get(), false)) {
                tooltipComponents.add(Component.translatable("tooltip.golem_logix.chronometer.resonator")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            } else {
                tooltipComponents.add(Component.translatable("tooltip.golem_logix.chronometer.charge", getCharge(stack), MAX_CHARGE)
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        ItemStack aspirator = getAspirator(stack);
        if (!aspirator.isEmpty()) {
            tooltipComponents.add(AetherialAspiratorItem.chronometerSummaryLine(aspirator));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
