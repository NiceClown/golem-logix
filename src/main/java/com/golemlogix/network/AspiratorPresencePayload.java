package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ClientHooks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server -> client: syncs whether a player currently has an active visible Phantom Vacuum Copper Golem companion
 * and its optional aim focal target position (visible to both the player and nearby multiplayer observers).
 */
public record AspiratorPresencePayload(
        int playerEntityId,
        boolean visible,
        boolean hasTarget,
        float targetX,
        float targetY,
        float targetZ
) implements CustomPacketPayload {
    public static final Type<AspiratorPresencePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "aspirator_presence"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AspiratorPresencePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.playerEntityId);
                buf.writeBoolean(p.visible);
                buf.writeBoolean(p.hasTarget);
                if (p.hasTarget) {
                    buf.writeFloat(p.targetX);
                    buf.writeFloat(p.targetY);
                    buf.writeFloat(p.targetZ);
                }
            },
            buf -> {
                int id = buf.readVarInt();
                boolean visible = buf.readBoolean();
                boolean hasTarget = buf.readBoolean();
                float tx = hasTarget ? buf.readFloat() : 0f;
                float ty = hasTarget ? buf.readFloat() : 0f;
                float tz = hasTarget ? buf.readFloat() : 0f;
                return new AspiratorPresencePayload(id, visible, hasTarget, tx, ty, tz);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AspiratorPresencePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientHooks.onAspiratorPresence(
                payload.playerEntityId, payload.visible, payload.hasTarget,
                payload.targetX, payload.targetY, payload.targetZ));
    }
}
