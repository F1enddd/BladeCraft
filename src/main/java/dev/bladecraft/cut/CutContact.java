package dev.bladecraft.cut;

import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Line-of-blade query against what is left of a mob. */
public final class CutContact {
    private CutContact() {}

    /** Whether the segment meets remaining material; {@code damage} may be null. */
    public static boolean touches(AnatomyGeometry geometry, BodyDamage damage, Vec3d from, Vec3d to) {
        List<AnatomyGeometry.Part> surfaces = new ArrayList<>();
        for (AnatomyGeometry.Part part : geometry.parts()) {
            if (damage == null || !part.voxelized() || damage.voxels(part.key()).isEmpty()) {
                surfaces.add(part);
                continue;
            }
            for (long voxel : PartVoxels.swept(part, from, to, to, from)) {
                if (!damage.voxels(part.key()).contains(voxel)) return true;
            }
        }
        return !surfaces.isEmpty() && new AnatomyGeometry(surfaces).raycastSegment(from, to).isPresent();
    }
}
