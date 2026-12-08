package com.golemlogix.network;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.system.CaliperRotations;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: applies the candidate index selected on the Brass Setting Caliper's Vernier Gimbal Dial.
 */
public record CaliperRotatePayload(BlockPos pos, int candidateIndex) implements CustomPacketPayload {
    public static final Type<CaliperRotatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GolemLogixMod.MOD_ID, "caliper_rotate"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CaliperRotatePayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, CaliperRotatePayload::pos,
                    ByteBufCodecs.VAR_INT, CaliperRotatePayload::candidateIndex,
                    CaliperRotatePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CaliperRotatePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) {
                return;
            }
            if (player.level() instanceof ServerLevel serverLevel) {
                CaliperRotations.apply(serverLevel, payload.pos(), player, payload.candidateIndex());
            }
        });
    }
}
