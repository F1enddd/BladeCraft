package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnatomySweepQueryTest {
    private static AnatomyGeometry surface() {
        Triangle3d face = new Triangle3d(new Vec3d(-1, -1, 0), new Vec3d(1, -1, 0), new Vec3d(0, 1, 0));
        return new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.TORSO,
                AnatomyMaterial.FLESH, face.bounds(), List.of(face))));
    }

    @Test void findsSurfaceContactAlongBladeAtSampledPose() {
        var result = AnatomySweepQuery.query(surface(),
                new Vec3d(-.5, 0, -1), new Vec3d(.5, 0, -1),
                new Vec3d(-.5, 0, 1), new Vec3d(.5, 0, 1), 8, 5);
        assertTrue(result.isPresent());
        assertEquals(0.5, result.get().temporalFraction(), 1e-9);
        assertEquals(AnatomyRegion.TORSO, result.get().contact().part().region());
    }

    @Test void emptyAreaInsideBroadBoundsDoesNotCountAsContact() {
        var result = AnatomySweepQuery.query(surface(),
                new Vec3d(2, 0, -1), new Vec3d(3, 0, -1),
                new Vec3d(2, 0, 1), new Vec3d(3, 0, 1), 8, 5);
        assertTrue(result.isEmpty());
    }

    @Test void boundsOnlyFixturesCannotProduceSurfaceContact() {
        AnatomyGeometry boundsOnly = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(
                AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(1,1,1)))));
        assertTrue(boundsOnly.raycastSurfaceOnly(new Vec3d(0,0,-2), new Vec3d(0,0,1), 5).isEmpty());
    }

    private static AnatomyGeometry.Part wall(AnatomyRegion region, double z) {
        Triangle3d face = new Triangle3d(new Vec3d(-1, -1, z), new Vec3d(1, -1, z), new Vec3d(0, 1, z));
        return new AnatomyGeometry.Part(region, AnatomyMaterial.FLESH, face.bounds(), List.of(face));
    }

    @Test void aSwipeThroughTheArmAlsoReportsTheTorsoBehindIt() {
        var body = new AnatomyGeometry(List.of(wall(AnatomyRegion.TORSO, .5), wall(AnatomyRegion.RIGHT_ARM, 0)));
        var found = AnatomySweepQuery.queryRegions(body,
                new Vec3d(-.5, 0, -1), new Vec3d(.5, 0, -1),
                new Vec3d(-.5, 0, 1), new Vec3d(.5, 0, 1), 1, 5, false);
        assertEquals(List.of(AnatomyRegion.RIGHT_ARM, AnatomyRegion.TORSO), List.copyOf(found.keySet()));
    }

    @Test void aRestingBladeTouchesOnlyWithoutTheSpeedCheck() {
        Vec3d grip = new Vec3d(0, 0, -1), tip = new Vec3d(0, 0, 1);
        assertTrue(AnatomySweepQuery.queryRegions(surface(), grip, tip, grip, tip, 1, 5, false).isEmpty());
        assertTrue(AnatomySweepQuery.queryRegions(surface(), grip, tip, grip, tip, 1, 5, true)
                .containsKey(AnatomyRegion.TORSO));
    }

    /** A tilted limb fills only a part of its bounds; small blade steps start and end inside them. */
    @Test void aShortStepInsideThePartBoundsStillMeetsTheSurface() {
        Triangle3d slope = new Triangle3d(new Vec3d(-1, -1, -1), new Vec3d(1, -1, -1), new Vec3d(0, 1, 1));
        var limb = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.RIGHT_ARM,
                AnatomyMaterial.FLESH, slope.bounds(), List.of(slope))));
        Vec3d from = new Vec3d(0, 0, -.1), direction = new Vec3d(0, 0, 1);
        assertTrue(limb.raycastSurfaceOnly(from, direction, .2).isPresent());
        assertEquals(1, limb.raycastSurfaceParts(from, direction, .2).size());
        assertTrue(limb.raycastSegment(from, new Vec3d(0, 0, .1)).isPresent());
    }

    @Test void invalidSamplingIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> AnatomySweepQuery.query(surface(),
                new Vec3d(0,0,0), new Vec3d(1,0,0), new Vec3d(0,0,1), new Vec3d(1,0,1), 0, 1));
    }
}
