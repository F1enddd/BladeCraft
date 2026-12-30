package dev.bladecraft.anatomy;

import java.util.Optional;

/** Immutable triangle on the posed surface mesh. Coordinates share the owning AnatomyGeometry space. */
public record Triangle3d(Vec3d a, Vec3d b, Vec3d c) {
    public Triangle3d {
        if (a == null || b == null || c == null) throw new IllegalArgumentException("Triangle vertices cannot be null");
        if (b.subtract(a).cross(c.subtract(a)).lengthSquared() < 1.0e-20)
            throw new IllegalArgumentException("Degenerate triangle");
    }

    /** Two-sided Möller–Trumbore ray test. Direction must be normalized. */
    public Optional<Hit> intersectRay(Vec3d origin, Vec3d direction, double maxDistance) {
        Vec3d edge1 = b.subtract(a), edge2 = c.subtract(a);
        Vec3d p = direction.cross(edge2);
        double det = edge1.dot(p);
        if (Math.abs(det) < 1.0e-10) return Optional.empty();
        double invDet = 1.0 / det;
        Vec3d t = origin.subtract(a);
        double u = t.dot(p) * invDet;
        if (u < -1.0e-9 || u > 1.0 + 1.0e-9) return Optional.empty();
        Vec3d q = t.cross(edge1);
        double v = direction.dot(q) * invDet;
        if (v < -1.0e-9 || u + v > 1.0 + 1.0e-9) return Optional.empty();
        double distance = edge2.dot(q) * invDet;
        if (distance < 1.0e-9 || distance > maxDistance) return Optional.empty();
        Vec3d normal = edge1.cross(edge2).normalized();
        if (normal.dot(direction) > 0) normal = normal.scale(-1);
        return Optional.of(new Hit(distance, origin.add(direction.scale(distance)), normal));
    }

    public Bounds3d bounds() {
        return new Bounds3d(Vec3d.min(a, Vec3d.min(b, c)), Vec3d.max(a, Vec3d.max(b, c)));
    }

    public Triangle3d transformed(Transform3d transform) {
        return new Triangle3d(transform.transformPoint(a), transform.transformPoint(b), transform.transformPoint(c));
    }

    public record Hit(double distance, Vec3d point, Vec3d normal) {}
}
