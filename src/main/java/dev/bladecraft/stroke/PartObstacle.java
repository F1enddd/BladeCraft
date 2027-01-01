package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;

import java.util.function.Supplier;

/** One posed model part as something solid: its cuboids, minus what has already been cut out. */
record PartObstacle(int owner, AnatomyGeometry.Part part, Supplier<BodyDamage> existing,
                    Supplier<BodyDamage> create) implements BladeCollision.Obstacle {
    PartObstacle(int owner, AnatomyGeometry.Part part, BodyDamage damage) {
        this(owner, part, () -> damage, () -> damage);
    }

    @Override
    public boolean within(Vec3d grip, Vec3d tip, double skin) {
        var frame = part.frame();
        Vec3d a = frame.toLocal(grip), b = frame.toLocal(tip);
        for (Bounds3d solid : part.solids()) if (meet(solid, a, b, skin, null) >= 0) return true;
        return false;
    }

    @Override
    public Vec3d probe(Vec3d grip, Vec3d tip, Vec3d fromGrip, Vec3d fromTip, double skin) {
        var frame = part.frame();
        Vec3d a = frame.toLocal(grip), b = frame.toLocal(tip);
        for (Bounds3d solid : part.solids()) {
            double s = meet(solid, a, b, skin, existing.get());
            if (s < 0) continue;
            Vec3d outside = frame.toLocal(fromGrip.add(fromTip.subtract(fromGrip).scale(s)));
            Vec3d local = faceNormal(solid, outside);
            Vec3d world = frame.toWorld(local).subtract(frame.toWorld(new Vec3d(0, 0, 0)));
            return world.normalized();
        }
        return null;
    }

    /** Where along a-b (0..1) the segment first meets material of this cuboid, or -1. */
    private double meet(Bounds3d solid, Vec3d a, Vec3d b, double skin, BodyDamage damage) {
        double[] o = {a.x(), a.y(), a.z()};
        double[] d = {b.x() - a.x(), b.y() - a.y(), b.z() - a.z()};
        double[] lo = {solid.min().x(), solid.min().y(), solid.min().z()};
        double[] hi = {solid.max().x(), solid.max().y(), solid.max().z()};
        double near = 0, far = 1;
        for (int axis = 0; axis < 3; axis++) {
            // A flat cube (wing, web) keeps the thickness of one voxel.
            double half = Math.max((hi[axis] - lo[axis]) / 2, PartVoxels.SIZE / 2) + skin;
            double middle = (hi[axis] + lo[axis]) / 2;
            double low = middle - half, high = middle + half;
            if (Math.abs(d[axis]) < 1.0e-12) {
                if (o[axis] < low || o[axis] > high) return -1;
                continue;
            }
            double first = (low - o[axis]) / d[axis], second = (high - o[axis]) / d[axis];
            near = Math.max(near, Math.min(first, second));
            far = Math.min(far, Math.max(first, second));
            if (near > far) return -1;
        }
        if (damage == null || damage.voxels(part.key()).isEmpty()) return near;
        // Cavities are open: walk the clipped piece and look for a voxel that is still there.
        double length = b.subtract(a).length();
        int samples = Math.max(1, (int) Math.ceil((far - near) * length / (PartVoxels.SIZE / 2)));
        for (int i = 0; i <= samples; i++) {
            double s = near + (far - near) * i / samples;
            long voxel = PartVoxels.key(cell(a.x() + d[0] * s, lo[0], hi[0]),
                    cell(a.y() + d[1] * s, lo[1], hi[1]), cell(a.z() + d[2] * s, lo[2], hi[2]));
            if (damage.intact(part.key(), voxel, BodyDamage.NEW_CONTACT)) return s;
        }
        return -1;
    }

    private static int cell(double value, double min, double max) {
        return Math.clamp((int) Math.floor(value / PartVoxels.SIZE),
                PartVoxels.first(min), PartVoxels.last(min, max));
    }

    /** Outward normal of the face the point is farthest outside of (nearest to, when inside). */
    private static Vec3d faceNormal(Bounds3d solid, Vec3d p) {
        double[] out = {solid.min().x() - p.x(), p.x() - solid.max().x(), solid.min().y() - p.y(),
                p.y() - solid.max().y(), solid.min().z() - p.z(), p.z() - solid.max().z()};
        int best = 0;
        for (int i = 1; i < 6; i++) if (out[i] > out[best]) best = i;
        double sign = best % 2 == 0 ? -1 : 1;
        return new Vec3d(best / 2 == 0 ? sign : 0, best / 2 == 1 ? sign : 0, best / 2 == 2 ? sign : 0);
    }
}
