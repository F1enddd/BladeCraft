package dev.bladecraft.stroke;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Body parts touched by one swipe, per mob. One swipe often reaches the arm and the torso in
 * different frames, so regions add up while contacts keep following each other closely.
 */
final class ContactRegions<T> {
    /** A longer pause between contacts starts a new list. */
    static final double MERGE_SECONDS = .35;

    private static final class Swipe<T> {
        final Set<T> regions = new LinkedHashSet<>();
        double last;
    }

    private final Map<Integer, Swipe<T>> swipes = new HashMap<>();

    /** Records a contact and returns the regions that are new in this swipe, in order. */
    Set<T> add(int id, double now, Collection<T> touched) {
        Swipe<T> swipe = swipes.get(id);
        if (swipe == null || now - swipe.last > MERGE_SECONDS) swipes.put(id, swipe = new Swipe<>());
        swipe.last = now;
        Set<T> fresh = new LinkedHashSet<>();
        for (T region : touched) if (swipe.regions.add(region)) fresh.add(region);
        return fresh;
    }

    /** Everything the current swipe has touched on this mob. */
    Set<T> all(int id) {
        Swipe<T> swipe = swipes.get(id);
        return swipe == null ? Set.of() : swipe.regions;
    }

    void clear() { swipes.clear(); }
}
