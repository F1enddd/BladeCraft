package dev.bladecraft.anatomy;

/**
 * Render-thread entry point for publishing a posed entity model to the blade narrow phase.
 *
 * <p>Call from the entity model render pass while {@code modelToWorld} still contains the active
 * renderer transforms. A frame-scoped snapshot is shared between render callbacks and combat
 * queries. This class deliberately does not guess entity transforms outside the renderer.</p>
 */
public final class AnatomyRenderCapture {
    private static final AnatomySnapshotCache SHARED_CACHE = new AnatomySnapshotCache();
    private static final AnatomyTargetRegistry SHARED_TARGETS = new AnatomyTargetRegistry();
    private static final AnatomyRenderCapture SHARED = new AnatomyRenderCapture(SHARED_CACHE, SHARED_TARGETS);

    private final AnatomySnapshotCache cache;
    private final AnatomyTargetRegistry targets;

    public static AnatomyRenderCapture shared() { return SHARED; }

    /** Called once by the GameRenderer mixin at the start of each rendered frame. */
    public static long beginFrame() { return AnatomyFrameClock.advance(); }

    public static long currentFrame() { return AnatomyFrameClock.current(); }

    public AnatomyRenderCapture(AnatomySnapshotCache cache, AnatomyTargetRegistry targets) {
        if (cache == null || targets == null) throw new IllegalArgumentException("Cache and registry are required");
        this.cache = cache;
        this.targets = targets;
    }

    public void publish(Object entity, long frameId, AnatomyGeometry geometry) {
        if (entity == null || geometry == null) throw new IllegalArgumentException("Entity and geometry are required");
        AnatomyGeometry cached = cache.getOrCapture(entity, frameId, () -> geometry);
        targets.publish(entity, frameId, cached);
    }

    public AnatomyTargetRegistry targets() { return targets; }

    public void invalidate(Object entity) {
        cache.invalidate(entity);
        targets.invalidate(entity);
    }

    public void clear() {
        cache.clear();
        targets.clear();
    }
}
