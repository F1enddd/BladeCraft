package dev.bladecraft.anatomy;

import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/**
 * Where one model part is in one posed snapshot: the map between the part's own coordinates
 * (blocks, as in its {@code ModelPart} cubes) and the world. Damage is stored in the part's
 * coordinates, so it stays on the limb while the mob walks, turns or raises an arm.
 */
public final class PartFrame {
    private final Matrix4d toWorld, toLocal;

    private PartFrame(Matrix4d toWorld) {
        this.toWorld = toWorld;
        this.toLocal = new Matrix4d(toWorld).invertAffine();
    }

    /** @return null for a flattened pose, which has no inverse and nothing to touch */
    public static PartFrame of(Matrix4f modelToCamera, Vec3d camera) {
        Matrix4d matrix = new Matrix4d().translation(camera.x(), camera.y(), camera.z())
                .mul(new Matrix4d(modelToCamera));
        double determinant = matrix.determinant3x3();
        return Double.isFinite(determinant) && Math.abs(determinant) > 1.0e-9 ? new PartFrame(matrix) : null;
    }

    public Vec3d toLocal(Vec3d world) { return apply(toLocal, world); }

    public Vec3d toWorld(Vec3d local) { return apply(toWorld, local); }

    private static Vec3d apply(Matrix4d matrix, Vec3d v) {
        Vector3d p = matrix.transformPosition(new Vector3d(v.x(), v.y(), v.z()));
        return new Vec3d(p.x, p.y, p.z);
    }
}
