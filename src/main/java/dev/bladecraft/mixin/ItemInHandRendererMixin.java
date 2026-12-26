package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bladecraft.combat.SwordDynamics;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void bladecraft$pose(float partialTick, PoseStack pose, BufferSource buffers,
                                 LocalPlayer player, int light, CallbackInfo ci) {
        SwordDynamics state = dev.bladecraft.combat.CombatInput.current();
        if (state == null || !state.isControlled()) return;
        pose.pushPose();
        pose.translate(state.position().x() - .35, state.position().y() + .25, state.position().z() - .55);
        pose.mulPose(new Quaternionf().rotateXYZ((float) state.rotation().x(),
                (float) state.rotation().y(), (float) state.rotation().z()));
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void bladecraft$restore(float partialTick, PoseStack pose, BufferSource buffers,
                                    LocalPlayer player, int light, CallbackInfo ci) {
        SwordDynamics state = dev.bladecraft.combat.CombatInput.current();
        if (state != null && state.isControlled()) pose.popPose();
    }
}
