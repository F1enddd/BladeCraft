package dev.bladecraft.combat;

/** Fixed-step inertial controller in the player's local frame. Angles are radians. */
public final class SwordDynamics {
    public static final double STEP = 1.0 / 120.0;
    public static final Vec3 GUARD = new Vec3(.35, -.25, .55);
    public static final Vec3 GUARD_ROTATION = new Vec3(-.2, 0, .1);
    private static final double MAX_SPEED = 14.0;
    private static final double MAX_ACCELERATION = 260.0;
    private static final double MAX_ANGULAR_SPEED = 30.0;
    private static final double MAX_ANGULAR_ACCELERATION = 520.0;
    // Stiff enough that the grip and the wrist chase the cursor almost instantly
    // while still integrating through the fixed-step inertial model.
    private static final double POSITION_STIFFNESS = 115.0;
    private static final double ROTATION_STIFFNESS = 145.0;
    // Slightly below critical damping: the hand absorbs the stroke with one small
    // natural overshoot instead of gluing the blade to the target.
    private static final double DAMPING_RATIO = 1.9;
    private static final double MAX_REACH = 1.55;
    private static final Vec3 JOINT_MIN = new Vec3(-0.88, -0.82, 0.08);
    private static final Vec3 JOINT_MAX = new Vec3(0.94, 0.68, 1.36);
    private static final double JOINT_MARGIN = 0.12;
    // Elevation limits stop short of the +/-90 deg gimbal pole of the elevation/yaw
    // parametrisation: exactly at the pole the yaw channel stops moving the tip, so a
    // diagonal stroke collapsed into a pure vertical one. cos(70 deg) ~ 0.34 keeps the
    // yaw authority alive at the extremes of both strokes.
    private static final Vec3 ANGLE_MIN = new Vec3(-2.08, -1.55, -3.0);
    private static final Vec3 ANGLE_MAX = new Vec3(0.45, 1.55, 3.0);
    private static final double ANGLE_MARGIN = 0.12;

    /** Joint and wrist angle envelopes shared with the scripted Blade Mode recorder. */
    public static Vec3 angleMin() { return ANGLE_MIN; }
    public static Vec3 angleMax() { return ANGLE_MAX; }
    public static Vec3 jointMin() { return JOINT_MIN; }
    public static Vec3 jointMax() { return JOINT_MAX; }

    private Vec3 position = GUARD;
    private Vec3 velocity = Vec3.ZERO;
    private Vec3 rotation = GUARD_ROTATION;
    private Vec3 angularVelocity = Vec3.ZERO;
    private Grip grip = Grip.ONE_HANDED;
    private boolean controlled;
    private boolean playback;

    public void setControlled(boolean controlled) { this.controlled = controlled; }
    public boolean isControlled() { return controlled; }
    public void setGrip(Grip grip) { this.grip = grip; }
    public Grip grip() { return grip; }
    public Vec3 position() { return position; }
    public Vec3 velocity() { return velocity; }
    public Vec3 rotation() { return rotation; }
    public Vec3 angularVelocity() { return angularVelocity; }
    public BladeMode.Pose pose() { return new BladeMode.Pose(position, rotation); }

    public void reset() {
        controlled = false;
        playback = false;
        position = GUARD;
        rotation = GUARD_ROTATION;
        velocity = angularVelocity = Vec3.ZERO;
    }

    /** Blade Mode playback scripts the pose directly; the spring stays out of the way. */
    public void beginPlayback() { playback = true; }
    public void endPlayback() { playback = false; }
    public boolean isPlayback() { return playback; }

    /** Kinematic drive for scripted playback: exact pose plus the scripted derivative. */
    public void driveKinematic(Vec3 scriptedPosition, Vec3 scriptedRotation, Vec3 scriptedVelocity,
                               Vec3 scriptedAngularVelocity) {
        playback = true;
        controlled = true;
        position = scriptedPosition;
        rotation = scriptedRotation;
        velocity = scriptedVelocity;
        angularVelocity = scriptedAngularVelocity;
    }

    /** A mouse sample adds bounded momentum; the controller still integrates the resulting motion. */
    public void addMouseImpulse(Vec3 deltaVelocity) {
        if (controlled) velocity = velocity.add(deltaVelocity).clampLength(MAX_SPEED / grip.inertia);
    }

    /** A mouse sample throws the blade into the swing direction; the wrist spring integrates it. */
    public void addMouseAngularImpulse(Vec3 deltaAngularVelocity) {
        if (controlled) angularVelocity = angularVelocity.add(deltaAngularVelocity)
                .clampLength(MAX_ANGULAR_SPEED / grip.inertia);
    }

