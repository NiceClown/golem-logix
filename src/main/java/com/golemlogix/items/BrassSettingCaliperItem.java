package com.golemlogix.items;

import com.golemlogix.blockentity.ReelRewinderBlockEntity;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.data.CaliperSettingsData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.init.ModSounds;
import com.golemlogix.menu.GolemMenu;
import com.golemlogix.system.CaliperTransfers;
import com.golemlogix.upgrade.RedstoneMode;
import com.golemlogix.upgrade.UpgradeType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Map;

/**
 * Brass Setting Caliper: copies and pastes full machine configurations
 * (modes, RedstoneMode, Priority, PatternProvider output side, filters/amounts, and upgrades)
 * while automatically installing or returning upgrades against the player's inventory.
 */
public class BrassSettingCaliperItem extends ModItemWithTooltip {
    /** Overridden on the client to format the Caliper rotate key cleanly across bilingual OS keyboard layouts. */
    public static java.util.function.Supplier<Component> rotateKeyDisplay =
            () -> Component.keybind("key.golem_logix.caliper_rotate");

    public BrassSettingCaliperItem(Properties properties) {
        super("tooltip.golem_logix.brass_setting_caliper", properties.stacksTo(1));
    }

    /** Intercepts BEFORE block useWithoutItem opens any machine GUI. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        return interactBlock(stack, ctx);
    }

    /** Fallback for programmatic callers invoking useOn directly. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return interactBlock(ctx.getItemInHand(), ctx);
    }

    private InteractionResult interactBlock(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockPos clickedPos = ctx.getClickedPos();
        CaliperTransfers.Target target = CaliperTransfers.resolveTarget(level, clickedPos);
        if (target == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!GolemMenu.hasBuildPermission(player, level, target.pos())) {
            player.displayClientMessage(Component.translatable("message.golem_logix.security_denied"), true);
            return InteractionResult.FAIL;
        }

        if (player.isShiftKeyDown()) {
            CaliperSettingsData snapshot = CaliperTransfers.capture(level, target);
            stack.set(ModDataComponents.CALIPER_SETTINGS.get(), snapshot);
            level.playSound(null, target.pos(), ModSounds.RELAY_CLICK.get(), SoundSource.PLAYERS, 0.7f, 1.35f);
            Component blockName = target.state().getBlock().getName();
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.copied", blockName)
                    .withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }

        CaliperSettingsData saved = stack.get(ModDataComponents.CALIPER_SETTINGS.get());
        if (saved == null) {
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.empty")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        CaliperTransfers.ApplyResult result = CaliperTransfers.apply(level, target, saved, player);
        if (!result.applied()) {
            level.playSound(null, target.pos(), SoundEvents.COPPER_PLACE, SoundSource.PLAYERS, 0.45f, 0.7f);
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.incompatible")
                    .withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }

        level.playSound(null, target.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55f, 1.55f);
        level.playSound(null, target.pos(), ModSounds.RELAY_CLICK.get(), SoundSource.PLAYERS, 0.5f, 1.15f);
        Component blockName = target.state().getBlock().getName();
        if (result.missingUpgrades() > 0) {
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.applied_missing",
                    blockName, result.installedUpgrades(), result.missingUpgrades()).withStyle(ChatFormatting.YELLOW), true);
        } else if (result.installedUpgrades() > 0 || result.removedUpgrades() > 0) {
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.applied_upgrades",
                    blockName, result.installedUpgrades(), result.removedUpgrades()).withStyle(ChatFormatting.AQUA), true);
        } else {
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.applied", blockName)
                    .withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.CONSUME;
    }

    /** Shift + Right-Click in the air clears stored Caliper settings. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || !stack.has(ModDataComponents.CALIPER_SETTINGS.get())) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) {
            stack.remove(ModDataComponents.CALIPER_SETTINGS.get());
            level.playSound(null, player.blockPosition(), ModSounds.RELAY_CLICK.get(), SoundSource.PLAYERS, 0.5f, 0.8f);
            player.displayClientMessage(Component.translatable("message.golem_logix.caliper.cleared")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModDataComponents.CALIPER_SETTINGS.get()) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, lines, tooltipFlag);
        lines.add(Component.translatable("tooltip.golem_logix.caliper.rotate_hint",
                rotateKeyDisplay.get()).withStyle(ChatFormatting.AQUA));
        CaliperSettingsData saved = stack.get(ModDataComponents.CALIPER_SETTINGS.get());
        if (saved == null) {
            lines.add(Component.translatable("tooltip.golem_logix.caliper.empty_hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        Block block = BuiltInRegistries.BLOCK.getOptional(saved.sourceBlockId()).orElse(null);
        Component name = block != null ? block.getName() : Component.literal(saved.sourceBlockId().toString());
        lines.add(Component.translatable("tooltip.golem_logix.caliper.stored", name).withStyle(ChatFormatting.GOLD));

        RedstoneMode rs = saved.redstoneMode();
        if (rs != null) {
            lines.add(Component.translatable("tooltip.golem_logix.caliper.redstone",
                    Component.translatable(rs.key())).withStyle(ChatFormatting.RED));
        }
        Integer provOut = saved.providerOutputOrdinal();
        Integer rewDir = saved.rewinderDirection();
        if (provOut != null) {
            ProviderOutput out = ProviderOutput.byId(provOut);
            Component dirComp = out.direction() == null
                    ? Component.translatable("gui.golem_logix.provider.output.all")
                    : Component.translatable("gui.golem_logix.provider.output." + out.direction().getName());
            lines.add(Component.translatable("tooltip.golem_logix.caliper.direction", dirComp)
                    .withStyle(ChatFormatting.AQUA));
        } else if (rewDir != null) {
            Component dirComp = Component.translatable(rewDir == ReelRewinderBlockEntity.NETWORK_TO_REEL
                    ? "gui.golem_logix.rewinder.dir.net_to_reel"
                    : "gui.golem_logix.rewinder.dir.reel_to_net");
            lines.add(Component.translatable("tooltip.golem_logix.caliper.direction", dirComp)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            Direction facing = saved.facing();
            if (facing != null) {
                lines.add(Component.translatable("tooltip.golem_logix.caliper.direction",
                        Component.translatable("gui.golem_logix.provider.output." + facing.getName()))
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        Integer prio = saved.priority();
        if (prio != null) {
            lines.add(Component.translatable("tooltip.golem_logix.caliper.priority", prio)
                    .withStyle(ChatFormatting.YELLOW));
        }
        int filters = saved.filterCount();
        if (filters > 0) {
            lines.add(Component.translatable("tooltip.golem_logix.caliper.filters", filters)
                    .withStyle(ChatFormatting.GRAY));
        }
        Map<UpgradeType, Integer> ups = saved.upgrades();
        if (!ups.isEmpty()) {
            net.minecraft.network.chat.MutableComponent list = Component.empty();
            boolean first = true;
            for (Map.Entry<UpgradeType, Integer> e : ups.entrySet()) {
                if (!first) {
                    list.append(", ");
                }
                first = false;
                list.append(e.getValue() + "x ")
                        .append(Component.translatable(CaliperTransfers.upgradeItemFor(e.getKey()).getDescriptionId()));
            }
            lines.add(Component.translatable("tooltip.golem_logix.caliper.upgrades", list)
                    .withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("tooltip.golem_logix.caliper.clear_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
