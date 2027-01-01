package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnatomyContactVoxelizerTest {
    private AnatomyGeometry geometry() {
        Triangle3d triangle = new Triangle3d(
                new Vec3d(-1,-1,0), new Vec3d(1,-1,0), new Vec3d(0,1,0));
        return new AnatomyGeometry(List.of(new AnatomyGeometry.Part(
                AnatomyRegion.TORSO, AnatomyMaterial.FLESH, triangle.bounds(), List.of(triangle))));
    }

    @Test void confirmedSurfaceContactTriggersLocalRefinement() {
        AnatomyGeometry geometry = geometry();
        AnatomyGeometry.Contact contact = geometry.raycastSegment(
                new Vec3d(0,0,2), new Vec3d(0,0,-2)).orElseThrow();

        var result = AnatomyContactVoxelizer.voxelizeConfirmedContact(
                geometry, contact, .5, .3, 2, 20_000).orElseThrow();

        assertEquals(contact, result.contact());
        assertTrue(result.focusArea().contains(contact.point()));
        assertFalse(result.voxelization().cells().isEmpty());
        assertTrue(result.voxelization().cells().stream().allMatch(v -> v.isCube(1e-12)));
        assertTrue(result.voxelization().cells().stream().anyMatch(v -> v.size() < .5));
    }

    @Test void missDoesNotProduceContactOrVoxelization() {
        AnatomyGeometry geometry = geometry();
        var contact = geometry.raycastSegment(
                new Vec3d(3,0,2), new Vec3d(3,0,-2));
        assertTrue(contact.isEmpty());
        assertTrue(AnatomyContactVoxelizer.voxelizeConfirmedContact(
                geometry, null, .5, .3, 2, 20_000).isEmpty());
    }

    @Test void rejectsContactFromAnotherSnapshot() {
        AnatomyGeometry first = geometry();
        AnatomyGeometry second = geometry();
        var contact = first.raycastSegment(new Vec3d(0,0,2), new Vec3d(0,0,-2)).orElseThrow();
        assertTrue(AnatomyContactVoxelizer.voxelizeConfirmedContact(
                second, contact, .5, .3, 1, 20_000).isEmpty());
    }

    @Test void rejectsInvalidFocusRadius() {
        AnatomyGeometry geometry = geometry();
        var contact = geometry.raycastSegment(new Vec3d(0,0,2), new Vec3d(0,0,-2)).orElseThrow();
        assertThrows(IllegalArgumentException.class, () ->
                AnatomyContactVoxelizer.voxelizeConfirmedContact(
                        geometry, contact, .5, 0, 1, 20_000));
    }
}
