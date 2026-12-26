package dev.bladecraft.combat;

/** Small immutable vector used by the deterministic combat simulation. */
public record Vec3(double x, double y, double z) {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);

    public Vec3 add(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
    public Vec3 subtract(Vec3 other) { return new Vec3(x - other.x, y - other.y, z - other.z); }
    public Vec3 multiply(double scale) { return new Vec3(x * scale, y * scale, z * scale); }
    public Vec3 lerp(Vec3 end, double t) { return add(end.subtract(this).multiply(t)); }
    public Vec3 cross(Vec3 other) {
        return new Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x);
    }
    public double dot(Vec3 other) { return x * other.x + y * other.y + z * other.z; }
    public double lengthSquared() { return dot(this); }
    public double length() { return Math.sqrt(lengthSquared()); }
    public Vec3 normalized() { double n = length(); return n < 1e-12 ? ZERO : multiply(1.0 / n); }
    public Vec3 clampLength(double maximum) {
        double n2 = lengthSquared();
        return n2 > maximum * maximum ? multiply(maximum / Math.sqrt(n2)) : this;
    }
    public net.minecraft.world.phys.Vec3 toMinecraft() { return new net.minecraft.world.phys.Vec3(x, y, z); }
}
