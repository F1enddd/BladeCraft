package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bladecraft.render.BladeRenderer;
import dev.bladecraft.render.PlayerRigAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerItemInHandLayer.class)
abstract class PlayerItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void bladecraft$atWrist(LivingEntity player, ItemStack item, ItemDisplayContext context, HumanoidArm arm,
                                    PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (player != Minecraft.getInstance().player) return;
        var model = ((PlayerItemInHandLayer<?, ?>) (Object) this).getParentModel();
        if (!(model instanceof PlayerRigAccess access)) return;
        var rig = access.bladecraft$existingRig();
        if (rig == null || rig.held() == null) return;
        if (arm == player.getMainArm()) {
            BladeRenderer.renderItem((AbstractClientPlayer) player, rig.held(), stack, buffers, light);
            ci.cancel();
        } else if (rig.supporting()) {
            ci.cancel();
        }
    }
}
