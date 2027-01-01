package dev.bladecraft.cut;

import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.anatomy.PartVoxels;

import java.util.BitSet;
import java.util.List;

/** Dense view of the voxel lattice of one part: which cells its cuboids fill. */
final class PartGrid {
    /** A part this large (about 8 blocks cubed) is left alone rather than stalling a frame. */
    private static final long MAX_CELLS = 1L << 24;

    final int x0, y0, z0, nx, ny, nz;
    final BitSet solid;

    private PartGrid(int x0, int y0, int z0, int nx, int ny, int nz) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.solid = new BitSet(nx * ny * nz);
    }

    /** @return null for a part without cuboids or too large to analyse */
    static PartGrid of(List<Bounds3d> solids) {
        if (solids.isEmpty()) return null;
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Bounds3d box : solids) {
            int[][] range = range(box);
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = Math.min(min[axis], range[0][axis]);
                max[axis] = Math.max(max[axis], range[1][axis]);
            }
        }
        long cells = (long) (max[0] - min[0] + 1) * (max[1] - min[1] + 1) * (max[2] - min[2] + 1);
        if (cells > MAX_CELLS) return null;
        PartGrid grid = new PartGrid(min[0], min[1], min[2],
                max[0] - min[0] + 1, max[1] - min[1] + 1, max[2] - min[2] + 1);
        for (Bounds3d box : solids) {
            int[][] range = range(box);
            for (int x = range[0][0]; x <= range[1][0]; x++)
                for (int y = range[0][1]; y <= range[1][1]; y++) {
                    int from = grid.index(x, y, range[0][2]);
                    grid.solid.set(from, from + range[1][2] - range[0][2] + 1);
                }
        }
        return grid;
    }

    /** First and last lattice index of a cuboid on each axis. */
    static int[][] range(Bounds3d box) {
        return new int[][]{
                {PartVoxels.first(box.min().x()), PartVoxels.first(box.min().y()), PartVoxels.first(box.min().z())},
                {PartVoxels.last(box.min().x(), box.max().x()), PartVoxels.last(box.min().y(), box.max().y()),
                        PartVoxels.last(box.min().z(), box.max().z())}};
    }

    /** Index of a cell, or -1 outside the grid. */
    int index(int x, int y, int z) {
        int a = x - x0, b = y - y0, c = z - z0;
        return a < 0 || b < 0 || c < 0 || a >= nx || b >= ny || c >= nz ? -1 : (a * ny + b) * nz + c;
    }

    int index(long key) { return index(PartVoxels.x(key), PartVoxels.y(key), PartVoxels.z(key)); }

    long key(int index) {
        return PartVoxels.key(x0 + index / (ny * nz), y0 + index / nz % ny, z0 + index % nz);
    }

    /** Index of the cell at the given offset from {@code index}, or -1 outside. */
    int neighbour(int index, int dx, int dy, int dz) {
        return index(x0 + index / (ny * nz) + dx, y0 + index / nz % ny + dy, z0 + index % nz + dz);
    }
}
