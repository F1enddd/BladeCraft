package dev.bladecraft.mixin;

import dev.bladecraft.combat.BladeAttacks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No crit stars for blade attacks: the server never sends the animation. */
@Mixin(ServerPlayer.class)
abstract class BladeCritMixin {
    @Inject(method = {"crit", "magicCrit"}, at = @At("HEAD"), cancellable = true)
    private void bladecraft$noCrit(Entity target, CallbackInfo ci) {
        if (BladeAttacks.running()) ci.cancel();
    }
}
