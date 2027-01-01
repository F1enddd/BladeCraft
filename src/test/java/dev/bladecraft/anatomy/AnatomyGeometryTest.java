package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

class AnatomyGeometryTest {
    @Test void broadPhaseEnvelopeDoesNotCreateAnatomicalContactInEmptySpace() {
        var geometry = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
            new Bounds3d(new Vec3d(-.2,.4,-.2),new Vec3d(.2,1.2,.2)))));
        assertTrue(geometry.raycast(new Vec3d(2,2,0),new Vec3d(1,0,0),10).isEmpty());
    }
    @Test void rayReturnsNearestRegionPointNormalAndMaterial() {
        var head = new AnatomyGeometry.Part(AnatomyRegion.HEAD,AnatomyMaterial.BONE,
            new Bounds3d(new Vec3d(-.2,1.2,-.2),new Vec3d(.2,1.6,.2)));
        var torso = new AnatomyGeometry.Part(AnatomyRegion.TORSO,AnatomyMaterial.FLESH,
            new Bounds3d(new Vec3d(-.3,.4,-.2),new Vec3d(.3,1.2,.2)));
        var geometry = new AnatomyGeometry(List.of(torso,head));
        var hit = geometry.raycast(new Vec3d(0,2,0),new Vec3d(0,-1,0),4).orElseThrow();
        assertEquals(AnatomyRegion.HEAD,hit.part().region());
        assertEquals(AnatomyMaterial.BONE,hit.part().material());
        assertEquals(new Vec3d(0,1,0),hit.normal());
        assertEquals(1.6,hit.point().y(),1e-9);
    }
    @Test void parallelRayOutsideSlabMisses() {
        var b = new Bounds3d(new Vec3d(-1,-1,-1),new Vec3d(1,1,1));
        assertTrue(b.intersectRay(new Vec3d(2,0,0),new Vec3d(0,1,0),10).isEmpty());
    }
    @Test void profilesCoverRequiredCreatureFamilies() {
        for (String id : List.of("minecraft:zombie","minecraft:skeleton","minecraft:creeper","minecraft:spider","minecraft:iron_golem"))
            assertNotNull(AnatomyProfiles.find(id),id);
        assertNotNull(AnatomyProfiles.find("quadruped"));
    }
    @Test void subdivisionIsLocalAndRepeatedRequestsAreStable() {
        var tree = new AdaptiveVoxelTree(new Bounds3d(new Vec3d(-1,-1,-1),new Vec3d(1,1,1)));
        var contact = new Bounds3d(new Vec3d(-.1,-.1,-.1),new Vec3d(.1,.1,.1));
        tree.subdivide(contact,3); int once=tree.leafCount();
        tree.subdivide(contact,3);
        assertEquals(once,tree.leafCount());
        assertTrue(once > 1);
        assertTrue(tree.leavesIntersecting(new Bounds3d(new Vec3d(.8,.8,.8),new Vec3d(.9,.9,.9))).size() < tree.leafCount());
    }

    @Test void rayNormalAndDirectionAreWorldSpaceAndNormalized() {
        var geometry = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(1,1,1)))));
        var hit = geometry.raycast(new Vec3d(3,0,0), new Vec3d(-5,0,0), 5).orElseThrow();
        assertEquals(new Vec3d(1,0,0), hit.normal());
        assertEquals(new Vec3d(-1,0,0), hit.direction());
        assertEquals(2.0, hit.distance(), 1e-9);
    }

    @Test void rayStartingInsideReportsFirstExitSurface() {
        var bounds = new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(1,1,1));
        var interval = bounds.intersectRay(new Vec3d(0,0,0), new Vec3d(0,1,0), 5).orElseThrow();
        assertEquals(1.0, interval.enter(), 1e-9);
        assertEquals(new Vec3d(0,1,0), interval.enterNormal());
    }

    @Test void zeroDirectionAndInvalidDistanceAreRejected() {
        var geometry = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(1,1,1)))));
        assertTrue(geometry.raycast(new Vec3d(2,0,0), new Vec3d(0,0,0), 5).isEmpty());
        assertTrue(geometry.raycast(new Vec3d(2,0,0), new Vec3d(-1,0,0), -1).isEmpty());
    }

    @Test void transformedGeometryUsesAllEightCorners() {
        var local = new AnatomyGeometry(List.of(new AnatomyGeometry.Part(AnatomyRegion.HEAD, AnatomyMaterial.BONE,
                new Bounds3d(new Vec3d(-1,-.5,-.5), new Vec3d(1,.5,.5)))));
        var transformed = local.transformed(new Transform3d(new Vec3d(4,2,0), new Vec3d(0,0,Math.PI / 2), new Vec3d(1,1,1)));
        var bounds = transformed.parts().getFirst().bounds();
        assertEquals(3.5, bounds.min().x(), 1e-9);
        assertEquals(4.5, bounds.max().x(), 1e-9);
        assertEquals(1.0, bounds.min().y(), 1e-9);
        assertEquals(3.0, bounds.max().y(), 1e-9);
    }

    @Test void spatialQueryOnlyReturnsIntersectingAnatomyParts() {
        var geometry = new AnatomyGeometry(List.of(
                new AnatomyGeometry.Part(AnatomyRegion.HEAD, AnatomyMaterial.BONE, new Bounds3d(new Vec3d(-.2,1,-.2),new Vec3d(.2,1.5,.2))),
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH, new Bounds3d(new Vec3d(-.3,0,-.2),new Vec3d(.3,.9,.2)))));
        assertEquals(1, geometry.query(new Bounds3d(new Vec3d(-.1,1.1,-.1),new Vec3d(.1,1.2,.1))).size());
    }


    @Test void finiteSegmentFindsFirstOccupiedAnatomyAndRejectsMisses() {
        var geometry = new AnatomyGeometry(List.of(
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                        new Bounds3d(new Vec3d(-.5,-.5,-.5), new Vec3d(.5,.5,.5)))));
        var hit = geometry.raycastSegment(new Vec3d(-2,0,0), new Vec3d(2,0,0)).orElseThrow();
        assertEquals(1.5, hit.distance(), 1e-9);
        assertEquals(new Vec3d(-.5,0,0), hit.point());
        assertTrue(geometry.raycastSegment(new Vec3d(-2,2,0), new Vec3d(2,2,0)).isEmpty());
        assertTrue(geometry.raycastSegment(new Vec3d(1,1,1), new Vec3d(1,1,1)).isEmpty());
    }

    @Test void candidatePlaneReturnsOnlyIntersectedBodyParts() {
        var geometry = new AnatomyGeometry(List.of(
                new AnatomyGeometry.Part(AnatomyRegion.HEAD, AnatomyMaterial.BONE,
                        new Bounds3d(new Vec3d(-.2,1,-.2), new Vec3d(.2,1.4,.2))),
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                        new Bounds3d(new Vec3d(-.4,0,-.2), new Vec3d(.4,.8,.2)))));
        var result = geometry.query(new Plane3d(new Vec3d(0,1.1,0), new Vec3d(0,1,0)));
        assertEquals(1, result.size());
        assertEquals(AnatomyRegion.HEAD, result.getFirst().region());
    }

    @Test void planeNormalIsNormalizedAndZeroNormalIsRejected() {
        var plane = new Plane3d(new Vec3d(0,0,0), new Vec3d(0,4,0));
        assertEquals(new Vec3d(0,1,0), plane.normal());
        assertThrows(IllegalArgumentException.class,
                () -> new Plane3d(new Vec3d(0,0,0), new Vec3d(0,0,0)));
    }

    @Test void octreeExposesStableNodeAndLeafMetrics() {
        var tree = new AdaptiveVoxelTree(new Bounds3d(new Vec3d(-1,-1,-1), new Vec3d(1,1,1)));
        assertEquals(1, tree.nodeCount());
        assertEquals(1, tree.leafCount());
        tree.subdivide(new Bounds3d(new Vec3d(-.1,-.1,-.1), new Vec3d(.1,.1,.1)), 2);
        int nodes = tree.nodeCount();
        int leaves = tree.leafCount();
        tree.subdivide(new Bounds3d(new Vec3d(-.1,-.1,-.1), new Vec3d(.1,.1,.1)), 2);
        assertEquals(nodes, tree.nodeCount());
        assertEquals(leaves, tree.leafCount());
        assertEquals((long) nodes * 64, tree.estimatedNodeBytes(64));
    }

}
