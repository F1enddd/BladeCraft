package dev.bladecraft.anatomy;

/** Immutable plane represented by a point and a normalized normal. */
public record Plane3d(Vec3d point, Vec3d normal) {
    public Plane3d {
        if (point == null || normal == null) throw new IllegalArgumentException("Plane components cannot be null");
        if (normal.lengthSquared() < 1.0e-24) throw new IllegalArgumentException("Plane normal cannot be zero");
        normal = normal.normalized();
    }

    public double signedDistance(Vec3d position) {
        return position.subtract(point).dot(normal);
    }

    /** True when the plane intersects or touches the supplied axis-aligned bounds. */
    public boolean intersects(Bounds3d bounds) {
        Vec3d center = bounds.min().add(bounds.max()).scale(0.5);
        Vec3d half = bounds.max().subtract(bounds.min()).scale(0.5);
        double projectedRadius = Math.abs(normal.x()) * half.x()
                + Math.abs(normal.y()) * half.y()
                + Math.abs(normal.z()) * half.z();
        return Math.abs(signedDistance(center)) <= projectedRadius + 1.0e-9;
    }
}
