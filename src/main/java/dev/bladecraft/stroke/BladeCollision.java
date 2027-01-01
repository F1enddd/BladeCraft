package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Moves the blade from its last pose towards the wanted one without letting it enter anything
 * solid: it stops on the surface and slides along it. Knows nothing about damage; the caller
 * only says which obstacles the current contact is allowed to cut into.
 *
 * <p>Pure math: world coordinates, no Minecraft types.
 */
final class BladeCollision {
    /** Longest movement of either blade end between two tests; the thinnest limb is 0.125. */
    static final double STEP = .03;
    /** Bounds the cost of a very long jump; beyond it steps get longer. */
    static final int MAX_STEPS = 128;
    /** A blade this close to a surface is still in contact with it. */
    static final double SKIN = 1.5 / 32;

    interface Obstacle {
        /** Whose body this is; contacts are reported per owner. */
        int owner();

        /**
         * @param skin margin added around the surface, negative to shrink it
         * @return the outward surface normal where the blade segment meets this obstacle, seen from
         *         the pose {@code fromGrip-fromTip}, or null when they are apart
         */
        Vec3d probe(Vec3d grip, Vec3d tip, Vec3d fromGrip, Vec3d fromTip, double skin);
    }

    record Result(Vec3d grip, Vec3d tip, Set<Integer> touched, boolean blocked) {}

    private BladeCollision() {}

    /**
     * @param mayEnter asked with the obstacle and the share of the movement already made; true lets
     *                 the blade cut into it
     */
    static Result resolve(Vec3d oldGrip, Vec3d oldTip, Vec3d grip, Vec3d tip, List<? extends Obstacle> obstacles,
                          BiPredicate<Obstacle, Double> mayEnter) {
        Set<Integer> touched = new HashSet<>();
        // A blade that already is inside something is never trapped there: it may leave freely.
        List<Obstacle> inside = new ArrayList<>();
        for (Obstacle obstacle : obstacles) {
            if (penetrates(obstacle, oldGrip, oldTip, oldGrip, oldTip)) inside.add(obstacle);
        }
        double longest = Math.max(grip.subtract(oldGrip).length(), tip.subtract(oldTip).length());
        int steps = Math.clamp((int) Math.ceil(longest / STEP), 1, MAX_STEPS);
        Vec3d g = oldGrip, t = oldTip;
        boolean blocked = false;
        for (int i = 0; i < steps; i++) {
            // Everything still to travel; a single step is never longer than the planned one, even
            // when a blocked blade has much left, so it cannot jump to the far side of a body.
            Vec3d dg = grip.subtract(g), dt = tip.subtract(t);
            // Each pass removes the motion into one more surface, so a corner stops the blade.
            for (int pass = 0; pass < 3; pass++) {
                double stride = Math.max(dg.length(), dt.length()), limit = longest / steps;
                double part = stride > limit ? limit / stride : 1;
                Vec3d ng = g.add(dg.scale(part)), nt = t.add(dt.scale(part));
                Obstacle hit = null;
                Vec3d normal = null;
                for (Obstacle obstacle : obstacles) {
                    if (inside.contains(obstacle)) continue;
                    Vec3d found = obstacle.probe(ng, nt, g, t, -1.0e-4);
                    if (found == null || mayEnter.test(obstacle, i / (double) steps)) continue;
                    hit = obstacle;
                    normal = found;
                    break;
                }
                if (hit == null) {
                    g = ng;
                    t = nt;
                    break;
                }
                blocked = true;
                touched.add(hit.owner());
                dg = tangent(dg, normal);
                dt = tangent(dt, normal);
                if (dg.lengthSquared() + dt.lengthSquared() < 1.0e-16) break;
            }
            Vec3d nowGrip = g, nowTip = t;
            inside.removeIf(obstacle -> !penetrates(obstacle, nowGrip, nowTip, nowGrip, nowTip));
        }
        for (Obstacle obstacle : obstacles) {
            if (obstacle.probe(g, t, g, t, SKIN) != null) touched.add(obstacle.owner());
        }
        return new Result(g, t, touched, blocked);
    }

    private static boolean penetrates(Obstacle obstacle, Vec3d g, Vec3d t, Vec3d fg, Vec3d ft) {
        return obstacle.probe(g, t, fg, ft, -1.0e-4) != null;
    }

    private static Vec3d tangent(Vec3d movement, Vec3d normal) {
        double into = movement.dot(normal);
        return into < 0 ? movement.subtract(normal.scale(into)) : movement;
    }
}
