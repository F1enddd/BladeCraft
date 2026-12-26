package dev.bladecraft.combat;

import java.util.concurrent.atomic.AtomicLong;

/** Freezes integrated-server world ticks during the ten-second Blade Mode recording window. */
public final class WorldTimeScale {
    private static final AtomicLong WORLD_TICKS = new AtomicLong();
    private static final AtomicLong FROZEN_TICKS = new AtomicLong();

    public boolean shouldTick(BladeMode.Phase phase) {
        if (phase == BladeMode.Phase.PLANNING) {
            FROZEN_TICKS.incrementAndGet();
            return false;
        }
        WORLD_TICKS.incrementAndGet();
        return true;
    }

    public static long worldTickCount() { return WORLD_TICKS.get(); }
    public static long frozenTickCount() { return FROZEN_TICKS.get(); }
}
