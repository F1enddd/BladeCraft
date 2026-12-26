package dev.bladecraft.combat;

/**
 * Local origin midway between the shoulders. +X right, +Y up, +Z forward.
 * Angles in radians. Minecraft yaw zero faces world +Z, so right is world -X.
 * The view in F5 never supplies a basis for a strike.
 */
public record PlayerSpace(Vec3 feet, double yaw, double pitch, double bodyYaw, double eyeHeight,
                          double scale, boolean crouching, boolean slim, boolean leftHanded) {
    public static final double MODEL_SCALE = 15.0 / 16; // PlayerRenderer.scale
    public static final double PIXEL = MODEL_SCALE / 16;

    public int mainSide() { return leftHanded ? -1 : 1; }
    public double shoulderWidth() { return (slim ? 5.5 : 6) * PIXEL; }
    public double pivotY() { return (crouching ? 5.2 : 2) / 16; }
    public double shoulderHeight() {
        return (1.501 - pivotY()) * MODEL_SCALE - (crouching ? 2.0 / 16 : 0);
    }
    public double eyeAboveShoulders() { return eyeHeight / scale - shoulderHeight(); }

    public static Vec3 turn(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(c * v.x() + s * v.z(), v.y(), c * v.z() - s * v.x());
    }

    private static Vec3 tilt(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(v.x(), c * v.y() - s * v.z(), s * v.y() + c * v.z());
    }

    /** The movement model specifies an aim relative to the player's eyes. */
    public Vec3 aimPoint(Vec3 handle) {
        return tilt(handle, pitch).add(new Vec3(0, eyeAboveShoulders(), 0));
    }
    public Vec3 aimDirection(Vec3 direction) { return tilt(direction, pitch); }

    public Vec3 worldDirection(Vec3 v) {
        Vec3 rotated = turn(v, yaw);
        return new Vec3(-rotated.x(), rotated.y(), rotated.z());
    }
    public Vec3 localDirection(Vec3 v) {
        return turn(new Vec3(-v.x(), v.y(), v.z()), -yaw);
    }
    public Vec3 world(Vec3 local) {
        return feet.add(worldDirection(local).add(new Vec3(0, shoulderHeight(), 0)).multiply(scale));
    }
    public Vec3 local(Vec3 world) {
        return localDirection(world.subtract(feet).multiply(1 / scale).subtract(new Vec3(0, shoulderHeight(), 0)));
    }

    /** Coordinates of PlayerModel before LivingEntityRenderer applies the root transform. */
    public Vec3 modelDirection(Vec3 v) { return turn(v, yaw - bodyYaw).multiply(-1); }
    public Vec3 model(Vec3 local) {
        return modelDirection(local).multiply(1 / MODEL_SCALE).add(new Vec3(0, pivotY(), 0));
    }
    public Vec3 camera(Vec3 local) {
        Vec3 p = tilt(local.subtract(new Vec3(0, eyeAboveShoulders(), 0)), -pitch);
        return new Vec3(p.x(), p.y(), -p.z()).multiply(scale);
    }
}
