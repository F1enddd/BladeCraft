package dev.bladecraft.combat;

/** Action ownership is immediate. The visual transition can outlive the button, never the item. */
public final class BladeAnimationController {
    private double previous, weight;
    private double previousSupport, support;

    /** startAttack is itself a queued press, even if LMB was released before the client tick. */
    public static boolean ownsAttack(boolean available, boolean activation, BladeMode.Phase phase) {
        return available && (activation || phase == BladeMode.Phase.EXECUTING);
    }

    public void advance(boolean controlled, Grip grip) {
        previous = weight;
        previousSupport = support;
        weight = controlled ? Math.min(1, weight + .34) : Math.max(0, weight - .1);
        support = grip == Grip.TWO_HANDED ? Math.min(1, support + .2) : Math.max(0, support - .2);
    }

    public void reset(Grip grip) {
        weight = previous = 0;
        previousSupport = support = grip == Grip.TWO_HANDED ? 1 : 0;
    }

    public double weight(double partialTick) { return smooth(previous, weight, partialTick); }
    public double support(double partialTick) { return smooth(previousSupport, support, partialTick); }
    public boolean visible() { return weight > 0 || previous > 0; }

    private static double smooth(double from, double to, double partialTick) {
        double t = from + (to - from) * Math.clamp(partialTick, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
