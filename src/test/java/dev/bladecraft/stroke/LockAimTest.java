package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LockAimTest {
    @Test void turnsTheShortWayAndArrives() {
        // Target straight along -z is yaw 180; from -170 the short way is 10 degrees back.
        assertEquals(-10, LockAim.step(-170, 0, 0, 0, -1, 100)[0], 1e-6);
        assertEquals(-45, LockAim.step(0, 0, 0, 1, 1, 100)[1] , 1e-6);
    }

    @Test void movesPartWayInOneFrame() {
        double yaw = LockAim.step(0, 0, -1, 0, 0, 1.0 / 60)[0];
        assertTrue(yaw > 0 && yaw < 90);
    }
}
