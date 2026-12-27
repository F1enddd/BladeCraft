package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Blade Mode must record what the mouse actually drew, preview exactly that line and
 * execute exactly that line. The drawn tip trajectory, the preview path and the
 * playback poses are one trajectory, not three approximations.
 */
class BladeModeDrawTrajectoryTest {
    private static Vec3 tipOf(BladeMode.Pose pose) {
        return pose.position().add(WeaponTransform.localAxis(pose.rotation(), 1).multiply(WeaponTransform.LENGTH));
    }

    @Test void drawnMouseStrokeBecomesTheExecutedTrajectory() {
        BladeMode mode = new BladeMode();
        BladeMode.Pose live = new SwordDynamics().pose();
        mode.begin(live, 1);
        for (int tick = 0; tick < 6; tick++) live = mode.planningSample().pose(); // glide to the stance
        for (int tick = 0; tick < 15; tick++) {
            mode.acceptMouse(20, 0); // a 300 px rightward stroke
            live = mode.planningSample().pose();
        }
        List<Vec3> drawn = mode.path().stream().map(BladeModeDrawTrajectoryTest::tipOf).toList();
        assertTrue(mode.path().size() >= 4, "a long stroke must be sampled, not collapsed");

        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        for (Vec3 tip : drawn) {
            minX = Math.min(minX, tip.x());
            maxX = Math.max(maxX, tip.x());
        }
        double reach = maxX - minX;
        assertTrue(reach > .5, () -> "300 px stroke must cover a real strike distance, got " + reach);

        // The stroke ends on the strike plane, moving in the mouse direction.
        Vec3 lastTip = drawn.get(drawn.size() - 1);
        assertEquals(BladeMode.PLANE_Z, lastTip.z(), .05, "the drawn stroke must land on the strike plane");
        assertTrue(lastTip.x() > drawn.get(drawn.size() / 2).x(), "a rightward stroke must move the tip right");

        mode.finish(live);
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());

