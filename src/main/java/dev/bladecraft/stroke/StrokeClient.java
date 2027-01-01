package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import dev.bladecraft.blade.BladeModeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.SwordItem;
import org.lwjgl.glfw.GLFW;

/**
 * Client glue between the desktop input mixins and the pure stroke model. One stroke at a
 * time; the model is validated against the live game context every frame, so a stroke ends
 * by itself when a screen opens, focus is lost, the player dies or the sword leaves the
 * main hand. Raw deltas arrive in window pixels and are converted to GUI-scaled pixels so
 * GUI scale and window resizes keep the trail and the blade on the same screen path.
 */
public final class StrokeClient {
    private static final ScreenStroke STROKE = new ScreenStroke();
    private static int lastViewportWidth = -1, lastViewportHeight = -1;
    private static boolean pressContextValid;

    private static boolean twoHanded;

    private StrokeClient() {}

    public static boolean twoHanded() { return twoHanded; }

    /** The G key switches between the one-handed and the centred two-handed stance. */
    public static void toggleTwoHanded() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        twoHanded = !twoHanded;
        minecraft.player.displayClientMessage(
                Component.literal(twoHanded ? "Хват: две руки" : "Хват: одна рука"), true);
    }

    /** Whether the running Blade Mode segment really reached the mob; true once. */
    public static boolean takeReached(int entityId) { return BladeHits.takeReached(entityId); }

    /** True while the mod draws the sword itself. */
    public static boolean drawsBlade() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && (STROKE.isActive()
                || minecraft.player.getMainHandItem().getItem() instanceof SwordItem);
    }

    public static ScreenStroke stroke() { return STROKE; }

    /** Raw mouse-button callback: LMB press starts a stroke with a sword in the main hand, release ends it. */
    public static void onMouseButton(int button, int action) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        double now = Blaze3D.getTime();
        if (BladeModeClient.active()) {
            if (action != GLFW.GLFW_REPEAT) BladeModeClient.onButton(action == GLFW.GLFW_PRESS && pressContextValid);
            return;
        }
        if (action == GLFW.GLFW_PRESS) {
            if (pressContextValid && canStroke()) {
                refreshViewport();
                STROKE.press(now);
            }
        } else if (action == GLFW.GLFW_RELEASE) {
            STROKE.release(now);
        }
    }

    /** Raw mouse-move callback with window-pixel deltas; ignored unless a stroke is live. */
    public static void onMouseMove(double deltaX, double deltaY) {
        if (!STROKE.isActive() && !BladeModeClient.planning()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isWindowActive()) return;
        double scale = viewportScale(minecraft);
        if (BladeModeClient.active()) {
            BladeModeClient.onMouseMove(deltaX * scale, deltaY * scale);
            return;
        }
        // The point follows the mouse; what stops is the blade itself, see BladeCollision.
        STROKE.move(deltaX * scale, deltaY * scale, Blaze3D.getTime());
    }

    /** Per-frame bookkeeping: end stale strokes, track viewport changes, advance fade and aim. */
    public static void syncFrame() {
        double now = Blaze3D.getTime();
        if (STROKE.isActive() && !canStroke()) STROKE.release(now);
        refreshViewport();
        BladeModeClient.update();
        CameraLock.update(STROKE.isActive() && !BladeModeClient.active());
        STROKE.update();
        STROKE.prune(now);
        BladeHits.attackPending();
    }

    /** The frame's accumulated camera deltas must not turn the player while a stroke is live. */
    public static boolean locksCamera() { return STROKE.isActive() || BladeModeClient.active(); }

    public static void onWindowFocus(boolean focused) {
        if (!focused) STROKE.release(Blaze3D.getTime());
        if (!focused) BladeModeClient.onButton(false);
    }

    /** A stroke may start only with an idle in-game client holding a sword in the main hand. */
    public static boolean canStroke() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen == null
                && minecraft.getOverlay() == null
                && minecraft.level != null
                && minecraft.player != null
                && minecraft.player.isAlive()
                && minecraft.isWindowActive()
                && minecraft.mouseHandler.isMouseGrabbed()
                && !minecraft.options.hideGui
                && minecraft.player.getMainHandItem().getItem() instanceof SwordItem;
    }

    /** Captured by the press mixin before vanilla handles the click, so a click that closes a GUI never strokes. */
    public static void capturePressContext(boolean screenAndOverlayAbsent) {
        pressContextValid = screenAndOverlayAbsent;
    }

    private static void refreshViewport() {
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        if (width != lastViewportWidth || height != lastViewportHeight) {
            lastViewportWidth = width;
            lastViewportHeight = height;
            STROKE.viewport(width, height);
        }
    }

    /** GUI pixels per window pixel. */
    private static double viewportScale(Minecraft minecraft) {
        double screen = minecraft.getWindow().getScreenWidth();
        return screen > 0 ? minecraft.getWindow().getGuiScaledWidth() / screen : 1;
    }
}
