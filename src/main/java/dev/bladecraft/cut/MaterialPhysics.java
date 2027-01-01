package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyMaterial;

/** Cutting resistance and density per material. Tuning values, not yet balanced in game. */
public final class MaterialPhysics {
    private MaterialPhysics() {}

    /** Strike energy needed to remove one voxel. */
    public static double hardness(AnatomyMaterial material) {
        return switch (material) {
            case SLIME -> .5;
            case FLESH, UNKNOWN -> 1;
            case HIDE -> 1.5;
            case CHITIN -> 2;
            case BONE -> 3;
            case IRON -> 8;
        };
    }

    /** Mass of one cubic block of the material, in kilograms. */
    public static double density(AnatomyMaterial material) {
        return switch (material) {
            case SLIME -> 900;
            case FLESH, UNKNOWN, HIDE -> 1000;
            case CHITIN -> 700;
            case BONE -> 1800;
            case IRON -> 7800;
        };
    }
}
