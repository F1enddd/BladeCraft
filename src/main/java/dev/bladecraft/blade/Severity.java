package dev.bladecraft.blade;

/** How heavy a planned cut is for one target, counting the cuts planned before it. */
public enum Severity {
    /** A miss or a light wound. */
    WHITE,
    /** At least a third of the remaining health. */
    YELLOW,
    /** The target will not survive. */
    RED;

    public static Severity of(double plannedBefore, double damage, double health) {
        double left = health - plannedBefore;
        if (damage >= left) return RED;
        return damage * 3 >= left ? YELLOW : WHITE;
    }
}
