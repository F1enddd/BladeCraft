package dev.bladecraft.cut;

/** The energy one contact of the blade has left; shared by every part that contact goes through. */
public final class Strike {
    /** A point of weapon attack damage removes about this many flesh voxels at reference speed. */
    private static final double ENERGY_PER_DAMAGE = 100;
    /** Blade speed, in screen heights per second, that gives a factor of 1. */
    private static final double REFERENCE_SPEED = 3;

    private double energy;

    public Strike(double energy) { this.energy = Math.max(0, energy); }

    /** @param speed screen heights per second */
    public static Strike of(double attackDamage, double speed) {
        double factor = Math.max(.35, Math.min(2, speed / REFERENCE_SPEED));
        return new Strike(attackDamage * ENERGY_PER_DAMAGE * factor);
    }

    public double energy() { return energy; }

    boolean spend(double cost) {
        if (cost > energy) return false;
        energy -= cost;
        return true;
    }
}
