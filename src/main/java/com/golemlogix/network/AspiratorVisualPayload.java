package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ClientHooks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client: coalesced Stage 2 suction burst (up to {@link #MAX_STACKS} sample stacks ingested this tick)
 * driving the Phantom Vacuum Copper Golem's swirling cyan vortex ribbons, orbiting 3D items, and Telegraph mirror flare.
 */
public record AspiratorVisualPayload(
        int playerEntityId,
        float sourceX,
        float sourceY,
        float sourceZ,
        List<ItemStack> stacks
) implements CustomPacketPayload {
    public static final int MAX_STACKS = 12;

    public static final Type<AspiratorVisualPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "aspirator_visual"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AspiratorVisualPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerEntityId);
                buf.writeFloat(p.sourceX);
                buf.writeFloat(p.sourceY);
                buf.writeFloat(p.sourceZ);
                int n = Math.min(MAX_STACKS, p.stacks.size());
                buf.writeVarInt(n);
                for (int i = 0; i < n; i++) {
                    ItemStack.STREAM_CODEC.encode(buf, p.stacks.get(i));
                }
            },
            buf -> {
                int id = buf.readVarInt();
                float sx = buf.readFloat();
                float sy = buf.readFloat();
                float sz = buf.readFloat();
                int n = PayloadCodecs.readCount(buf, MAX_STACKS);
                List<ItemStack> stacks = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    stacks.add(ItemStack.STREAM_CODEC.decode(buf));
                }
                return new AspiratorVisualPayload(id, sx, sy, sz, stacks);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AspiratorVisualPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientHooks.onAspiratorVisual(
                payload.playerEntityId, payload.sourceX, payload.sourceY, payload.sourceZ, payload.stacks));
    }
}
