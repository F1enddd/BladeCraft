package dev.bladecraft.anatomy;

import java.util.Optional;

/**
 * Connects a confirmed narrow-phase surface contact to local adaptive voxelization.
 * The focus bounds are expressed in the same coordinate space as the immutable geometry snapshot.
 */
public final class AnatomyContactVoxelizer {
    private AnatomyContactVoxelizer() {}

    /**
     * Refines surface cells only after the caller has obtained a real contact from this geometry.
     * A contact from another snapshot is rejected to avoid mixing stale pose coordinates.
     */
    public static Optional<ContactVoxelization> voxelizeConfirmedContact(
            AnatomyGeometry geometry,
            AnatomyGeometry.Contact contact,
            double coarseVoxelSize,
            double focusRadius,
            int refinementLevels,
            int maxCandidates) {
        if (geometry == null || contact == null) return Optional.empty();
        if (contact.snapshot() != geometry) return Optional.empty();
        if (!Double.isFinite(focusRadius) || focusRadius <= 0)
            throw new IllegalArgumentException("focusRadius must be finite and positive");

        Vec3d p = contact.point();
        Bounds3d focus = new Bounds3d(
                new Vec3d(p.x() - focusRadius, p.y() - focusRadius, p.z() - focusRadius),
                new Vec3d(p.x() + focusRadius, p.y() + focusRadius, p.z() + focusRadius));
        VoxelizationResult voxels = geometry.voxelizeSurfaceAdaptive(
                coarseVoxelSize, focus, refinementLevels, maxCandidates);
        return Optional.of(new ContactVoxelization(contact, focus, voxels));
    }

    public record ContactVoxelization(
            AnatomyGeometry.Contact contact,
            Bounds3d focusArea,
            VoxelizationResult voxelization) {}
}
