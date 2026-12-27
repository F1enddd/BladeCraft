package dev.bladecraft.stroke;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the fading screen trail: a narrow bright ribbon that tapers and fades out over
 * the trail window. Pure geometry in GUI pixels with per-vertex colors, so the renderer
 * only pushes vertices and tests can assert the shape.
 */
public final class TrailGeometry {
    /** Ribbon width at the head of the trail, in GUI pixels. */
    public static final double MAX_WIDTH = 2.5;
    /** Fully transparent past this age; must match the record window in ScreenStroke. */
    public static final double TRAIL_SECONDS = ScreenStroke.TRAIL_SECONDS;
    /** Bright white core of the ribbon. */
    public static final int RED = 255, GREEN = 255, BLUE = 255;

    /** One quad of the ribbon; vertices are in GUI pixels (y down) with per-vertex ARGB colors. */
    public record Quad(double x1, double y1, double x2, double y2,
                       double x3, double y3, double x4, double y4,
                       int color1, int color2, int color3, int color4) {}

    private TrailGeometry() {}

    /**
     * Builds ribbon quads for the given path (oldest first). Expired points are skipped,
     * zero-length segments produce nothing, and the width/alpha follow the age of each
     * endpoint so the ribbon narrows and fades toward its tail.
     */
    public static List<Quad> ribbon(List<StrokePoint> path, double now) {
        List<Quad> quads = new ArrayList<>();
        StrokePoint previous = null;
        for (StrokePoint point : path) {
            double age = now - point.time();
            if (age < 0 || age >= TRAIL_SECONDS) {
                previous = null;
                continue;
            }
            if (previous != null) {
                double dx = point.x() - previous.x(), dy = point.y() - previous.y();
                double length = Math.hypot(dx, dy);
                if (length >= 1e-4) {
                    double px = -dy / length, py = dx / length;
                    double ageOld = now - previous.time(), ageNew = age;
                    double wOld = width(ageOld), wNew = width(ageNew);
                    int cOld = color(ageOld), cNew = color(ageNew);
                    quads.add(new Quad(
                            previous.x() + px * wOld, previous.y() + py * wOld,
                            point.x() + px * wNew, point.y() + py * wNew,
                            point.x() - px * wNew, point.y() - py * wNew,
                            previous.x() - px * wOld, previous.y() - py * wOld,
                            cOld, cNew, cNew, cOld));
                }
            }
            previous = point;
        }
        return quads;
    }

    /** Half-width of the ribbon at the given age: widest at the head, closed at the tail. */
    public static double width(double age) {
        double fade = clampFade(age);
        return MAX_WIDTH / 2 * fade;
    }

    /** ARGB color at the given age: bright white fading to transparent. */
    public static int color(double age) {
        double fade = clampFade(age);
        int alpha = (int) Math.round(255 * fade * fade);
        return alpha << 24 | RED << 16 | GREEN << 8 | BLUE;
    }

    private static double clampFade(double age) {
        return Math.clamp(1 - age / TRAIL_SECONDS, 0, 1);
    }
}
