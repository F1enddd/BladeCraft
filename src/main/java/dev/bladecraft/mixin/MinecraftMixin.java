package dev.bladecraft.mixin;

import dev.bladecraft.combat.CombatInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$cancelVanillaAttackLoop(boolean leftClick, CallbackInfo ci) {
        if (leftClick && CombatInput.ownsAttack(true)) ci.cancel();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$useHeldMouseForControl(CallbackInfoReturnable<Boolean> cir) {
        if (CombatInput.ownsAttack(true)) cir.setReturnValue(true);
    }

    @Inject(method = "setWindowActive", at = @At("TAIL"))
    private void bladecraft$releaseOnFocusLoss(boolean focused, CallbackInfo ci) {
        if (!focused) CombatInput.loseFocus();
    }
}
