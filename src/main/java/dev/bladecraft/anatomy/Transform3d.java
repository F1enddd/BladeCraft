package dev.bladecraft.anatomy;

/** Immutable entity/model-space transform. Euler rotations are applied X, then Y, then Z. */
public record Transform3d(Vec3d translation, Vec3d rotationRadians, Vec3d scale) {
    public static final Transform3d IDENTITY = new Transform3d(new Vec3d(0, 0, 0), new Vec3d(0, 0, 0), new Vec3d(1, 1, 1));

    public Transform3d {
        if (translation == null || rotationRadians == null || scale == null) throw new IllegalArgumentException("Transform components cannot be null");
        if (Math.abs(scale.x()) < 1e-12 || Math.abs(scale.y()) < 1e-12 || Math.abs(scale.z()) < 1e-12)
            throw new IllegalArgumentException("Transform scale cannot be zero");
    }

    public Vec3d transformPoint(Vec3d point) {
        double x = point.x() * scale.x();
        double y = point.y() * scale.y();
        double z = point.z() * scale.z();
        double cx = Math.cos(rotationRadians.x()), sx = Math.sin(rotationRadians.x());
        double cy = Math.cos(rotationRadians.y()), sy = Math.sin(rotationRadians.y());
        double cz = Math.cos(rotationRadians.z()), sz = Math.sin(rotationRadians.z());
        double y1 = y * cx - z * sx, z1 = y * sx + z * cx;
        double x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
        double x3 = x2 * cz - y1 * sz, y3 = x2 * sz + y1 * cz;
        return new Vec3d(x3 + translation.x(), y3 + translation.y(), z2 + translation.z());
    }

    /** Converts all eight corners; result is a conservative world-axis-aligned envelope. */
    public Bounds3d transformBounds(Bounds3d bounds) {
        Vec3d min = new Vec3d(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
        Vec3d max = new Vec3d(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
        for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) {
            Vec3d corner = new Vec3d(x == 0 ? bounds.min().x() : bounds.max().x(),
                    y == 0 ? bounds.min().y() : bounds.max().y(), z == 0 ? bounds.min().z() : bounds.max().z());
            Vec3d transformed = transformPoint(corner);
            min = Vec3d.min(min, transformed);
            max = Vec3d.max(max, transformed);
        }
        return new Bounds3d(min, max);
    }
}
