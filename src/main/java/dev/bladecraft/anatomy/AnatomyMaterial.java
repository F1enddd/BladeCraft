package dev.bladecraft.anatomy;

/** Geometry material classification, intentionally independent from Minecraft block materials. */
public enum AnatomyMaterial { FLESH, BONE, CHITIN, SLIME, IRON, HIDE, UNKNOWN;

    /** Material by entity type id. Exact paths for hides: "piglin" is not a pig. */
    public static AnatomyMaterial forEntity(String entityId) {
        String id = entityId == null ? "" : entityId.toLowerCase(java.util.Locale.ROOT);
        String path = id.substring(id.indexOf(':') + 1);
        if (path.contains("skeleton") || path.equals("stray") || path.equals("bogged")) return BONE;
        if (path.contains("spider")) return CHITIN;
        if (path.equals("creeper") || path.equals("slime")) return SLIME;
        if (path.equals("iron_golem")) return IRON;
        return switch (path) {
            case "cow", "mooshroom", "pig", "sheep", "horse", "donkey", "mule" -> HIDE;
            default -> FLESH;
        };
    }
}
