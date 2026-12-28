package dev.bladecraft.stroke;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The screen-space stroke of a cut. While it is active a virtual point follows the raw mouse
 * deltas 1:1 in GUI-scaled pixels and stops at the viewport edges; every moved position is
 * recorded with its time. The record feeds the fading trail and the "last segment" the blade
 * is aligned with. Nothing here has mass, springs or joint limits: the point is exactly where
 * the mouse put it.
 *
 * The model has no Minecraft types and takes time in seconds, so tests are deterministic.
 */
public final class ScreenStroke {
    // The blade aligns with the stroke covered by this window: long enough to average frame
    // jitter, short enough to answer a reversal within a few frames.
    public static final double SEGMENT_SECONDS = .04;
    // Motion shorter than this (GUI pixels) does not re-aim the blade: a resting mouse keeps
    // the current direction.
    public static final double MIN_SEGMENT_LENGTH = 2;
    // Recorded positions live this long; the trail fades out over the same time.
    public static final double TRAIL_SECONDS = .35;
    // Aim before the first movement: the blade points up from the centre, ready to cut.
    public static final double DEFAULT_AIM_X = 0, DEFAULT_AIM_Y = -1;

    private final ArrayDeque<StrokePoint> path = new ArrayDeque<>();
    private double width = 1, height = 1;
    private boolean active;
    private double aimX = DEFAULT_AIM_X, aimY = DEFAULT_AIM_Y;
    private double pressedAt, releasedAt = Double.NEGATIVE_INFINITY;

    public boolean isActive() { return active; }
    public double width() { return width; }
    public double height() { return height; }
    /** Unit direction of the last segment in GUI pixels (y grows downward). */
    public double aimX() { return aimX; }
    public double aimY() { return aimY; }
    public double pressedAt() { return pressedAt; }
    public double releasedAt() { return releasedAt; }

    /** The current virtual point, or null when nothing is recorded. */
    public StrokePoint head() { return path.peekLast(); }

    /** Snapshot of the recorded positions, oldest first. */
    public List<StrokePoint> path() { return new ArrayList<>(path); }

    /** Viewport in GUI-scaled pixels. Also called after a resize so the point and the trail stay on screen. */
    public void viewport(double width, double height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        List<StrokePoint> kept = new ArrayList<>(path.size());
        for (StrokePoint point : path) kept.add(clamp(point));
        path.clear();
        path.addAll(kept);
    }

    /** Starts a stroke with the point in the centre of the viewport, where the captured cursor rests. */
    public void press(double now) {
        path.clear();
        active = true;
        pressedAt = now;
        aimX = DEFAULT_AIM_X;
        aimY = DEFAULT_AIM_Y;
        path.addLast(new StrokePoint(width / 2, height / 2, now));
    }

    /** Starts a stroke at a given point; used to swing the sword along a planned Blade Mode segment. */
    public void pressAt(double x, double y, double now) {
        press(now);
        path.clear();
        path.addLast(new StrokePoint(Math.clamp(x, 0, width), Math.clamp(y, 0, height), now));
    }

    /** Moves the point by deltas in GUI pixels; it stops at the viewport edge and records nothing while pinned. */
    public void move(double dx, double dy, double now) {
        if (!active || dx == 0 && dy == 0) return;
        StrokePoint head = path.getLast();
        double x = Math.clamp(head.x() + dx, 0, width), y = Math.clamp(head.y() + dy, 0, height);
        if (x != head.x() || y != head.y()) path.addLast(new StrokePoint(x, y, now));
    }

    /** Ends the stroke. The record stays behind only to let the trail fade. */
    public void release(double now) {
        if (!active) return;
        active = false;
        releasedAt = now;
    }

    /** Re-aims the blade along the last segment, see {@link #segmentStart}. */
    public void update() {
        StrokePoint head = head(), start = segmentStart();
        if (start == null) return;
        double dx = head.x() - start.x(), dy = head.y() - start.y(), length = Math.hypot(dx, dy);
        if (length >= MIN_SEGMENT_LENGTH) {
            aimX = dx / length;
            aimY = dy / length;
        }
    }

    /**
     * Start of the last segment: where the point was {@link #SEGMENT_SECONDS} before the head,
     * interpolated between the surrounding records. The window is anchored at the head's own
     * time, so the direction reflects the last stretch of motion regardless of frame rate.
     * Returns the head itself when nothing older is recorded (no motion in the window).
     */
    public StrokePoint segmentStart() {
        StrokePoint head = head();
        if (head == null) return null;
        double then = head.time() - SEGMENT_SECONDS;
        StrokePoint previous = null;
        for (StrokePoint point : path) {
            if (point.time() <= then) {
                previous = point;
                continue;
            }
            if (previous == null) return point.time() == head.time() ? head : point;
            double f = (then - previous.time()) / (point.time() - previous.time());
            return new StrokePoint(previous.x() + (point.x() - previous.x()) * f,
                    previous.y() + (point.y() - previous.y()) * f, then);
        }
        return head;
    }

    /** Window over which the cutting speed is measured. */
    public static final double SPEED_SECONDS = .08;

    /**
     * How fast the point is moving right now, in screen heights per second, so the value does
     * not depend on resolution or GUI scale. A resting mouse drops to zero.
     */
    public double speed(double now) {
        double travelled = 0;
        StrokePoint previous = null;
        for (StrokePoint point : path) {
            if (previous != null && point.time() > now - SPEED_SECONDS) travelled += point.distanceTo(previous);
            previous = point;
        }
        return travelled / SPEED_SECONDS / height;
    }

    /**
     * Speed the point had on reaching a contact found between two frames: everything recorded
     * up to {@code previousFrame}, plus only the share {@code fraction} of the newer motion
     * that came before the contact.
     */
    public double speedBefore(double previousFrame, double now, double fraction) {
        double travelled = 0;
        StrokePoint previous = null;
        for (StrokePoint point : path) {
            if (previous != null && point.time() > now - SPEED_SECONDS) {
                travelled += point.distanceTo(previous) * (point.time() > previousFrame ? fraction : 1);
            }
            previous = point;
        }
        return travelled / SPEED_SECONDS / height;
    }

    /** Drops expired positions, always keeping the live point. Returns true when nothing is left to draw. */
    public boolean prune(double now) {
        double oldest = now - TRAIL_SECONDS;
        while (path.size() > (active ? 1 : 0) && path.peekFirst().time() < oldest) path.pollFirst();
        return path.isEmpty();
    }

    private StrokePoint clamp(StrokePoint point) {
        double x = Math.clamp(point.x(), 0, width), y = Math.clamp(point.y(), 0, height);
        return x == point.x() && y == point.y() ? point : new StrokePoint(x, y, point.time());
    }
}
