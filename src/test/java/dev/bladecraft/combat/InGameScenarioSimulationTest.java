package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end replays of the two Test Lab strike scenarios against the same geometric
 * checks the game runs. The player frame, the swept blade sampling and the segment
 * math here are the production ones; only the Minecraft clip/broad-phase wrappers are
 * replaced by their equivalent AABB boxes. These simulations prove the strikes reach
 * the block collider and the target hitbox with eligible speed before an in-game run.
 */
class InGameScenarioSimulationTest {
    private static final double TICK = .05;

    private record Sweep(Vec3 handle, Vec3 tip) {}

    private Sweep sweep(WeaponController controller, PlayerSpace frame) {
        SwordDynamics d = controller.dynamics();
        WeaponTransform weapon = HandPose.solve(frame, d.pose(), d.velocity(), 0).weapon();
        return new Sweep(frame.world(weapon.edge()), frame.world(weapon.tip()));
    }

    private static boolean sweptSegmentHits(Vec3 oldHandle, Vec3 oldTip, Vec3 handle, Vec3 tip,
                                            Vec3 min, Vec3 max) {
        int samples = SweptBlade.sampleCount(oldHandle, oldTip, handle, tip);
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            Vec3 sampleTip = oldTip.add(tip.subtract(oldTip).multiply(t));
            Vec3 sampleHandle = oldHandle.add(handle.subtract(oldHandle).multiply(t));
            if (SegmentAabb.intersects(sampleHandle, sampleTip, min, max)) return true;
        }
        return false;
    }

    private static boolean tipSweepHits(Vec3 oldTip, Vec3 tip, Vec3 min, Vec3 max) {
        return sweptSegmentHits(oldTip, oldTip, oldTip, tip, min, max);
    }

    @Test void labWallTraceStillReachesTheBlockCollider() {
        // Lab wall scenario: tp 12.5 101 1.5, yaw 180, pitch 25; wall blocks at (12,101..102,0).
        PlayerSpace frame = new PlayerSpace(new Vec3(12.5, 101, 1.5), Math.PI, Math.toRadians(25), Math.PI,
                1.62, 1, false, false, false);
        Vec3 wallMin = new Vec3(12, 101, 0), wallMax = new Vec3(13, 103, 1);
        WeaponController controller = new WeaponController();
        Sweep previous = sweep(controller, frame);
        int[] contacts = {0};
        for (int tick = 0; tick <= 60; tick++) {
            boolean held = tick >= 30 && tick < 60;
            double dx = tick == 31 ? 35 : tick == 35 ? -35 : 0;
            double dy = tick == 39 ? -30 : tick == 43 ? 30 : 0;
            controller.acceptInput(held, true, dx, dy);
            controller.step(TICK);
            Sweep current = sweep(controller, frame);
            if (held && sweptSegmentHits(previous.handle(), previous.tip(),
                    current.handle(), current.tip(), wallMin, wallMax)) contacts[0]++;
            previous = current;
        }
        assertTrue(contacts[0] > 0, () -> "the wall scenario lost its block contact: " + contacts[0]);
    }

    @Test void labCombatTraceReachesTheSkeletonWithEligibleSpeed() {
        // Lab combat scenario: tp 12.5 101 9, yaw 180; skeleton at 12.8 101 8.2 (0.6 x 1.95 box).
        PlayerSpace frame = new PlayerSpace(new Vec3(12.5, 101, 9), Math.PI, 0, Math.PI,
                1.62, 1, false, false, false);
        Vec3 targetMin = new Vec3(12.5, 101, 7.9), targetMax = new Vec3(13.1, 102.95, 8.5);
        WeaponController controller = new WeaponController();
        Sweep previous = sweep(controller, frame);
        int[] hits = {0};
        double[] bestSpeed = {0};
        for (int tick = 0; tick <= 55; tick++) {
            boolean held = tick >= 25 && tick < 55;
            double dx = tick == 26 ? 35 : tick == 34 ? -35 : 0;
            double dy = tick == 30 ? -35 : tick == 38 ? 35 : 0;
            controller.acceptInput(held, true, dx, dy);
            controller.step(TICK);
            Sweep current = sweep(controller, frame);
            if (held && sweptSegmentHits(previous.handle(), previous.tip(),
                    current.handle(), current.tip(), targetMin, targetMax)) {
                Vec3 movement = current.tip().subtract(previous.tip()).multiply(20);
                bestSpeed[0] = Math.max(bestSpeed[0], movement.length());
                hits[0]++;
            }
            previous = current;
        }
        assertTrue(hits[0] > 0, () -> "the combat scenario no longer reaches the skeleton: " + hits[0]);
        // The entering contact must carry real strike speed for the damage path to fire.
        assertTrue(bestSpeed[0] >= .45,
                () -> "no contact reached the damage eligibility speed: " + bestSpeed[0]);
    }

    @Test void bladeModePlaybackDrivesTheTipAlongTheDrawnStrikeThroughTheTarget() {
        // Draw a left-to-right slash through the strike zone in front of the player.
        // Local coordinates (+X right, +Y up from the shoulders, +Z forward).
        Vec3 targetMin = new Vec3(-.3, -.4, .3), targetMax = new Vec3(1.2, .6, .8);
        BladeMode mode = new BladeMode();
        WeaponController controller = new WeaponController();
        BladeMode.Pose live = controller.dynamics().pose();
        mode.begin(live, 1);
        for (int tick = 0; tick < 6; tick++) live = mode.planningSample().pose();
        for (int tick = 0; tick < 12; tick++) { mode.acceptMouse(30, 0); live = mode.planningSample().pose(); }
        mode.finish(live);

        Vec3 previousTip = null;
        int contacts = 0;
        BladeMode.Sample sample;
        while ((sample = mode.next()) != null) {
            controller.driveSample(sample);
            Vec3 tip = sample.pose().position().add(
                    WeaponTransform.localAxis(sample.pose().rotation(), 1).multiply(WeaponTransform.LENGTH));
            if (previousTip != null
                    && tipSweepHits(previousTip, tip, targetMin, targetMax)) {
                contacts++;
            }
            previousTip = tip;
        }
        assertTrue(contacts > 0, "an executed drawn slash must cut through the space in front of the player");
    }
}
