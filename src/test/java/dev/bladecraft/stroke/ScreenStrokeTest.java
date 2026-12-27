package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScreenStrokeTest {
    private static final double W = 400, H = 300;

    private ScreenStroke activeStroke() {
        ScreenStroke stroke = new ScreenStroke();
        stroke.viewport(W, H);
        stroke.press(0);
        return stroke;
    }

    @Test void pressStartsAtViewportCentreAndTracksMouseOneToOne() {
        ScreenStroke stroke = activeStroke();
        assertTrue(stroke.isActive());
        assertEquals(W / 2, stroke.head().x());
        assertEquals(H / 2, stroke.head().y());
        stroke.move(30, -20, 1);
        assertEquals(W / 2 + 30, stroke.head().x());
        assertEquals(H / 2 - 20, stroke.head().y());
    }

    @Test void pointStopsAtViewportEdgesWithoutRecordingWhilePinned() {
        ScreenStroke stroke = activeStroke();
        stroke.move(10000, 0, 1);
        assertEquals(W, stroke.head().x());
        int count = stroke.path().size();
        stroke.move(50, 0, 2);
        assertEquals(W, stroke.head().x());
        assertEquals(count, stroke.path().size(), "pinned moves must not add points");
        stroke.move(0, -10000, 3);
        assertEquals(0, stroke.head().y());
    }

    @Test void releasedStrokeEndsAndRecordFadesAway() {
        ScreenStroke stroke = activeStroke();
        stroke.move(40, 0, 1);
        stroke.release(2);
        assertFalse(stroke.isActive());
        assertTrue(stroke.prune(2 + ScreenStroke.TRAIL_SECONDS + 0.01), "nothing is left to draw");
        assertTrue(stroke.path().isEmpty());
    }

    @Test void aimFollowsTheLastSegment() {
        ScreenStroke stroke = activeStroke();
        stroke.move(100, 0, 1);
        stroke.update();
        assertEquals(1, stroke.aimX(), 1e-9);
        assertEquals(0, stroke.aimY(), 1e-9);
    }

    @Test void aimReversesAfterTheSegmentWindowPasses() {
        ScreenStroke stroke = activeStroke();
        stroke.move(100, 0, 1);
        stroke.update();
        assertEquals(1, stroke.aimX(), 1e-9);
        // Reverse well after the first motion: the segment window now covers only the
        // fresh leftward motion, so the aim flips to match the mouse.
        stroke.move(-40, 0, 1.5);
        stroke.update();
        assertEquals(-1, stroke.aimX(), 1e-9);
        assertEquals(0, stroke.aimY(), 1e-9);
    }

    @Test void smallJitterBarelyChangesTheAimOfALongStroke() {
        ScreenStroke stroke = activeStroke();
        stroke.move(100, 0, 1);
        stroke.update();
        // A tiny wiggle after a long stroke keeps the aim dominated by the stroke itself.
        stroke.move(1, 1, 1.01);
        stroke.update();
        double dot = stroke.aimX();
        assertTrue(dot >= .9, "aim must stay along the stroke, was " + dot);
    }

    @Test void segmentStartInterpolatesAcrossTheWindow() {
        ScreenStroke stroke = activeStroke();
        stroke.move(40, 0, 1);
        StrokePoint start = stroke.segmentStart();
        StrokePoint head = stroke.head();
        // The window reaches SEGMENT_SECONDS back from the head: 96% of the 40 px move.
        assertEquals(W / 2 + 40 * (1 - ScreenStroke.SEGMENT_SECONDS), start.x(), 1e-9);
        assertEquals(head.x() - 40 * ScreenStroke.SEGMENT_SECONDS, head.x() - (head.x() - start.x()), 1e-9);
    }

    @Test void aimHoldsWhenThereIsNoFreshMotion() {
        ScreenStroke stroke = new ScreenStroke();
        stroke.viewport(W, H);
        stroke.press(0);
        stroke.update();
        assertEquals(ScreenStroke.DEFAULT_AIM_X, stroke.aimX());
        assertEquals(ScreenStroke.DEFAULT_AIM_Y, stroke.aimY());
        stroke.move(80, 0, 1);
        stroke.update();
        assertEquals(1, stroke.aimX(), 1e-9);
        // Later updates without new motion keep the last direction.
        stroke.update();
        stroke.update();
        assertEquals(1, stroke.aimX(), 1e-9);
    }

    @Test void resizeClampsTheRecordedPathAndFutureMoves() {
        ScreenStroke stroke = activeStroke();
        stroke.move(W - W / 2 + 10, 0, 1); // to x = 210
        stroke.viewport(W / 2, H);
        assertEquals(W / 2, stroke.head().x());
        stroke.move(50, 0, 2);
        assertEquals(W / 2, stroke.head().x());
    }

    @Test void newPressStartsACleanStrokeWithTheDefaultUpwardAim() {
        ScreenStroke stroke = activeStroke();
        stroke.move(80, -40, 1);
        stroke.update();
        stroke.release(3);
        stroke.press(4);
        assertEquals(1, stroke.path().size());
        assertEquals(W / 2, stroke.head().x());
        assertEquals(ScreenStroke.DEFAULT_AIM_X, stroke.aimX());
        assertEquals(ScreenStroke.DEFAULT_AIM_Y, stroke.aimY());
    }

    @Test void idleRecordKeepsOnlyTheLivePointWhileHeldThenEmptiesAfterRelease() {
        ScreenStroke stroke = activeStroke();
        stroke.move(50, 0, 1);
        stroke.move(50, 0, 2);
        // Long idle: everything except the head expires, the trail disappears.
        assertFalse(stroke.prune(10), "the held point still shows");
        assertEquals(1, stroke.path().size());
        stroke.release(10);
        assertTrue(stroke.prune(10 + ScreenStroke.TRAIL_SECONDS + 0.01));
        assertTrue(stroke.path().isEmpty());
    }

    @Test void movesBeforePressAndAfterReleaseAreIgnored() {
        ScreenStroke stroke = new ScreenStroke();
        stroke.viewport(W, H);
        stroke.move(30, 0, 1);
        assertNull(stroke.head());
        stroke.press(2);
        stroke.release(3);
        stroke.move(30, 0, 4);
        assertEquals(W / 2, stroke.head().x());
    }
}
