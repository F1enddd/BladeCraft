package dev.bladecraft.anatomy;

import java.util.*;

/**
 * Locally adaptive sparse surface voxelizer. The coarse lattice covers the
 * complete posed surface; only surface cells intersecting the focus bounds
 * are recursively split. Every emitted cell remains a true cube.
 */
public final class AdaptiveCubicSurfaceVoxelizer {
    private AdaptiveCubicSurfaceVoxelizer() {}

    public static VoxelizationResult voxelize(AnatomyGeometry geometry, double coarseSize,
                                               Bounds3d focus, int refinementLevels,
                                               int maxCandidates) {
        if (geometry == null || !Double.isFinite(coarseSize) || coarseSize <= 0 || focus == null
                || refinementLevels < 0 || refinementLevels > 8 || maxCandidates <= 0)
            throw new IllegalArgumentException("Invalid adaptive voxelization arguments");
        Set<CellKey> occupied = new HashSet<>();
        List<VoxelCell> cells = new ArrayList<>();
        Bounds3d total = null;
        Counter counter = new Counter(maxCandidates);
        for (AnatomyGeometry.Part part : geometry.parts()) {
            if (part.surface().isEmpty()) continue;
            total = total == null ? part.bounds() : union(total, part.bounds());
            for (Triangle3d triangle : part.surface()) {
                Bounds3d tb = triangle.bounds();
                int minX = floor(tb.min().x(), coarseSize), minY = floor(tb.min().y(), coarseSize), minZ = floor(tb.min().z(), coarseSize);
                int maxX = floor(tb.max().x(), coarseSize), maxY = floor(tb.max().y(), coarseSize), maxZ = floor(tb.max().z(), coarseSize);
                long candidates = (long)(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1);
                if (candidates < 0 || candidates > maxCandidates - counter.tested)
                    throw new IllegalArgumentException("Voxelization candidate budget exceeded: " + maxCandidates);
                for (int x=minX;x<=maxX;x++) for (int y=minY;y<=maxY;y++) for (int z=minZ;z<=maxZ;z++) {
                    Vec3d min = new Vec3d(x*coarseSize,y*coarseSize,z*coarseSize);
                    emitIfIntersecting(triangle, min, coarseSize, 0, focus, refinementLevels,
                            part, occupied, cells, counter);
                }
            }
        }
        cells.sort(Comparator.comparingDouble((VoxelCell v)->v.min().x())
                .thenComparingDouble(v->v.min().y()).thenComparingDouble(v->v.min().z())
                .thenComparingDouble(VoxelCell::size).thenComparing(v->v.region().ordinal()));
        if (total == null) total = new Bounds3d(new Vec3d(0,0,0),new Vec3d(0,0,0));
        return new VoxelizationResult(coarseSize, total, cells, counter.tested);
    }

    private static void emitIfIntersecting(Triangle3d triangle, Vec3d min, double size, int depth,
                                           Bounds3d focus, int maxDepth, AnatomyGeometry.Part part,
                                           Set<CellKey> occupied, List<VoxelCell> cells, Counter counter) {
        counter.increment();
        if (!CubicSurfaceVoxelizer.triangleIntersectsCube(triangle.a(),triangle.b(),triangle.c(),min,size)) return;
        Bounds3d cellBounds = new Bounds3d(min,min.add(new Vec3d(size,size,size)));
        if (depth < maxDepth && cellBounds.intersects(focus)) {
            double child = size * .5;
            for(int x=0;x<2;x++) for(int y=0;y<2;y++) for(int z=0;z<2;z++) {
                Vec3d childMin=min.add(new Vec3d(x*child,y*child,z*child));
                emitIfIntersecting(triangle,childMin,child,depth+1,focus,maxDepth,part,occupied,cells,counter);
            }
            return;
        }
        CellKey key = new CellKey(min.x(),min.y(),min.z(),size,part.region(),part.material());
        if (occupied.add(key)) cells.add(new VoxelCell(min,size,part.region(),part.material()));
    }

    private static int floor(double v,double s) { return (int)Math.floor(v/s); }
    private static Bounds3d union(Bounds3d a,Bounds3d b) {
        return new Bounds3d(Vec3d.min(a.min(),b.min()),Vec3d.max(a.max(),b.max()));
    }
    private record CellKey(double x,double y,double z,double size,AnatomyRegion region,AnatomyMaterial material) {}
    private static final class Counter {
        final int limit; int tested;
        Counter(int limit){this.limit=limit;}
        void increment(){ if(++tested>limit) throw new IllegalArgumentException("Voxelization candidate budget exceeded: "+limit); }
    }
}
