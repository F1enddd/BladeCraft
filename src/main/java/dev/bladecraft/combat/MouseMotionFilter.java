package dev.bladecraft.combat;

/** Dampens high-frequency sensor noise while keeping large, intentional flicks responsive. */
final class MouseMotionFilter {
    static final double SUBPIXEL_DEAD_ZONE = 0.25;
    private static final double IDLE_DECAY = 0.15;
    private double x;
    private double y;

    record Motion(double x, double y) {}

    Motion accept(double dx, double dy) {
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) {
            reset();
            return new Motion(0, 0);
        }

        double length = Math.hypot(dx, dy);
        if (length <= SUBPIXEL_DEAD_ZONE) {
            x *= IDLE_DECAY;
            y *= IDLE_DECAY;
            if (Math.hypot(x, y) < SUBPIXEL_DEAD_ZONE) reset();
            return new Motion(x, y);
        }

        // Remove only subpixel noise, then adapt the filter response to the gesture size.
        double scale = (length - SUBPIXEL_DEAD_ZONE) / length;
        dx *= scale;
        dy *= scale;
        double alpha = Math.clamp(0.38 + (length - SUBPIXEL_DEAD_ZONE) * 0.035, 0.38, 0.82);
        x += (dx - x) * alpha;
        y += (dy - y) * alpha;
        return new Motion(x, y);
    }

    void reset() {
        x = y = 0;
    }
}
