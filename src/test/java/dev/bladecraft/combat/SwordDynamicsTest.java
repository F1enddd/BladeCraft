package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SwordDynamicsTest {
    @Test void releasedSwordReturnsToGuardWithoutTeleporting() {
        SwordDynamics d = new SwordDynamics();
        d.setControlled(true);
        d.step(new Vec3(1, .2, .5), new Vec3(.8, .1, 0), .25);
        Vec3 before = d.position();
        d.setControlled(false);
        d.step(Vec3.ZERO, Vec3.ZERO, 1.0 / 120);
        assertTrue(d.position().subtract(before).length() < .2);
        for (int i = 0; i < 600; i++) d.step(Vec3.ZERO, Vec3.ZERO, 1.0 / 120);
        assertTrue(d.position().subtract(new Vec3(.35, -.25, .55)).length() < .03);
    }

    @Test void twoHandedGripMovesSlowerAndMaintainsReach() {
        SwordDynamics one = new SwordDynamics(), two = new SwordDynamics();
        one.setControlled(true); two.setControlled(true); two.setGrip(Grip.TWO_HANDED);
        for (int i = 0; i < 3; i++) {
            Vec3 target = new Vec3(1.3, .4, .2);
            one.step(target, Vec3.ZERO, 1.0 / 120);
            two.step(target, Vec3.ZERO, 1.0 / 120);
        }
        assertTrue(two.position().length() <= 1.55);
        assertTrue(two.position().subtract(new Vec3(.35, -.25, .55)).length() < one.position().subtract(new Vec3(.35, -.25, .55)).length());
    }

    @Test void wallResponseRemovesInwardVelocity() {
        SwordDynamics d = new SwordDynamics();
        d.setControlled(true);
        for (int i = 0; i < 30; i++) d.step(new Vec3(1, 0, 0), Vec3.ZERO, 1.0 / 120);
        d.collide(new Vec3(-1, 0, 0), .1);
        assertTrue(d.velocity().x() <= 0);
        assertTrue(d.velocity().length() > 0);
    }

    @Test void invalidTimeDoesNotChangeState() {
        SwordDynamics d = new SwordDynamics();
        Vec3 before = d.position();
        d.step(Vec3.ZERO, Vec3.ZERO, Double.NaN);
        assertEquals(before, d.position());
    }
}
