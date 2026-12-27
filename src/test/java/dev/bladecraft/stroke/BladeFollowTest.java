package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BladeFollowTest {
    private static final double[] EYE = {0, 0, 0};
    private static final double[] GRIP = {BladeFollow.REST_X, BladeFollow.REST_Y, BladeFollow.REST_Z};
    private static final double LENGTH = .769;

    private static double[] tip(BladeFollow.Pose p) {
        return new double[]{p.grip()[0] + p.direction()[0] * LENGTH,
                p.grip()[1] + p.direction()[1] * LENGTH, p.grip()[2] + p.direction()[2] * LENGTH};
    }

    /** Sine of the angle between the tip and the cursor ray, as seen from the camera. */
    private static double miss(double[] ray, double[] tip) {
        double x = ray[1] * tip[2] - ray[2] * tip[1], y = ray[2] * tip[0] - ray[0] * tip[2],
                z = ray[0] * tip[1] - ray[1] * tip[0];
        return Math.sqrt(x * x + y * y + z * z) / Math.hypot(ray[0], Math.hypot(ray[1], ray[2]))
                / Math.hypot(tip[0], Math.hypot(tip[1], tip[2]));
    }

    @Test void tipCoversTheCursorAcrossTheWholeScreen() {
        for (double x = -1.24; x <= 1.24; x += .08) {
            for (double y = -.7; y <= .7; y += .07) {
                double[] ray = {x, y, -1};
                assertEquals(0, miss(ray, tip(BladeFollow.solve(EYE, ray, GRIP, LENGTH))), 1e-6);
            }
        }
    }

    @Test void handNeverLeavesItsReach() {
        for (double x = -3; x <= 3; x += .25) {
            double[] grip = BladeFollow.solve(EYE, new double[]{x, .7, -1}, GRIP, LENGTH).grip();
            double shift = Math.hypot(grip[0] - GRIP[0], Math.hypot(grip[1] - GRIP[1], grip[2] - GRIP[2]));
            assertTrue(shift <= BladeFollow.MAX_REACH + 1e-9);
        }
    }

    @Test void poseChangesSmoothlyWithTheCursor() {
        double[] previous = null;
        for (double x = -2; x <= 2; x += .002) {
            double[] now = tip(BladeFollow.solve(EYE, new double[]{x, .2, -1}, GRIP, LENGTH));
            if (previous != null) {
                assertTrue(Math.hypot(now[0] - previous[0], Math.hypot(now[1] - previous[1], now[2] - previous[2])) < .06);
            }
            previous = now;
        }
    }

    @Test void edgeLeadsTheMotion() {
        double[] axis = {0, 1, 0};
        double[] normal = BladeFollow.bladeNormal(axis, new double[]{1, 0, 0}, new double[]{0, 0, 1}, Math.PI);
        assertEquals(1, Math.abs(normal[2]), 1e-9);
        double[] depth = BladeFollow.bladeNormal(axis, new double[]{0, 0, -1}, new double[]{0, 0, 1}, Math.PI);
        assertEquals(1, Math.abs(depth[0]), 1e-9);
    }

    /** Cuts across the middle of the screen in all eight directions, in both stances. */
    @Test void everyCutKeepsTheTipOnTheLineAndLeadsWithTheEdge() {
        double[][] stances = {GRIP, {0, BladeFollow.CENTER_Y, BladeFollow.REST_Z}};
        for (double[] rest : stances) {
            boolean twoHanded = rest[0] == 0;
            for (int angle = 0; angle < 360; angle += 45) {
                double dx = Math.cos(Math.toRadians(angle)), dy = Math.sin(Math.toRadians(angle));
                double[] normal = {0, 0, 1};
                double alignment = 0;
                int frames = 0;
                for (double s = -.45; s <= .45; s += .03) {
                    double[] ray = {dx * s, dy * s, -1};
                    BladeFollow.Pose now = BladeFollow.solve(EYE, ray, rest, LENGTH);
                    BladeFollow.Pose before = BladeFollow.solve(EYE,
                            new double[]{dx * (s - .06), dy * (s - .06), -1}, rest, LENGTH);
                    double[] axis = now.direction(), a = tip(now), b = tip(before);
                    double[] motion = {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
                    normal = BladeFollow.bladeNormal(axis, motion, normal, Math.PI);
                    double[] shown = twoHanded
                            ? BladeFollow.showFlat(axis, normal, new double[]{-a[0], -a[1], -a[2]}, 1) : normal;
                    assertEquals(0, miss(ray, a), 1e-6);
                    // The edge lies in the blade plane, across the axis.
                    double[] edge = {shown[1] * axis[2] - shown[2] * axis[1], shown[2] * axis[0] - shown[0] * axis[2],
                            shown[0] * axis[1] - shown[1] * axis[0]};
                    double along = motion[0] * axis[0] + motion[1] * axis[1] + motion[2] * axis[2];
                    double x = motion[0] - axis[0] * along, y = motion[1] - axis[1] * along,
                            z = motion[2] - axis[2] * along;
                    alignment += Math.abs(edge[0] * x + edge[1] * y + edge[2] * z) / Math.sqrt(x * x + y * y + z * z);
                    frames++;
                }
                System.out.printf("%s %3d deg: edge alignment %.3f%n",
                        twoHanded ? "two hands" : "one hand ", angle, alignment / frames);
                assertTrue(alignment / frames > .9);
            }
        }
    }

    @Test void onlyAFastMovementCountsAsSpeed() {
        ScreenStroke slow = new ScreenStroke(), fast = new ScreenStroke();
        for (ScreenStroke stroke : new ScreenStroke[]{slow, fast}) {
            stroke.viewport(800, 400);
            stroke.press(0);
        }
        for (int i = 1; i <= 30; i++) {
            slow.move(2, 0, i * .016);
            fast.move(12, 0, i * .016);
        }
        assertTrue(slow.speed(.48) < 1.5);
        assertTrue(fast.speed(.48) > 1.5);
        assertEquals(0, fast.speed(1), 1e-9);
    }

    @Test void turnIsLimitedEvenForAReversal() {
        double[] result = BladeFollow.rotateTowards(new double[]{1, 0, 0}, new double[]{-1, 0, 0}, .5);
        assertEquals(Math.cos(.5), result[0], 1e-9);
    }
}
