package com.golemlogix.mixin.client;

import com.golemlogix.mixin.DevShotsFlags;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents DevShots from ever grabbing or warping the user's OS mouse cursor when entering worlds or closing screens.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerDevShotsMixin {
    @Shadow
    private boolean mouseGrabbed;

    @Inject(method = "grabMouse", at = @At("HEAD"), cancellable = true)
    private void golemlogix$suppressDevShotsMouseGrab(CallbackInfo ci) {
        if (DevShotsFlags.isDevShotsActive()) {
            this.mouseGrabbed = false;
            ci.cancel();
        }
    }

    @Inject(method = "releaseMouse", at = @At("HEAD"), cancellable = true)
    private void golemlogix$suppressDevShotsMouseReleaseWarp(CallbackInfo ci) {
        if (DevShotsFlags.isDevShotsActive()) {
            this.mouseGrabbed = false;
            ci.cancel();
        }
    }
}
