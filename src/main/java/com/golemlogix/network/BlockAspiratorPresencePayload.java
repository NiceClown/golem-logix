package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server -> client: syncs whether a stationary Golem Interface in Magnet-Collector Mode currently has an active
 * visible Phantom Vacuum Copper Golem and its optional aim focal target position.
 */
public record BlockAspiratorPresencePayload(
        BlockPos pos,
        boolean visible,
        boolean hasTarget,
        float targetX,
        float targetY,
        float targetZ
) implements CustomPacketPayload {
    public static final Type<BlockAspiratorPresencePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "block_aspirator_presence"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlockAspiratorPresencePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeBoolean(p.visible);
                buf.writeBoolean(p.hasTarget);
                if (p.hasTarget) {
                    buf.writeFloat(p.targetX);
                    buf.writeFloat(p.targetY);
                    buf.writeFloat(p.targetZ);
                }
            },
            buf -> {
                BlockPos pos = buf.readBlockPos();
                boolean visible = buf.readBoolean();
                boolean hasTarget = buf.readBoolean();
                float tx = hasTarget ? buf.readFloat() : 0f;
                float ty = hasTarget ? buf.readFloat() : 0f;
                float tz = hasTarget ? buf.readFloat() : 0f;
                return new BlockAspiratorPresencePayload(pos, visible, hasTarget, tx, ty, tz);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BlockAspiratorPresencePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientHooks.onBlockAspiratorPresence(
                payload.pos, payload.visible, payload.hasTarget,
                payload.targetX, payload.targetY, payload.targetZ));
    }
}
