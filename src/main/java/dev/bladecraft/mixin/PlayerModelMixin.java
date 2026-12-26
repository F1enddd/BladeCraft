package dev.bladecraft.mixin;

import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.render.BladeRenderer;
import dev.bladecraft.render.PlayerRig;
import dev.bladecraft.render.PlayerRigAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin implements PlayerRigAccess {
    @Shadow @Final private boolean slim;
    @Unique private PlayerRig bladecraft$playerRig;

    @Override public PlayerRig bladecraft$existingRig() { return bladecraft$playerRig; }

    @Override public PlayerRig bladecraft$rig() {
        if (bladecraft$playerRig == null) bladecraft$playerRig = new PlayerRig((PlayerModel<?>) (Object) this, slim);
        return bladecraft$playerRig;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void bladecraft$beforeAnimation(LivingEntity entity, float swing, float amount, float age,
                                           float yaw, float pitch, CallbackInfo ci) {
        if (bladecraft$playerRig != null) bladecraft$playerRig.restore();
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void bladecraft$applyPose(LivingEntity entity, float swing, float amount, float age,
                                    float yaw, float pitch, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (entity != client.player || client.options.getCameraType().isFirstPerson()) return;
        var player = (AbstractClientPlayer) entity;
        var view = CombatInput.view(player, client.getTimer().getGameTimeDeltaPartialTick(true));
        if (view == null) return;
        var model = (PlayerModel<?>) (Object) this;
        bladecraft$rig().bind(view, BladeRenderer.itemMatrix(player, model, view, false, 0));
    }
}
