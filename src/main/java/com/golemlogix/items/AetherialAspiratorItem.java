package com.golemlogix.items;

import com.golemlogix.data.AspiratorConfigData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.menu.AetherialAspiratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Aetherial Aspirator: a patinated copper-and-glass spectral golem vacuum module that slots directly into a
 * {@link PortableChronometerItem}. Right-clicking it in hand opens its 54-slot filter &amp; settings menu directly.
 */
public class AetherialAspiratorItem extends Item {
    public AetherialAspiratorItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static AspiratorConfigData getConfig(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AetherialAspiratorItem)) {
            return AspiratorConfigData.DEFAULT;
        }
        return stack.getOrDefault(ModDataComponents.ASPIRATOR_CONFIG.get(), AspiratorConfigData.DEFAULT);
    }

    public static void setConfig(ItemStack stack, @Nullable AspiratorConfigData config) {
        if (stack.isEmpty() || !(stack.getItem() instanceof AetherialAspiratorItem)) {
            return;
        }
        if (config == null || config.isDefault()) {
            stack.remove(ModDataComponents.ASPIRATOR_CONFIG.get());
        } else {
            stack.set(ModDataComponents.ASPIRATOR_CONFIG.get(), config);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        int locked = hand == InteractionHand.MAIN_HAND ? sp.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
        openForItem(sp, locked);
        return InteractionResult.CONSUME;
    }

    /** Opens the Aspirator configuration screen for a standalone module held in {@code lockedSlot}. */
    public static void openForItem(ServerPlayer sp, int lockedSlot) {
        sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new AetherialAspiratorMenu(id, inv, lockedSlot, false),
                        Component.translatable("container.golem_logix.aetherial_aspirator")),
                buf -> {
                    buf.writeVarInt(lockedSlot);
                    buf.writeBoolean(false);
                    buf.writeBoolean(false);
                });
    }

    /** Opens the Aspirator configuration screen for the module installed inside a Chronometer at {@code lockedSlot}. */
    public static void openForChronometer(ServerPlayer sp, int lockedSlot) {
        sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new AetherialAspiratorMenu(id, inv, lockedSlot, true),
                        Component.translatable("container.golem_logix.aetherial_aspirator")),
                buf -> {
                    buf.writeVarInt(lockedSlot);
                    buf.writeBoolean(true);
                    buf.writeBoolean(false);
                });
    }

    /** Opens the Aspirator configuration screen for the module installed inside a Golem Interface at {@code pos}. */
    public static void openForInterface(ServerPlayer sp, BlockPos pos) {
        sp.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new AetherialAspiratorMenu(id, inv, pos),
                        Component.translatable("container.golem_logix.aetherial_aspirator")),
                buf -> {
                    buf.writeVarInt(-1);
                    buf.writeBoolean(false);
                    buf.writeBoolean(true);
                    buf.writeBlockPos(pos);
                });
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(newStack.getItem());
    }

    /** Compact single-line summary used inside the Portable Chronometer's tooltip when an Aspirator is installed. */
    public static Component chronometerSummaryLine(ItemStack aspirator) {
        AspiratorConfigData cfg = getConfig(aspirator);
        Component state = Component.translatable(cfg.enabled()
                        ? "tooltip.golem_logix.aspirator.state.active"
                        : "tooltip.golem_logix.aspirator.state.paused")
                .withStyle(cfg.enabled() ? ChatFormatting.AQUA : ChatFormatting.GOLD);
        Component filter = formatFilterSummary(cfg);
        Component golem = Component.translatable(cfg.showGolem()
                        ? "tooltip.golem_logix.aspirator.golem.visible"
                        : "tooltip.golem_logix.aspirator.golem.hidden")
                .withStyle(cfg.showGolem() ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY);
        return Component.translatable("tooltip.golem_logix.chronometer.aspirator_installed",
                        state, cfg.radius(), filter, golem)
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component formatFilterSummary(AspiratorConfigData cfg) {
        int count = cfg.filterCount();
        if (count == 0) {
            return Component.translatable("tooltip.golem_logix.aspirator.filter.all")
                    .withStyle(ChatFormatting.GRAY);
        }
        String key = cfg.blacklist()
                ? "tooltip.golem_logix.aspirator.filter.deny"
                : "tooltip.golem_logix.aspirator.filter.allow";
        ChatFormatting col = cfg.blacklist() ? ChatFormatting.RED : ChatFormatting.GREEN;
        Component base = Component.translatable(key, count).withStyle(col);
        if (cfg.fuzzy()) {
            return base.copy().append(Component.literal(" "))
                    .append(Component.translatable("tooltip.golem_logix.aspirator.filter.fuzzy_tag")
                            .withStyle(ChatFormatting.AQUA));
        }
        return base;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag tooltipFlag) {
        AspiratorConfigData cfg = getConfig(stack);
        Component state = Component.translatable(cfg.enabled()
                        ? "tooltip.golem_logix.aspirator.state.active"
                        : "tooltip.golem_logix.aspirator.state.paused")
                .withStyle(cfg.enabled() ? ChatFormatting.AQUA : ChatFormatting.GOLD);
        lines.accept(Component.translatable("tooltip.golem_logix.aspirator.status_line", state, cfg.radius())
                .withStyle(ChatFormatting.GRAY));

        lines.accept(Component.translatable("tooltip.golem_logix.aspirator.filter_line", formatFilterSummary(cfg))
                .withStyle(ChatFormatting.GRAY));

        Component golemState = Component.translatable(cfg.showGolem()
                        ? "tooltip.golem_logix.aspirator.golem.visible"
                        : "tooltip.golem_logix.aspirator.golem.hidden")
                .withStyle(cfg.showGolem() ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY);
        lines.accept(Component.translatable("tooltip.golem_logix.aspirator.golem_line", golemState)
                .withStyle(ChatFormatting.GRAY));

        lines.accept(Component.translatable("tooltip.golem_logix.aspirator.hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, display, lines, tooltipFlag);
    }
}
