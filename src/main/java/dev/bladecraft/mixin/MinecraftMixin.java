package dev.bladecraft.mixin;

import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.combat.SwordDynamics;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$cancelVanillaAttackLoop(boolean leftClick, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (CombatInput.isSwordControlled()) ci.cancel();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void bladecraft$useHeldMouseForControl(CallbackInfoReturnable<Boolean> cir) {
        SwordDynamics state = CombatInput.current();
        if (state != null && state.isControlled()) cir.setReturnValue(true);
    }
}
