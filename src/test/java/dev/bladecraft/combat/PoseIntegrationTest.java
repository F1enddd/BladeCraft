package dev.bladecraft.combat;

import dev.bladecraft.render.PoseMatrices;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PoseIntegrationTest {
    private static final BladeMode.Pose GUARD = new SwordDynamics().pose();
    private static final Vec3 ORIGIN = new Vec3(12, 101, 9.5);

    private static PlayerSpace standing(double yaw) {
        return new PlayerSpace(ORIGIN, Math.toRadians(yaw), 0, Math.toRadians(yaw), 1.62, 1, false, false, false);
    }

    private static void close(Vec3 expected, Vec3 actual) {
        assertTrue(expected.subtract(actual).length() < 1e-6, () -> "expected " + expected + ", got " + actual);
    }

    private static void close(Vec3 expected, Vector3f actual) {
        close(expected, new Vec3(actual.x, actual.y, actual.z));
    }

    @Test void rightIsWestWhenFacingSouthAndEastWhenFacingNorth() {
        Vec3 right = new Vec3(1, 0, 0), forward = new Vec3(0, 0, 1);
        close(new Vec3(-1, 0, 0), standing(0).worldDirection(right));
        close(new Vec3(0, 0, -1), standing(90).worldDirection(right));
        close(new Vec3(1, 0, 0), standing(180).worldDirection(right));
        close(new Vec3(0, 0, 1), standing(-90).worldDirection(right));
        close(new Vec3(-1, 0, 0), standing(90).worldDirection(forward));
        for (int angle : new int[]{0, 90, 180, -90, 37}) {
            PlayerSpace frame = standing(angle);
            close(right, frame.local(frame.world(right)));
            close(forward, frame.localDirection(frame.worldDirection(forward)));
            Vec3 handle = HandPose.solve(frame, GUARD, Vec3.ZERO, 0).weapon().handle();
            assertTrue(frame.camera(handle).x() > 0, "guard stays on the dominant side");
            assertTrue(frame.camera(handle).z() < 0);
            assertTrue(frame.model(handle).x() < 0, "Minecraft right arm is negative model X");
        }
    }

    @Test void activeGripAndTipAgreeWithBothRenderingPathsAndCollision() {
        for (boolean slim : new boolean[]{true, false}) {
            for (boolean left : new boolean[]{true, false}) {
                for (boolean crouch : new boolean[]{true, false}) {
                    for (int pitch : new int[]{-60, -20, 0, 25, 65}) {
                        PlayerSpace frame = new PlayerSpace(ORIGIN, 1.2, Math.toRadians(pitch), .63,
                                crouch ? 1.27 : 1.62, 1, crouch, slim, left);
                        checkPose(frame, GUARD, 0);
                        checkPose(frame, GUARD, 1);
                        checkPose(frame, new BladeMode.Pose(new Vec3(-.5, .15, .55), new Vec3(-.6, -.9, .7)), 1);
                    }
                }
            }
        }
    }

    private static void checkPose(PlayerSpace frame, BladeMode.Pose pose, double support) {
        HandPose result = HandPose.solve(frame, pose, new Vec3(.25, .6, 0), support);
        WeaponTransform weapon = result.weapon();
        assertEquals(1, weapon.axis().length(), 1e-9);
        assertEquals(0, weapon.axis().dot(weapon.across()), 1e-9);
        close(weapon.handle(), result.main().joints().wrist());
        if (support == 1) close(weapon.secondGrip(), result.other().joints().wrist());
        else assertTrue(weapon.secondGrip().subtract(result.other().joints().wrist()).length() > .1);
        for (HandPose.Arm arm : new HandPose.Arm[]{result.main(), result.other()}) {
            assertTrue(arm.joints().reachable());
            assertEquals(HandPose.BONE, arm.joints().elbow().subtract(arm.shoulder()).length(), 1e-8);
            assertEquals(HandPose.BONE, arm.joints().elbow().subtract(arm.joints().wrist()).length(), 1e-8);
            var bones = PoseMatrices.bones(PoseMatrices.vector(frame.model(arm.shoulder())),
                    PoseMatrices.vector(frame.model(arm.joints().elbow())), PoseMatrices.vector(frame.model(arm.joints().wrist())));
            Vector3f upper = bones.upper();
            Vector3f lower = bones.forearm();
            // Same quaternion path as ModelPart.translateAndRotate, including its float precision.
            var rig = new Matrix4f().translation(bones.origin()).rotate(new Quaternionf().rotationZYX(upper.z, upper.y, upper.x))
                    .translate(0, bones.upperLength(), 0).rotate(new Quaternionf().rotationZYX(lower.z, lower.y, lower.x));
            close(frame.model(arm.joints().wrist()), rig.transformPosition(new Vector3f(0, bones.forearmLength(), 0)));
        }
        Matrix4f item = PoseMatrices.weapon(frame, weapon);
        close(frame.model(weapon.handle()), PoseMatrices.grip(item));
        close(frame.model(weapon.secondGrip()), PoseMatrices.pixel(item, 1.25));
        close(frame.model(weapon.tip()), PoseMatrices.pixel(item, 15.5));
        Matrix4f camera = PoseMatrices.modelToCamera(frame).mul(item);
        close(frame.camera(weapon.handle()), PoseMatrices.grip(camera));
        close(frame.camera(weapon.secondGrip()), PoseMatrices.pixel(camera, 1.25));
        close(frame.camera(weapon.tip()), PoseMatrices.pixel(camera, 15.5));
        close(weapon.tip(), frame.local(frame.world(weapon.tip())));
        assertEquals(WeaponTransform.LENGTH, weapon.handle().subtract(weapon.tip()).length(), 1e-8);
    }

    @Test void largeGesturesDoNotPullTheForearmOrReverseTheBladeThroughTheFace() {
        for (int pitch : new int[]{-15, 0, 30, 55}) {
            for (int turn : new int[]{-45, 0, 45}) {
                var frame = new PlayerSpace(ORIGIN, 0, Math.toRadians(pitch), Math.toRadians(turn),
                        1.62, 1, false, false, false);
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
                    var target = new BladeMode.Pose(new Vec3(.35 + x, -.25 + y, .55),
                            new Vec3(1.35 * y, 1.55 * x, x));
                    for (int support : new int[]{0, 1}) {
                        var pose = HandPose.solve(frame, target, Vec3.ZERO, support);
                        var wrist = frame.camera(pose.weapon().handle());
                        assertTrue(wrist.z() <= -5 * PlayerSpace.PIXEL, wrist::toString);
                        assertTrue(frame.camera(pose.weapon().tip()).z() < wrist.z());
                        close(pose.weapon().handle(), pose.main().joints().wrist());
                        if (support == 1) close(pose.weapon().secondGrip(), pose.other().joints().wrist());
                    }
                }
            }
        }
    }

    @Test void movingThePlayerMovesWorldContactWithoutChangingTheHandPose() {
        PlayerSpace before = standing(90);
        Vec3 offset = new Vec3(4, 1, -3);
        PlayerSpace after = new PlayerSpace(ORIGIN.add(offset), before.yaw(), before.pitch(), before.bodyYaw(),
                1.62, 1, false, false, false);
        var first = HandPose.solve(before, GUARD, Vec3.ZERO, 1).weapon();
        var second = HandPose.solve(after, GUARD, Vec3.ZERO, 1).weapon();
        close(before.world(first.tip()).add(offset), after.world(second.tip()));
        close(before.camera(first.tip()), after.camera(second.tip()));
    }

    @Test void supportHandClosesOnTheMovingHandleGradually() {
        PlayerSpace frame = standing(0);
        Vec3 wrist = HandPose.solve(frame, GUARD, Vec3.ZERO, 0).other().joints().wrist();
        for (int i = 1; i <= 50; i++) {
            var pose = HandPose.solve(frame, GUARD, Vec3.ZERO, i / 50.0);
            Vec3 next = pose.other().joints().wrist();
            assertTrue(wrist.subtract(next).length() < .04);
            close(pose.main().joints().wrist(), pose.weapon().handle());
            wrist = next;
        }
        close(HandPose.solve(frame, GUARD, Vec3.ZERO, 1).weapon().secondGrip(), wrist);
    }

    @Test void releaseBlendInterpolatesTheHandleInsteadOfOrbitingTheCamera() {
        var vanilla = new Matrix4f().translate(.5f, -.3f, -.7f).rotateY(-1.5f).scale(.68f);
        var controlled = PoseMatrices.weapon(standing(0), HandPose.solve(standing(0), GUARD, Vec3.ZERO, 0).weapon());
        assertSame(vanilla, PoseMatrices.blend(vanilla, controlled, 0));
        assertSame(controlled, PoseMatrices.blend(vanilla, controlled, 1));
        Vector3f middle = PoseMatrices.grip(vanilla).lerp(PoseMatrices.grip(controlled), .5f);
        assertTrue(middle.distance(PoseMatrices.grip(PoseMatrices.blend(vanilla, controlled, .5f))) < 1e-6);
    }
}
