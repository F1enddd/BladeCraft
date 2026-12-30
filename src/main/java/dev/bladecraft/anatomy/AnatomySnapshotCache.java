package dev.bladecraft.anatomy;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Render-thread cache for posed anatomy snapshots.
 *
 * <p>A living model is posed during rendering. Re-extracting all cube polygons for every
 * blade sweep sample is wasteful, so callers share one immutable snapshot per entity/tick.
 * The weak keys avoid retaining removed entities. This class is intentionally not internally
 * synchronized: model traversal and use must remain on the client render thread.
 */
public final class AnatomySnapshotCache {
    private final Map<Object, Entry> entries = new WeakHashMap<>();

    public AnatomyGeometry getOrCapture(Object entity, long frameId, Supplier<AnatomyGeometry> capture) {
        if (entity == null) throw new IllegalArgumentException("entity cannot be null");
        if (capture == null) throw new IllegalArgumentException("capture cannot be null");
        Entry existing = entries.get(entity);
        if (existing != null && existing.frameId == frameId) return existing.geometry;

        AnatomyGeometry geometry = capture.get();
        if (geometry == null) throw new IllegalStateException("Anatomy capture returned null");
        entries.put(entity, new Entry(frameId, geometry));
        return geometry;
    }

    public void invalidate(Object entity) {
        if (entity != null) entries.remove(entity);
    }

    public void clear() {
        entries.clear();
    }

    /** Number of currently reachable entity entries; mainly useful for diagnostics and tests. */
    public int size() {
        return entries.size();
    }

    private record Entry(long frameId, AnatomyGeometry geometry) {}
}
