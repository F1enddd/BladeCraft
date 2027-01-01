package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CubicSurfaceVoxelizerTest {
    @Test void createsAxisAlignedCubesForSurface() {
        Triangle3d triangle = new Triangle3d(new Vec3d(0,0,0), new Vec3d(1,0,0), new Vec3d(0,1,0));
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of(
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH, triangle.bounds(), java.util.List.of(triangle))));
        VoxelizationResult result = geometry.voxelizeSurface(.25, 1000);
        assertFalse(result.cells().isEmpty());
        assertTrue(result.cells().stream().allMatch(v -> v.isCube(1e-12)));
        assertTrue(result.cells().stream().allMatch(v -> v.region() == AnatomyRegion.TORSO));
        assertTrue(result.cells().stream().allMatch(v -> v.material() == AnatomyMaterial.FLESH));
    }

    @Test void doesNotFillEmptySpaceInsidePartBounds() {
        Triangle3d triangle = new Triangle3d(new Vec3d(0,0,0), new Vec3d(1,0,0), new Vec3d(0,1,0));
        Bounds3d inflated = new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(2,2,2));
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of(
                new AnatomyGeometry.Part(AnatomyRegion.HEAD, AnatomyMaterial.FLESH, inflated, java.util.List.of(triangle))));
        VoxelizationResult result = geometry.voxelizeSurface(.25, 5000);
        assertTrue(result.cells().stream().noneMatch(v -> v.center().z() > .5));
    }

    @Test void enforcesCandidateBudget() {
        Triangle3d triangle = new Triangle3d(new Vec3d(0,0,0), new Vec3d(4,0,0), new Vec3d(0,4,0));
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of(
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH, triangle.bounds(), java.util.List.of(triangle))));
        assertThrows(IllegalArgumentException.class, () -> geometry.voxelizeSurface(.01, 100));
    }
}
