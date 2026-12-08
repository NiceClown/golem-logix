package com.golemlogix.client;

import com.golemlogix.GolemLogixMod;
import com.golemlogix.client.ghost.GolemKeys;
import com.golemlogix.system.CaliperRotations;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;

/**
 * Listens for the Brass Setting Caliper rotate keybind ({@link GolemKeys#CALIPER_ROTATE}, default R)
 * and opens the Vernier Gimbal Dial when the player is holding a Caliper and aiming at a rotatable block.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class CaliperKeyEvents {
    private CaliperKeyEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean triggered = false;
        while (GolemKeys.CALIPER_ROTATE.consumeClick()) {
            triggered = true;
        }
        if (!triggered || mc.screen != null || mc.player == null || mc.level == null) {
            return;
        }
        if (!CaliperRotations.isHoldingCaliper(mc.player)) {
            return;
        }
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = bhr.getBlockPos();
        if (!mc.player.canInteractWithBlock(pos, 1.0)) {
            return;
        }
        List<CaliperRotations.RotationCandidate> candidates = CaliperRotations.candidates(mc.level, pos);
        if (candidates.size() >= 2) {
            mc.setScreen(new CaliperRotateScreen(pos, candidates));
        }
    }
}
