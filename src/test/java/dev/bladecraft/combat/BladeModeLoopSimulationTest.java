package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Replays the exact Blade Mode orchestration of CombatInput.tick end to end: activation,
 * frozen-time planning driven by mouse deltas, drawing finish, scripted playback with
 * collisions, damage eligibility and recovery. This is the whole twelve-step loop the
 * game runs, minus the thin Minecraft wrappers (clip, entity list, attack packet).
 */
class BladeModeLoopSimulationTest {
    private static final double TICK = .05;
    private static final Vec3 TARGET_MIN = new Vec3(-.4, -.4, .25);
    private static final Vec3 TARGET_MAX = new Vec3(1.1, .7, .85);

    private static Vec3 tipOf(BladeMode.Pose pose) {
        return pose.position().add(WeaponTransform.localAxis(pose.rotation(), 1).multiply(WeaponTransform.LENGTH));
    }

    @Test void fullBladeModeCycleExecutesTheDrawnStrikeWithRealDamageEligibility() {
        WeaponController controller = new WeaponController();
        BladeMode mode = new BladeMode();
        Vec3 previousTip = null;

        // 1. activation (V key): READY -> PLANNING
        assertEquals(BladeMode.Phase.READY, mode.phase());
        mode.begin(controller.dynamics().pose(), 1);
        assertEquals(BladeMode.Phase.PLANNING, mode.phase());

        boolean held = true;
        boolean previousHeld = false;
        final int[] samples = {0};
        final double[] bestSpeed = {0};
        final int[] contacts = {0};
        final boolean[] damageEligible = {false};
        for (int tick = 0; tick < 300; tick++) {
            double dx = 0, dy = 0;
            if (tick >= 10 && tick < 22) dx = 30;          // draw right
            else if (tick >= 22 && tick < 32) dy = -30;    // draw down
            else if (tick >= 32 && tick < 44) dx = -30;    // draw left (a Z-slash)
            if (tick == 190) held = false;                  // release finishes the drawing
            BladeMode.Phase phase = mode.phase();
            if (phase == BladeMode.Phase.READY || phase == BladeMode.Phase.RECOVERY) {
                controller.acceptInput(held, true, dx, dy);
            }
            if (phase == BladeMode.Phase.PLANNING) {
                if (held) {
                    // 3+4+5. mouse -> game-space cursor on the strike plane, preview follows
                    mode.acceptMouse(dx, dy);
                    BladeMode.Sample planning = mode.planningSample();
                    if (planning != null) controller.driveSample(planning);
                    samples[0]++;
                } else if (previousHeld) {
                    // 6+7. the drawn stroke is saved; planning ends
                    mode.finish(controller.dynamics().pose());
                }
            }
            previousHeld = held;
            mode.tick(controller.dynamics().pose());
            if (mode.phase() == BladeMode.Phase.EXECUTING) {
                // 8+9. playback starts and the script owns the blade
                BladeMode.Sample scripted = mode.next();
                if (scripted != null) controller.driveSample(scripted);
            } else if (controller.isPlayback() && mode.phase() != BladeMode.Phase.PLANNING) {
                controller.endPlayback();
            }
            controller.step(TICK);
            // 10+11. collisions and damage during the executed strike
            if (controller.dynamics().isControlled() && mode.phase() == BladeMode.Phase.EXECUTING) {
                Vec3 tip = tipOf(controller.dynamics().pose());
                if (previousTip != null) {
                    Vec3 movement = tip.subtract(previousTip).multiply(20);
                    if (SegmentAabb.intersects(previousTip, tip, TARGET_MIN, TARGET_MAX)) {
                        contacts[0]++;
                        bestSpeed[0] = Math.max(bestSpeed[0], movement.length());
                        if (movement.length() >= .45) damageEligible[0] = true;
                    }
                }
                previousTip = tip;
            } else {
                previousTip = null;
            }
        }
        // 12. the mode returns to READY after recovery
        assertTrue(samples[0] > 100, () -> "planning produced only " + samples[0] + " scripted samples");
        assertTrue(mode.path().size() > 6, () -> "the drawn Z-slash collapsed to " + mode.path().size() + " waypoints");
        assertEquals(BladeMode.Phase.READY, mode.phase());
        assertTrue(contacts[0] > 0, "the executed drawn strike never touched the target box");
        assertTrue(damageEligible[0], () -> "the strike never reached damage speed, best " + bestSpeed[0]);
        assertTrue(bestSpeed[0] >= 1, () -> "executed strike was slow: " + bestSpeed[0]);
    }
}
