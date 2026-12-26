package dev.bladecraft.combat;

/** Slab narrow phase for a swept blade tip against a game entity AABB. */
public final class SegmentAabb {
    private SegmentAabb() {}

    public static boolean intersects(Vec3 from, Vec3 to, Vec3 min, Vec3 max) {
        double low = 0, high = 1;
        double[] a = {from.x(), from.y(), from.z()};
        double[] d = {to.x() - from.x(), to.y() - from.y(), to.z() - from.z()};
        double[] lo = {min.x(), min.y(), min.z()};
        double[] hi = {max.x(), max.y(), max.z()};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < 1e-12) {
                if (a[axis] < lo[axis] || a[axis] > hi[axis]) return false;
            } else {
                double t1 = (lo[axis] - a[axis]) / d[axis];
                double t2 = (hi[axis] - a[axis]) / d[axis];
                low = Math.max(low, Math.min(t1, t2));
                high = Math.min(high, Math.max(t1, t2));
                if (low > high) return false;
            }
        }
        return true;
    }
}
