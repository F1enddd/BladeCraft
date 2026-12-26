package dev.bladecraft.combat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.SwordItem;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.nio.DoubleBuffer;

/** Polls captured mouse motion and advances the local weapon simulation. */
public final class CombatInput {
    private final SwordDynamics dynamics = new SwordDynamics();
    private final Minecraft client;
    private double lastX, lastY;
    private boolean primed;
    private Vec3 target = new Vec3(.35, -.25, .55);
    private Vec3 targetRotation = new Vec3(-.2, 0, .1);

    private CombatInput(Minecraft client) { this.client = client; }

    public static void register(Minecraft client) {
        CombatInput input = new CombatInput(client);
        ClientTickEvents.END_CLIENT_TICK.register(input::tick);
    }

    private void tick(Minecraft ignored) {
        if (client.player == null || client.level == null) { primed = false; return; }
        boolean sword = client.player.getMainHandItem().getItem() instanceof SwordItem;
        dynamics.setControlled(client.options.keyAttack.isDown() && sword);
        readMouse();
        dynamics.step(target, targetRotation, 1.0 / 20.0);
    }

    private void readMouse() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            DoubleBuffer x = stack.mallocDouble(1), y = stack.mallocDouble(1);
            GLFW.glfwGetCursorPos(client.getWindow().getWindow(), x, y);
            double mx = x.get(0), my = y.get(0);
            if (primed && dynamics.isControlled()) {
                double dx = Math.max(-40, Math.min(40, mx - lastX));
                double dy = Math.max(-40, Math.min(40, my - lastY));
                target = target.add(new Vec3(dx * .006, -dy * .006, 0)).clampLength(1.45);
                targetRotation = targetRotation.add(new Vec3(-dy * .012, dx * .012, dx * .006));
            }
            lastX = mx; lastY = my; primed = true;
        }
    }

    public SwordDynamics dynamics() { return dynamics; }
}
