package dev.bladecraft.mixin;

import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.combat.WorldTimeScale;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Unique private WorldTimeScale bladecraft$timeScale;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void bladecraft$slowWorldDuringBladeMode(BooleanSupplier hasTime, CallbackInfo ci) {
        if (bladecraft$timeScale == null) bladecraft$timeScale = new WorldTimeScale();
        if (!bladecraft$timeScale.shouldTick(CombatInput.currentBladeMode())) ci.cancel();
    }
}
