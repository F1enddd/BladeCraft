package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.PartFrame;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Turns the voxels a blade passed through into damage. Carving and plane cutting work on the same
 * lattice: the strike removes what it can pay for, finishes the cut along the blade plane if it is
 * already deep enough, and whatever lost its connection to the body comes off as a fragment.
 */
public final class CuttingEngine {
    /** Smaller pieces are crumbs: removed without a fragment. */
    static final int MIN_FRAGMENT = 8;
    /** A blade moving closer to its own axis than this (sine of the angle) stabs, it does not slice. */
    private static final double MIN_SLICE = .5;

    private CuttingEngine() {}

    /** The blade at the start and end of a movement, world coordinates, and how long it took. */
    public record Sweep(Vec3d gripFrom, Vec3d tipFrom, Vec3d gripTo, Vec3d tipTo, double seconds) {}

    public record Result(int removed, boolean planeCut, List<Fragment> fragments) {
        static final Result NOTHING = new Result(0, false, List.of());
    }

    /**
     * @param swept voxels of the part the blade passed through, as found by {@link PartVoxels#swept}
     */
    public static Result apply(BodyDamage damage, AnatomyGeometry.Part part, Collection<Long> swept,
                               Sweep sweep, Strike strike) {
        if (swept.isEmpty() || !part.voxelized()) return Result.NOTHING;
        PartGrid grid = PartGrid.of(part.solids());
        if (grid == null) return Result.NOTHING;
        String key = part.key();
        PartFrame frame = part.frame();
        Vec3d gripA = frame.toLocal(sweep.gripFrom()), tipA = frame.toLocal(sweep.tipFrom());
        Vec3d gripB = frame.toLocal(sweep.gripTo()), tipB = frame.toLocal(sweep.tipTo());
        Vec3d motion = tipB.subtract(tipA).add(gripB.subtract(gripA));

        int removed = carve(damage, part, grid, swept, motion, strike);

        boolean planeCut = false;
        // Area vector of the whole swept quad: right also when the blade pivots rather than translates.
        Vec3d normal = tipA.subtract(gripA).cross(tipB.subtract(gripA))
                .add(tipB.subtract(gripA).cross(gripB.subtract(gripA)));
        double scale = tipB.subtract(gripB).length() * motion.length();
        if (scale > 1.0e-12 && normal.length() / scale >= MIN_SLICE) {
            int finished = finishPlane(damage, part, grid, normal.normalized(), strike);
            planeCut = finished > 0;
            removed += finished;
        }
        if (removed == 0) return Result.NOTHING;
        return new Result(removed, planeCut, separate(damage, part, grid, sweep));
    }

    /** Removes swept voxels, entry side first, for as long as the strike can pay for them. */
    private static int carve(BodyDamage damage, AnatomyGeometry.Part part, PartGrid grid, Collection<Long> swept,
                             Vec3d motion, Strike strike) {
        LongSet gone = damage.voxels(part.key());
        List<Long> order = new ArrayList<>();
        for (long voxel : swept) {
            int index = grid.index(voxel);
            if (index >= 0 && grid.solid.get(index) && !gone.contains(voxel)) order.add(voxel);
        }
        order.sort(Comparator.comparingDouble(voxel -> PartVoxels.center(voxel).dot(motion)));
        int removed = 0;
        for (long voxel : order) {
            double cost = strike.cost(part.materialAt(PartVoxels.center(voxel)));
            if (!strike.spend(cost)) break;
            if (damage.take(part.key(), voxel)) removed++;
        }
        return removed;
    }

