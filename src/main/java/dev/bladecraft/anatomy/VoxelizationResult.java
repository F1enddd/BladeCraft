package dev.bladecraft.anatomy;

import java.util.List;

/** Immutable sparse set of occupied cubic surface cells. */
public record VoxelizationResult(double voxelSize, Bounds3d bounds, List<VoxelCell> cells,
                                 int testedCandidates) {
    public VoxelizationResult {
        if (!Double.isFinite(voxelSize) || voxelSize <= 0 || bounds == null || cells == null || testedCandidates < 0)
            throw new IllegalArgumentException("Invalid voxelization result");
        cells = List.copyOf(cells);
    }
    public long estimatedPayloadBytes() {
        // Approximate primitive payload only; excludes JVM collection/object headers.
        return (long) cells.size() * (3L * Double.BYTES + Double.BYTES + Integer.BYTES * 2L);
    }
}
