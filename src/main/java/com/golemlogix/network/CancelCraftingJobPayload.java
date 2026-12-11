package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.menu.CalculatorMenu;
import com.golemlogix.menu.RecipeMonitorMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: cancel a specific crafting job by its unique {@code jobId}, preventing stale clicks
 * from cancelling a newer job started on the same CPU after the client's last snapshot.
 */
public record CancelCraftingJobPayload(int containerId, int rowIndex, long jobId) implements CustomPacketPayload {
    public static final Type<CancelCraftingJobPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "cancel_crafting_job"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CancelCraftingJobPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeVarInt(p.rowIndex);
                buf.writeLong(p.jobId);
            },
            buf -> new CancelCraftingJobPayload(buf.readVarInt(), buf.readVarInt(), buf.readLong()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CancelCraftingJobPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)
                    || player.containerMenu.containerId != payload.containerId
                    || !player.containerMenu.stillValid(player)) {
                return;
            }
            if (player.containerMenu instanceof RecipeMonitorMenu menu) {
                menu.cancelJobById(player, payload.rowIndex, payload.jobId);
                menu.broadcastChanges();
            } else if (player.containerMenu instanceof CalculatorMenu menu) {
                menu.cancelJobById(player, payload.jobId);
                menu.broadcastChanges();
            }
        });
    }
}
