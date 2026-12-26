package dev.bladecraft.combat;

/** Deterministic 3:1 integrated-server time dilation used while planning and executing Blade Mode. */
public final class WorldTimeScale {
    private static final int DIVISOR = 3;
    private int counter;

    public boolean shouldTick(BladeMode.Phase phase) {
        if (phase != BladeMode.Phase.PLANNING && phase != BladeMode.Phase.EXECUTING) {
            counter = 0;
            return true;
        }
        counter = (counter + 1) % DIVISOR;
        return counter == 0;
    }
}
