package dev.bladecraft.combat;

/** One client tick of relative mouse input. Never carries motion over a release or a menu. */
public final class AttackInputState {
    public record Sample(boolean held, double dx, double dy) {}
    private static final Sample IDLE = new Sample(false, 0, 0);
    // A deliberate flick easily exceeds 100 pixels per client tick; the bound only
    // guards against pathological input floods, not against fast human strokes.
    private static final double MAX_DELTA = 120;
    private double dx, dy;
    private boolean waitForRelease;

    public void move(boolean held, boolean available, double x, double y) {
        if (!available || !held || waitForRelease || !Double.isFinite(x) || !Double.isFinite(y)) return;
        dx = Math.clamp(dx + x, -MAX_DELTA, MAX_DELTA);
        dy = Math.clamp(dy + y, -MAX_DELTA, MAX_DELTA);
    }

    public Sample collect(boolean held, boolean available) {
        if (!held) waitForRelease = false;
        if (!available && held) waitForRelease = true;
        Sample result = available && held && !waitForRelease ? new Sample(true, dx, dy) : IDLE;
        dx = dy = 0;
        return result;
    }

    public void loseFocus(boolean held) {
        dx = dy = 0;
        waitForRelease = held;
    }
}