        List<Vec3> executed = new ArrayList<>();
        BladeMode.Sample sample;
        while ((sample = mode.next()) != null) executed.add(tipOf(sample.pose()));
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
        assertFalse(executed.isEmpty());
        // The executed tips follow the drawn polyline (the bridging sweep interpolates
        // the wrist rotation, so allow a small bow there) and the endpoints are exact.
        final int total = executed.size();
        final int[] onLine = {0};
        for (Vec3 point : executed) {
            if (distanceToPolyline(point, drawn) < .06) onLine[0]++;
        }
        assertTrue(onLine[0] >= total * 3 / 4,
                () -> "only " + onLine[0] + "/" + total + " executed tips stayed on the drawn line");
        assertEquals(tipOf(live), executed.get(0), "playback starts at the live pose, no teleport");
        assertEquals(tipOf(mode.path().get(mode.path().size() - 1)),
                executed.get(executed.size() - 1), "the strike ends exactly where the drawing ended");
    }

    @Test void drawnStrokeWithATurnKeepsTheCornerAndTheEdgeLeads() {
        BladeMode mode = new BladeMode();
        BladeMode.Pose live = new SwordDynamics().pose();
        mode.begin(live, 1);
        for (int tick = 0; tick < 6; tick++) mode.planningSample();
        // The stroke stays inside the honest reach envelope: the far corner of the old
        // 25 px drawing sat outside the arm's reach sphere, so the pen slid along the
        // boundary and the last segment measured the boundary transient, not the cut.
        for (int tick = 0; tick < 8; tick++) { mode.acceptMouse(25, 0); mode.planningSample(); }
        for (int tick = 0; tick < 8; tick++) { mode.acceptMouse(0, -25); mode.planningSample(); }
        live = mode.planningSample().pose();
        // Corner detection still works in tip space: the turn becomes a waypoint.
        assertTrue(mode.path().size() >= 4, "a 90 degree turn must produce a corner waypoint");
        List<Vec3> drawn = mode.path().stream().map(BladeModeDrawTrajectoryTest::tipOf).toList();
        Vec3 lastTip = drawn.get(drawn.size() - 1);
        assertTrue(lastTip.y() > drawn.get(drawn.size() / 2).y(), "the upward leg must raise the tip");

        mode.finish(live);
        // While executing, the cutting edge aims along the drawn direction (tip leads);
        // right after a corner the bounded re-aim still catches up within a few ticks.
        Vec3 previousTip = tipOf(mode.path().get(0));
        BladeMode.Sample sample = mode.next();
        assertNotNull(sample);
        final double[] lastAlignment = {-1};
        while ((sample = mode.next()) != null) {
            Vec3 axis = WeaponTransform.localAxis(sample.pose().rotation(), 1);
            Vec3 tip = tipOf(sample.pose());
            Vec3 tipVelocity = tip.subtract(previousTip).multiply(20);
            previousTip = tip;
            if (tipVelocity.length() > 1) {
                lastAlignment[0] = axis.dot(tipVelocity.normalized());
            }
        }
        assertTrue(lastAlignment[0] > .7,
                () -> "the edge must end up cutting along the motion: " + lastAlignment[0]);
    }

    @Test void planningCursorNeverTeleportsAndStaysInsideTheReachEnvelope() {
        BladeMode mode = new BladeMode();
        mode.begin(new SwordDynamics().pose(), 1);
        BladeMode.Pose previous = null;
        for (int tick = 0; tick < 30; tick++) {
            mode.acceptMouse(120, -60); // an aggressive fast scribble
            BladeMode.Sample sample = mode.planningSample();
            if (previous != null) {
                assertTrue(sample.pose().position().subtract(previous.position()).length() < .45,
                        "the scripted wrist must glide, never jump");
            }
            previous = sample.pose();
        }
        Vec3 min = SwordDynamics.jointMin(), max = SwordDynamics.jointMax();
        assertTrue(previous.position().x() >= min.x() && previous.position().x() <= max.x());
        assertTrue(previous.position().y() >= min.y() && previous.position().y() <= max.y());
        assertTrue(previous.position().z() >= min.z() && previous.position().z() <= max.z());
    }

    @Test void penRestsOnTheReachBoundaryWithoutJitterAndStaysReachable() {
        BladeMode mode = new BladeMode();
        mode.begin(new SwordDynamics().pose(), 1);
        for (int tick = 0; tick < 6; tick++) mode.planningSample();
        BladeMode.Pose previous = null;
        for (int tick = 0; tick < 40; tick++) {
            mode.acceptMouse(120, -60); // push far past the reach envelope and keep pushing
            BladeMode.Sample sample = mode.planningSample();
            if (tick >= 30 && previous != null) {
                assertTrue(sample.pose().position().subtract(previous.position()).length() < .01,
                        "a resting pen must converge on the boundary, not jitter: tick " + tick);
            }
            previous = sample.pose();
        }
        // The pen is the tip: it must rest exactly on the arm's reach sphere.
        Vec3 shoulder = new Vec3(1 * .3, 0, .05);
        assertTrue(previous.position().subtract(shoulder).length() <= 2 * HandPose.BONE + 1e-6,
                "the resting tip must be exactly reachable");
    }

    @Test void pullingThePenBackIntoReachReturnsItToTheStrikePlane() {
        BladeMode mode = new BladeMode();
        mode.begin(new SwordDynamics().pose(), 1);
        for (int tick = 0; tick < 6; tick++) mode.planningSample();
        for (int tick = 0; tick < 30; tick++) { mode.acceptMouse(120, -60); mode.planningSample(); }
        for (int tick = 0; tick < 24; tick++) { mode.acceptMouse(-60, 30); mode.planningSample(); }
        BladeMode.Sample sample = mode.planningSample();
        Vec3 tip = sample.pose().position()
                .add(WeaponTransform.localAxis(sample.pose().rotation(), 1).multiply(WeaponTransform.LENGTH));
        assertEquals(BladeMode.PLANE_Z, tip.z(), .08,
                "an in-reach pen must ride the strike plane again");
    }

    private static double distanceToPolyline(Vec3 point, List<Vec3> waypoints) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < waypoints.size(); i++) {
            best = Math.min(best, distanceToSegment(point, waypoints.get(i - 1), waypoints.get(i)));
        }
        return best;
    }

    private static double distanceToSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lengthSquared = ab.lengthSquared();
        double t = lengthSquared < 1e-12 ? 0 : Math.clamp(point.subtract(a).dot(ab) / lengthSquared, 0, 1);
        return point.subtract(a.add(ab.multiply(t))).length();
    }
}
