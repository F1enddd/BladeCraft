package dev.bladecraft.combat;

/** Fixed-step inertial controller in the player's local frame. Angles are radians. */
public final class SwordDynamics {
    public static final double STEP = 1.0 / 120.0;
    private static final double MAX_SPEED = 7.5;
    private static final double MAX_ACCELERATION = 32.0;
    private static final double MAX_ANGULAR_SPEED = 14.0;
    private static final double MAX_ANGULAR_ACCELERATION = 70.0;
    private static final double MAX_REACH = 1.55;

    private Vec3 position = new Vec3(0.35, -0.25, 0.55);
    private Vec3 velocity = Vec3.ZERO;
    private Vec3 rotation = new Vec3(-0.2, 0.0, 0.1);
    private Vec3 angularVelocity = Vec3.ZERO;
    private Grip grip = Grip.ONE_HANDED;
    private boolean controlled;

    public void setControlled(boolean controlled) { this.controlled = controlled; }
    public boolean isControlled() { return controlled; }
    public void setGrip(Grip grip) { this.grip = grip; }
    public Grip grip() { return grip; }
    public Vec3 position() { return position; }
    public Vec3 velocity() { return velocity; }
    public Vec3 rotation() { return rotation; }
    public Vec3 angularVelocity() { return angularVelocity; }

    /** Target is clamped in player-local coordinates. Invalid delta times are ignored. */
    public void step(Vec3 target, Vec3 targetRotation, double deltaSeconds) {
        if (!(deltaSeconds > 0) || !Double.isFinite(deltaSeconds)) return;
        int steps = Math.max(1, (int) Math.ceil(deltaSeconds / STEP));
        double dt = Math.min(deltaSeconds / steps, STEP);
        Vec3 rest = new Vec3(0.35, -0.25, 0.55);
        Vec3 desired = controlled ? target.clampLength(MAX_REACH) : rest;
        Vec3 desiredRotation = controlled ? targetRotation : new Vec3(-0.2, 0.0, 0.1);
        for (int i = 0; i < steps; i++) {
            Vec3 accel = desired.subtract(position).multiply(20 * grip.returnStrength)
                    .subtract(velocity.multiply(6.5)).clampLength(MAX_ACCELERATION * grip.acceleration / grip.inertia);
            velocity = velocity.add(accel.multiply(dt)).clampLength(MAX_SPEED / grip.inertia);
            position = position.add(velocity.multiply(dt));
            if (position.lengthSquared() > MAX_REACH * MAX_REACH) {
                Vec3 radial = position.normalized();
                position = radial.multiply(MAX_REACH);
                double outward = velocity.dot(radial);
                if (outward > 0) velocity = velocity.subtract(radial.multiply(outward));
            }
            Vec3 torque = desiredRotation.subtract(rotation).multiply(24 * grip.returnStrength)
                    .subtract(angularVelocity.multiply(7.0)).clampLength(MAX_ANGULAR_ACCELERATION * grip.acceleration);
            angularVelocity = angularVelocity.add(torque.multiply(dt)).clampLength(MAX_ANGULAR_SPEED / grip.inertia);
            rotation = rotation.add(angularVelocity.multiply(dt));
        }
    }

    /** Apply a local-space collision response while preserving tangential momentum. */
    public void collide(Vec3 normal, double restitution) {
        Vec3 n = normal.normalized();
        double intoSurface = velocity.dot(n);
        if (intoSurface < 0) velocity = velocity.subtract(n.multiply((1 + Math.max(0, Math.min(1, restitution))) * intoSurface));
        velocity = velocity.multiply(0.72);
    }
}
