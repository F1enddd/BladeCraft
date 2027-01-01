package dev.bladecraft.stroke;

/** Angles for turning the view towards a point, in Minecraft degrees. */
final class LockAim {
    /** How quickly the view closes the gap, per second. */
    static final double RATE = 12;

    private LockAim() {}

    /**
     * The spot of a target the player was looking at when the lock took it, as an offset from the
     * box centre: the look line at the distance of the centre, pulled into the box.
     */
    static double[] aimOffset(double[] eye, double[] look, double[] min, double[] max) {
        double[] centre = new double[3];
        double distance = 0;
        for (int i = 0; i < 3; i++) {
            centre[i] = (min[i] + max[i]) / 2;
            distance += (centre[i] - eye[i]) * (centre[i] - eye[i]);
        }
        distance = Math.sqrt(distance);
        double[] offset = new double[3];
        for (int i = 0; i < 3; i++) {
            offset[i] = Math.clamp(eye[i] + look[i] * distance, min[i], max[i]) - centre[i];
        }
        return offset;
    }

    /** {yaw, pitch} change for this frame towards the offset (dx, dy, dz) from the eyes. */
    static double[] step(double yaw, double pitch, double dx, double dy, double dz, double dt) {
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double targetPitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        double share = 1 - Math.exp(-RATE * Math.max(0, dt));
        double turn = ((targetYaw - yaw) % 360 + 540) % 360 - 180;
        return new double[]{turn * share, (targetPitch - pitch) * share};
    }
}
