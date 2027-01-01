package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Moves the blade from its last pose towards the wanted one without letting it enter anything
 * solid: it stops on the surface and slides along it. Where the current contact may cut, each step
 * is first cut by the {@link Cutter} and taken only if that really cleared the way.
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
         * @return the outward surface normal where the blade segment meets remaining material, seen
         *         from the pose {@code fromGrip-fromTip}, or null when they are apart
         */
        Vec3d probe(Vec3d grip, Vec3d tip, Vec3d fromGrip, Vec3d fromTip, double skin);

        /** Whether the segment is at the body at all, cavities included. */
        default boolean within(Vec3d grip, Vec3d tip, double skin) {
            return probe(grip, tip, grip, tip, skin) != null;
        }
    }

    /** Decides what the blade may cut, and cuts it. */
    interface Cutter {
        /**
         * @param share    share of the movement already made
         * @param entering the blade is about to enter material; only then may a contact be judged
         */
        boolean accepts(Obstacle obstacle, double share, boolean entering);

        /** Cuts the way from one pose to the next; true only if nothing of the obstacle is left in it. */
        boolean clear(Obstacle obstacle, Vec3d grip, Vec3d tip, Vec3d nextGrip, Vec3d nextTip);
    }

    record Result(Vec3d grip, Vec3d tip, Set<Integer> touched, boolean blocked) {}

    private BladeCollision() {}

    static Result resolve(Vec3d oldGrip, Vec3d oldTip, Vec3d grip, Vec3d tip, List<? extends Obstacle> obstacles,
                          Cutter cutter) {
        Set<Integer> touched = new HashSet<>();
        // A body that moved into the blade pushes its tip back towards the hand. Only what holds the
        // hand itself cannot do that, and is left to be walked out of.
        List<Obstacle> inside = new ArrayList<>();
        for (Obstacle obstacle : obstacles) {
            if (!penetrates(obstacle, oldGrip, oldTip, oldGrip, oldTip)) continue;
            touched.add(obstacle.owner());
            double free = 0, hit = 1;
            for (int i = 0; i < 16; i++) {
                double middle = (free + hit) / 2;
                Vec3d end = oldGrip.add(oldTip.subtract(oldGrip).scale(middle));
                if (penetrates(obstacle, oldGrip, end, oldGrip, end)) hit = middle;
                else free = middle;
            }
            if (free > .01) oldTip = oldGrip.add(oldTip.subtract(oldGrip).scale(free));
            else inside.add(obstacle);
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
                    boolean at = found != null || obstacle.within(ng, nt, 0);
                    if (at && cutter.accepts(obstacle, i / (double) steps, found != null)) {
                        if (cutter.clear(obstacle, g, t, ng, nt)) continue;
                        // Material is left in the way: back off along its surface.
                        if (found == null) found = obstacle.probe(ng, nt, g, t, SKIN);
                        if (found == null) found = g.add(t).subtract(ng.add(nt)).normalized();
                    }
                    if (found == null) continue;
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
            if (obstacle.within(g, t, SKIN)) touched.add(obstacle.owner());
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
