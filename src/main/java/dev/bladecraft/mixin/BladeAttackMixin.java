package dev.bladecraft.mixin;

import dev.bladecraft.combat.BladeAttacks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the span of a server-side attack that the blade asked for. */
@Mixin(Player.class)
abstract class BladeAttackMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void bladecraft$beginBladeAttack(Entity target, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (!player.level().isClientSide) BladeAttacks.begin(player.getUUID(), target.getId());
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void bladecraft$endBladeAttack(Entity target, CallbackInfo ci) {
        if (!((Player) (Object) this).level().isClientSide) BladeAttacks.end();
    }
}
