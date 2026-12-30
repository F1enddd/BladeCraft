package dev.bladecraft.anatomy;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.bladecraft.anatomy.AnatomyMaterial.*;
import static dev.bladecraft.anatomy.AnatomyProfile.Rule;
import static dev.bladecraft.anatomy.AnatomyRegion.*;

/** Profiles by entity type id. Part names are those of the vanilla 1.21.1 models. */
public final class AnatomyProfiles {
    private static final Map<String, AnatomyProfile> PROFILES = new LinkedHashMap<>();
    private static final Rule HORN = new Rule(null, BONE);

    static {
        register(new AnatomyProfile("humanoid", FLESH, BONE, .4, Map.of()),
                "zombie", "husk", "drowned", "zombie_villager", "villager", "witch", "pillager", "vindicator",
                "evoker", "piglin", "piglin_brute", "zombified_piglin", "enderman");
        register(new AnatomyProfile("skeleton", BONE, null, 0, Map.of()),
                "skeleton", "stray", "bogged", "wither_skeleton");
        register(new AnatomyProfile("creeper", SLIME, null, 0, Map.of()), "creeper");
        register(new AnatomyProfile("slime", SLIME, null, 0, Map.of()), "slime");
        register(new AnatomyProfile("spider", CHITIN, FLESH, .6, Map.of(
                "body0", new Rule(CEPHALOTHORAX, null),
                "body1", new Rule(ABDOMEN, null))), "spider", "cave_spider");
        register(new AnatomyProfile("iron_golem", IRON, null, 0, Map.of()), "iron_golem");
        AnatomyProfile quadruped = new AnatomyProfile("quadruped", HIDE, BONE, .35, Map.of());
        register(quadruped, "cow", "mooshroom", "pig", "sheep", "horse", "donkey", "mule");
        PROFILES.put("quadruped", quadruped);
        register(new AnatomyProfile("horned", HIDE, BONE, .35, Map.of(
                "left_horn", HORN, "right_horn", HORN)), "goat", "hoglin", "zoglin");
        register(new AnatomyProfile("small_animal", FLESH, BONE, .35, Map.of()),
                "wolf", "fox", "cat", "ocelot", "rabbit", "polar_bear", "panda", "llama");
        register(new AnatomyProfile("chicken", FLESH, BONE, .3, Map.of("beak", new Rule(HEAD, BONE))), "chicken");
        register(new AnatomyProfile("turtle", FLESH, null, 0, Map.of(
                "body", new Rule(SHELL, BONE), "shell", new Rule(SHELL, BONE))), "turtle");
        // Bosses: their parts are named for anatomy the generic name rules do not know.
        register(new AnatomyProfile("wither", BONE, null, 0, Map.of(
                "shoulders", new Rule(TORSO, null), "ribcage", new Rule(TORSO, null))), "wither");
        register(new AnatomyProfile("warden", FLESH, BONE, .45, Map.of(
                "left_ribcage", new Rule(TORSO, BONE), "right_ribcage", new Rule(TORSO, BONE))), "warden");
    }

    private AnatomyProfiles() {}

    private static void register(AnatomyProfile profile, String... paths) {
        for (String path : List.of(paths)) PROFILES.put("minecraft:" + path, profile);
    }

    /** The registered profile, or null. */
    public static AnatomyProfile find(String entityId) { return PROFILES.get(entityId); }

    /** The registered profile, or a uniform body of the type's material. */
    public static AnatomyProfile forEntity(String entityId) {
        AnatomyProfile profile = find(entityId);
        return profile != null ? profile : uniform(AnatomyMaterial.forEntity(entityId));
    }

    public static AnatomyProfile uniform(AnatomyMaterial material) {
        return new AnatomyProfile("uniform", material, null, 0, Map.of());
    }

    public static Map<String, AnatomyProfile> all() { return new HashMap<>(PROFILES); }
}