    /** Target is clamped in player-local coordinates. Invalid delta times are ignored. */
    public void step(Vec3 target, Vec3 targetRotation, double deltaSeconds) {
        if (playback) return; // the playback script owns the state this tick
        if (!(deltaSeconds > 0) || !Double.isFinite(deltaSeconds)) return;
        int steps = Math.max(1, (int) Math.ceil(deltaSeconds / STEP));
        double dt = Math.min(deltaSeconds / steps, STEP);
        Vec3 desired = controlled ? softJointTarget(target.clampLength(MAX_REACH)) : GUARD;
        Vec3 desiredRotation = controlled ? softAngleTarget(targetRotation) : GUARD_ROTATION;
        double positionStiffness = POSITION_STIFFNESS * grip.returnStrength / grip.inertia;
        double positionDamping = DAMPING_RATIO * Math.sqrt(positionStiffness);
        double rotationStiffness = ROTATION_STIFFNESS * grip.returnStrength / grip.inertia;
        double rotationDamping = DAMPING_RATIO * Math.sqrt(rotationStiffness);
        for (int i = 0; i < steps; i++) {
            Vec3 accel = desired.subtract(position).multiply(positionStiffness)
                    .subtract(velocity.multiply(positionDamping))
                    .clampLength(MAX_ACCELERATION * grip.acceleration / grip.inertia);
            velocity = velocity.add(accel.multiply(dt)).clampLength(MAX_SPEED / grip.inertia);
            position = position.add(velocity.multiply(dt));
            position = constrainJoints(position);
            if (position.lengthSquared() > MAX_REACH * MAX_REACH) {
                Vec3 radial = position.normalized();
                position = radial.multiply(MAX_REACH);
                double outward = velocity.dot(radial);
                if (outward > 0) velocity = velocity.subtract(radial.multiply(outward));
            }
            Vec3 torque = desiredRotation.subtract(rotation).multiply(rotationStiffness)
                    .subtract(angularVelocity.multiply(rotationDamping))
                    .clampLength(MAX_ANGULAR_ACCELERATION * grip.acceleration);
            angularVelocity = angularVelocity.add(torque.multiply(dt)).clampLength(MAX_ANGULAR_SPEED / grip.inertia);
            rotation = rotation.add(angularVelocity.multiply(dt));
            rotation = constrainAngles(rotation);
        }
    }

    static Vec3 softJointTarget(Vec3 target) {
        return new Vec3(
                clamp(target.x(), JOINT_MIN.x() + JOINT_MARGIN, JOINT_MAX.x() - JOINT_MARGIN),
                clamp(target.y(), JOINT_MIN.y() + JOINT_MARGIN, JOINT_MAX.y() - JOINT_MARGIN),
                clamp(target.z(), JOINT_MIN.z() + JOINT_MARGIN, JOINT_MAX.z() - JOINT_MARGIN));
    }

    static Vec3 softAngleTarget(Vec3 target) {
        return new Vec3(clamp(target.x(), ANGLE_MIN.x() + ANGLE_MARGIN, ANGLE_MAX.x() - ANGLE_MARGIN),
                clamp(target.y(), ANGLE_MIN.y() + ANGLE_MARGIN, ANGLE_MAX.y() - ANGLE_MARGIN),
                clamp(target.z(), ANGLE_MIN.z() + ANGLE_MARGIN, ANGLE_MAX.z() - ANGLE_MARGIN));
    }

    private Vec3 constrainAngles(Vec3 candidate) {
        double x = clamp(candidate.x(), ANGLE_MIN.x(), ANGLE_MAX.x());
        double y = clamp(candidate.y(), ANGLE_MIN.y(), ANGLE_MAX.y());
        double z = clamp(candidate.z(), ANGLE_MIN.z(), ANGLE_MAX.z());
        if (x != candidate.x() && Math.signum(angularVelocity.x()) == Math.signum(candidate.x() - x)) {
            angularVelocity = new Vec3(0, angularVelocity.y(), angularVelocity.z());
        }
        if (y != candidate.y() && Math.signum(angularVelocity.y()) == Math.signum(candidate.y() - y)) {
            angularVelocity = new Vec3(angularVelocity.x(), 0, angularVelocity.z());
        }
        if (z != candidate.z() && Math.signum(angularVelocity.z()) == Math.signum(candidate.z() - z)) {
            angularVelocity = new Vec3(angularVelocity.x(), angularVelocity.y(), 0);
        }
        return new Vec3(x, y, z);
    }

    private Vec3 constrainJoints(Vec3 candidate) {
        double x = clamp(candidate.x(), JOINT_MIN.x(), JOINT_MAX.x());
        double y = clamp(candidate.y(), JOINT_MIN.y(), JOINT_MAX.y());
        double z = clamp(candidate.z(), JOINT_MIN.z(), JOINT_MAX.z());
        if (x != candidate.x() && Math.signum(velocity.x()) == Math.signum(candidate.x() - x)) velocity = new Vec3(0, velocity.y(), velocity.z());
        if (y != candidate.y() && Math.signum(velocity.y()) == Math.signum(candidate.y() - y)) velocity = new Vec3(velocity.x(), 0, velocity.z());
        if (z != candidate.z() && Math.signum(velocity.z()) == Math.signum(candidate.z() - z)) velocity = new Vec3(velocity.x(), velocity.y(), 0);
        return new Vec3(x, y, z);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /** Apply a local-space collision response while preserving tangential momentum. */
    public void collide(Vec3 normal, double restitution) {
        Vec3 n = normal.normalized();
        double intoSurface = velocity.dot(n);
        if (intoSurface < 0) velocity = velocity.subtract(n.multiply((1 + Math.max(0, Math.min(1, restitution))) * intoSurface));
        velocity = velocity.multiply(0.72);
    }
}
