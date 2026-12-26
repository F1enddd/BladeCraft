package dev.bladecraft.combat;

/** One client tick of relative mouse input. Never carries motion over a release or a menu. */
public final class AttackInputState {
    public record Sample(boolean held, double dx, double dy) {}
    private static final Sample IDLE = new Sample(false, 0, 0);
    private double dx, dy;
    private boolean waitForRelease;

    public void move(boolean held, boolean available, double x, double y) {
        if (!available || !held || waitForRelease || !Double.isFinite(x) || !Double.isFinite(y)) return;
        dx = Math.clamp(dx + x, -40, 40);
        dy = Math.clamp(dy + y, -40, 40);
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
