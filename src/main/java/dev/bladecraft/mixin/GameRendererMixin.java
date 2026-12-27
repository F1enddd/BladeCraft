package dev.bladecraft.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.bladecraft.stroke.StrokeClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla clears the depth buffer before the hand pass, which draws the hand over the whole
 * world. While the mod draws the sword the world depth is kept, so blocks and mobs hide the
 * parts of the blade that are behind them.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Redirect(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clear(IZ)V"))
    private void bladecraft$keepWorldDepth(int mask, boolean checkError) {
        if (!StrokeClient.drawsBlade()) RenderSystem.clear(mask, checkError);
    }
}
