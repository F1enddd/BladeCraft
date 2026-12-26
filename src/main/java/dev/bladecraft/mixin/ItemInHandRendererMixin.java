package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.render.BladeRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void bladecraft$renderArm(AbstractClientPlayer player, float partialTick, float pitch,
                                     InteractionHand hand, float swing, ItemStack item, float equip,
                                     PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        var view = CombatInput.view(player, partialTick);
        if (view == null) return;
        if (hand == InteractionHand.MAIN_HAND) {
            BladeRenderer.firstPerson(player, view, equip, stack, buffers, light);
            ci.cancel();
        } else if (view.pose().support() > 0) {
            ci.cancel();
        }
    }
}
