package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyMaterial;

/** The energy one contact of the blade has left; shared by every part that contact goes through. */
public final class Strike {
    /** Blade speed, in screen heights per second, that gives a factor of 1. */
    private static final double REFERENCE_SPEED = 3;

    private final WeaponProfile weapon;
    private double energy;

    public Strike(double energy) { this(energy, WeaponProfile.UNLIMITED); }

    private Strike(double energy, WeaponProfile weapon) {
        this.energy = Math.max(0, energy);
        this.weapon = weapon;
    }

    /** @param speed screen heights per second */
    public static Strike of(WeaponProfile weapon, double speed) {
        double factor = Math.max(.35, Math.min(2, speed / REFERENCE_SPEED));
        return new Strike(weapon.cuttingPower() * factor, weapon);
    }

    public double energy() { return energy; }

    WeaponProfile weapon() { return weapon; }

    /** Energy one voxel of the material takes from this weapon. */
    double cost(AnatomyMaterial material) {
        double hardness = MaterialPhysics.hardness(material);
        return hardness * Math.max(1, hardness / weapon.durability()) / weapon.sharpness();
    }

    boolean spend(double cost) {
        if (cost > energy) return false;
        energy -= cost;
        return true;
    }
}
