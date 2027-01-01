package dev.bladecraft.cut;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Profiles by item id. Other mods may {@link #register} their swords. Values are a first tuning. */
public final class WeaponProfiles {
    public static final WeaponProfile WOOD = new WeaponProfile(50, .8, 3, 1, .9);
    public static final WeaponProfile STONE = new WeaponProfile(110, .9, 6, 1.5, .8);
    public static final WeaponProfile IRON = new WeaponProfile(320, 1, 14, 3, .65);
    public static final WeaponProfile DIAMOND = new WeaponProfile(600, 1.15, 22, 5, .6);
    public static final WeaponProfile NETHERITE = new WeaponProfile(900, 1.25, 32, 6, .55);
    /** Keen but soft. */
    public static final WeaponProfile GOLD = new WeaponProfile(70, 1.1, 5, 1, .85);

    private static final Map<String, WeaponProfile> BY_ITEM = new ConcurrentHashMap<>(Map.of(
            "minecraft:wooden_sword", WOOD, "minecraft:stone_sword", STONE, "minecraft:iron_sword", IRON,
            "minecraft:diamond_sword", DIAMOND, "minecraft:netherite_sword", NETHERITE,
            "minecraft:golden_sword", GOLD));

    private WeaponProfiles() {}

    public static void register(String itemId, WeaponProfile profile) { BY_ITEM.put(itemId, profile); }

    /** The registered profile; an unknown sword is placed by its attack damage. */
    public static WeaponProfile of(String itemId, double attackDamage) {
        WeaponProfile known = BY_ITEM.get(itemId);
        if (known != null) return known;
        if (attackDamage <= 4.5) return WOOD;
        if (attackDamage <= 5.5) return STONE;
        if (attackDamage <= 6.5) return IRON;
        return attackDamage <= 7.5 ? DIAMOND : NETHERITE;
    }
}
