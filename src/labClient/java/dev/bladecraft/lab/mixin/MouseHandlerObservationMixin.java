package dev.bladecraft.lab.mixin;

import dev.bladecraft.lab.LabClient;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes real desktop mouse callbacks only in the opt-in Test Lab companion. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerObservationMixin {
    @Shadow private double xpos;
    @Shadow private double ypos;

    @Inject(method = "onMove", at = @At("HEAD"))
    private void bladecraft$observeMove(long window, double x, double y, CallbackInfo ci) {
        LabClient.observe("move", x - xpos, y - ypos);
    }

    @Inject(method = "onPress", at = @At("HEAD"))
    private void bladecraft$observeButton(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (action == GLFW.GLFW_PRESS) LabClient.observe("down", 0, 0);
        else if (action == GLFW.GLFW_RELEASE) LabClient.observe("up", 0, 0);
    }
}
