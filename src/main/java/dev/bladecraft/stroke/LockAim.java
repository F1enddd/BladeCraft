package dev.bladecraft.stroke;

/** Angles for turning the view towards a point, in Minecraft degrees. */
final class LockAim {
    /** How quickly the view closes the gap, per second. */
    static final double RATE = 12;

    private LockAim() {}

    /** {yaw, pitch} change for this frame towards the offset (dx, dy, dz) from the eyes. */
    static double[] step(double yaw, double pitch, double dx, double dy, double dz, double dt) {
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double targetPitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        double share = 1 - Math.exp(-RATE * Math.max(0, dt));
        double turn = ((targetYaw - yaw) % 360 + 540) % 360 - 180;
        return new double[]{turn * share, (targetPitch - pitch) * share};
    }
}
