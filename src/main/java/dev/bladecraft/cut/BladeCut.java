package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.PartFrame;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One contact of the blade with one mob: its energy and what it has done to each part so far. The
 * blade asks it to clear every step of its way; what is not removed stays solid.
 */
public final class BladeCut {
    /** Voxels farther than this from one plane (RMS) were cut along a curve: nothing snaps. */
    private static final double FLAT = 1.5 * PartVoxels.SIZE;

    private final BodyDamage damage;
    private final Strike strike;
    private final Map<String, PartCut> parts = new LinkedHashMap<>();
    private boolean wounded;

    /** What happened to one part since the last {@link #finish}. */
    private static final class PartCut {
        AnatomyGeometry.Part part;
        /** Where and which way the contact entered this part, part coordinates. */
        Vec3d entryMotion;
        double entry;
        /** Sum of the area vectors of the swept blade surface: the normal of the cut. */
        Vec3d area = new Vec3d(0, 0, 0);
        double sweptArea;
        final LongList fresh = new LongArrayList();
    }

    public record PartResult(AnatomyGeometry.Part part, LongList removed, boolean planeCut,
                             List<Fragment> fragments) {}

    public BladeCut(BodyDamage damage, Strike strike) {
        this.damage = damage;
        this.strike = strike;
        damage.beginContact();
    }

    public Strike strike() { return strike; }

    /**
     * Removes what the blade passes through while moving between two poses, entry side first, as
     * far as energy and penetration allow.
     *
     * @return true when nothing of this part is left in the way
     */
    public boolean advance(AnatomyGeometry.Part part, CuttingEngine.Sweep step) {
        var swept = PartVoxels.swept(part, step.gripFrom(), step.tipFrom(), step.gripTo(), step.tipTo());
        var gone = damage.voxels(part.key());
        List<Long> way = new ArrayList<>();
        for (long voxel : swept) if (!gone.contains(voxel)) way.add(voxel);
        if (way.isEmpty()) return true;

        PartFrame frame = part.frame();
        Vec3d gripA = frame.toLocal(step.gripFrom()), tipA = frame.toLocal(step.tipFrom());
        Vec3d gripB = frame.toLocal(step.gripTo()), tipB = frame.toLocal(step.tipTo());
        Vec3d motion = tipB.subtract(tipA).add(gripB.subtract(gripA));
        way.sort(Comparator.comparingDouble(voxel -> PartVoxels.center(voxel).dot(motion)));

        PartCut cut = parts.computeIfAbsent(part.key(), key -> new PartCut());
        cut.part = part;
        if (cut.entryMotion == null && motion.lengthSquared() > 1.0e-18) {
            cut.entryMotion = motion.normalized();
            cut.entry = Double.MAX_VALUE;
            for (long voxel : way) cut.entry = Math.min(cut.entry, PartVoxels.center(voxel).dot(cut.entryMotion));
        }
        double deepest = strike.weapon().penetration() * PartVoxels.SIZE;
        boolean clear = true;
        int removed = 0;
        for (long voxel : way) {
            Vec3d center = PartVoxels.center(voxel);
            if (cut.entryMotion != null && center.dot(cut.entryMotion) - cut.entry >= deepest - 1.0e-9) {
                clear = false;
                continue;
            }
            double cost = strike.cost(part.materialAt(center));
            if (!strike.spend(cost)) {
                // Every accepted contact leaves a mark, even a weak blade on a hard body.
                if (wounded) {
                    clear = false;
                    break;
                }
                strike.spend(strike.energy());
            }
            if (!damage.take(part.key(), voxel)) {
                clear = false;
                continue;
            }
            wounded = true;
            cut.fresh.add(voxel);
            removed++;
        }
        if (removed > 0) {
            Vec3d area = tipA.subtract(gripA).cross(tipB.subtract(gripA))
                    .add(tipB.subtract(gripA).cross(gripB.subtract(gripA)));
            cut.sweptArea += area.length();
            cut.area = cut.area.dot(area) < 0 ? cut.area.subtract(area) : cut.area.add(area);
        }
        return clear;
    }

    /**
     * Once a frame: finishes cuts that are deep enough and drops what lost its connection.
     *
     * @param movement the blade's whole movement of the frame, for the velocity of fragments
     */
    public List<PartResult> finish(CuttingEngine.Sweep movement) {
        List<PartResult> results = new ArrayList<>();
        parts.forEach((key, cut) -> {
            if (cut.fresh.isEmpty()) return;
            PartGrid grid = PartGrid.of(cut.part.solids());
            if (grid == null) return;
            int finished = 0;
            // A slice has a consistent surface; a thrust or a twisting path has not.
            if (cut.area.length() >= .5 * cut.sweptArea && cut.area.lengthSquared() > 1.0e-18) {
                Vec3d normal = cut.area.normalized();
                if (flat(damage.takenNow(key), normal)) {
                    finished = CuttingEngine.finishPlane(damage, cut.part, grid, normal, strike);
                }
            }
            results.add(new PartResult(cut.part, new LongArrayList(cut.fresh), finished > 0,
                    CuttingEngine.separate(damage, cut.part, grid, movement)));
            cut.fresh.clear();
        });
        return results;
    }

    /** Whether the voxels lie near the plane of that normal through their centroid. */
    private static boolean flat(LongList voxels, Vec3d normal) {
        if (voxels.isEmpty()) return false;
        double sum = 0, squares = 0;
        for (long voxel : voxels) {
            double d = PartVoxels.center(voxel).dot(normal);
            sum += d;
            squares += d * d;
        }
        double mean = sum / voxels.size();
        return Math.sqrt(Math.max(0, squares / voxels.size() - mean * mean)) <= FLAT;
    }
}
