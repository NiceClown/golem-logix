package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> client: coalesced Stage 2 suction burst for a stationary Golem Interface in Magnet-Collector Mode
 * (up to {@link #MAX_STACKS} sample stacks ingested this tick).
 */
public record BlockAspiratorVisualPayload(
        BlockPos pos,
        float sourceX,
        float sourceY,
        float sourceZ,
        List<ItemStack> stacks
) implements CustomPacketPayload {
    public static final int MAX_STACKS = AspiratorVisualPayload.MAX_STACKS;

    public static final Type<BlockAspiratorVisualPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block_aspirator_visual"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlockAspiratorVisualPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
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
                BlockPos pos = buf.readBlockPos();
                float sx = buf.readFloat();
                float sy = buf.readFloat();
                float sz = buf.readFloat();
                int n = PayloadCodecs.readCount(buf, MAX_STACKS);
                List<ItemStack> stacks = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    stacks.add(ItemStack.STREAM_CODEC.decode(buf));
                }
                return new BlockAspiratorVisualPayload(pos, sx, sy, sz, stacks);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BlockAspiratorVisualPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientHooks.onBlockAspiratorVisual(
                payload.pos, payload.sourceX, payload.sourceY, payload.sourceZ, payload.stacks));
    }
}
