package dev.bladecraft.anatomy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Immutable posed surface snapshot. Bounds are broad-phase only when a triangle mesh is present. */
public record AnatomyGeometry(List<Part> parts) {
    public AnatomyGeometry { parts = List.copyOf(parts); }

    /**
     * @param key    identity of the model part, stable between snapshots; empty for plain fixtures
     * @param frame  where the part is, or null when it is not a vanilla model part
     * @param solids cuboids filling the part, in the coordinates of {@code frame}
     * @param core   material along the long axis of a limb or trunk, or null
     */
    public record Part(AnatomyRegion region, AnatomyMaterial material, Bounds3d bounds, List<Triangle3d> surface,
                       String key, PartFrame frame, List<Bounds3d> solids,
                       AnatomyMaterial core, double coreFraction) {
        public Part {
            if (region == null || material == null || bounds == null) throw new IllegalArgumentException("Part fields cannot be null");
            surface = surface == null ? List.of() : List.copyOf(surface);
            key = key == null ? "" : key;
            solids = solids == null ? List.of() : List.copyOf(solids);
        }
        public Part(AnatomyRegion region, AnatomyMaterial material, Bounds3d bounds, List<Triangle3d> surface) {
            this(region, material, bounds, surface, "", null, List.of(), null, 0);
        }
        /** Compatibility constructor for mathematical fixtures without an extracted render mesh. */
        public Part(AnatomyRegion region, AnatomyMaterial material, Bounds3d bounds) { this(region, material, bounds, List.of()); }

        /** Whether damage can be stored for this part. */
        public boolean voxelized() { return frame != null && !solids.isEmpty(); }

        /** Material at a point in part coordinates. */
        public AnatomyMaterial materialAt(Vec3d local) {
            if (core == null || !hasCore(region)) return material;
            for (Bounds3d solid : solids) if (solid.contains(local) && inCore(solid, local)) return core;
            return material;
        }

        private static boolean hasCore(AnatomyRegion region) {
            return switch (region) {
                case TORSO, PELVIS, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, LEG, TAIL -> true;
                default -> false;
            };
        }

        private boolean inCore(Bounds3d solid, Vec3d point) {
            double[] size = {solid.max().x() - solid.min().x(), solid.max().y() - solid.min().y(),
                    solid.max().z() - solid.min().z()};
            double[] offset = {point.x() - (solid.min().x() + solid.max().x()) / 2,
                    point.y() - (solid.min().y() + solid.max().y()) / 2,
                    point.z() - (solid.min().z() + solid.max().z()) / 2};
            int along = size[0] >= size[1] && size[0] >= size[2] ? 0 : size[1] >= size[2] ? 1 : 2;
            for (int axis = 0; axis < 3; axis++)
                if (axis != along && Math.abs(offset[axis]) > size[axis] * coreFraction / 2) return false;
            return true;
        }
    }

    /** Nearest exact surface contact. A mesh-backed part never confirms a hit from its enclosing AABB. */
    public Optional<Contact> raycast(Vec3d origin, Vec3d direction, double maxDistance) {
        if (origin == null || direction == null || !Double.isFinite(maxDistance) || maxDistance < 0 || direction.lengthSquared() < 1.0e-24) return Optional.empty();
        Vec3d unit = direction.normalized();
        List<Contact> contacts = new ArrayList<>();
        for (Part part : parts) {
            if (part.surface().isEmpty()) {
                // Bounds-only parts are reserved for unit fixtures/profile envelopes, not live ModelPart snapshots.
                part.bounds().intersectRay(origin, unit, maxDistance).ifPresent(hit -> contacts.add(
                        new Contact(this, part, hit.enter(), origin.add(unit.scale(hit.enter())), hit.enterNormal(), unit)));
            } else if (part.bounds().overlapsSegment(origin, unit, maxDistance)) {
                for (Triangle3d triangle : part.surface()) triangle.intersectRay(origin, unit, maxDistance)
                        .ifPresent(hit -> contacts.add(new Contact(this, part, hit.distance(), hit.point(), hit.normal(), unit)));
            }
        }
        return contacts.stream().min(Comparator.comparingDouble(Contact::distance));
    }

