package dev.bladecraft.combat;

/** Two-link reach solver used to drive the visible shoulder pose toward the weapon grip. */
public final class ArmKinematics {
    private ArmKinematics() {}

    public record Pose(Vec3 elbow, Vec3 wrist, Vec3 upperDirection, Vec3 forearmDirection, boolean reachable) {}

    public static Pose solve(Vec3 shoulder, Vec3 target, double upperLength, double forearmLength, int side) {
        if (!(upperLength > 0) || !(forearmLength > 0)) throw new IllegalArgumentException("Arm lengths must be positive");
        Vec3 delta = target.subtract(shoulder);
        double distance = delta.length();
        Vec3 direction = distance < 1e-9 ? new Vec3(0, -1, 0) : delta.multiply(1.0 / distance);
        double maximum = upperLength + forearmLength - 1e-6;
        double minimum = Math.abs(upperLength - forearmLength) + 1e-6;
        double solvedDistance = Math.max(minimum, Math.min(maximum, distance));
        Vec3 wrist = shoulder.add(direction.multiply(solvedDistance));

        double along = (upperLength * upperLength - forearmLength * forearmLength
                + solvedDistance * solvedDistance) / (2 * solvedDistance);
        double height = Math.sqrt(Math.max(0, upperLength * upperLength - along * along));
        // A low elbow with an outward pole keeps both wrists clear of the torso.
        Vec3 axis = new Vec3(side < 0 ? -.7 : .7, -1, -.25);
        Vec3 perpendicular = axis.subtract(direction.multiply(axis.dot(direction)));
        if (perpendicular.lengthSquared() < 1e-8) {
            axis = new Vec3(0, 0, 1);
            perpendicular = axis.subtract(direction.multiply(axis.dot(direction)));
        }
        Vec3 elbow = shoulder.add(direction.multiply(along)).add(perpendicular.normalized().multiply(height));
        return new Pose(elbow, wrist, elbow.subtract(shoulder).normalized(), wrist.subtract(elbow).normalized(),
                distance <= maximum && distance >= minimum);
    }
}
