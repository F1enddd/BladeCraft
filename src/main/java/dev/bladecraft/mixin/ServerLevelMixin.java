package dev.bladecraft.mixin;

import dev.bladecraft.combat.BladeMode;
import dev.bladecraft.combat.CombatInput;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Unique private int bladecraft$timeScaleCounter;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void bladecraft$slowWorldDuringBladeMode(BooleanSupplier hasTime, CallbackInfo ci) {
        BladeMode.Phase phase = CombatInput.currentBladeMode();
        if (phase != BladeMode.Phase.PLANNING && phase != BladeMode.Phase.EXECUTING) return;
        bladecraft$timeScaleCounter = (bladecraft$timeScaleCounter + 1) % 3;
        if (bladecraft$timeScaleCounter != 0) ci.cancel();
    }
}
