package com.golemlogix.mixin.client;

import com.golemlogix.mixin.DevShotsFlags;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Defense-in-depth guard ensuring no code path calls {@code glfwSetCursorPos} or {@code glfwSetInputMode(..., GLFW_CURSOR, ...)}
 * while {@code golemlogix.devshots} is active.
 */
@Mixin(InputConstants.class)
public abstract class InputConstantsDevShotsMixin {
    @Inject(
            method = "grabOrReleaseMouse(JIDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void golemlogix$suppressDevShotsCursorControl(
            long window,
            int cursorValue,
            double xPos,
            double yPos,
            CallbackInfo ci
    ) {
        if (DevShotsFlags.isDevShotsActive()) {
            ci.cancel();
        }
    }
}
