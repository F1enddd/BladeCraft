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
}