    /** Exact triangle-only raycast. Parts without extracted render surfaces are ignored. */
    public Optional<Contact> raycastSurfaceOnly(Vec3d origin, Vec3d direction, double maxDistance) {
        if (origin == null || direction == null || !Double.isFinite(maxDistance) || maxDistance < 0
                || direction.lengthSquared() < 1.0e-24) return Optional.empty();
        Vec3d unit = direction.normalized();
        List<Contact> contacts = new ArrayList<>();
        for (Part part : parts) {
            if (part.surface().isEmpty() || !part.bounds().overlapsSegment(origin, unit, maxDistance)) continue;
            for (Triangle3d triangle : part.surface()) {
                triangle.intersectRay(origin, unit, maxDistance).ifPresent(hit ->
                        contacts.add(new Contact(this, part, hit.distance(), hit.point(), hit.normal(), unit)));
            }
        }
        return contacts.stream().min(Comparator.comparingDouble(Contact::distance));
    }

    /**
     * The nearest triangle contact of <em>every</em> part the ray crosses, so that an arm in front
     * of the chest does not hide the chest. {@code unit} must be normalized.
     */
    public List<Contact> raycastSurfaceParts(Vec3d origin, Vec3d unit, double maxDistance) {
        List<Contact> contacts = new ArrayList<>();
        for (Part part : parts) {
            if (part.surface().isEmpty() || !part.bounds().overlapsSegment(origin, unit, maxDistance)) continue;
            Triangle3d.Hit nearest = null;
            for (Triangle3d triangle : part.surface()) {
                Triangle3d.Hit hit = triangle.intersectRay(origin, unit, maxDistance).orElse(null);
                if (hit != null && (nearest == null || hit.distance() < nearest.distance())) nearest = hit;
            }
            if (nearest != null) contacts.add(
                    new Contact(this, part, nearest.distance(), nearest.point(), nearest.normal(), unit));
        }
        return contacts;
    }

    /**
     * Builds sparse cubic surface cells for this posed snapshot. Resolution is
     * explicit and bounded by maxCandidates to prevent accidental full-body oversampling.
     */
    public VoxelizationResult voxelizeSurface(double voxelSize, int maxCandidates) {
        return CubicSurfaceVoxelizer.voxelize(this, voxelSize, maxCandidates);
    }

    /** Locally refines cubic surface cells near a focus area; all emitted cells remain cubes. */
    public VoxelizationResult voxelizeSurfaceAdaptive(double coarseVoxelSize, Bounds3d focusArea,
                                                       int refinementLevels, int maxCandidates) {
        return AdaptiveCubicSurfaceVoxelizer.voxelize(this, coarseVoxelSize, focusArea,
                refinementLevels, maxCandidates);
    }

    /** Broad-phase candidate query only; callers must perform a surface query before treating a candidate as hit. */
    public List<Part> query(Bounds3d area) { return parts.stream().filter(p -> p.bounds().intersects(area)).toList(); }

    /** Returns parts whose conservative bounds cross a plane; exact triangle-plane clipping is exposed separately. */
    public List<Part> query(Plane3d plane) {
        if (plane == null) return List.of();
        return parts.stream().filter(part -> plane.intersects(part.bounds())).toList();
    }

    public Optional<Contact> raycastSegment(Vec3d start, Vec3d end) {
        if (start == null || end == null) return Optional.empty();
        Vec3d delta = end.subtract(start);
        double length = delta.length();
        if (length < 1.0e-12) return Optional.empty();
        return raycast(start, delta.scale(1.0 / length), length);
    }

    public AnatomyGeometry transformed(Transform3d transform) {
        return new AnatomyGeometry(parts.stream().map(part -> {
            List<Triangle3d> mesh = part.surface().stream().map(t -> t.transformed(transform)).toList();
            // A transformed fixture loses its part frame: the frame belongs to the captured pose.
            return new Part(part.region(), part.material(), transform.transformBounds(part.bounds()), mesh,
                    part.key(), null, List.of(), part.core(), part.coreFraction());
        }).toList());
    }

    /**
     * A contact is tied to the exact immutable geometry instance that produced it.
     * This prevents a structurally identical snapshot from accepting stale contacts.
     */
    public record Contact(AnatomyGeometry snapshot, Part part, double distance,
                          Vec3d point, Vec3d normal, Vec3d direction) {
        public Contact {
            if (snapshot == null || part == null || point == null || normal == null || direction == null)
                throw new IllegalArgumentException("Contact fields cannot be null");
        }
    }
}
