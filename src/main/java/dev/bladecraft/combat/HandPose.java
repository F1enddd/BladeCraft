package dev.bladecraft.combat;

/** A single immutable solution for the local player model, the held item and the swept blade. */
public record HandPose(WeaponTransform weapon, Arm main, Arm other, double torsoYaw, double support) {
    // Five model pixels between each joint; the last pixel wraps around the grip.
    public static final double BONE = 5 * PlayerSpace.PIXEL;
    private static final double REACH = 2 * BONE - 1e-5;
    public record Arm(Vec3 shoulder, ArmKinematics.Pose joints) {}

    public static HandPose solve(PlayerSpace frame, BladeMode.Pose pose, Vec3 velocity, double support) {
        int side = frame.mainSide();
        WeaponTransform desired = WeaponTransform.from(frame, pose, velocity, support);
        double relativeYaw = Math.IEEEremainder(frame.bodyYaw() - frame.yaw(), 2 * Math.PI);
        double twist = Math.clamp(.32 * (desired.handle().x() - side * frame.shoulderWidth())
                + .07 * velocity.x() - .65 * relativeYaw, -.85, .85);
        Vec3 shoulder = PlayerSpace.turn(new Vec3(side * frame.shoulderWidth(), 0, 0), relativeYaw + twist);
        Vec3 other = shoulder.multiply(-1);
        Vec3 forward = frame.aimDirection(new Vec3(0, 0, 1));
        double plane = frame.aimPoint(new Vec3(0, 0, 7 * PlayerSpace.PIXEL)).dot(forward);
        Vec3 primary = clearFace(constrain(shoulder, desired.handle()), shoulder.add(forward.multiply(REACH)),
                forward, plane);
        // Constrain the same rigid handle to both reach spheres before solving either elbow.
        Vec3 secondCentre = other.add(desired.axis().multiply(WeaponTransform.SPACING));
        Vec3 dual = intersection(shoulder, secondCentre, desired.handle());
        if (dual.dot(forward) < plane) {
            dual = clearFace(dual, intersection(shoulder, secondCentre, forward.multiply(2)), forward, plane);
        }
        WeaponTransform weapon = desired.at(primary.lerp(dual, support));
        Vec3 free = other.add(new Vec3(-side * PlayerSpace.PIXEL, -REACH * .94, REACH * .27));
        Vec3 helper = free.lerp(weapon.secondGrip(), support);
        return new HandPose(weapon, solveArm(shoulder, weapon.handle(), side), solveArm(other, helper, -side), twist, support);
    }

    /**
     * Scripted placement for Blade Mode planning and playback: the weapon stays exactly
     * on the recorded pose so the tip traces the drawn trajectory. The arms still solve
     * toward it, and the support hand closes on the second grip when the grip demands it.
     */
    public static HandPose solveDirect(PlayerSpace frame, BladeMode.Pose pose, double support) {
        int side = frame.mainSide();
        WeaponTransform weapon = WeaponTransform.direct(frame, pose, support);
        double relativeYaw = Math.IEEEremainder(frame.bodyYaw() - frame.yaw(), 2 * Math.PI);
        double twist = Math.clamp(.32 * (weapon.handle().x() - side * frame.shoulderWidth()) - .65 * relativeYaw,
                -.85, .85);
        Vec3 shoulder = PlayerSpace.turn(new Vec3(side * frame.shoulderWidth(), 0, 0), relativeYaw + twist);
        Vec3 other = shoulder.multiply(-1);
        Vec3 free = other.add(new Vec3(-side * PlayerSpace.PIXEL, -REACH * .94, REACH * .27));
        Vec3 helper = free.lerp(weapon.secondGrip(), support);
        return new HandPose(weapon, solveArm(shoulder, weapon.handle(), side), solveArm(other, helper, -side),
                twist, support);
    }

    private static Arm solveArm(Vec3 shoulder, Vec3 target, int side) {
        return new Arm(shoulder, ArmKinematics.solve(shoulder, target, BONE, BONE, side));
    }

    private static Vec3 constrain(Vec3 centre, Vec3 point) {
        return centre.add(point.subtract(centre).clampLength(REACH));
    }

    // Both reach volumes are convex. Moving toward a reachable forward extension keeps
    // the wrist in reach even when the head is turned too far to reach the clearance plane.
    private static Vec3 clearFace(Vec3 wrist, Vec3 extended, Vec3 forward, double plane) {
        double missing = plane - wrist.dot(forward);
        double travel = extended.subtract(wrist).dot(forward);
        return missing > 0 && travel > 0 ? wrist.lerp(extended, Math.min(1, missing / travel)) : wrist;
    }

    /** Closest point in the intersection of two equal balls, including their common rim. */
    private static Vec3 intersection(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 onA = constrain(a, point);
        if (onA.subtract(b).lengthSquared() <= REACH * REACH) return onA;
        Vec3 onB = constrain(b, point);
        if (onB.subtract(a).lengthSquared() <= REACH * REACH) return onB;
        Vec3 middle = a.lerp(b, .5);
        Vec3 normal = b.subtract(a).normalized();
        Vec3 delta = point.subtract(middle);
        Vec3 radial = delta.subtract(normal.multiply(delta.dot(normal)));
        double radius = Math.sqrt(Math.max(0, REACH * REACH - middle.subtract(a).lengthSquared()));
        return middle.add(radial.clampLength(radius));
    }
}
