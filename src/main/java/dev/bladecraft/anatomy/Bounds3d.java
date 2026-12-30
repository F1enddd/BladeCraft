package dev.bladecraft.anatomy;

import java.util.Optional;

/** Axis-aligned bounds in model or world units, depending on the owning geometry snapshot. */
public record Bounds3d(Vec3d min, Vec3d max) {
    public Bounds3d {
        if (min == null || max == null) throw new IllegalArgumentException("Bounds cannot be null");
        if (min.x() > max.x() || min.y() > max.y() || min.z() > max.z()) throw new IllegalArgumentException("Inverted bounds");
    }
    public boolean contains(Vec3d p) {
        return p.x() >= min.x() && p.x() <= max.x() && p.y() >= min.y() && p.y() <= max.y() && p.z() >= min.z() && p.z() <= max.z();
    }
    public boolean intersects(Bounds3d b) {
        return max.x() >= b.min.x() && min.x() <= b.max.x() && max.y() >= b.min.y() && min.y() <= b.max.y() && max.z() >= b.min.z() && min.z() <= b.max.z();
    }
    /**
     * Broad phase for surface queries: does any point of the ray up to {@code maxDistance} lie in
     * these bounds? Unlike {@link #intersectRay} this is true for a short segment wholly inside.
     */
    public boolean overlapsSegment(Vec3d origin, Vec3d direction, double maxDistance) {
        double near = 0, far = maxDistance;
        double[] o = {origin.x(), origin.y(), origin.z()};
        double[] d = {direction.x(), direction.y(), direction.z()};
        double[] lo = {min.x(), min.y(), min.z()};
        double[] hi = {max.x(), max.y(), max.z()};
        for (int axis = 0; axis < 3; axis++) {
            // A flat face has flat bounds: widen a little so rounding cannot drop it.
            double low = lo[axis] - 1.0e-7, high = hi[axis] + 1.0e-7;
            if (Math.abs(d[axis]) < 1.0e-12) {
                if (o[axis] < low || o[axis] > high) return false;
                continue;
            }
            double a = (low - o[axis]) / d[axis], b = (high - o[axis]) / d[axis];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
            if (near > far) return false;
        }
        return true;
    }
    /** Slab ray test. Direction is expected to be normalized; t is therefore world distance. */
    public Optional<RayInterval> intersectRay(Vec3d origin, Vec3d direction, double maxDistance) {
        if (origin == null || direction == null || !Double.isFinite(maxDistance) || maxDistance < 0) return Optional.empty();
        double near = 0, far = maxDistance;
        Vec3d nearNormal = new Vec3d(0, 0, 0);
        Vec3d farNormal = new Vec3d(0, 0, 0);
        double[] o = {origin.x(), origin.y(), origin.z()};
        double[] d = {direction.x(), direction.y(), direction.z()};
        double[] lo = {min.x(), min.y(), min.z()};
        double[] hi = {max.x(), max.y(), max.z()};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < 1.0e-12) {
                if (o[axis] < lo[axis] || o[axis] > hi[axis]) return Optional.empty();
                continue;
            }
            double a = (lo[axis] - o[axis]) / d[axis];
            double b = (hi[axis] - o[axis]) / d[axis];
            double entrySign = -Math.signum(d[axis]);
            double exitSign = Math.signum(d[axis]);
            if (a > b) { double t = a; a = b; b = t; }
            if (a > near || (a == near && nearNormal.lengthSquared() == 0)) {
                near = a;
                nearNormal = switch (axis) {
                    case 0 -> new Vec3d(entrySign, 0, 0);
                    case 1 -> new Vec3d(0, entrySign, 0);
                    default -> new Vec3d(0, 0, entrySign);
                };
            }
            if (b < far || (b == far && farNormal.lengthSquared() == 0)) {
                far = b;
                farNormal = switch (axis) {
                    case 0 -> new Vec3d(exitSign, 0, 0);
                    case 1 -> new Vec3d(0, exitSign, 0);
                    default -> new Vec3d(0, 0, exitSign);
                };
            }
            if (near > far) return Optional.empty();
        }
        if (far < 0 || near > maxDistance) return Optional.empty();
        // A ray starting inside a solid reports its first exit surface.
        boolean startsInside = contains(origin);
        double contactDistance = startsInside ? far : Math.max(0, near);
        Vec3d contactNormal = startsInside ? farNormal : nearNormal;
        if (contactDistance > maxDistance || contactNormal.lengthSquared() == 0) return Optional.empty();
        return Optional.of(new RayInterval(contactDistance, far, contactNormal));
    }
    public record RayInterval(double enter, double exit, Vec3d enterNormal) {}
}
