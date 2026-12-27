package dev.bladecraft.stroke;

/**
 * Screen-to-view mapping for the stroke. The blade is anchored at the vanilla hand grip and
 * only its direction follows the mouse, so the one quantity the renderer needs from the
 * stroke is the view-space direction of the last segment: a GUI-pixel direction (y growing
 * downward) maps to a view-space direction by flipping y, staying parallel to the screen
 * plane through the grip.
 *
 * Pure math without Minecraft types.
 */
public final class BladeFollow {
    private BladeFollow() {}

    /**
     * Unit view-space direction for a GUI-pixel stroke direction (y down). Falls back to
     * straight up when the direction is negligible.
     */
    public static double[] viewDirection(double aimX, double aimY) {
        double x = aimX, y = -aimY;
        double length = Math.hypot(x, y);
        if (length < 1e-9) return new double[]{0, 1, 0};
        return new double[]{x / length, y / length, 0};
    }
}
