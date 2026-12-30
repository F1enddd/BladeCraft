package dev.bladecraft.anatomy;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The voxel lattice of one model part, in part coordinates. The solid of a part is the union of
 * its cuboids, so nothing has to be filled in advance: voxels exist only where the blade has been.
 */
public final class PartVoxels {
    /** Half a texture pixel. */
    public static final double SIZE = 1.0 / 32;
    /** A cube face lying on a lattice plane must not claim the voxel on the far side of it. */
    private static final double SNAP = 1.0e-4;
    private static final int BITS = 21, MASK = (1 << BITS) - 1, BIAS = 1 << (BITS - 1);

    private PartVoxels() {}

    public static long key(int x, int y, int z) {
        return (long) (x + BIAS & MASK) << 2 * BITS | (long) (y + BIAS & MASK) << BITS | (z + BIAS & MASK);
    }

    public static int x(long key) { return (int) (key >>> 2 * BITS & MASK) - BIAS; }
    public static int y(long key) { return (int) (key >>> BITS & MASK) - BIAS; }
    public static int z(long key) { return (int) (key & MASK) - BIAS; }

    public static Vec3d center(long key) {
        return new Vec3d((x(key) + .5) * SIZE, (y(key) + .5) * SIZE, (z(key) + .5) * SIZE);
    }

    /** First and last lattice index of a span; a flat cube (wing, web) still gets one layer. */
    public static int first(double min) { return (int) Math.floor(min / SIZE + SNAP); }
    public static int last(double min, double max) { return Math.max(first(min), (int) Math.ceil(max / SIZE - SNAP) - 1); }

    /**
     * The voxels of the part that the blade passed through while moving from the segment
     * {@code gripA-tipA} to {@code gripB-tipB}, all four given in world coordinates. The swept
     * surface is two triangles; a blade that did not move degenerates to its own segment.
     */
    public static Set<Long> swept(AnatomyGeometry.Part part, Vec3d gripA, Vec3d tipA, Vec3d gripB, Vec3d tipB) {
        Set<Long> found = new LinkedHashSet<>();
        PartFrame frame = part.frame();
        if (frame == null || part.solids().isEmpty()) return found;
        Vec3d a = frame.toLocal(gripA), b = frame.toLocal(tipA), c = frame.toLocal(tipB), d = frame.toLocal(gripB);
        for (Bounds3d solid : part.solids()) {
            triangle(solid, a, b, c, found);
            triangle(solid, a, c, d, found);
        }
        return found;
    }

    private static void triangle(Bounds3d solid, Vec3d a, Vec3d b, Vec3d c, Set<Long> out) {
        Vec3d min = Vec3d.min(a, Vec3d.min(b, c)), max = Vec3d.max(a, Vec3d.max(b, c));
        int x0 = Math.max(first(solid.min().x()), (int) Math.floor(min.x() / SIZE));
        int y0 = Math.max(first(solid.min().y()), (int) Math.floor(min.y() / SIZE));
        int z0 = Math.max(first(solid.min().z()), (int) Math.floor(min.z() / SIZE));
        int x1 = Math.min(last(solid.min().x(), solid.max().x()), (int) Math.floor(max.x() / SIZE));
        int y1 = Math.min(last(solid.min().y(), solid.max().y()), (int) Math.floor(max.y() / SIZE));
        int z1 = Math.min(last(solid.min().z(), solid.max().z()), (int) Math.floor(max.z() / SIZE));
        if (x0 <= x1 && y0 <= y1 && z0 <= z1) split(a, b, c, x0, y0, z0, x1, y1, z1, out);
    }

    /** Octree descent over a block of voxels: a block the triangle misses is dropped as a whole. */
    private static void split(Vec3d a, Vec3d b, Vec3d c, int x0, int y0, int z0, int x1, int y1, int z1,
                              Set<Long> out) {
        Vec3d min = new Vec3d(x0 * SIZE, y0 * SIZE, z0 * SIZE);
        Vec3d extent = new Vec3d((x1 - x0 + 1) * SIZE, (y1 - y0 + 1) * SIZE, (z1 - z0 + 1) * SIZE);
        if (!CubicSurfaceVoxelizer.triangleIntersectsBox(a, b, c, min, extent)) return;
        if (x0 == x1 && y0 == y1 && z0 == z1) {
            out.add(key(x0, y0, z0));
            return;
        }
        int mx = x0 + (x1 - x0) / 2, my = y0 + (y1 - y0) / 2, mz = z0 + (z1 - z0) / 2;
        for (int i = 0; i < 8; i++) {
            if ((i & 1) != 0 && x0 == x1 || (i & 2) != 0 && y0 == y1 || (i & 4) != 0 && z0 == z1) continue;
            split(a, b, c,
                    (i & 1) == 0 ? x0 : mx + 1, (i & 2) == 0 ? y0 : my + 1, (i & 4) == 0 ? z0 : mz + 1,
                    (i & 1) == 0 ? mx : x1, (i & 2) == 0 ? my : y1, (i & 4) == 0 ? mz : z1, out);
        }
    }
}
