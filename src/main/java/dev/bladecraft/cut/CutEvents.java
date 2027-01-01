package dev.bladecraft.cut;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Where later stages (animation, ragdoll) learn that a piece came off a mob. */
public final class CutEvents {
    public record Severed(UUID entity, Fragment fragment) {}

    private static final List<Consumer<Severed>> LISTENERS = new CopyOnWriteArrayList<>();

    private CutEvents() {}

    /** @return removes the listener again */
    public static Runnable onSevered(Consumer<Severed> listener) {
        LISTENERS.add(listener);
        return () -> LISTENERS.remove(listener);
    }

    public static void severed(UUID entity, Fragment fragment) {
        Severed event = new Severed(entity, fragment);
        for (Consumer<Severed> listener : LISTENERS) listener.accept(event);
    }
}
