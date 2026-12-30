package dev.bladecraft.anatomy;

/** Semantic body regions; profiles may use only the regions appropriate to a creature. */
public enum AnatomyRegion { HEAD, TORSO, PELVIS, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, WING, TAIL, LEG, ABDOMEN, CEPHALOTHORAX, SHELL, UNKNOWN;

    /** Region from a vanilla model part name, such as {@code right_hind_leg}; UNKNOWN if it names none. */
    public static AnatomyRegion fromPartName(String name) {
        String n = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        if (n.contains("head") || n.contains("hat") || n.contains("skull") || n.contains("jaw")) return HEAD;
        if (n.contains("body") || n.contains("torso") || n.contains("chest")) return TORSO;
        boolean left = n.contains("left"), right = n.contains("right");
        if (n.contains("arm")) return left ? LEFT_ARM : right ? RIGHT_ARM : UNKNOWN;
        if (n.contains("leg")) return left ? LEFT_LEG : right ? RIGHT_LEG : LEG;
        if (n.contains("tail")) return TAIL;
        if (n.contains("wing")) return WING;
        return UNKNOWN;
    }
}
