package dev.bladecraft.anatomy;

/**
 * One cubic surface voxel. All edges have exactly {@code size} length; the
 * voxel is a spatial cell, not a Minecraft Block or Entity.
 */
public record VoxelCell(Vec3d min, double size, AnatomyRegion region, AnatomyMaterial material) {
    public VoxelCell {
        if (min == null || !Double.isFinite(size) || size <= 0 || region == null || material == null)
            throw new IllegalArgumentException("Invalid voxel cell");
    }
    public Vec3d max() { return min.add(new Vec3d(size, size, size)); }
    public Vec3d center() { return min.add(new Vec3d(size * .5, size * .5, size * .5)); }
    public Bounds3d bounds() { return new Bounds3d(min, max()); }
    public boolean isCube(double epsilon) {
        return epsilon >= 0 && Math.abs((max().x() - min.x()) - size) <= epsilon
                && Math.abs((max().y() - min.y()) - size) <= epsilon
                && Math.abs((max().z() - min.z()) - size) <= epsilon;
    }
}
