package dev.bladecraft.combat;

/** The diagonal of Minecraft's 16x16 handheld sword runs from the pommel to the tip. */
public record WeaponTransform(Vec3 handle, Vec3 axis, Vec3 across) {
    public static final double MODEL_SIZE = .85;
    public static final double GRIP_PIXEL = 4.25;
    public static final double PIVOT = GRIP_PIXEL / 16 - .5;
    private static final double DIAGONAL = Math.sqrt(2) * MODEL_SIZE * PlayerSpace.PIXEL;
    public static final double SPACING = 3 * DIAGONAL;
    public static final double LENGTH = (15.5 - GRIP_PIXEL) * DIAGONAL;

    public static WeaponTransform from(PlayerSpace frame, BladeMode.Pose pose, double support) {
        return from(frame, pose, Vec3.ZERO, support);
    }

    public static WeaponTransform from(PlayerSpace frame, BladeMode.Pose pose, Vec3 velocity, double support) {
        int side = frame.mainSide();
        Vec3 angles = pose.rotation();
        double elevation = bend(Math.PI / 4 + angles.x());
        double yaw = bend(angles.y() + side * Math.PI / 12);
        double roll = angles.z() * side;
        // Fast hand motion yaws the blade slightly into the stroke. The lead is yaw-only:
        // blending the axis toward the raw velocity vector pulled the elevation down and
        // laid the blade flat sideways on horizontal strokes.
        double leadYaw = leadYaw(velocity.x());
        Vec3 axis = PlayerSpace.turn(new Vec3(0, Math.sin(elevation), Math.cos(elevation)), yaw + leadYaw);
        Vec3 across = edgeBasis(axis, yaw + leadYaw, roll);
        Vec3 p = pose.position();
        // A gesture is a target, not a displacement in metres. The wrist travels within
        // the arm's arc; the rest of a long stroke comes from rotating the blade.
        double lateral = p.x() - SwordDynamics.GUARD.x();
        double arc = HandPose.BONE * ((lateral * side > 0 ? .8 : 1.6) * (1 - support) + support);
        double x = side * frame.shoulderWidth() * (1 - support) + arc * Math.tanh(lateral / arc);
        double vertical = p.y() - SwordDynamics.GUARD.y();
        double lift = HandPose.BONE * .65;
        double y = SwordDynamics.GUARD.y() + lift * Math.tanh(vertical / lift);
        return new WeaponTransform(frame.aimPoint(new Vec3(x, y, p.z())),
                frame.aimDirection(axis), frame.aimDirection(across));
    }

    /**
     * Scripted Blade Mode placement: the recorded pose is the wrist state itself, so
     * the tip lands exactly where the player drew. No gesture compression is applied.
     */
    public static WeaponTransform direct(PlayerSpace frame, BladeMode.Pose pose, double support) {
        int side = frame.mainSide();
        Vec3 axis = localAxis(pose.rotation(), side);
        double roll = pose.rotation().z() * side;
        Vec3 across = edgeBasis(axis, bend(pose.rotation().y() + side * Math.PI / 12), roll);
        return new WeaponTransform(frame.aimPoint(pose.position()),
                frame.aimDirection(axis), frame.aimDirection(across));
    }

    /** Blade axis in player-local space for a stored wrist rotation. */
    public static Vec3 localAxis(Vec3 rotation, int side) {
        double elevation = bend(Math.PI / 4 + rotation.x());
        double yaw = bend(rotation.y() + side * Math.PI / 12);
        return PlayerSpace.turn(new Vec3(0, Math.sin(elevation), Math.cos(elevation)), yaw);
    }

    /** The shared yaw-into-stroke lead so the controller and the renderer agree exactly. */
    public static double leadYaw(double handVelocityX) {
        return Math.clamp(handVelocityX * .1, -.5, .5);
    }

    /**
     * Tip velocity direction the current mouse gesture intends, in player-local space.
     * Derived from the same axis parametrisation the blade uses: mouse dx yaws the
     * blade, mouse dy pitches it (screen up lifts the tip). The wrist roll target is
     * computed against this direction so the cutting edge leads the cut.
     */
    public static Vec3 swingTipVelocity(double mouseDx, double mouseDy, Vec3 rotation, int side, double handVelocityX) {
        double elevation = bend(Math.PI / 4 + rotation.x());
        double yaw = bend(rotation.y() + side * Math.PI / 12) + leadYaw(handVelocityX);
        double ce = Math.cos(elevation);
        double se = Math.sin(elevation);
        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        double pitchRate = -mouseDy; // screen up (dy < 0) raises the elevation
        return new Vec3(mouseDx * cy * ce, pitchRate * ce,
                -mouseDx * sy * ce - pitchRate * se);
    }

