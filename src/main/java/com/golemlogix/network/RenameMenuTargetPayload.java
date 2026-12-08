package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.menu.GolemMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: inline Brass Nameplate rename in supported menus (Stamping Gateway &amp; Cryo-Void Relief Valve).
 * An empty string clears the custom name.
 */
public record RenameMenuTargetPayload(int containerId, String name) implements CustomPacketPayload {
    public static final Type<RenameMenuTargetPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "rename_menu_target"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RenameMenuTargetPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeUtf(p.name, 64);
            },
            buf -> new RenameMenuTargetPayload(buf.readVarInt(), buf.readUtf(64)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RenameMenuTargetPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof GolemMenu menu
                    && menu.containerId == p.containerId
                    && menu.stillValid(player)) {
                menu.renameTarget(player, p.name);
                menu.broadcastChanges();
            }
        });
    }
}
