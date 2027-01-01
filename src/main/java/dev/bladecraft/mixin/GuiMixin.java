package dev.bladecraft.mixin;

import dev.bladecraft.blade.BladeModeRenderer;
import dev.bladecraft.stroke.StrokeRenderer;
import dev.bladecraft.stroke.TestMode;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the fading stroke trail on top of the HUD at the tail of the GUI pass. */
@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void bladecraft$strokeTrail(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        StrokeRenderer.renderTrail(guiGraphics);
        BladeModeRenderer.render(guiGraphics);
        TestMode.renderIndicator(guiGraphics);
    }
}
