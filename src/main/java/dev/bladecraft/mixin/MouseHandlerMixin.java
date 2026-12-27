package dev.bladecraft.mixin;

import dev.bladecraft.combat.CombatInput;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean ignoreFirstMove;

    @Inject(method = "onMove", at = @At("HEAD"))
    private void bladecraft$captureMouse(long window, double x, double y, CallbackInfo ci) {
        // Vanilla discards the re-grab jump via ignoreFirstMove (it only re-seeds the
        // cursor position); capturing it anyway would throw a phantom impulse into the
        // sword physics every time the mouse is grabbed or focus returns.
        if (ignoreFirstMove) return;
        CombatInput.onMouseMove(x - xpos, y - ypos);
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void bladecraft$keepWeaponIndependentOfView(CallbackInfo ci) {
        if (CombatInput.isViewLocked()) ci.cancel();
    }
}
