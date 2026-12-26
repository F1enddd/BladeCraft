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

    @Test void softJointLimitsKeepTheHandleInsideAReachableRange() {
        SwordDynamics d = new SwordDynamics();
        d.setControlled(true);
        for (int i = 0; i < 240; i++) d.step(new Vec3(20, 20, -20), new Vec3(100, -100, 100), 1.0 / 120);
        assertTrue(d.position().x() <= .94 && d.position().x() >= -.88);
        assertTrue(d.position().y() <= .68 && d.position().y() >= -.82);
        assertTrue(d.position().z() <= 1.36 && d.position().z() >= .08);
        assertTrue(d.rotation().x() <= 1.35 && d.rotation().x() >= -1.35);
        assertTrue(d.rotation().y() <= 1.55 && d.rotation().y() >= -1.55);
    }

    @Test void twoLinkArmSolverPreservesSegmentLengths() {
        Vec3 shoulder = new Vec3(.25, 1.25, 0);
        ArmKinematics.Pose pose = ArmKinematics.solve(shoulder, new Vec3(.35, .85, .55), .35, .35, 1);
        assertTrue(pose.reachable());
        assertEquals(.35, pose.elbow().subtract(shoulder).length(), 1e-8);
        assertEquals(.35, pose.wrist().subtract(pose.elbow()).length(), 1e-8);
    }

    @Test void sweptTipMustIntersectActualCandidateBox() {
        assertTrue(SegmentAabb.intersects(new Vec3(-2, 0, 0), new Vec3(2, 0, 0),
                new Vec3(-.2, -.2, -.2), new Vec3(.2, .2, .2)));
        assertFalse(SegmentAabb.intersects(new Vec3(-2, 1, 0), new Vec3(2, 1, 0),
                new Vec3(-.2, -.2, -.2), new Vec3(.2, .2, .2)));
    }

    @Test void sweptBladeChecksTheWholeRotatingSegment() {
        Vec3 min = new Vec3(.48, -.04, -.04), max = new Vec3(.52, .04, .04);
        assertTrue(SweptBlade.intersects(new Vec3(-1, 0, 0), new Vec3(-.2, 0, 0),
                new Vec3(1, 0, 0), new Vec3(.2, 0, 0), min, max));
        assertFalse(SweptBlade.intersects(new Vec3(-1, 1, 0), new Vec3(-.2, 1, 0),
                new Vec3(1, 1, 0), new Vec3(.2, 1, 0), min, max));
    }

    @Test void bladeModeRecordsOrderedSegmentsAndPlaysBackQuickly() {
        BladeMode mode = new BladeMode();
        mode.begin();
        mode.record(new BladeMode.Pose(Vec3.ZERO, Vec3.ZERO));
        mode.record(new BladeMode.Pose(new Vec3(.2, 0, 0), Vec3.ZERO));
        mode.record(new BladeMode.Pose(new Vec3(.4, 0, 0), new Vec3(0, .3, 0)));
        mode.finish();
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());
        assertEquals(new Vec3(.0, 0, 0), mode.next().position());
        mode.next();
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());
        mode.next();
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
    }

    @Test void bladeModeRecordsWristRotationChangesAsSegments() {
        BladeMode mode = new BladeMode();
        mode.begin();
        mode.record(new BladeMode.Pose(Vec3.ZERO, Vec3.ZERO));
        mode.record(new BladeMode.Pose(Vec3.ZERO, new Vec3(.2, 0, 0)));
        assertEquals(2, mode.path().size());
    }

    @Test void bladeModeSeverityIsAnEstimateWithThreeLevels() {
        assertNotEquals(BladeMode.severityColor(.1), BladeMode.severityColor(1.5));
        assertNotEquals(BladeMode.severityColor(1.5), BladeMode.severityColor(3.5));
    }

    @Test void strikeAssessmentUsesSpeedAngleAndWeaponFactor() {
        double acrossBlade = CombatEngine.angleFactor(new Vec3(1, 0, 0), new Vec3(0, 0, 1));
        double alongBlade = CombatEngine.angleFactor(new Vec3(0, 0, 1), new Vec3(0, 0, 1));
        assertTrue(acrossBlade > alongBlade);
        double weak = CombatEngine.score(.8, alongBlade, 1, 1);
        double strong = CombatEngine.score(2.4, acrossBlade, 5, 1.4);
        assertTrue(strong > weak);
        assertEquals(CombatEngine.Severity.CRITICAL, CombatEngine.severityFor(strong));
        assertEquals(0, CombatEngine.score(Double.NaN, 1, 1, 1));
    }

    @Test void vanillaDamageEnchantEstimatesRespectTargetType() {
        assertEquals(2.0, CombatEngine.vanillaDamageBonus(3, 0, 0, CombatEngine.TargetAffinity.GENERAL));
        assertEquals(7.5, CombatEngine.vanillaDamageBonus(0, 3, 3, CombatEngine.TargetAffinity.UNDEAD));
        assertEquals(7.5, CombatEngine.vanillaDamageBonus(0, 3, 3, CombatEngine.TargetAffinity.ARTHROPOD));
    }
}
