package dev.bladecraft.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tells apart the attacks made by the blade from all others. The client thread announces an
 * attack, the integrated server thread picks it up when it performs it. On a remote server
 * nothing picks it up: knockback and crit effects there are the server's decision.
 */
public final class BladeAttacks {
    private static final long VALID_NANOS = 2_000_000_000L;
    /** Game ticks the red overlay stays on a mob hit by the blade; vanilla shows it for 10. */
    public static final int FLASH_TICKS = 3;

    private record Key(UUID attacker, int target) {}

    private static final Map<Key, Long> announced = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> flashed = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> running = ThreadLocal.withInitial(() -> false);

    private BladeAttacks() {}

    public static void announce(UUID attacker, int target) {
        announced.put(new Key(attacker, target), System.nanoTime());
    }

    /** Server side, at the start of the attack. */
    public static void begin(UUID attacker, int target) {
        Long at = announced.remove(new Key(attacker, target));
        running.set(at != null && System.nanoTime() - at < VALID_NANOS);
    }

    public static void end() { running.set(false); }

    /** True on the thread that is performing a blade attack right now. */
    public static boolean running() { return running.get(); }

    /** Client side: remember that this mob's next damage flash comes from the blade. */
    public static void flash(int target, long gameTime) { flashed.put(target, gameTime); }

    /** True when the overlay of a blade hit has been shown long enough. */
    public static boolean flashOver(int target, long gameTime, int hurtTime, int hurtDuration) {
        Long at = flashed.get(target);
        if (at == null || gameTime - at > 20 || gameTime < at) return false;
        return hurtTime > 0 && hurtTime <= hurtDuration - FLASH_TICKS;
    }
}
