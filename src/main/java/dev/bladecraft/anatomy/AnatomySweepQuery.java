package dev.bladecraft.anatomy;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Sampled narrow-phase query for a blade segment moving between two poses.
 *
 * <p>Each temporal sample casts several rays along the blade against the extracted triangle
 * surface. Entity AABBs are deliberately not used to confirm contact. This is a bounded,
 * deterministic approximation of the swept blade surface; callers can raise sample counts
 * for faster or wider strokes.
 */
public final class AnatomySweepQuery {
    private AnatomySweepQuery() {}

    /** Widest gap between lanes; a skeleton limb is 0.125 blocks thick. */
    private static final double LANE_SPACING = 0.06;

    /** Lanes needed so that a thin limb cannot pass between two of them. */
    public static int lanesFor(Vec3d grip, Vec3d tip) {
        return Math.max(6, (int) Math.ceil(tip.subtract(grip).length() / LANE_SPACING) + 1);
    }

    /** The earliest contact of the sweep, whatever the body region. */
    public static Optional<SweepContact> query(AnatomyGeometry geometry,
                                                Vec3d previousGrip, Vec3d previousTip,
                                                Vec3d currentGrip, Vec3d currentTip,
                                                int temporalSteps, int bladeLanes) {
        return queryRegions(geometry, previousGrip, previousTip, currentGrip, currentTip,
                temporalSteps, bladeLanes, false).values().stream().findFirst();
    }

    /**
     * The earliest contact with each body region the blade crosses, ordered by time.
     *
     * @param resting also test the blade segment itself in each sampled pose, so that a blade lying
     *                on a limb without moving counts as touching it
     */
    public static Map<AnatomyRegion, SweepContact> queryRegions(AnatomyGeometry geometry,
                                                Vec3d previousGrip, Vec3d previousTip,
                                                Vec3d currentGrip, Vec3d currentTip,
                                                int temporalSteps, int bladeLanes, boolean resting) {
        if (geometry == null || previousGrip == null || previousTip == null
                || currentGrip == null || currentTip == null) return Map.of();
        if (temporalSteps < 1 || bladeLanes < 2) throw new IllegalArgumentException("Need at least one temporal step and two blade lanes");

        Map<AnatomyRegion, SweepContact> found = new EnumMap<>(AnatomyRegion.class);
        for (int timeIndex = 0; timeIndex < temporalSteps; timeIndex++) {
            double t0 = timeIndex / (double) temporalSteps;
            double t1 = (timeIndex + 1) / (double) temporalSteps;
            Vec3d oldGrip = lerp(previousGrip, currentGrip, t0);
            Vec3d oldTip = lerp(previousTip, currentTip, t0);
            Vec3d newGrip = lerp(previousGrip, currentGrip, t1);
            Vec3d newTip = lerp(previousTip, currentTip, t1);

            for (int lane = 0; lane < bladeLanes; lane++) {
                double alongBlade = lane / (double) (bladeLanes - 1);
                Vec3d from = lerp(oldGrip, oldTip, alongBlade);
                Vec3d movement = lerp(newGrip, newTip, alongBlade).subtract(from);
                double distance = movement.length();
                if (distance < 1.0e-9) continue;
                for (AnatomyGeometry.Contact contact : geometry.raycastSurfaceParts(
                        from, movement.scale(1.0 / distance), distance)) {
                    keepEarliest(found, new SweepContact(contact,
                            t0 + (t1 - t0) * (contact.distance() / distance), alongBlade));
                }
            }
            if (!resting) continue;
            Vec3d blade = newTip.subtract(newGrip);
            double length = blade.length();
            if (length < 1.0e-9) continue;
            for (AnatomyGeometry.Contact contact : geometry.raycastSurfaceParts(
                    newGrip, blade.scale(1.0 / length), length)) {
                keepEarliest(found, new SweepContact(contact, t1, contact.distance() / length));
            }
        }
        Map<AnatomyRegion, SweepContact> ordered = new LinkedHashMap<>();
        found.values().stream().sorted(Comparator.comparingDouble(SweepContact::temporalFraction))
                .forEach(hit -> ordered.put(hit.contact().part().region(), hit));
        return ordered;
    }

    private static void keepEarliest(Map<AnatomyRegion, SweepContact> found, SweepContact candidate) {
        found.merge(candidate.contact().part().region(), candidate,
                (old, next) -> next.temporalFraction() < old.temporalFraction() ? next : old);
    }

    private static Vec3d lerp(Vec3d a, Vec3d b, double t) {
        return a.add(b.subtract(a).scale(t));
    }

    public record SweepContact(AnatomyGeometry.Contact contact, double temporalFraction, double bladeFraction) {}
}
