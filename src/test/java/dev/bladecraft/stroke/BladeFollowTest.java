package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BladeFollowTest {
    @Test void screenRightMapsToViewRight() {
        double[] direction = BladeFollow.viewDirection(1, 0);
        assertEquals(1, direction[0], 1e-9);
        assertEquals(0, direction[1], 1e-9);
        assertEquals(0, direction[2], 1e-9);
    }

    @Test void screenDownMapsToViewDown() {
        double[] direction = BladeFollow.viewDirection(0, 1);
        assertEquals(-1, direction[1], 1e-9);
    }

    @Test void screenUpMapsToViewUp() {
        double[] direction = BladeFollow.viewDirection(ScreenStroke.DEFAULT_AIM_X, ScreenStroke.DEFAULT_AIM_Y);
        assertEquals(1, direction[1], 1e-9);
        assertEquals(0, direction[0], 1e-9);
    }

    @Test void diagonalAimNormalizesToUnitDirection() {
        double[] direction = BladeFollow.viewDirection(3, -3);
        double length = Math.hypot(direction[0], Math.hypot(direction[1], direction[2]));
        assertEquals(1, length, 1e-9);
        // Screen up-right maps to view up-right: both components positive and equal.
        assertEquals(direction[0], direction[1], 1e-9);
        assertTrue(direction[0] > 0);
        assertEquals(0, direction[2], 1e-9);
    }

    @Test void negligibleAimFallsBackToStraightUp() {
        double[] direction = BladeFollow.viewDirection(0, 0);
        assertEquals(0, direction[0], 1e-9);
        assertEquals(1, direction[1], 1e-9);
    }

    @Test void theDirectionStaysParallelToTheScreenPlane() {
        for (double[] aim : new double[][]{{1, 0}, {0, 1}, {-3, 7}, {5, 5}, {0, 0}}) {
            assertEquals(0, BladeFollow.viewDirection(aim[0], aim[1])[2], 1e-9);
        }
    }
}
