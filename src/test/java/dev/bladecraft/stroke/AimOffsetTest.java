package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AimOffsetTest {
    private static final double[] MIN = {-.3, 0, 2.7}, MAX = {.3, 1.95, 3.3};

    @Test
    void keepsTheHeadThePlayerLooksAt() {
        double[] eye = {0, 1.62, 0};
        double[] offset = LockAim.aimOffset(eye, new double[]{0, 0, 1}, MIN, MAX);
        assertEquals(1.62 - .975, offset[1], 1e-9);
        assertEquals(0, offset[0], 1e-9);
    }

    @Test
    void aLookBesideTheTargetIsPulledIntoItsBox() {
        double[] offset = LockAim.aimOffset(new double[]{0, 1, 0}, new double[]{1, 0, 0}, MIN, MAX);
        assertEquals(.3, offset[0], 1e-9);
    }
}
