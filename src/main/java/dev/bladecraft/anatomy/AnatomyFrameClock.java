package dev.bladecraft.anatomy;

/**
 * Monotonic client-render frame identifier shared by renderer capture and blade queries.
 * Must be advanced once at the beginning of each GameRenderer.render invocation.
 */
public final class AnatomyFrameClock {
    private static long frameId;

    private AnatomyFrameClock() {}

    public static long current() {
        return frameId;
    }

    public static long advance() {
        return ++frameId;
    }
}
