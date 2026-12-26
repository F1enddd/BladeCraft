package dev.bladecraft.render;

import dev.bladecraft.combat.PlayerSpace;
import dev.bladecraft.combat.Vec3;
import dev.bladecraft.combat.WeaponTransform;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** All rendering adapters use the same local-to-model matrix and the same diagonal pivot. */
public final class PoseMatrices {
    private PoseMatrices() {}

    public static Vector3f vector(Vec3 v) {
        return new Vector3f((float) v.x(), (float) v.y(), (float) v.z());
    }

    public record Bones(Vector3f origin, Vector3f upper, float upperLength,
                        Vector3f forearm, float forearmLength) {}

    /** Child rotation is relative to the parent quaternion, not an Euler-angle difference. */
    public static Bones bones(Vector3f shoulder, Vector3f elbow, Vector3f wrist) {
        Vector3f upper = elbow.sub(shoulder, new Vector3f());
        Vector3f forearm = wrist.sub(elbow, new Vector3f());
        // The elbow usually points forward (-Z). A yaw followed by flexion keeps
        // the skin upright as the upper arm passes through horizontal.
        Vector3f parent = new Vector3f((float) -Math.atan2(Math.hypot(upper.x, upper.z), upper.y),
                (float) Math.atan2(-upper.x, -upper.z), 0);
        var inverse = new org.joml.Quaterniond().rotationZYX(parent.z, parent.y, parent.x).conjugate();
        var local = inverse.transform(new org.joml.Vector3d(forearm));
        var child = new Vector3f((float) local.x, (float) local.y, (float) local.z);
        return new Bones(shoulder, parent, upper.length(), along(child), forearm.length());
    }

    private static Vector3f along(Vector3f direction) {
        // Solve Rz * Rx * (0, 1, 0) directly. rotationTo rounds near-antiparallel vectors
        // to an exact flip, which displaces the palm when the elbow folds back.
        return new Vector3f((float) Math.atan2(direction.z, Math.hypot(direction.x, direction.y)),
                0, (float) Math.atan2(-direction.x, direction.y));
    }

    /** Inverse of the player's eye frame composed with the actual PlayerRenderer root. */
    public static Matrix4f modelToCamera(PlayerSpace frame) {
        float s = (float) PlayerSpace.MODEL_SCALE;
        return new Matrix4f().scale((float) frame.scale()).rotateX((float) frame.pitch())
                .translate(0, (float) -frame.eyeAboveShoulders(), 0)
                .rotateY((float) (frame.yaw() - frame.bodyYaw()))
                .scale(-s, -s, s).translate(0, (float) -frame.pivotY(), 0);
    }

    /** Maps the centred baked model into the same PlayerModel frame as the arm bones. */
    public static Matrix4f weapon(PlayerSpace space, WeaponTransform weapon) {
        Vector3f x = vector(space.modelDirection(weapon.across()));
        Vector3f y = vector(space.modelDirection(weapon.axis()));
        Vector3f z = x.cross(y, new Vector3f());
        Quaternionf rotation = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z))
                .rotateZ((float) (Math.PI / 4));
        return aroundGrip(vector(space.model(weapon.handle())), rotation, (float) WeaponTransform.MODEL_SIZE);
    }

    public static Matrix4f blend(Matrix4f vanilla, Matrix4f controlled, float weight) {
        if (weight <= 0) return vanilla;
        if (weight >= 1) return controlled;
        var grip = grip(vanilla).lerp(grip(controlled), weight);
        var orientation = vanilla.getUnnormalizedRotation(new Quaternionf())
                .slerp(controlled.getUnnormalizedRotation(new Quaternionf()), weight);
        var size = vanilla.getScale(new Vector3f()).lerp(controlled.getScale(new Vector3f()), weight);
        float centre = (float) -WeaponTransform.PIVOT;
        return new Matrix4f().translation(grip).rotate(orientation).scale(size).translate(centre, centre, 0);
    }

    private static Matrix4f aroundGrip(Vector3f grip, Quaternionf rotation, float size) {
        float centre = (float) -WeaponTransform.PIVOT;
        return new Matrix4f().translation(grip).rotate(rotation).scale(size).translate(centre, centre, 0);
    }

    public static Vector3f grip(Matrix4f item) { return pixel(item, WeaponTransform.GRIP_PIXEL); }
    public static Vector3f pixel(Matrix4f item, double pixel) {
        float p = (float) (pixel / 16 - .5);
        return item.transformPosition(new Vector3f(p, p, 0));
    }
}
