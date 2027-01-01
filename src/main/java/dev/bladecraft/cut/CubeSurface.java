package dev.bladecraft.cut;

import dev.bladecraft.anatomy.Bounds3d;

import java.util.List;

/**
 * One cuboid of a model part with where its faces lie in the texture, read from the quads the cube
 * itself emits. Faces are indexed {@code axis * 2 + (positive ? 1 : 0)}; a face the model does not
 * draw is null.
 */
public record CubeSurface(Bounds3d bounds, Face[] faces) {
    /** Texture coordinates as affine functions of the two other axes, and the vanilla winding. */
    public record Face(double u0, double us, double ut, double v0, double vs, double vt, boolean counterClockwise) {
        float u(double s, double t) { return (float) (u0 + us * s + ut * t); }
        float v(double s, double t) { return (float) (v0 + vs * s + vt * t); }
    }

    /** A vertex as the cube emits it, in part coordinates. */
    public record Vertex(double x, double y, double z, double u, double v) {
        double get(int axis) { return axis == 0 ? x : axis == 1 ? y : z; }
    }

    /** @param vertices four per quad, in emission order */
    public static CubeSurface of(List<Vertex> vertices) {
        if (vertices.isEmpty()) return null;
        double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Vertex vertex : vertices) {
            for (int axis = 0; axis < 3; axis++) {
                min[axis] = Math.min(min[axis], vertex.get(axis));
                max[axis] = Math.max(max[axis], vertex.get(axis));
            }
        }
        Face[] faces = new Face[6];
        for (int i = 0; i + 3 < vertices.size(); i += 4) add(faces, vertices.subList(i, i + 4), min, max);
        return new CubeSurface(new Bounds3d(new dev.bladecraft.anatomy.Vec3d(min[0], min[1], min[2]),
                new dev.bladecraft.anatomy.Vec3d(max[0], max[1], max[2])), faces);
    }

    private static void add(Face[] faces, List<Vertex> quad, double[] min, double[] max) {
        for (int axis = 0; axis < 3; axis++) {
            int s = (axis + 1) % 3, t = (axis + 2) % 3;
            double at = quad.get(0).get(axis);
            boolean flat = true;
            for (Vertex vertex : quad) flat &= Math.abs(vertex.get(axis) - at) < 1.0e-6;
            if (!flat) continue;
            Vertex a = quad.get(0), b = quad.get(1), c = quad.get(2);
            double s1 = b.get(s) - a.get(s), t1 = b.get(t) - a.get(t), s2 = c.get(s) - a.get(s), t2 = c.get(t) - a.get(t);
            double det = s1 * t2 - s2 * t1;
            if (Math.abs(det) < 1.0e-12) continue; // a sliver of a flat cube: it has no area
            double us = ((b.u - a.u) * t2 - (c.u - a.u) * t1) / det, ut = ((c.u - a.u) * s1 - (b.u - a.u) * s2) / det;
            double vs = ((b.v - a.v) * t2 - (c.v - a.v) * t1) / det, vt = ((c.v - a.v) * s1 - (b.v - a.v) * s2) / det;
            int low = axis * 2;
            boolean atMin = Math.abs(at - min[axis]) < 1.0e-6, atMax = Math.abs(at - max[axis]) < 1.0e-6;
            int slot = atMin && (!atMax || faces[low] == null) ? low : low + 1;
            faces[slot] = new Face(a.u - us * a.get(s) - ut * a.get(t), us, ut,
                    a.v - vs * a.get(s) - vt * a.get(t), vs, vt, det > 0);
            return;
        }
    }
}
