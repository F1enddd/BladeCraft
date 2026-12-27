package dev.bladecraft.lab.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Calls the private desktop mouse callbacks from the opt-in Test Lab companion, exactly
 * where the operating system would deliver them. Everything downstream - vanilla
 * accumulation, the BladeCraft mixins, the camera lock and the stroke model - runs for real.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    @Invoker("onMove")
    void bladecraft$move(long window, double x, double y);

    @Invoker("onPress")
    void bladecraft$press(long window, int button, int action, int modifiers);
}
