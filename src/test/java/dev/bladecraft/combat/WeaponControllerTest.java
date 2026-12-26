package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeaponControllerTest {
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

    @Test void renderedStrokeDirectionInterpolatesBetweenClientTicks() {
        WeaponController controller = new WeaponController();
        controller.acceptInput(true, true, 28, -12);
        controller.step(.05);

        Vec3 previous = controller.renderStrokeDirection(0);
        for (int i = 1; i <= 4; i++) {
            Vec3 rendered = controller.renderStrokeDirection(i / 4.0);
            assertTrue(rendered.subtract(previous).length() < .1,
                    "rendered stroke direction must not jump at the 20 Hz simulation boundary");
            previous = rendered;
        }
        assertEquals(controller.strokeDirection(), controller.renderStrokeDirection(1));
    }
}
