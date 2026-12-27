package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression coverage for the reported Stage 2 control defects: a horizontal mouse
 * stroke used to pin the blade flat sideways, spin its edge and flip the rendered
 * orientation. The blade must instead sweep in the mouse direction with a stable,
 * naturally raised orientation, and the mouse must keep driving it without lag.
 */
class StrikeDirectionRegressionTest {
    private static final PlayerSpace FRAME = new PlayerSpace(Vec3.ZERO, 0, 0, 0, 1.62, 1, false, false, false);

    private static Vec3 axis(WeaponController controller) {
        return WeaponTransform.from(FRAME, controller.dynamics().pose(), controller.dynamics().velocity(), 0).axis();
    }

    private static Vec3 across(WeaponController controller) {
        return WeaponTransform.from(FRAME, controller.dynamics().pose(), controller.dynamics().velocity(), 0).across();
    }

    @Test void sustainedHorizontalStrokeSweepsTheBladeRightWithoutLayingItFlat() {
        WeaponController controller = new WeaponController();
        double initialTipX = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().x();
        Vec3 previousOrientation = null;
        for (int tick = 0; tick < 30; tick++) {
            controller.acceptInput(true, true, 40, 0);
            controller.step(.05);
            final int at = tick;
            final Vec3 stable = axis(controller);
            final Vec3 across = across(controller);
            assertTrue(stable.y() > .3, () -> "blade went flat sideways at tick " + at + ": " + stable);
            assertTrue(stable.x() > -.2, () -> "rightward stroke pointed the blade left at tick " + at);
            assertEquals(1, across.length(), 1e-6, () -> "edge basis degenerated at tick " + at);
            assertEquals(0, across.dot(stable), 1e-6, () -> "edge left the blade axis at tick " + at);
            // A hard flick legitimately swings fast (the swing impulse is the point);
            // the bound only catches the old full orientation flips.
            if (tick >= 2 && previousOrientation != null) {
                assertTrue(stable.subtract(previousOrientation).length() < .55,
                        () -> "orientation flipped between ticks at " + at);
            }
            previousOrientation = stable;
        }
        Vec3 finalTip = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip();
        assertTrue(finalTip.x() > initialTipX + .5, "the tip must sweep toward the mouse direction");
    }

    @Test void downThenHorizontalStrokeNeverDegeneratesTheEdge() {
        WeaponController controller = new WeaponController();
        for (int tick = 0; tick < 12; tick++) {
            controller.acceptInput(true, true, 0, 20);
            controller.step(.05);
        }
        for (int tick = 0; tick < 15; tick++) {
            controller.acceptInput(true, true, 30, 0);
            controller.step(.05);
            final int at = tick;
            final Vec3 across = across(controller);
            final Vec3 current = axis(controller);
            assertEquals(1, across.length(), 1e-6, () -> "edge basis collapsed at tick " + at);
            assertEquals(0, across.dot(current), 1e-6);
        }
    }

    @Test void upwardStrokePointsTheBladeUpAndKeepsTheEdgeStable() {
        WeaponController controller = new WeaponController();
        for (int tick = 0; tick < 12; tick++) {
            controller.acceptInput(true, true, 0, -30);
            controller.step(.05);
        }
        Vec3 axis = axis(controller);
        assertTrue(axis.y() > .9, () -> "upward stroke must raise the blade, got " + axis);
        assertEquals(1, across(controller).length(), 1e-6);
    }

    @Test void reversalRespondsImmediatelyWithoutFlatPoses() {
        WeaponController controller = new WeaponController();
        for (int tick = 0; tick < 20; tick++) {
            controller.acceptInput(true, true, 40, 0);
            controller.step(.05);
        }
        double before = axis(controller).x();
        controller.acceptInput(true, true, -40, 0);
        controller.step(.05);
        assertTrue(axis(controller).x() < before, "a reversal must turn the blade back the same tick chain");
        for (int tick = 0; tick < 15; tick++) {
            controller.acceptInput(true, true, -40, 0);
            controller.step(.05);
            final Vec3 current = axis(controller);
            assertTrue(current.y() > .25, () -> "leftward stroke laid the blade flat: " + current);
        }
    }

    @Test void fastStrokeReachesTheBladeWithinOneClientTick() {
        WeaponController controller = new WeaponController();
        controller.acceptInput(true, true, 30, 0);
        controller.step(.05);
        // The swing impulse must already be visible after the first client tick: the
        // wrist angular velocity and rotation both moved toward the stroke direction.
        assertTrue(controller.dynamics().angularVelocity().y() > .5,
                "the blade must start moving the same tick the mouse moves");
        assertTrue(controller.dynamics().rotation().y() > SwordDynamics.GUARD_ROTATION.y());
    }

