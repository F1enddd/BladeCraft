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

    @Test void quickMouseMotionIsDecisiveWithoutTeleportingAndTurnsTheBladeOverSeveralTicks() {
        WeaponController quick = new WeaponController();
        WeaponController gentle = new WeaponController();
        quick.acceptInput(true, true, 35, 0);
        gentle.acceptInput(true, true, 2, 0);
        quick.step(.05);
        gentle.step(.05);
        assertTrue(quick.dynamics().position().subtract(SwordDynamics.GUARD).length()
                > 2 * gentle.dynamics().position().subtract(SwordDynamics.GUARD).length());
        assertTrue(quick.dynamics().position().subtract(SwordDynamics.GUARD).length() < .25,
                "one mouse sample must not teleport the grip across the arm span");

        PlayerSpace frame = new PlayerSpace(Vec3.ZERO, 0, 0, 0, 1.62, 1, false, false, false);
        Vec3 initialAxis = WeaponTransform.from(frame, quick.dynamics().pose(), Vec3.ZERO, 0).axis();
        Vec3 quickAxis = WeaponTransform.from(frame, quick.dynamics().pose(), quick.dynamics().velocity(), 0).axis();
        assertTrue(quickAxis.dot(new Vec3(1, 0, 0)) > initialAxis.dot(new Vec3(1, 0, 0)),
                "the blade turns toward the mouse direction from the first tick");
        assertTrue(quickAxis.dot(new Vec3(1, 0, 0)) < .995,
                "first render step must turn toward the stroke without snapping to it");
        for (int i = 0; i < 2; i++) {
            quick.acceptInput(true, true, 0, 0);
            quick.step(.05);
        }
        quickAxis = WeaponTransform.from(frame, quick.dynamics().pose(), quick.dynamics().velocity(), 0).axis();
        assertTrue(quickAxis.dot(new Vec3(1, 0, 0)) > .6,
                "a sharp flick should carry the blade decisively toward the stroke side");
        assertTrue(quickAxis.y() > .3,
                "the blade keeps its natural elevation instead of lying flat sideways");

        double rollBefore = quick.dynamics().rotation().z();
        quick.acceptInput(true, true, 0, -28);
        quick.step(.05);
        double rollAfter = quick.dynamics().rotation().z();
        // The wrist roll now deliberately tracks the cut plane, but only at a bounded,
        // spring-smoothed pace - it must never snap edge-on on a direction change.
        assertTrue(Math.abs(rollAfter - rollBefore) < .25,
                "the wrist roll must stay spring-smoothed on a direction change");
        assertTrue(rollAfter >= SwordDynamics.angleMin().z() && rollAfter <= SwordDynamics.angleMax().z(),
                "the wrist roll stays inside its limits");
    }

    @Test void aSharpMouseImpulseDoesNotMakeTheSwordOscillateAroundItsTarget() {
        SwordDynamics dynamics = new SwordDynamics();
        dynamics.setControlled(true);
        dynamics.addMouseImpulse(new Vec3(1, 0, 0));
        Vec3 target = new Vec3(.50, SwordDynamics.GUARD.y(), SwordDynamics.GUARD.z());
        int velocityReversals = 0;
        boolean wasMovingRight = true;
        for (int i = 0; i < 240; i++) {
            dynamics.step(target, SwordDynamics.GUARD_ROTATION, 1.0 / 120);
            double vx = dynamics.velocity().x();
            if (wasMovingRight && vx < -.015) {
                velocityReversals++;
                wasMovingRight = false;
            } else if (!wasMovingRight && vx > .015) {
                velocityReversals++;
                wasMovingRight = true;
            }
        }
        assertTrue(velocityReversals <= 1,
                "the damped hand should settle without repeated back-and-forth corrections");
    }

    @Test void fastDiagonalHandMotionLeadsTheBladeWithoutFlatteningIt() {
        PlayerSpace frame = new PlayerSpace(Vec3.ZERO, 0, 0, 0, 1.62, 1, false, false, false);
        var pose = new BladeMode.Pose(SwordDynamics.GUARD, SwordDynamics.GUARD_ROTATION);
        Vec3 still = WeaponTransform.from(frame, pose, Vec3.ZERO, 0).axis();
        Vec3 diagonal = WeaponTransform.from(frame, pose, new Vec3(6, 6, 0), 0).axis();
        assertTrue(diagonal.dot(new Vec3(1, 1, 0).normalized()) > still.dot(new Vec3(1, 1, 0).normalized()),
                diagonal::toString);
        // The lead yaws the blade toward the motion but must never trade away the
        // raised elevation (that is what laid the blade flat on horizontal strokes).
        assertEquals(still.y(), diagonal.y(), 1e-9, diagonal::toString);
    }

    @Test void horizontalVerticalAndDiagonalMouseMovesTurnTowardTheirMatchingStrikeDirection() {
        PlayerSpace frame = new PlayerSpace(Vec3.ZERO, 0, 0, 0, 1.62, 1, false, false, false);
        for (Vec3 pixels : new Vec3[]{new Vec3(24, 0, 0), new Vec3(0, -24, 0),
                new Vec3(24, -24, 0), new Vec3(-24, 0, 0), new Vec3(0, 24, 0)}) {
            WeaponController controller = new WeaponController();
            Vec3 expected = new Vec3(pixels.x(), -pixels.y(), 0).normalized();
            Vec3 baseline = WeaponTransform.from(frame, controller.dynamics().pose(), Vec3.ZERO, 0).axis();
            for (int i = 0; i < 4; i++) {
                controller.acceptInput(true, true, pixels.x(), pixels.y());
                controller.step(.05);
            }
            Vec3 axis = WeaponTransform.from(frame, controller.dynamics().pose(),
                    controller.dynamics().velocity(), 0).axis();
            assertTrue(axis.dot(expected) > baseline.dot(expected), () -> pixels + " did not turn toward " + expected);
            assertTrue(axis.dot(expected) > .5, () -> pixels + " produced only " + axis);
            if (pixels.y() == 0) {
                assertTrue(axis.y() > .3, () -> "a horizontal stroke must never lay the blade flat sideways: " + axis);
                if (pixels.x() > 0) {
                    // A rightward cut from the guard already leads with the edge; the
                    // wrist must hold its pose instead of spinning.
                    assertTrue(Math.abs(controller.dynamics().rotation().z() - SwordDynamics.GUARD_ROTATION.z()) < .2,
                            "a rightward stroke must not spin the edge roll: "
                                    + controller.dynamics().rotation().z());
                } else {
                    // A leftward cut is a backhand: the wrist deliberately rolls toward
                    // the reversed cut plane, but only inside the wrist envelope.
                    double roll = controller.dynamics().rotation().z();
                    assertTrue(roll >= SwordDynamics.angleMin().z() && roll <= SwordDynamics.angleMax().z(),
                            "a leftward stroke must roll the edge inside the wrist limits: " + roll);
                }
            }
        }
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
        assertTrue(d.rotation().x() <= 1.35 && d.rotation().x() >= -2.4);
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
                new Vec3(1, 1, 0), new Vec3(.2, 0, 0), min, max));
    }

    @Test void bladeModeRecordsOrderedSegmentsAndPlaysBackTheDrawnPath() {
        BladeMode mode = new BladeMode();
        mode.begin(new BladeMode.Pose(Vec3.ZERO, Vec3.ZERO));
        mode.record(new BladeMode.Pose(Vec3.ZERO, Vec3.ZERO));
        mode.record(new BladeMode.Pose(new Vec3(.2, 0, 0), Vec3.ZERO));
        mode.record(new BladeMode.Pose(new Vec3(.4, 0, 0), new Vec3(0, .3, 0)));
        assertEquals(2, mode.path().size(), "straight movement stays a single preview segment");
        mode.finish(new BladeMode.Pose(new Vec3(.4, 0, 0), new Vec3(0, .3, 0)));
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());
        assertEquals(3, mode.path().size(), "the live blade is bridged in front of the recording");
        BladeMode.Sample first = mode.next();
        assertEquals(new Vec3(.4, 0, 0), first.pose().position(), "playback starts at the live pose, no teleport");
        BladeMode.Sample last = first;
        for (int i = 0; i < 200 && mode.phase() == BladeMode.Phase.EXECUTING; i++) {
            BladeMode.Sample sample = mode.next();
            if (sample != null) last = sample;
        }
        assertEquals(BladeMode.Phase.RECOVERY, mode.phase());
        assertEquals(new Vec3(.4, 0, 0), last.pose().position(), "playback settles exactly on the drawn endpoint");
    }

    @Test void bladeModeAddsOnlySharpDirectionChangesAsStraightPreviewCorners() {
        BladeMode mode = new BladeMode();
        mode.begin(new BladeMode.Pose(Vec3.ZERO, Vec3.ZERO));
        mode.record(pose(.2, 0));
        mode.record(pose(.4, .02));
        mode.record(pose(.6, .05));
        assertEquals(2, mode.path().size(), "gradual direction changes are simplified");
        mode.record(pose(.6, .4));
        assertEquals(3, mode.path().size(), "a sudden turn creates a corner");
        mode.record(pose(.6, .8));
        assertEquals(3, mode.path().size(), "the new straight run extends to its endpoint");
        mode.record(pose(.25, .8));
        assertEquals(4, mode.path().size(), "a reversal creates the next corner");
        assertEquals(new Vec3(.6, .05, 0), mode.path().get(1).position());
        assertEquals(new Vec3(.6, .8, 0), mode.path().get(2).position());
    }

    @Test void bladeModeRecordsMoreThanEightStrikesForTenSecondsThenStartsPlayback() {
        BladeMode mode = new BladeMode();
        mode.begin(pose(0, 0));
        mode.record(pose(.2, 0));
        for (int i = 0; i < 12; i++) {
            double x = .2 + (i % 2 == 0 ? 0 : .2);
            double y = (i % 2 == 0 ? .2 : .2 * i);
            mode.record(pose(x, y));
            mode.record(pose(x, y + .2));
        }
        assertEquals(BladeMode.Phase.PLANNING, mode.phase(), "path length must not end the ten-second window early");
        assertTrue(mode.path().size() > 8, "the recording window must preserve a long strike sequence");
        for (int i = 0; i < BladeMode.PLANNING_TICKS - 1; i++) mode.tick(pose(.2, 0));
        assertEquals(BladeMode.Phase.PLANNING, mode.phase());
        assertEquals(1, mode.planningTicksRemaining());
        mode.tick(pose(.2, 0));
        assertEquals(BladeMode.Phase.EXECUTING, mode.phase());
        assertEquals(0, mode.planningTicksRemaining());
        assertNotNull(mode.next(), "recording automatically starts ordered playback at ten seconds");
    }

    private static BladeMode.Pose pose(double x, double y) {
        return new BladeMode.Pose(new Vec3(x, y, 0), Vec3.ZERO);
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
