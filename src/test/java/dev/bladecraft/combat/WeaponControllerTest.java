package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeaponControllerTest {
    @Test void mouseFilterDampensSmallAlternatingNoiseButKeepsFastFlicksResponsive() {
        MouseMotionFilter filter = new MouseMotionFilter();
        double peakNoise = 0;
        for (int i = 0; i < 30; i++) {
            double direction = i % 2 == 0 ? 1 : -1;
            double filtered = Math.abs(filter.accept(direction * 2, 0).x());
            if (i >= 4) peakNoise = Math.max(peakNoise, filtered);
        }
        assertTrue(peakNoise < .6, "alternating sensor noise must not fully reach the weapon controller");

        MouseMotionFilter.Motion flick = filter.accept(24, 0);
        assertTrue(flick.x() > 18, "a deliberate fast flick should still respond in the current client tick");
        filter.accept(0, 0);
        filter.accept(0, 0);
        MouseMotionFilter.Motion settled = filter.accept(0, 0);
        assertTrue(Math.abs(settled.x()) < .1, "filtered motion must not keep drifting after the mouse stops");
    }

    @Test void subpixelMouseNoiseDoesNotMoveTheSword() {
        WeaponController controller = new WeaponController();
        for (int i = 0; i < 40; i++) {
            controller.acceptInput(true, true, i % 2 == 0 ? .2 : -.2, i % 3 == 0 ? .1 : -.1);
            controller.step(.05);
        }
        assertEquals(SwordDynamics.GUARD, controller.dynamics().position());
        assertEquals(Vec3.ZERO, controller.dynamics().velocity());
    }

    @Test void syntheticLeftButtonAndMouseTraceDrivesTheWeaponWithoutDesktopInput() {
        WeaponController controller = new WeaponController();
        Vec3 guard = controller.dynamics().position();
        controller.acceptInput(true, true, 18, -6);
        controller.step(.05);

        assertTrue(controller.dynamics().isControlled());
        Vec3 moved = controller.dynamics().position();
        assertTrue(moved.subtract(guard).length() > .001);
        assertTrue(moved.subtract(guard).length() < .3);

        controller.acceptInput(false, true, 0, 0);
        controller.step(.05);
        assertFalse(controller.dynamics().isControlled());
        assertTrue(controller.dynamics().position().subtract(moved).length() < .2);
        for (int i = 0; i < 80; i++) controller.step(.05);
        assertTrue(controller.dynamics().position().subtract(guard).length() < .03);
    }

    @Test void syntheticMouseDoesNotControlAnEmptyHand() {
        WeaponController controller = new WeaponController();
        Vec3 guard = controller.dynamics().position();
        controller.acceptInput(true, false, 40, -40);
        controller.step(.05);
        assertFalse(controller.dynamics().isControlled());
        assertEquals(guard, controller.dynamics().position());
    }

    @Test void recordedInputSequenceProducesIdenticalControllerStates() {
        WeaponController first = new WeaponController();
        WeaponController second = new WeaponController();
        double[][] trace = {{0, 0}, {8, -2}, {11, -6}, {4, -10}, {-14, 3}, {-9, 9}, {0, 0}};
        for (double[] delta : trace) {
            first.acceptInput(true, true, delta[0], delta[1]);
            second.acceptInput(true, true, delta[0], delta[1]);
            first.step(.05);
            second.step(.05);
            assertEquals(first.dynamics().position(), second.dynamics().position());
            assertEquals(first.dynamics().rotation(), second.dynamics().rotation());
        }
    }

    @Test void swingImpulseTurnsTheBladeSmoothlyAcrossClientTicks() {
        WeaponController controller = new WeaponController();
        controller.acceptInput(true, true, 28, -12);
        controller.step(.05);
        Vec3 previous = controller.dynamics().rotation();
        for (int i = 1; i <= 4; i++) {
            controller.acceptInput(true, true, 0, 0);
            controller.step(.05);
            Vec3 rotation = controller.dynamics().rotation();
            assertTrue(rotation.subtract(previous).length() < .9,
                    "rendered rotation must not jump at the 20 Hz simulation boundary");
            previous = rotation;
        }
        assertTrue(controller.dynamics().rotation().subtract(SwordDynamics.GUARD_ROTATION).length() > .15,
                "a flick must leave the blade visibly swung");
    }
}
