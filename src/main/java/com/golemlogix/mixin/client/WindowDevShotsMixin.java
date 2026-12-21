package com.golemlogix.mixin.client;

import com.golemlogix.mixin.DevShotsFlags;
import com.mojang.blaze3d.platform.DisplayData;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.WindowEventHandler;
import com.mojang.blaze3d.systems.GpuBackend;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.IntBuffer;

/**
 * Prevents the DevShots GLFW window from stealing OS foreground/keyboard focus on startup or covering any active monitor.
 */
@Mixin(Window.class)
public abstract class WindowDevShotsMixin {
    @Shadow
    @Final
    private long handle;

    @Shadow
    private int windowedX;

    @Shadow
    private int windowedY;

    @Shadow
    private int x;

    @Shadow
    private int y;

    @Shadow
    private boolean focused;

    @Shadow
    private boolean fullscreen;

    @Shadow
    private boolean actuallyFullscreen;

    @Shadow
    private void refreshFramebufferSize() {
    }

    @Inject(
            method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;Lcom/mojang/blaze3d/systems/GpuBackend;)V",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwGetPrimaryMonitor()J")
    )
    private void golemlogix$preventDevShotsFullscreenHijack(
            WindowEventHandler eventHandler,
            DisplayData displayData,
            String fullscreenVideoModeString,
            String title,
            GpuBackend backend,
            CallbackInfo ci
    ) {
        if (DevShotsFlags.isDevShotsActive() && !DevShotsFlags.isKeepWindow()) {
            this.fullscreen = false;
            this.actuallyFullscreen = false;
        }
    }

    @Inject(
            method = "createGlfwWindow(IILjava/lang/String;JLcom/mojang/blaze3d/systems/GpuBackend;)J",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J")
    )
    private static void golemlogix$applyDevShotsWindowHints(
            int width,
            int height,
            String title,
            long monitor,
            GpuBackend backend,
            CallbackInfoReturnable<Long> cir
    ) {
        if (!DevShotsFlags.isDevShotsActive()) {
            return;
        }
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        if (!DevShotsFlags.isKeepWindow()) {
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        }
    }

    @Inject(
            method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;Lcom/mojang/blaze3d/systems/GpuBackend;)V",
            at = @At("RETURN")
    )
    private void golemlogix$finishDevShotsWindowSetup(
            WindowEventHandler eventHandler,
            DisplayData displayData,
            String fullscreenVideoModeString,
            String title,
            GpuBackend backend,
            CallbackInfo ci
    ) {
        if (!DevShotsFlags.isDevShotsActive() || this.handle == 0L) {
            return;
        }
        GLFW.glfwSetWindowAttrib(this.handle, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        this.focused = GLFW.glfwGetWindowAttrib(this.handle, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
        if (!DevShotsFlags.isKeepWindow()) {
            int[] pos = golemlogix$computeOutOfTheWayPos(this.handle);
            if (pos != null) {
                this.windowedX = this.x = pos[0];
                this.windowedY = this.y = pos[1];
                GLFW.glfwSetWindowPos(this.handle, pos[0], pos[1]);
            }
            GLFW.glfwShowWindow(this.handle);
            this.refreshFramebufferSize();
        }
    }

    @Unique
    private static int[] golemlogix$computeOutOfTheWayPos(long windowHandle) {
        try {
            long primary = GLFW.glfwGetPrimaryMonitor();
            PointerBuffer monitors = GLFW.glfwGetMonitors();
            int minX = 0;
            int minY = 0;
            IntBuffer px = MemoryUtil.memAllocInt(1);
            IntBuffer py = MemoryUtil.memAllocInt(1);
            try {
                for (int i = 0; monitors != null && i < monitors.limit(); i++) {
                    long monitor = monitors.get(i);
                    GLFW.glfwGetMonitorPos(monitor, px, py);
                    int mx = px.get(0);
                    int my = py.get(0);
                    if (DevShotsFlags.isSecondMonitorWindow() && monitor != primary) {
                        return new int[]{mx + 60, my + 60};
                    }
                    if (mx < minX) {
                        minX = mx;
                        minY = my;
                    }
                }
            } finally {
                MemoryUtil.memFree(px);
                MemoryUtil.memFree(py);
            }
            int[] width = new int[1];
            int[] height = new int[1];
            GLFW.glfwGetWindowSize(windowHandle, width, height);
            return new int[]{minX - (Math.max(width[0], 320) + 240), minY};
        } catch (Throwable ignored) {
            return null;
        }
    }
}
