package com.golemlogix.mixin.client;

import com.golemlogix.mixin.DevShotsFlags;
import com.mojang.blaze3d.platform.DisplayData;
import com.mojang.blaze3d.platform.ScreenManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.WindowEventHandler;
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

import java.nio.IntBuffer;

/**
 * Prevents the DevShots GLFW window from stealing OS foreground/keyboard focus on startup or covering any active monitor.
 */
@Mixin(Window.class)
public abstract class WindowDevShotsMixin {
    @Shadow
    @Final
    private long window;

    @Shadow
    private int windowedX;

    @Shadow
    private int windowedY;

    @Shadow
    private int x;

    @Shadow
    private int y;

    @Shadow
    private boolean fullscreen;

    @Shadow
    private boolean actuallyFullscreen;

    @Shadow
    private void refreshFramebufferSize() {
    }

    @Inject(
            method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/ScreenManager;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/fml/loading/ImmediateWindowHandler;setupMinecraftWindow(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;Ljava/util/function/LongSupplier;)J"
            )
    )
    private void golemlogix$applyDevShotsWindowHints(
            WindowEventHandler eventHandler,
            ScreenManager screenManager,
            DisplayData displayData,
            String fullscreenVideoModeString,
            String title,
            CallbackInfo ci
    ) {
        if (!DevShotsFlags.isDevShotsActive()) {
            return;
        }
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        if (!DevShotsFlags.isKeepWindow()) {
            this.fullscreen = false;
            this.actuallyFullscreen = false;
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        }
    }

    @Inject(
            method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/ScreenManager;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;)V",
            at = @At("RETURN")
    )
    private void golemlogix$finishDevShotsWindowSetup(
            WindowEventHandler eventHandler,
            ScreenManager screenManager,
            DisplayData displayData,
            String fullscreenVideoModeString,
            String title,
            CallbackInfo ci
    ) {
        if (!DevShotsFlags.isDevShotsActive() || this.window == 0L) {
            return;
        }
        GLFW.glfwSetWindowAttrib(this.window, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        if (!DevShotsFlags.isKeepWindow()) {
            int[] pos = golemlogix$computeOutOfTheWayPos(this.window);
            if (pos != null) {
                this.windowedX = this.x = pos[0];
                this.windowedY = this.y = pos[1];
                GLFW.glfwSetWindowPos(this.window, pos[0], pos[1]);
            }
            GLFW.glfwShowWindow(this.window);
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
