package dev.bladecraft.mixin;

import dev.bladecraft.stroke.StrokeClient;
import dev.bladecraft.stroke.StrokeRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla first-person main-hand item with the stroke-driven blade. The
 * method only runs in the first-person hand pass, so the third-person model is untouched.
 * The vanilla arm and swing animation are skipped for this stage: the blade follows the
 * stroke without a hand pose, while the grip stays on the vanilla hand position.
 */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void bladecraft$strokeBlade(AbstractClientPlayer player, float partialTick, float pitch,
                                        InteractionHand hand, float swingProgress, ItemStack itemStack,
                                        float equipProgress, PoseStack poseStack, MultiBufferSource bufferSource,
                                        int light, CallbackInfo ci) {
        if (!StrokeClient.drawsBlade()) return;
        if (hand != InteractionHand.MAIN_HAND) {
            if (StrokeClient.twoHanded()) ci.cancel(); // both hands are on the sword
            return;
        }
        // While items are being swapped the renderer may still hold the previous one.
        if (!(itemStack.getItem() instanceof SwordItem)) return;
        ci.cancel();
        StrokeRenderer.renderBlade(poseStack, bufferSource, light, itemStack,
                player.getMainArm() == HumanoidArm.RIGHT);
    }
}
