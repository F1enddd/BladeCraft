package dev.bladecraft.stroke;

/**
 * Sword pose for the stroke: the grip is in the hand, the tip aims at the cursor. The cursor
 * is given as a ray in the hand-pass space. The tip is where that ray meets the sphere of
 * blade length around the grip, so it is drawn on top of the cursor. When the sphere does not
 * reach the ray, the hand stretches towards it by at most {@link #MAX_REACH}.
 *
 * Pure math without Minecraft types; vectors are double[3].
 */
public final class BladeFollow {
    /** Hand position during a stroke (right hand; mirror x for the left), camera at origin looking -z. */
    public static final double REST_X = .45, REST_Y = -.4, REST_Z = -.9;
    /** How far the hand may leave the rest position to let the tip reach the cursor. */
    public static final double MAX_REACH = 1.2;
    /** Angular speed limit of the blade, radians per second. */
    public static final double MAX_TURN_RATE = 30;

    /** Hand position of the two-handed stance: centred and low. */
    public static final double CENTER_Y = -.42;
    /** Smallest share of the flat side shown in the two-handed stance, so the blade never vanishes into a line. */
    public static final double MIN_FLAT = .35;

    public record Pose(double[] grip, double[] direction) {}

    private BladeFollow() {}

    /** Target pose for the ray (origin, any-length direction), rest grip and grip-to-tip length. */
    public static Pose solve(double[] origin, double[] ray, double[] restGrip, double length) {
        double[] d = normalize(ray);
        double[] toGrip = sub(restGrip, origin);
        double along = Math.max(0, dot(toGrip, d));
        double[] closest = add(origin, d, along);
        double[] gap = sub(closest, restGrip);
        double distance = Math.sqrt(dot(gap, gap));
        // Stay slightly inside the sphere radius so the intersection is well defined.
        double shift = Math.clamp(distance - length * .98, 0, MAX_REACH);
        double[] grip = distance > 0 ? add(restGrip, gap, shift / distance) : restGrip.clone();

        double[] oc = sub(origin, grip);
        double b = dot(oc, d);
        double disc = b * b - (dot(oc, oc) - length * length);
        // Far intersection: the blade always reaches away from the player, never flips to the front root.
        double t = Math.max(0, disc > 0 ? -b + Math.sqrt(disc) : -b);
        return new Pose(grip, normalize(sub(add(origin, d, t), grip)));
    }

    /** Turns unit vector {@code from} towards unit vector {@code to} by at most {@code maxAngle}. */
    public static double[] rotateTowards(double[] from, double[] to, double maxAngle) {
        double cos = Math.clamp(dot(from, to), -1, 1);
        if (Math.acos(cos) <= maxAngle) return to.clone();
        double[] side = add(to, from, -cos);
        if (dot(side, side) < 1e-12) {
            // Opposite directions: any perpendicular will do.
            side = Math.abs(from[0]) < .9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0};
            side = add(side, from, -dot(side, from));
        }
        side = normalize(side);
        double c = Math.cos(maxAngle), s = Math.sin(maxAngle);
        return new double[]{from[0] * c + side[0] * s, from[1] * c + side[1] * s, from[2] * c + side[2] * s};
    }

    /**
     * Flat-side normal of a blade whose edge leads the motion: the blade plane holds both the
     * axis and the motion. The sword is double-edged, so the face nearer to {@code previous}
     * wins. A thrust along the axis keeps the previous roll.
     */
    public static double[] bladeNormal(double[] axis, double[] motion, double[] previous, double maxAngle) {
        double[] kept = add(previous, axis, -dot(previous, axis));
        if (dot(kept, kept) < 1e-6) {
            kept = Math.abs(axis[1]) < .9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            kept = add(kept, axis, -dot(kept, axis));
        }
        kept = normalize(kept);
        if (dot(motion, motion) < 1e-8) return kept;
        double[] m = normalize(motion);
        double[] n = {axis[1] * m[2] - axis[2] * m[1], axis[2] * m[0] - axis[0] * m[2],
                axis[0] * m[1] - axis[1] * m[0]};
        if (dot(n, n) < .04) return kept;
        n = normalize(n);
        if (dot(n, kept) < 0) n = new double[]{-n[0], -n[1], -n[2]};
        return rotateTowards(kept, n, maxAngle);
    }

    /**
     * Turns the blade slightly about its axis when it would be seen exactly edge-on, as a cut
     * straight down the middle would be. {@code side} (+1 or -1) keeps the turn from flickering.
     */
    public static double[] showFlat(double[] axis, double[] normal, double[] toEye, double side) {
        double[] v = add(toEye, axis, -dot(toEye, axis));
        if (dot(v, v) < 1e-6) return normal.clone();
        v = normalize(v);
        double c = dot(normal, v);
        if (Math.abs(c) >= MIN_FLAT) return normal.clone();
        double[] edge = normalize(add(normal, v, -c));
        double k = Math.sqrt(1 - MIN_FLAT * MIN_FLAT);
        return new double[]{edge[0] * k + v[0] * MIN_FLAT * side, edge[1] * k + v[1] * MIN_FLAT * side,
                edge[2] * k + v[2] * MIN_FLAT * side};
    }

    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double[] add(double[] a, double[] b, double k) {
        return new double[]{a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k};
    }
    private static double[] normalize(double[] a) {
        double length = Math.sqrt(dot(a, a));
        return length < 1e-9 ? new double[]{0, 0, -1} : new double[]{a[0] / length, a[1] / length, a[2] / length};
    }
}
