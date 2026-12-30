package dev.bladecraft.anatomy;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Render-thread bridge between live entity model capture and blade narrow-phase queries.
 * Geometry registered here must already be in world coordinates.
 */
public final class AnatomyTargetRegistry {
    private final Map<Object, Entry> targets = new WeakHashMap<>();

    public void publish(Object entity, long frameId, AnatomyGeometry worldGeometry) {
        if (entity == null || worldGeometry == null) throw new IllegalArgumentException("Entity and geometry are required");
        targets.put(entity, new Entry(frameId, worldGeometry));
    }

    public Optional<AnatomyGeometry> find(Object entity, long frameId) {
        Entry entry = targets.get(entity);
        if (entry == null || entry.frameId != frameId) return Optional.empty();
        return Optional.of(entry.geometry);
    }

    public void invalidate(Object entity) {
        if (entity != null) targets.remove(entity);
    }

    public void clear() { targets.clear(); }

    public int size() { return targets.size(); }

    private record Entry(long frameId, AnatomyGeometry geometry) {}
}
