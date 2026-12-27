package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TrailGeometryTest {
    @Test void ribbonFollowsThePathWithOneQuadPerMovedSegment() {
        List<StrokePoint> path = List.of(
                new StrokePoint(100, 100, 0.1),
                new StrokePoint(140, 100, 0.2),
                new StrokePoint(140, 140, 0.3));
        List<TrailGeometry.Quad> quads = TrailGeometry.ribbon(path, 0.3);
        assertEquals(2, quads.size());
        // First quad spans the horizontal segment; its offsets are vertical, so x is exact.
        TrailGeometry.Quad first = quads.get(0);
        assertEquals(100, first.x1(), 1e-9);
        assertEquals(140, first.x2(), 1e-9);
        assertEquals((first.y1() + first.y4()) / 2, 100, 1e-9);
        assertEquals((first.y2() + first.y3()) / 2, 100, 1e-9);
        // Newest quad spans the vertical segment; offsets are horizontal, y is exact.
        TrailGeometry.Quad last = quads.get(1);
        assertEquals((last.x1() + last.x4()) / 2, 140, 1e-9);
        assertEquals((last.x2() + last.x3()) / 2, 140, 1e-9);
        assertEquals(100, last.y1(), 1e-9);
        assertEquals(140, last.y3(), 1e-9);
    }

    @Test void ribbonTapersAndFadesTowardTheTail() {
        double now = TrailGeometry.TRAIL_SECONDS;
        List<StrokePoint> path = List.of(
                new StrokePoint(0, 0, now - 0.25),
                new StrokePoint(100, 0, now - 0.02));
        List<TrailGeometry.Quad> quads = TrailGeometry.ribbon(path, now);
        assertEquals(1, quads.size());
        TrailGeometry.Quad quad = quads.get(0);
        // The fresh end is wide and bright, the stale end is narrow and dim.
        double freshWidth = Math.abs(quad.y2() - quad.y3());
        double staleWidth = Math.abs(quad.y1() - quad.y4());
        assertEquals(TrailGeometry.width(0.02) * 2, freshWidth, 1e-9);
        assertEquals(TrailGeometry.width(0.25) * 2, staleWidth, 1e-9);
        assertTrue(staleWidth < freshWidth);
        assertTrue((quad.color1() >>> 24) < (quad.color2() >>> 24));
        assertTrue((quad.color2() >>> 24) > 200);
    }

    @Test void expiredPointsProduceNothing() {
        List<StrokePoint> path = List.of(new StrokePoint(0, 0, 0), new StrokePoint(50, 0, 0.2));
        assertTrue(TrailGeometry.ribbon(path, TrailGeometry.TRAIL_SECONDS + 0.01).isEmpty());
    }

    @Test void zeroLengthSegmentsAreSkippedButBreakTaperGroups() {
        List<StrokePoint> path = List.of(
                new StrokePoint(10, 10, 0),
                new StrokePoint(10, 10, 0.05),
                new StrokePoint(40, 10, 0.1));
        List<TrailGeometry.Quad> quads = TrailGeometry.ribbon(path, 0.1);
        assertEquals(1, quads.size());
        TrailGeometry.Quad quad = quads.get(0);
        assertEquals(10, quad.x1(), 1e-9);
        assertEquals(40, quad.x3(), 1e-9);
    }

    @Test void ribbonIsSymmetricAroundThePath() {
        List<StrokePoint> path = List.of(
                new StrokePoint(0, 0, 0),
                new StrokePoint(0, 100, 0.05));
        TrailGeometry.Quad quad = TrailGeometry.ribbon(path, 0.05).get(0);
        assertEquals((quad.x1() + quad.x4()) / 2, 0, 1e-9);
        assertEquals((quad.x2() + quad.x3()) / 2, 0, 1e-9);
        assertEquals((quad.y1() + quad.y4()) / 2, 0, 1e-9);
        assertEquals((quad.y2() + quad.y3()) / 2, 100, 1e-9);
    }

    @Test void widthShrinksMonotonicallyWithAge() {
        double previous = Double.MAX_VALUE;
        for (double age = 0; age < TrailGeometry.TRAIL_SECONDS; age += TrailGeometry.TRAIL_SECONDS / 20) {
            double width = TrailGeometry.width(age);
            assertTrue(width <= previous);
            assertTrue(width >= 0);
            previous = width;
        }
        assertEquals(0, TrailGeometry.width(TrailGeometry.TRAIL_SECONDS), 1e-12);
    }
}
