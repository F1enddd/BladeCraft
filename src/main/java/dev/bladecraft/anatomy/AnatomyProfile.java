package dev.bladecraft.anatomy;

import java.util.Map;
import java.util.Objects;

/**
 * What a creature is made of, part by part. Geometry always comes from the drawn model; the
 * profile only adds what the model cannot say: the region of a part with an uninformative name,
 * its material, and the material in the middle of a limb or trunk.
 *
 * @param surface      material of parts without a rule of their own
 * @param core         material along the long axis of limbs and trunk, or null for a uniform body
 * @param coreFraction size of that core as a fraction of the cross-section's width
 */
public record AnatomyProfile(String id, AnatomyMaterial surface, AnatomyMaterial core, double coreFraction,
                             Map<String, Rule> parts) {
    public AnatomyProfile {
        Objects.requireNonNull(id);
        Objects.requireNonNull(surface);
        parts = Map.copyOf(parts);
        if (coreFraction < 0 || coreFraction > 1) throw new IllegalArgumentException("coreFraction is 0..1");
    }

    /** For one vanilla part name; a null field keeps what the part would get anyway. */
    public record Rule(AnatomyRegion region, AnatomyMaterial material) {}
}
