package dev.bladecraft.anatomy;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The voxels one mob has lost to the blade, per model part. Each voxel remembers the contact that
 * took it: for later contacts it is a cavity, while the contact still going on does not count its
 * own earlier frames as empty. Render thread only.
 */
public final class BodyDamage {
    /** About 1.5 MB; a full slice through a humanoid torso is a few hundred voxels. */
    public static final int MAX_VOXELS = 50_000;
    /** Passed as the running contact when the blade enters anew. */
    public static final int NEW_CONTACT = -1;

    private final Map<String, Long2IntOpenHashMap> parts = new LinkedHashMap<>();
    private static final int DETACHED = -2;
    private int contact, total, revision;

    public int beginContact() { return ++contact; }

    public int contact() { return contact; }

    /** Whether the voxel still holds material as seen by the running contact. */
    public boolean intact(String part, long voxel, int running) {
        Long2IntOpenHashMap stored = parts.get(part);
        if (stored == null) return true;
        int taken = stored.get(voxel); // contacts count from 1, so 0 means never taken
        return taken == 0 || taken == running;
    }

    /** Takes the voxels in the current contact; returns how many were new. */
    public int remove(String part, Collection<Long> voxels) {
        Long2IntOpenHashMap stored = parts.computeIfAbsent(part, key -> new Long2IntOpenHashMap());
        int added = 0;
        for (long voxel : voxels) {
            if (total >= MAX_VOXELS) break;
            if (stored.putIfAbsent(voxel, contact) == 0) {
                added++;
                total++;
                revision++;
            }
        }
        return added;
    }

    /** Takes one voxel in the current contact; false if it was already gone or the budget is full. */
    public boolean take(String part, long voxel) {
        if (total >= MAX_VOXELS) return false;
        if (parts.computeIfAbsent(part, key -> new Long2IntOpenHashMap()).putIfAbsent(voxel, contact) != 0) return false;
        total++;
        revision++;
        return true;
    }

    /**
     * Marks voxels that left the body with a fragment: unlike a cavity of the running contact, the
     * blade can never meet them again. Not limited by {@link #MAX_VOXELS}: a half-detached piece
     * would stay drawn.
     */
    public void detach(String part, LongCollection voxels) {
        Long2IntOpenHashMap stored = parts.computeIfAbsent(part, key -> new Long2IntOpenHashMap());
        for (LongIterator i = voxels.iterator(); i.hasNext(); ) {
            if (stored.put(i.nextLong(), DETACHED) == 0) total++;
        }
        revision++;
    }

    /** Voxels of one part taken by the running contact. */
    public LongList takenNow(String part) {
        LongList found = new LongArrayList();
        Long2IntOpenHashMap stored = parts.get(part);
        if (stored != null) for (var entry : stored.long2IntEntrySet()) {
            if (entry.getIntValue() == contact) found.add(entry.getLongKey());
        }
        return found;
    }

    /** Changes whenever voxels leave the body: drawn meshes are rebuilt from it. */
    public int revision() { return revision; }

    public LongSet voxels(String part) {
        Long2IntOpenHashMap stored = parts.get(part);
        return stored == null ? LongSets.EMPTY_SET : LongSets.unmodifiable(stored.keySet());
    }

    public Set<String> parts() { return Collections.unmodifiableSet(parts.keySet()); }

    public int size() { return total; }
}
