package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

class AdaptiveCubicSurfaceVoxelizerTest {
    private AnatomyGeometry geometry() {
        Triangle3d t = new Triangle3d(new Vec3d(0,0,0), new Vec3d(2,0,0), new Vec3d(0,2,0));
        return new AnatomyGeometry(List.of(new AnatomyGeometry.Part(
                AnatomyRegion.TORSO, AnatomyMaterial.FLESH, t.bounds(), List.of(t))));
    }

    @Test void refinesOnlyNearFocusAndKeepsEveryCellCubic() {
        VoxelizationResult result = geometry().voxelizeSurfaceAdaptive(1.0,
                new Bounds3d(new Vec3d(0,0,-.1),new Vec3d(.6,.6,.1)), 2, 20_000);
        assertFalse(result.cells().isEmpty());
        assertTrue(result.cells().stream().allMatch(v -> v.isCube(1e-12)));
        assertTrue(result.cells().stream().anyMatch(v -> Math.abs(v.size()-.25)<1e-12));
        assertTrue(result.cells().stream().anyMatch(v -> Math.abs(v.size()-1.0)<1e-12));
    }

    @Test void preservesAnatomyAndMaterialOnRefinedCells() {
        VoxelizationResult result = geometry().voxelizeSurfaceAdaptive(.5,
                new Bounds3d(new Vec3d(0,0,-1),new Vec3d(1,1,1)), 1, 20_000);
        assertTrue(result.cells().stream().allMatch(v -> v.region()==AnatomyRegion.TORSO));
        assertTrue(result.cells().stream().allMatch(v -> v.material()==AnatomyMaterial.FLESH));
    }

    @Test void respectsCandidateBudget() {
        assertThrows(IllegalArgumentException.class, () -> geometry().voxelizeSurfaceAdaptive(
                1.0,new Bounds3d(new Vec3d(-1,-1,-1),new Vec3d(3,3,1)),8,10));
    }
}
