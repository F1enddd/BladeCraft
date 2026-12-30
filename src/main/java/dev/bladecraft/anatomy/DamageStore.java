package dev.bladecraft.anatomy;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Damage of every mob cut in this world. Keyed by UUID, so a mob that leaves tracking range and
 * comes back keeps its wounds; bounded by forgetting the mob untouched for longest. Not saved.
 */
public final class DamageStore {
    public static final int MAX_MOBS = 64;
    private static final DamageStore SHARED = new DamageStore();

    private final Map<UUID, BodyDamage> mobs = new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<UUID, BodyDamage> eldest) { return size() > MAX_MOBS; }
    };

    private WeakReference<Object> world = new WeakReference<>(null);

    public static DamageStore shared() { return SHARED; }

    public BodyDamage of(UUID mob) { return mobs.computeIfAbsent(mob, id -> new BodyDamage()); }

    public Optional<BodyDamage> find(UUID mob) { return Optional.ofNullable(mobs.get(mob)); }

    /** Forgets everything when the client is in another world than at the last call, and says so. */
    public boolean enter(Object current) {
        if (world.get() == current) return false;
        world = new WeakReference<>(current);
        clear();
        return true;
    }

    public void clear() { mobs.clear(); }

    public int size() { return mobs.size(); }
}