    /**
     * Cuts through what is left of the cross-section when this contact has already swept most of it.
     * Only material connected to the wound within the plane is touched.
     */
    static int finishPlane(BodyDamage damage, AnatomyGeometry.Part part, PartGrid grid, Vec3d n,
                                   Strike strike) {
        LongList taken = damage.takenNow(part.key());
        if (taken.isEmpty()) return 0;
        Vec3d sum = new Vec3d(0, 0, 0);
        for (long voxel : taken) sum = sum.add(PartVoxels.center(voxel));
        Vec3d origin = sum.scale(1.0 / taken.size());
        // Half the diagonal of a voxel seen along n: a slab this thick has no face-to-face leaks.
        double half = PartVoxels.SIZE / 2 * (Math.abs(n.x()) + Math.abs(n.y()) + Math.abs(n.z())) + 1.0e-9;

        BitSet seen = new BitSet();
        IntArrayList queue = new IntArrayList();
        int done = 0;
        for (long voxel : taken) {
            int index = grid.index(voxel);
            if (index < 0 || Math.abs(PartVoxels.center(voxel).subtract(origin).dot(n)) > half) continue;
            seen.set(index);
            queue.add(index);
            done++;
        }
        LongSet gone = damage.voxels(part.key());
        LongList rest = new LongArrayList();
        double cost = 0;
        for (int head = 0; head < queue.size(); head++) {
            int index = queue.getInt(head);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                int next = grid.neighbour(index, dx, dy, dz);
                if (next < 0 || seen.get(next) || !grid.solid.get(next)) continue;
                long voxel = grid.key(next);
                Vec3d center = PartVoxels.center(voxel);
                if (gone.contains(voxel) || Math.abs(center.subtract(origin).dot(n)) > half) continue;
                seen.set(next);
                queue.add(next);
                rest.add(voxel);
                cost += strike.cost(part.materialAt(center));
            }
        }
        if (rest.isEmpty() || done < strike.weapon().severDepth() * (done + rest.size()) || !strike.spend(cost)) return 0;
        int removed = 0;
        for (long voxel : rest) if (damage.take(part.key(), voxel)) removed++;
        return removed;
    }

    /**
     * Detaches what no longer hangs on. Of each piece the undamaged part consisted of, the remainder
     * nearest the part's pivot stays: the pivot is where the part joins the body.
     */
    static List<Fragment> separate(BodyDamage damage, AnatomyGeometry.Part part, PartGrid grid, Sweep sweep) {
        LongSet gone = damage.voxels(part.key());
        BitSet present = (BitSet) grid.solid.clone();
        for (long voxel : gone) {
            int index = grid.index(voxel);
            if (index >= 0) present.clear(index);
        }
        List<Fragment> fragments = new ArrayList<>();
        for (IntArrayList whole : components(grid, grid.solid)) {
            BitSet left = new BitSet();
            for (int index : whole.toIntArray()) if (present.get(index)) left.set(index);
            List<IntArrayList> pieces = components(grid, left);
            if (pieces.size() < 2) continue;
            IntArrayList anchor = null;
            double nearest = Double.MAX_VALUE;
            for (IntArrayList piece : pieces) {
                for (int i = 0; i < piece.size(); i++) {
                    double distance = PartVoxels.center(grid.key(piece.getInt(i))).lengthSquared();
                    if (distance < nearest) {
                        nearest = distance;
                        anchor = piece;
                    }
                }
            }
            for (IntArrayList piece : pieces) {
                if (piece == anchor) continue;
                LongOpenHashSet voxels = new LongOpenHashSet(piece.size());
                for (int i = 0; i < piece.size(); i++) voxels.add(grid.key(piece.getInt(i)));
                damage.detach(part.key(), voxels);
                if (voxels.size() >= MIN_FRAGMENT) fragments.add(fragment(part, voxels, sweep));
            }
        }
        return fragments;
    }

    /** Face-connected components of the set cells. */
    private static List<IntArrayList> components(PartGrid grid, BitSet cells) {
        List<IntArrayList> found = new ArrayList<>();
        BitSet seen = new BitSet();
        for (int start = cells.nextSetBit(0); start >= 0; start = cells.nextSetBit(start + 1)) {
            if (seen.get(start)) continue;
            IntArrayList component = new IntArrayList();
            component.add(start);
            seen.set(start);
            for (int head = 0; head < component.size(); head++) {
                int index = component.getInt(head);
                for (int face = 0; face < 6; face++) {
                    int step = (face & 1) == 0 ? -1 : 1;
                    int next = grid.neighbour(index, face / 2 == 0 ? step : 0, face / 2 == 1 ? step : 0,
                            face / 2 == 2 ? step : 0);
                    if (next < 0 || seen.get(next) || !cells.get(next)) continue;
                    seen.set(next);
                    component.add(next);
                }
            }
            found.add(component);
        }
        return found;
    }

    private static Fragment fragment(AnatomyGeometry.Part part, LongSet voxels, Sweep sweep) {
        double cell = PartVoxels.SIZE * PartVoxels.SIZE * PartVoxels.SIZE;
        double mass = 0;
        Vec3d weighted = new Vec3d(0, 0, 0), min = null, max = null;
        for (long voxel : voxels) {
            Vec3d center = PartVoxels.center(voxel);
            double m = cell * MaterialPhysics.density(part.materialAt(center));
            mass += m;
            weighted = weighted.add(center.scale(m));
            min = min == null ? center : Vec3d.min(min, center);
            max = max == null ? center : Vec3d.max(max, center);
        }
        Vec3d local = weighted.scale(1 / mass), world = part.frame().toWorld(local);
        double half = PartVoxels.SIZE / 2;
        Vec3d extents = max.subtract(min).scale(.5).add(new Vec3d(half, half, half));
        // The blade drags the piece along; a heavy piece takes less of its speed.
        Vec3d blade = sweep.seconds() > 0
                ? sweep.tipTo().subtract(sweep.tipFrom()).add(sweep.gripTo().subtract(sweep.gripFrom()))
                        .scale(.5 / sweep.seconds())
                : new Vec3d(0, 0, 0);
        Vec3d velocity = blade.scale(.3 * 4 / (4 + mass));
        Vec3d arm = world.subtract(sweep.gripTo().add(sweep.tipTo()).scale(.5));
        Vec3d spin = arm.cross(velocity).scale(1 / (arm.lengthSquared() + .25));
        return new Fragment(part.key(), part.region(), voxels, mass, world, local, extents, velocity, spin);
    }
}
