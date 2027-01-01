package dev.bladecraft.cut;

/**
 * What a sword can do to material. Independent of the vanilla attack damage, which only decides
 * the health a hit takes.
 *
 * @param cuttingPower energy of one contact at reference speed; a flesh voxel costs about 1
 * @param sharpness    divides the cost of every voxel
 * @param penetration  how many voxels deep one contact can go, measured from where it entered
 * @param durability   materials harder than this cost disproportionately more
 * @param severDepth   share of a cross-section the blade has to cut itself before the rest gives way
 */
public record WeaponProfile(double cuttingPower, double sharpness, int penetration, double durability,
                            double severDepth) {
    public WeaponProfile {
        if (!(cuttingPower > 0 && sharpness > 0 && penetration > 0 && durability > 0 && severDepth > 0
                && severDepth <= 1)) {
            throw new IllegalArgumentException("Weapon profile values must be positive");
        }
    }

    /** No limits of its own: the energy of the strike alone decides. */
    static final WeaponProfile UNLIMITED = new WeaponProfile(1, 1, Integer.MAX_VALUE, Double.MAX_VALUE, .6);
}
