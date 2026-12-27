package dev.bladecraft.stroke;

/** A recorded position of the virtual point, in GUI-scaled pixels at a monotonic time in seconds. */
public record StrokePoint(double x, double y, double time) {
    public double distanceTo(StrokePoint other) {
        return Math.hypot(x - other.x, y - other.y);
    }
}
