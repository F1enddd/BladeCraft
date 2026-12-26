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
        return from(frame, pose, velocity, Vec3.ZERO, support);
    }

    public static WeaponTransform from(PlayerSpace frame, BladeMode.Pose pose, Vec3 velocity,
                                       Vec3 strokeDirection, double support) {
        int side = frame.mainSide();
        Vec3 angles = pose.rotation();
        // Positive input pitch raises the blade. Neutral is a raised guard.
        // Keep the edge in the forward hemisphere even at the model's angular stops.
        double elevation = bend(Math.PI / 4 + angles.x());
        double yaw = bend(angles.y() + side * Math.PI / 12);
        double roll = angles.z() * side;
        Vec3 axis = PlayerSpace.turn(new Vec3(0, Math.sin(elevation), Math.cos(elevation)), yaw);
        if (strokeDirection.lengthSquared() > 1e-8) {
            double strokeWeight = Math.min(.95, strokeDirection.length());
            axis = axis.lerp(strokeDirection.normalized(), strokeWeight).normalized();
        } else {
            double planarSpeed = Math.hypot(velocity.x(), velocity.y());
            if (planarSpeed > .25) {
                double blend = smoothstep((planarSpeed - .05) / .75);
                Vec3 stroke = new Vec3(velocity.x(), velocity.y(), 0).normalized();
                axis = axis.lerp(stroke, blend).normalized();
            }
        }
        Vec3 horizontal = PlayerSpace.turn(new Vec3(1, 0, 0), yaw);
        horizontal = horizontal.subtract(axis.multiply(horizontal.dot(axis))).normalized();
        Vec3 across = horizontal.multiply(Math.cos(roll)).add(axis.cross(horizontal).multiply(Math.sin(roll)));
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

    private static double bend(double angle) {
        double start = Math.PI / 3;
        if (Math.abs(angle) <= start) return angle;
        double margin = Math.PI / 2 - start;
        return Math.copySign(start + margin * Math.tanh((Math.abs(angle) - start) / margin), angle);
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
