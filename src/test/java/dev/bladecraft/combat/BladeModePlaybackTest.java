package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Blade Mode playback must reproduce the drawn trajectory, not approximate it. */
class BladeModePlaybackTest {
    private static BladeMode.Pose pose(double x, double y, double z) {
        return new BladeMode.Pose(new Vec3(x, y, z), Vec3.ZERO);
    }

    @Test void playbackPlacesTheBladeExactlyOnTheDrawnPolyline() {
        BladeMode mode = new BladeMode();
        mode.begin(pose(0, 0, .55));
        mode.record(pose(.3, .1, .55));
        mode.record(pose(.3, .4, .55));
        mode.record(pose(-.1, .5, .55));
        mode.finish(pose(-.1, .5, .55));
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());

        List<Vec3> waypoints = mode.path().stream().map(BladeMode.Pose::position).toList();
        List<Vec3> visited = new ArrayList<>();
        BladeMode.Sample last = null;
        for (int i = 0; i < 400 && mode.phase() == BladeMode.Phase.EXECUTING; i++) {
            BladeMode.Sample sample = mode.next();
            if (sample == null) break;
            visited.add(sample.pose().position());
            last = sample;
            Vec3 velocity = sample.velocity();
            assertTrue(velocity.length() <= BladeMode.PLAYBACK_SPEED + 1e-9,
                    () -> "scripted speed " + velocity.length() + " exceeds the execution pace");
        }
        assertNotNull(last);
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
        // Every scripted position lies on the drawn polyline.
        for (Vec3 point : visited) {
            assertTrue(distanceToPolyline(point, waypoints) < 1e-9,
                    () -> point + " left the drawn trajectory");
        }
        assertEquals(waypoints.get(waypoints.size() - 1), last.pose().position(),
                "the strike ends exactly where the drawing ended");
        assertTrue(distanceToPolyline(waypoints.get(0), waypoints) == 0);
        assertTrue(visited.contains(waypoints.get(1)) || passesThrough(visited, waypoints.get(1), waypoints.get(2)),
                "the middle of the drawing is actually traversed");
    }

    @Test void playbackTimeScalesWithSegmentLength() {
        BladeMode longStroke = new BladeMode();
        longStroke.begin(pose(0, 0, .55));
        longStroke.record(pose(2.6, 0, .55));
        longStroke.finish(pose(2.6, 0, .55));
        int longTicks = executionTicks(longStroke);
        assertTrue(longTicks >= 4, "a long strike needs several ticks of fast execution");

        BladeMode shortStroke = new BladeMode();
        shortStroke.begin(pose(0, 0, .55));
        shortStroke.record(pose(.13, 0, .55));
        shortStroke.finish(pose(.13, 0, .55));
        int shortTicks = executionTicks(shortStroke);
        // The live blade is 0.13 from the recording start, so playback adds a one-tick
        // bridge: bridge + flick + endpoint settle.
        assertEquals(3, shortTicks, "a short flick plays out almost immediately");
        assertTrue(longTicks >= shortTicks + 4, "a long strike takes proportionally longer");
    }

    @Test void finishingWithALivePoseBridgesWithoutTeleportingTheBlade() {
        BladeMode mode = new BladeMode();
        mode.begin(pose(0, 0, .55));
        mode.record(pose(.8, 0, .55));
        // The blade ended the drawing somewhere past the last sampled corner.
        BladeMode.Pose live = pose(.95, .05, .55);
        mode.finish(live);
        BladeMode.Sample first = mode.next();
        assertEquals(live.position(), first.pose().position(),
                "execution must begin where the sword actually is");
        Vec3 velocity = first.velocity();
        assertTrue(velocity.length() > 0, "the bridge sweep moves the blade back to the drawing start");
    }

    @Test void releasingADrawingWithoutMovementDoesNotExecute() {
        BladeMode mode = new BladeMode();
        mode.begin(pose(0, 0, .55));
        mode.finish(pose(.02, 0, .55));
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
        assertNull(mode.next());
    }

    @Test void cancelStopsTheScriptedStrikeImmediately() {
        BladeMode mode = new BladeMode();
        mode.begin(pose(0, 0, .55));
        mode.record(pose(1.5, 0, .55));
        mode.finish(pose(1.5, 0, .55));
        assertNotNull(mode.next());
        mode.cancel();
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
        assertNull(mode.next(), "a cancelled strike must not keep replaying");
    }

    @Test void controllerPlaybackDrivesKinematicallyAndHandsBackToTheSpring() {
        WeaponController controller = new WeaponController();
        controller.driveSample(new BladeMode.Sample(pose(.9, .2, .9),
                new Vec3(4, 0, 0), Vec3.ZERO));
        controller.step(.05);
        assertTrue(controller.isPlayback());
        assertEquals(pose(.9, .2, .9).position(), controller.dynamics().position(),
                "the script, not the spring, owns the blade during playback");
        assertTrue(controller.dynamics().isControlled());
        assertEquals(new Vec3(4, 0, 0), controller.dynamics().velocity());

        controller.endPlayback();
        controller.step(.05);
        assertFalse(controller.isPlayback());
        Vec3 afterHandover = controller.dynamics().position();
        controller.acceptInput(false, true, 0, 0);
        for (int i = 0; i < 12; i++) controller.step(.05);
        assertTrue(controller.dynamics().position().length() < afterHandover.length() + 1e-9,
                "after playback the spring returns the blade toward the guard");
        assertTrue(controller.dynamics().position().subtract(SwordDynamics.GUARD).length()
                < afterHandover.subtract(SwordDynamics.GUARD).length());
    }

    private static int executionTicks(BladeMode mode) {
        int ticks = 0;
        while (mode.phase() == BladeMode.Phase.EXECUTING && ticks < 500) {
            if (mode.next() != null) ticks++;
        }
        return ticks;
    }

    private static boolean passesThrough(List<Vec3> visited, Vec3 corner, Vec3 next) {
        for (Vec3 point : visited) {
            if (point.subtract(corner).length() < 1e-9) return true;
        }
        return visited.size() > 1 && visited.get(visited.size() - 1).subtract(corner).length() < .3;
    }

    private static double distanceToPolyline(Vec3 point, List<Vec3> waypoints) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < waypoints.size(); i++) {
            best = Math.min(best, distanceToSegment(point, waypoints.get(i - 1), waypoints.get(i)));
        }
        if (waypoints.size() == 1) best = point.subtract(waypoints.get(0)).length();
        return best;
    }

    private static double distanceToSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lengthSquared = ab.lengthSquared();
        if (lengthSquared < 1e-12) return point.subtract(a).length();
        double t = Math.clamp(point.subtract(a).dot(ab) / lengthSquared, 0, 1);
        return point.subtract(a.add(ab.multiply(t))).length();
    }
}
