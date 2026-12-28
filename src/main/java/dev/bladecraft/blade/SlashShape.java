package dev.bladecraft.blade;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a hand-drawn drag into straight lines with sharp corners. The mouse record is never
 * shown: a corner is committed where the drag leaves the straight line from the last corner
 * by more than the tolerance, a reversal included.
 */
public final class SlashShape {
    public record Point(double x, double y) {
        double distanceTo(Point other) { return Math.hypot(x - other.x, y - other.y); }
    }

    private final double tolerance, minLength;
    private final List<Point> corners = new ArrayList<>();
    private final List<Point> raw = new ArrayList<>();

    public SlashShape(double tolerance, double minLength, Point start) {
        this.tolerance = tolerance;
        this.minLength = minLength;
        corners.add(start);
    }

    public void add(Point point) {
        raw.add(point);
        while (true) {
            Point anchor = corners.getLast();
            int far = -1;
            double worst = tolerance;
            for (int i = 0; i < raw.size() - 1; i++) {
                double d = distance(raw.get(i), anchor, point);
                if (d > worst) {
                    worst = d;
                    far = i;
                }
            }
            if (far < 0) return;
            Point corner = raw.get(far);
            if (corner.distanceTo(anchor) >= minLength) corners.add(corner);
            raw.subList(0, far + 1).clear();
        }
    }

    /** Committed corners, the start included. */
    public List<Point> corners() { return List.copyOf(corners); }

    /** Corners plus the end of the line still being drawn, if it is long enough to count. */
    public List<Point> vertices() {
        List<Point> result = new ArrayList<>(corners);
        if (!raw.isEmpty() && raw.getLast().distanceTo(corners.getLast()) >= minLength) result.add(raw.getLast());
        return result;
    }

    private static double distance(Point p, Point a, Point b) {
        double dx = b.x - a.x, dy = b.y - a.y, len = dx * dx + dy * dy;
        double t = len == 0 ? 0 : Math.clamp(((p.x - a.x) * dx + (p.y - a.y) * dy) / len, 0, 1);
        return Math.hypot(p.x - a.x - dx * t, p.y - a.y - dy * t);
    }
}
