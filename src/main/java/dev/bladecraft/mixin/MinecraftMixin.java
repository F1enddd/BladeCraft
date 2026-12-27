package dev.bladecraft.mixin;

import dev.bladecraft.stroke.StrokeClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While a stroke is live the left button no longer attacks or breaks blocks (the stage has
 * no stroke damage yet), and losing window focus ends the stroke so the vanilla camera
 * resumes cleanly.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$noAttackDuringStroke(CallbackInfoReturnable<Boolean> cir) {
        if (StrokeClient.stroke().isActive()) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$noDestroyDuringStroke(boolean bl, CallbackInfo ci) {
        if (StrokeClient.stroke().isActive()) ci.cancel();
    }

    @Inject(method = "setWindowActive", at = @At("TAIL"))
    private void bladecraft$releaseOnFocusLoss(boolean bl, CallbackInfo ci) {
        StrokeClient.onWindowFocus(bl);
    }
}
