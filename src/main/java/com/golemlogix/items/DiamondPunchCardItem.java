package com.golemlogix.items;

import com.golemlogix.data.PatternData;
import com.golemlogix.init.ModDataComponents;
import com.golemlogix.menu.DiamondCardMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Diamond-Dusted Punch Card: supports per-input directional face routing for machine processing patterns
 * from a single Stamping Gateway. Shift + Right-Click in air opens its side-routing & clear GUI.
 */
public class DiamondPunchCardItem extends CopperPunchCardItem {
    public DiamondPunchCardItem(Properties properties) {
        super(properties);
    }

    /** Localized human-readable label for a target machine face (null = Default gateway side). */
    public static Component faceLabel(@Nullable Direction face) {
        if (face == null) {
            return Component.translatable("gui.golem_logix.diamond_card.side.default");
        }
        return Component.translatable("gui.golem_logix.diamond_card.side." + face.getSerializedName());
    }

    /** Short badge code drawn inside the routing GUI tile (AUTO, UP, DN, N, S, E, W). */
    public static String faceBadge(@Nullable Direction face) {
        return com.golemlogix.data.InputFaceRouting.badgeForName(PatternData.serializeFace(face));
    }

    /** Shift + right-click with an encoded card opens its side-routing & clear GUI instead of silently erasing. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && hasPattern(stack)) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                PatternData data = stack.get(ModDataComponents.PATTERN.get());
                if (data != null) {
                    int locked = hand == InteractionHand.MAIN_HAND
                            ? sp.getInventory().selected
                            : Inventory.SLOT_OFFHAND;
                    sp.openMenu(new SimpleMenuProvider(
                            (id, inv, p) -> new DiamondCardMenu(id, inv, locked, data),
                            Component.translatable("gui.golem_logix.diamond_card.title")),
                            buf -> {
                                buf.writeVarInt(locked);
                                PatternData.STREAM_CODEC.encode(buf, data);
                            });
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    protected void appendBlankTooltip(List<Component> lines) {
        lines.add(Component.translatable("tooltip.golem_logix.diamond_punch_card.blank")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
    }

    @Override
    protected void appendPatternExtra(PatternData data, List<Component> lines) {
        if (data.mode() != PatternData.Mode.PROCESSING || !data.hasInputFaces()) {
            return;
        }
        lines.add(Component.translatable("tooltip.golem_logix.diamond_punch_card.routing")
                .withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < data.inputs().size(); i++) {
            Direction face = data.inputFace(i);
            ItemStack in = data.inputs().get(i);
            if (face == null || in.isEmpty()) {
                continue;
            }
            Component name = FluidGhostItem.is(in) ? FluidGhostItem.fluid(in).getHoverName() : in.getHoverName();
            lines.add(Component.literal("  ↳ ").append(name).append(" -> ").append(faceLabel(face))
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    @Override
    protected void appendPatternHint(List<Component> lines) {
        lines.add(Component.translatable("tooltip.golem_logix.diamond_punch_card.configure_hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
