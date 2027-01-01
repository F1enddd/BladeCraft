package dev.bladecraft.stroke;

import java.util.HashSet;
import java.util.Set;

/**
 * One verdict per contact, taken at the moment the blade enters a hitbox, from the speed it
 * had before entering. Speeding up inside the hitbox never turns a slow touch into a cut.
 */
final class CutGate {
    private final Set<Integer> inside = new HashSet<>();
    private final Set<Integer> cut = new HashSet<>();

    /** True only on the entering frame of a contact that arrived fast enough. */
    boolean enter(int id, double speedBeforeEntry, double minSpeed) {
        boolean entered = inside.add(id) && speedBeforeEntry >= minSpeed;
        if (entered) cut.add(id);
        return entered;
    }

    /** True while the blade is still in the mob, whether or not the contact was accepted. */
    boolean isInside(int id) { return inside.contains(id); }

    /** True while a contact that was accepted on entry goes on. */
    boolean isCut(int id) { return cut.contains(id); }

    /** Contacts missing from {@code touched} are over: the next touch is judged anew. */
    void retain(Set<Integer> touched) {
        inside.retainAll(touched);
        cut.retainAll(touched);
    }

    void clear() {
        inside.clear();
        cut.clear();
    }
}