    /**
     * Wrist roll whose rendered edge matches the given swing direction. Returns the
     * unbounded angle in the same convention edgeBasis uses (roll rotates the flat
     * reference toward axis x flat); callers rate-limit and clamp it to wrist limits.
     */
    public static double rollForEdge(Vec3 rotation, Vec3 swing, int side, double handVelocityX) {
        if (swing.lengthSquared() < 1e-9) return Double.NaN;
        double yaw = bend(rotation.y() + side * Math.PI / 12) + leadYaw(handVelocityX);
        double elevation = bend(Math.PI / 4 + rotation.x());
        Vec3 axis = PlayerSpace.turn(new Vec3(0, Math.sin(elevation), Math.cos(elevation)), yaw);
        Vec3 flat = reject(PlayerSpace.turn(new Vec3(1, 0, 0), yaw), axis);
        if (flat.lengthSquared() < 1e-8) return Double.NaN;
        flat = flat.normalized();
        Vec3 normal = axis.cross(flat);
        Vec3 direction = swing.normalized();
        return Math.atan2(direction.dot(normal), direction.dot(flat));
    }

    /** Wrist rotation whose blade axis matches the desired local axis, within the wrist limits. */
    public static Vec3 localRotationFor(Vec3 desiredAxis, int side) {
        Vec3 axis = desiredAxis.normalized();
        double elevation = Math.asin(Math.clamp(axis.y(), -1, 1));
        double yaw = Math.atan2(axis.x(), axis.z());
        Vec3 min = SwordDynamics.angleMin(), max = SwordDynamics.angleMax();
        return new Vec3(
                Math.clamp(unbend(elevation) - Math.PI / 4, min.x(), max.x()),
                Math.clamp(unbend(yaw) - side * Math.PI / 12, min.y(), max.y()),
                SwordDynamics.GUARD_ROTATION.z());
    }

    /**
     * Edge orientation that never degenerates. The edge starts from the yaw-rotated
     * right vector; when the blade axis approaches it (horizontal strokes exactly used
     * to collapse here and flip the model), the fallback walks through forward and up.
     */
    private static Vec3 edgeBasis(Vec3 axis, double yaw, double roll) {
        Vec3 flat = reject(PlayerSpace.turn(new Vec3(1, 0, 0), yaw), axis);
        if (flat.lengthSquared() < .04) flat = reject(new Vec3(0, 0, 1), axis);
        if (flat.lengthSquared() < 1e-6) flat = reject(new Vec3(0, 1, 0), axis);
        flat = flat.normalized();
        return flat.multiply(Math.cos(roll)).add(axis.cross(flat).multiply(Math.sin(roll)));
    }

    private static Vec3 reject(Vec3 value, Vec3 axis) {
        return value.subtract(axis.multiply(value.dot(axis)));
    }

    private static double bend(double angle) {
        double start = Math.PI / 3;
        if (Math.abs(angle) <= start) return angle;
        double margin = Math.PI / 2 - start;
        return Math.copySign(start + margin * Math.tanh((Math.abs(angle) - start) / margin), angle);
    }

    private static double unbend(double angle) {
        double start = Math.PI / 3;
        double value = Math.abs(angle);
        if (value <= start) return angle;
        double margin = Math.PI / 2 - start;
        double ratio = Math.min(.999999, (value - start) / margin);
        double excess = 0.5 * Math.log((1 + ratio) / (1 - ratio));
        return Math.copySign(start + margin * excess, angle);
    }

    private static double smoothstep(double value) {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }

    public Vec3 secondGrip() { return handle.subtract(axis.multiply(SPACING)); }
    public Vec3 edge() { return handle.add(axis.multiply((6 - GRIP_PIXEL) * DIAGONAL)); }
    public Vec3 tip() { return handle.add(axis.multiply(LENGTH)); }
    public WeaponTransform at(Vec3 position) { return new WeaponTransform(position, axis, across); }
}
