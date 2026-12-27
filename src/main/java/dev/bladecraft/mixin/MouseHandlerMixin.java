package dev.bladecraft.mixin;

import dev.bladecraft.stroke.StrokeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds the stroke from the desktop mouse callbacks. During a stroke the frame's
 * accumulated deltas are drained, so vanilla turns the camera with zero movement and the
 * cursor deltas drive the virtual point instead; outside a stroke everything passes
 * through untouched. The first move after a grab is skipped exactly like vanilla's own
 * phantom-delta handling.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow private Minecraft minecraft;
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean ignoreFirstMove;
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "onMove", at = @At("HEAD"))
    private void bladecraft$strokeMove(long window, double x, double y, CallbackInfo ci) {
        if (window != this.minecraft.getWindow().getWindow()) return;
        if (this.ignoreFirstMove || !StrokeClient.stroke().isActive() || !this.minecraft.isWindowActive()) return;
        StrokeClient.onMouseMove(x - this.xpos, y - this.ypos);
    }

    @Inject(method = "onPress", at = @At("HEAD"))
    private void bladecraft$capturePressContext(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || action != GLFW.GLFW_PRESS) return;
        if (window != this.minecraft.getWindow().getWindow()) return;
        // Captured before vanilla handles the click: a press that closes a screen (resume
        // button) must not start a stroke even though the screen is gone by the tail.
        StrokeClient.capturePressContext(this.minecraft.screen == null && this.minecraft.getOverlay() == null);
    }

    @Inject(method = "onPress", at = @At("TAIL"))
    private void bladecraft$strokeButton(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (window != this.minecraft.getWindow().getWindow()) return;
        StrokeClient.onMouseButton(button, action);
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void bladecraft$syncStroke(CallbackInfo ci) {
        StrokeClient.syncFrame();
        if (StrokeClient.locksCamera()) {
            this.accumulatedDX = 0;
            this.accumulatedDY = 0;
        }
    }
}
