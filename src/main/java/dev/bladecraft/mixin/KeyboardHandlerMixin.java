package dev.bladecraft.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.bladecraft.anatomy.AnatomyDebugRenderer;
import dev.bladecraft.blade.BladeModeClient;
import dev.bladecraft.stroke.CameraLock;
import dev.bladecraft.stroke.StrokeClient;
import dev.bladecraft.stroke.TestMode;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** R drives Blade Mode, V toggles the camera lock, the configurable test key (B) lifts the cut speed limit, N the damaged voxel view. G switches the sword stance in game; F3+G stays the vanilla chunk borders. */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void bladecraft$stanceKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (key != GLFW.GLFW_KEY_G && key != GLFW.GLFW_KEY_R && key != GLFW.GLFW_KEY_V && !TestMode.KEY.matches(key, scancode) && key != GLFW.GLFW_KEY_N || action != GLFW.GLFW_PRESS || window != minecraft.getWindow().getWindow()
                || minecraft.screen != null || minecraft.getOverlay() != null
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_F3)) return;
        if (TestMode.KEY.matches(key, scancode)) TestMode.toggle();
        else if (key == GLFW.GLFW_KEY_R) BladeModeClient.onKey();
        else if (key == GLFW.GLFW_KEY_V) CameraLock.toggle();
        else if (key == GLFW.GLFW_KEY_N) AnatomyDebugRenderer.toggle();
        else StrokeClient.toggleTwoHanded();
    }
}
