package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyMaterial;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongPredicate;

/**
 * Builds the drawn surface of whatever voxels of a part are present: the body that is left, or one
 * fragment. A face on the outside of a cuboid keeps the texture of the model; a face towards a
 * removed voxel inside the cuboid closes the wound. Equal neighbouring cells merge into rectangles.
 */
public final class PartMesher {
    private PartMesher() {}

    /**
     * @param corners four corners, x y z each, in part coordinates
     * @param uv      four texture coordinates, u v each
     * @param cut     material exposed by a cut, or null for the skin of the model
     */
    public record Quad(double[] corners, float[] uv, int axis, int sign, AnatomyMaterial cut) {}

    /**
     * @param present  whether a lattice cell still holds material
     * @param material material at a point in part coordinates, for cut faces
     */
    public static List<Quad> mesh(List<CubeSurface> cubes, LongPredicate present,
                                  Function<Vec3d, AnatomyMaterial> material) {
        List<Quad> out = new ArrayList<>();
        for (CubeSurface cube : cubes) {
            int[][] range = PartGrid.range(cube.bounds());
            for (int face = 0; face < 6; face++) faces(cube, range, face, present, material, out);
        }
        return out;
    }

    private static void faces(CubeSurface cube, int[][] range, int face, LongPredicate present,
                              Function<Vec3d, AnatomyMaterial> material, List<Quad> out) {
        int axis = face / 2, sign = (face & 1) == 0 ? -1 : 1, s = (axis + 1) % 3, t = (axis + 2) % 3;
        int width = range[1][s] - range[0][s] + 1, height = range[1][t] - range[0][t] + 1;
        // 0: nothing to draw, 1: skin, 2 and up: cut face of material ordinal + 2.
        int[] mask = new int[width * height];
        int[] cell = new int[3];
        for (int layer = range[0][axis]; layer <= range[1][axis]; layer++) {
            boolean border = layer == (sign < 0 ? range[0][axis] : range[1][axis]);
            for (int i = 0; i < width; i++) {
                for (int j = 0; j < height; j++) {
                    cell[axis] = layer;
                    cell[s] = range[0][s] + i;
                    cell[t] = range[0][t] + j;
                    mask[j * width + i] = 0;
                    if (!present.test(PartVoxels.key(cell[0], cell[1], cell[2]))) continue;
                    if (border) {
                        if (cube.faces()[face] != null) mask[j * width + i] = 1;
                        continue;
                    }
                    cell[axis] = layer + sign;
                    long neighbour = PartVoxels.key(cell[0], cell[1], cell[2]);
                    if (!present.test(neighbour)) {
                        mask[j * width + i] = 2 + material.apply(PartVoxels.center(neighbour)).ordinal();
                    }
                }
            }
            merge(cube, range, face, layer, mask, width, height, out);
        }
    }

    private static void merge(CubeSurface cube, int[][] range, int face, int layer, int[] mask, int width, int height,
                              List<Quad> out) {
        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                int kind = mask[j * width + i];
                if (kind == 0) continue;
                int w = 1;
                while (i + w < width && mask[j * width + i + w] == kind) w++;
                int h = 1;
                grow:
                while (j + h < height) {
                    for (int k = 0; k < w; k++) if (mask[(j + h) * width + i + k] != kind) break grow;
                    h++;
                }
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) mask[(j + y) * width + i + x] = 0;
                out.add(quad(cube, range, face, layer, i, j, w, h, kind));
            }
        }
    }

    private static Quad quad(CubeSurface cube, int[][] range, int face, int layer, int i, int j, int w, int h,
                             int kind) {
        int axis = face / 2, sign = (face & 1) == 0 ? -1 : 1, s = (axis + 1) % 3, t = (axis + 2) % 3;
        double at = sign < 0 ? low(cube, range, axis, layer) : high(cube, range, axis, layer);
        double s0 = low(cube, range, s, range[0][s] + i), s1 = high(cube, range, s, range[0][s] + i + w - 1);
        double t0 = low(cube, range, t, range[0][t] + j), t1 = high(cube, range, t, range[0][t] + j + h - 1);
        CubeSurface.Face skin = cube.faces()[face];
        // A cut face borrows the texture that lies behind it, so its colour belongs to the mob.
        for (int other = 0; skin == null && other < 6; other++) skin = cube.faces()[other];
        boolean counterClockwise = cube.faces()[face] != null ? cube.faces()[face].counterClockwise() : sign > 0;
        double[][] ring = {{s0, t0}, {s1, t0}, {s1, t1}, {s0, t1}};
        double[] corners = new double[12];
        float[] uv = new float[8];
        for (int c = 0; c < 4; c++) {
            double[] p = ring[counterClockwise ? c : 3 - c];
            corners[c * 3 + axis] = at;
            corners[c * 3 + s] = p[0];
            corners[c * 3 + t] = p[1];
            if (skin != null) {
                uv[c * 2] = skin.u(p[0], p[1]);
                uv[c * 2 + 1] = skin.v(p[0], p[1]);
            }
        }
        return new Quad(corners, uv, axis, sign, kind == 1 ? null : AnatomyMaterial.values()[kind - 2]);
    }

    /** Where a cell starts; the outer cells reach exactly to the cuboid's own face. */
    private static double low(CubeSurface cube, int[][] range, int axis, int index) {
        Vec3d min = cube.bounds().min();
        return index == range[0][axis] ? axis == 0 ? min.x() : axis == 1 ? min.y() : min.z() : index * PartVoxels.SIZE;
    }

    private static double high(CubeSurface cube, int[][] range, int axis, int index) {
        Vec3d max = cube.bounds().max();
        return index == range[1][axis] ? axis == 0 ? max.x() : axis == 1 ? max.y() : max.z()
                : (index + 1) * PartVoxels.SIZE;
    }
}
