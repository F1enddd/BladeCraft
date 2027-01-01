package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyMaterial;
import dev.bladecraft.anatomy.AnatomyRegion;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.anatomy.PartFrame;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BladeCollisionTest {
    private static final Vec3d ZERO = new Vec3d(0, 0, 0);

    /** A limb 0.25 x 0.75 x 0.25 standing at x = 0, z = 0. */
    private static AnatomyGeometry.Part limb(double half) {
        Bounds3d box = new Bounds3d(new Vec3d(-half, 0, -half), new Vec3d(half, .75, half));
        return new AnatomyGeometry.Part(AnatomyRegion.RIGHT_ARM, AnatomyMaterial.FLESH, box, List.of(),
                "right_arm", PartFrame.of(new Matrix4f(), ZERO), List.of(box), null, 0);
    }

    /** A blade along z, from the hand at z = .5 to the tip at z = -.5. */
    private static Vec3d grip(double x, double y) { return new Vec3d(x, y, .5); }
    private static Vec3d tip(double x, double y) { return new Vec3d(x, y, -.5); }

    private static BladeCollision.Cutter allow(boolean all) {
        return new BladeCollision.Cutter() {
            @Override public boolean accepts(BladeCollision.Obstacle o, double share, boolean entering) { return all; }

            @Override public boolean clear(BladeCollision.Obstacle o, Vec3d g, Vec3d t, Vec3d ng, Vec3d nt) {
                return all;
            }
        };
    }

    private static BladeCollision.Result swing(PartObstacle obstacle, double fromX, double toX, double toY,
                                               boolean mayEnter) {
        return BladeCollision.resolve(grip(fromX, .4), tip(fromX, .4), grip(toX, toY), tip(toX, toY),
                List.of(obstacle), allow(mayEnter));
    }

    @Test
    void slowTouchStopsOnTheSurface() {
        var result = swing(new PartObstacle(1, limb(.125), null), -.6, .6, .4, false);
        assertTrue(result.blocked());
        assertTrue(result.tip().x() <= -.125 + 1e-3, "not inside: " + result.tip());
        assertTrue(result.tip().x() > -.125 - BladeCollision.STEP - 1e-9, "on the surface: " + result.tip());
        assertTrue(result.touched().contains(1));
    }

    @Test
    void acceptedCutPassesThrough() {
        assertEquals(.6, swing(new PartObstacle(1, limb(.125), null), -.6, .6, .4, true).tip().x(), 1e-9);
    }

    @Test
    void longFrameCannotJumpOverAThinLimb() {
        var result = swing(new PartObstacle(1, limb(.02), null), -3, 3, .4, false);
        assertTrue(result.tip().x() < 0, "tunnelled: " + result.tip());
    }

    @Test
    void slidesAlongTheSurface() {
        var result = swing(new PartObstacle(1, limb(.125), null), -.3, .3, .6, false);
        assertTrue(result.tip().x() < -.12);
        assertEquals(.6, result.tip().y(), 1e-6);
    }

    @Test
    void restingAgainstTheSurfaceDoesNotJitter() {
        var obstacle = new PartObstacle(1, limb(.125), null);
        var first = swing(obstacle, -.6, .6, .4, false);
        var next = first;
        for (int frame = 0; frame < 20; frame++) {
            next = BladeCollision.resolve(next.grip(), next.tip(), grip(.6, .4), tip(.6, .4),
                    List.of(obstacle), allow(false));
            assertEquals(first.tip().x(), next.tip().x(), 1e-9);
            assertTrue(next.touched().contains(1), "contact is kept");
        }
    }

    @Test
    void aBladeThatStartsInsideCanLeaveButNotReturn() {
        var obstacle = new PartObstacle(1, limb(.125), null);
        // The tip is pushed out to the surface first and rounds the corner, so it arrives a frame later.
        var first = swing(obstacle, 0, .6, .4, false);
        var out = BladeCollision.resolve(first.grip(), first.tip(), grip(.6, .4), tip(.6, .4),
                List.of(obstacle), allow(false));
        assertEquals(.6, out.tip().x(), 1e-9);
        var back = BladeCollision.resolve(out.grip(), out.tip(), grip(-.6, .4), tip(-.6, .4),
                List.of(obstacle), allow(false));
        assertTrue(back.tip().x() >= .125 - 1e-3);
    }

    @Test
    void cavitiesAreOpen() {
        var damage = new BodyDamage();
        damage.beginContact();
        List<Long> all = new ArrayList<>();
        for (int x = -4; x < 4; x++) for (int y = 0; y < 24; y++) for (int z = -4; z < 4; z++) {
            all.add(PartVoxels.key(x, y, z));
        }
        damage.remove("right_arm", all);
        assertEquals(.6, swing(new PartObstacle(1, limb(.125), damage), -.6, .6, .4, false).tip().x(), 1e-9);
    }

    @Test
    void smallTargetLowDownIsMet() {
        // A silverfish: a few pixels high, right above the floor.
        Bounds3d box = new Bounds3d(new Vec3d(-.1, 0, -.1), new Vec3d(.1, .12, .1));
        var part = new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH, box, List.of(), "body",
                PartFrame.of(new Matrix4f(), ZERO), List.of(box), null, 0);
        var result = BladeCollision.resolve(grip(-.5, .06), tip(-.5, .06), grip(.5, .06), tip(.5, .06),
                List.of(new PartObstacle(2, part, null)), allow(false));
        assertTrue(result.blocked());
        assertTrue(result.tip().x() < -.09);
    }
}