    @Test void mouseDownDragsTheTipDownAndMouseUpDragsTheTipUp() {
        WeaponController controller = new WeaponController();
        double initialTipY = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().y();
        for (int tick = 0; tick < 8; tick++) {
            controller.acceptInput(true, true, 0, 30);
            controller.step(.05);
        }
        assertTrue(WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().y() < initialTipY,
                "moving the mouse down must carry the tip down");
        for (int tick = 0; tick < 12; tick++) {
            controller.acceptInput(true, true, 0, -30);
            controller.step(.05);
        }
        assertTrue(WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().y() > initialTipY,
                "moving the mouse up must carry the tip up");
    }

    @Test void verticalStrokeRollsTheEdgeIntoTheCutPlane() {
        for (double dy : new double[]{30, -30}) {
            WeaponController controller = new WeaponController();
            for (int tick = 0; tick < 14; tick++) {
                controller.acceptInput(true, true, 0, dy);
                controller.step(.05);
            }
            WeaponTransform weapon = WeaponTransform.from(FRAME, controller.dynamics().pose(),
                    controller.dynamics().velocity(), 0);
            Vec3 intent = WeaponTransform.swingTipVelocity(0, dy, controller.targetRotation(), 1,
                    WeaponTransform.leadYaw(controller.dynamics().velocity().x()));
            double error = Math.min(angleBetween(weapon.across(), intent),
                    angleBetween(weapon.across().multiply(-1), intent));
            assertTrue(error < 30, () -> "the edge must lead a vertical cut, off by " + error + " degrees");
        }
    }

    @Test void leftwardStrokeTurnsTheWristTowardTheBackhandCutWithoutTumbling() {
        WeaponController controller = new WeaponController();
        final double[] roll = {controller.dynamics().rotation().z()};
        final double[] rate = {0};
        for (int tick = 0; tick < 14; tick++) {
            controller.acceptInput(true, true, -40, 0);
            controller.step(.05);
            double next = controller.dynamics().rotation().z();
            rate[0] = Math.abs(next - roll[0]);
            // The wrist deliberately rotates toward the reversed cut, but never snaps.
            final int at = tick;
            assertTrue(rate[0] < .6, () -> "the edge roll must stay spring-smoothed at tick " + at);
            roll[0] = next;
        }
        assertTrue(roll[0] > 1.2, () -> "a reversed cut must rotate the wrist toward the backhand, got " + roll[0]);
        assertTrue(rate[0] < .05, () -> "the roll must have settled, still moving " + rate[0]);
    }

    @Test void sustainedDiagonalStrokeKeepsBothComponentsNearTheTop() {
        // The elevation pole used to swallow the yaw channel: an up-right stroke ended
        // as a pure vertical strike with no horizontal component at all.
        WeaponController controller = new WeaponController();
        double initialTipX = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().x();
        double initialTipY = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0).tip().y();
        for (int tick = 0; tick < 16; tick++) {
            controller.acceptInput(true, true, 30, -30);
            controller.step(.05);
        }
        WeaponTransform weapon = WeaponTransform.from(FRAME, controller.dynamics().pose(), Vec3.ZERO, 0);
        assertTrue(weapon.tip().x() > initialTipX + .25,
                () -> "the horizontal half of a diagonal stroke must survive: " + weapon.tip());
        assertTrue(weapon.tip().y() > initialTipY + .25,
                () -> "the vertical half of a diagonal stroke must survive: " + weapon.tip());
    }

    @Test void mixedStrokeSequenceKeepsTheEdgeInsideTheWristLimits() {
        WeaponController controller = new WeaponController();
        double[][] gestures = {{40, 0}, {0, 30}, {-40, 0}, {0, -30}, {30, -30}, {-30, 30}};
        for (double[] gesture : gestures) {
            for (int tick = 0; tick < 10; tick++) {
                controller.acceptInput(true, true, gesture[0], gesture[1]);
                controller.step(.05);
                Vec3 limitsMin = SwordDynamics.angleMin();
                Vec3 limitsMax = SwordDynamics.angleMax();
                Vec3 rotation = controller.dynamics().rotation();
                assertTrue(rotation.z() >= limitsMin.z() - 1e-9 && rotation.z() <= limitsMax.z() + 1e-9,
                        () -> "the edge roll escaped the wrist envelope: " + rotation);
            }
        }
    }

    private static double angleBetween(Vec3 a, Vec3 b) {
        double d = Math.clamp(a.normalized().dot(b.normalized()), -1, 1);
        return Math.toDegrees(Math.acos(d));
    }
}
