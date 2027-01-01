package dev.bladecraft.mixin;

import dev.bladecraft.combat.BladeAttacks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A blade attack does not push; every other source of knockback is untouched. */
@Mixin(LivingEntity.class)
abstract class BladeKnockbackMixin {
    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void bladecraft$noBladeKnockback(double strength, double x, double z, CallbackInfo ci) {
        if (BladeAttacks.running()) ci.cancel();
    }
}
