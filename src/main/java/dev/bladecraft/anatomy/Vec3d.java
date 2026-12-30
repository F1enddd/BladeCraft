package dev.bladecraft.anatomy;

/** Immutable double-precision vector used by anatomy and collision code. */
public record Vec3d(double x, double y, double z) {
    public Vec3d add(Vec3d v) { return new Vec3d(x + v.x, y + v.y, z + v.z); }
    public Vec3d subtract(Vec3d v) { return new Vec3d(x - v.x, y - v.y, z - v.z); }
    public Vec3d scale(double s) { return new Vec3d(x * s, y * s, z * s); }
    public double dot(Vec3d v) { return x * v.x + y * v.y + z * v.z; }
    public Vec3d cross(Vec3d v) { return new Vec3d(y * v.z - z * v.y, z * v.x - x * v.z, x * v.y - y * v.x); }
    public double lengthSquared() { return dot(this); }
    public double length() { return Math.sqrt(lengthSquared()); }
    public Vec3d normalized() {
        double length = length();
        if (length < 1.0e-12) throw new IllegalArgumentException("Cannot normalize a zero vector");
        return scale(1.0 / length);
    }
    public static Vec3d min(Vec3d a, Vec3d b) { return new Vec3d(Math.min(a.x,b.x), Math.min(a.y,b.y), Math.min(a.z,b.z)); }
    public static Vec3d max(Vec3d a, Vec3d b) { return new Vec3d(Math.max(a.x,b.x), Math.max(a.y,b.y), Math.max(a.z,b.z)); }
}
