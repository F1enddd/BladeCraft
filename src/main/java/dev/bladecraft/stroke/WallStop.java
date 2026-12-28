package dev.bladecraft.stroke;

/** Keeps the blade point out of the screen area where a wall is within reach of the blade. */
final class WallStop {
    /** Longest step between two wall checks, GUI pixels. */
    static final double STEP = 6;
    /** Share of the motion kept when the blade is already against a wall. */
    static final double DRAG = .25;

    interface Blocked { boolean at(double x, double y); }

    private WallStop() {}

    /**
     * Where the point ends up when moving from (x, y) to (toX, toY). It stops before a wall
     * and slides along it on the free axis. A point that already is against a wall is only
     * slowed, so the player can always pull the blade out.
     */
    static double[] resolve(double x, double y, double toX, double toY, Blocked blocked) {
        if (blocked.at(x, y)) return new double[]{x + (toX - x) * DRAG, y + (toY - y) * DRAG};
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(toX - x, toY - y) / STEP));
        double dx = (toX - x) / steps, dy = (toY - y) / steps;
        for (int i = 0; i < steps; i++) {
            if (!blocked.at(x + dx, y + dy)) {
                x += dx;
                y += dy;
            } else if (dx != 0 && !blocked.at(x + dx, y)) {
                x += dx;
            } else if (dy != 0 && !blocked.at(x, y + dy)) {
                y += dy;
            } else {
                break;
            }
        }
        return new double[]{x, y};
    }
}
