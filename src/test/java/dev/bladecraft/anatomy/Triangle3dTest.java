package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Triangle3dTest {
    private final Triangle3d triangle = new Triangle3d(
            new Vec3d(-1, -1, 0), new Vec3d(1, -1, 0), new Vec3d(0, 1, 0));

    @Test void rayHitsActualTriangleAndReturnsFacingNormal() {
        var hit = triangle.intersectRay(new Vec3d(0, 0, 2), new Vec3d(0, 0, -1), 5).orElseThrow();
        assertEquals(2, hit.distance(), 1e-9);
        assertEquals(0, hit.point().z(), 1e-9);
        assertEquals(1, hit.normal().z(), 1e-9);
    }

    @Test void rayThroughTriangleBoundsButOutsideSurfaceMisses() {
        assertTrue(triangle.intersectRay(new Vec3d(.95, .9, 2), new Vec3d(0, 0, -1), 5).isEmpty());
    }

    @Test void geometryUsesMeshInsteadOfPartEnvelopeForHitConfirmation() {
        var bounds = triangle.bounds();
        var part = new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH, bounds, java.util.List.of(triangle));
        var geometry = new AnatomyGeometry(java.util.List.of(part));
        assertTrue(geometry.raycast(new Vec3d(.95, .9, 2), new Vec3d(0, 0, -1), 5).isEmpty());
        assertTrue(geometry.raycast(new Vec3d(0, 0, 2), new Vec3d(0, 0, -1), 5).isPresent());
    }
}
