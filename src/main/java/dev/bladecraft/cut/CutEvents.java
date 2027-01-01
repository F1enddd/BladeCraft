package dev.bladecraft.cut;

import it.unimi.dsi.fastutil.longs.LongList;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Where later stages (animation, ragdoll) learn that a piece came off a mob. */
public final class CutEvents {
    public record Severed(UUID entity, Fragment fragment) {}

    /**
     * Voxels the blade took from one part, in that part's lattice, so that surface wounds can later
     * stick to the animated limb. Nothing listens yet.
     */
    public record Wounded(UUID entity, String part, LongList voxels) {}

    private static final List<Consumer<Severed>> LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Wounded>> WOUNDS = new CopyOnWriteArrayList<>();

    private CutEvents() {}

    /** @return removes the listener again */
    public static Runnable onSevered(Consumer<Severed> listener) {
        LISTENERS.add(listener);
        return () -> LISTENERS.remove(listener);
    }

    /** @return removes the listener again */
    public static Runnable onWounded(Consumer<Wounded> listener) {
        WOUNDS.add(listener);
        return () -> WOUNDS.remove(listener);
    }

    public static void wounded(UUID entity, String part, LongList voxels) {
        Wounded event = new Wounded(entity, part, voxels);
        for (Consumer<Wounded> listener : WOUNDS) listener.accept(event);
    }

    public static void severed(UUID entity, Fragment fragment) {
        Severed event = new Severed(entity, fragment);
        for (Consumer<Severed> listener : LISTENERS) listener.accept(event);
    }
}
