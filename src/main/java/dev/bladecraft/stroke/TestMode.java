package dev.bladecraft.stroke;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Developer mode that lifts the minimum swing speed, and nothing else. */
public final class TestMode {
    /** Without Fabric API the mod has no language files in game, so the name is the text itself. */
    public static final KeyMapping KEY = new KeyMapping("BladeCraft — тестовый режим", GLFW.GLFW_KEY_B,
            "key.categories.gameplay");
    private static boolean on;

    private TestMode() {}

    static boolean on() { return on; }

    public static void toggle() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        on = !on;
        minecraft.player.displayClientMessage(Component.literal(on
                ? "Тестовый режим: включён, порог скорости снят" : "Тестовый режим: выключен"), true);
    }

    public static void renderIndicator(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!on || minecraft.options.hideGui) return;
        graphics.drawString(minecraft.font, "ТЕСТ: порог скорости выключен", 4, 4, 0xFFFFD040);
    }
}
