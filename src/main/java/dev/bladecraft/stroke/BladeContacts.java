package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.Vec3d;
import dev.bladecraft.cut.BladeCut;
import dev.bladecraft.cut.CuttingEngine;
import dev.bladecraft.cut.Strike;
import dev.bladecraft.cut.WeaponProfile;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;

/**
 * The blade's contacts over one stroke, from first touch to geometry change. Per mob and contact:
 * contact detected, speed judged once, energy given, cut attempted step by step, and the blade
 * goes on only where material is really gone. No Minecraft types.
 */
final class BladeContacts {
    /**
     * @param speed    mouse speed in screen heights per second at a share of this frame's movement
     * @param planned  a Blade Mode segment
     * @param seconds  duration of the frame
     */
    record Input(DoubleUnaryOperator speed, boolean testMode, boolean planned, WeaponProfile weapon,
                 double seconds) {}

    /**
     * @param started the contact changed the body for the first time this frame (or met a body
     *                without anatomy): this is when vanilla damage belongs to it
     */
    record Hit(boolean started, boolean box, List<BladeCut.PartResult> parts) {}

    record Frame(Vec3d grip, Vec3d tip, Map<Integer, Hit> hits, Set<Integer> touched) {}

    private final CutGate gate = new CutGate();
    private final Map<Integer, BladeCut> cuts = new HashMap<>();
    private final Map<Integer, Double> accepted = new HashMap<>();
    private final Set<Integer> reported = new java.util.HashSet<>();

    /** True while an accepted contact with this mob goes on. */
    boolean cutting(int id) { return gate.isCut(id); }

    void clear() {
        gate.clear();
        cuts.clear();
        accepted.clear();
        reported.clear();
    }

    Frame frame(Vec3d oldGrip, Vec3d oldTip, Vec3d grip, Vec3d tip, List<BladeCollision.Obstacle> obstacles,
                Input input) {
        Map<Integer, BodyDamage> damaged = new HashMap<>();
        Set<Integer> boxes = new java.util.LinkedHashSet<>();
        BladeCollision.Cutter cutter = new BladeCollision.Cutter() {
            @Override public boolean accepts(BladeCollision.Obstacle obstacle, double share, boolean entering) {
                int id = obstacle.owner();
                if (id < 0) return false; // blocks are never cut
                if (gate.isInside(id)) return gate.isCut(id);
                if (!entering) return false;
                double speed = input.speed().applyAsDouble(share);
                // No verdict while it does not move.
                if (speed < SpeedRule.MIN_MOVING_SPEED
                        || !gate.enter(id, speed, SpeedRule.minSpeed(input.testMode(), input.planned()))) {
                    return false;
                }
                accepted.put(id, speed);
                return true;
            }

            @Override public boolean clear(BladeCollision.Obstacle obstacle, Vec3d g, Vec3d t, Vec3d ng, Vec3d nt) {
                int id = obstacle.owner();
                if (!(obstacle instanceof PartObstacle part)) {
                    boxes.add(id); // nothing to carve: an accepted swing goes through
                    return true;
                }
                BladeCut cut = cuts.get(id);
                if (cut == null) {
                    cut = new BladeCut(part.create().get(), Strike.of(input.weapon(), SpeedRule.strikeSpeed(
                            accepted.getOrDefault(id, 0.0), input.testMode(), input.planned())));
                    cuts.put(id, cut);
                }
                damaged.put(id, null);
                return cut.advance(part.part(), new CuttingEngine.Sweep(g, t, ng, nt, input.seconds()));
            }
        };
        BladeCollision.Result moved = BladeCollision.resolve(oldGrip, oldTip, grip, tip, obstacles, cutter);

        Map<Integer, Hit> hits = new LinkedHashMap<>();
        var movement = new CuttingEngine.Sweep(oldGrip, oldTip, moved.grip(), moved.tip(), input.seconds());
        for (int id : damaged.keySet()) {
            List<BladeCut.PartResult> parts = cuts.get(id).finish(movement);
            if (!parts.isEmpty()) hits.put(id, new Hit(reported.add(id), false, parts));
        }
        for (int id : boxes) if (reported.add(id)) hits.put(id, new Hit(true, true, List.of()));

        // A contact is over only when the blade is out of the body; a cavity is still inside it.
        gate.retain(moved.touched());
        cuts.keySet().retainAll(moved.touched());
        accepted.keySet().retainAll(moved.touched());
        reported.retainAll(moved.touched());
        return new Frame(moved.grip(), moved.tip(), hits, moved.touched());
    }
}
