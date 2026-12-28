package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CutRulesTest {
    @Test void speedingUpInsideTheHitboxDoesNotCut() {
        CutGate gate = new CutGate();
        assertFalse(gate.enter(1, .2, 1.5));
        assertFalse(gate.enter(1, 9, 1.5));
        gate.retain(Set.of());
        assertTrue(gate.enter(1, 9, 1.5));
        assertFalse(gate.enter(1, 9, 1.5), "one hit per contact");
    }

    @Test void onlyMotionBeforeContactCounts() {
        ScreenStroke stroke = new ScreenStroke();
        stroke.viewport(400, 300);
        stroke.press(0);
        stroke.move(100, 0, 1);
        assertEquals(0, stroke.speedBefore(.99, 1, 0), 1e-9);
        assertEquals(50 / .08 / 300, stroke.speedBefore(.99, 1, .5), 1e-9);
    }

    @Test void wallStopsThePointAndLetsItSlide() {
        double[] stopped = WallStop.resolve(0, 0, 100, 0, (x, y) -> x > 50);
        assertTrue(stopped[0] <= 50 && stopped[0] > 40);
        double[] slid = WallStop.resolve(0, 0, 100, 40, (x, y) -> x > 50);
        assertTrue(slid[0] <= 50);
        assertEquals(40, slid[1], 1e-6);
        assertEquals(70, WallStop.resolve(60, 0, 100, 0, (x, y) -> x > 50)[0], 1e-9);
    }
}
