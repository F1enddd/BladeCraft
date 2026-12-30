package dev.bladecraft.anatomy;

import java.util.*;

/**
 * Sparse surface voxelizer. Occupied cells are axis-aligned cubes in the same
 * coordinate space as the input posed triangles. It does not create blocks or
 * entities. Triangle/cube overlap uses the separating-axis theorem.
 */
public final class CubicSurfaceVoxelizer {
    private static final double EPS = 1.0e-9;
    private CubicSurfaceVoxelizer() {}

    public static VoxelizationResult voxelize(AnatomyGeometry geometry, double voxelSize, int maxCandidates) {
        if (geometry == null || !Double.isFinite(voxelSize) || voxelSize <= 0 || maxCandidates <= 0)
            throw new IllegalArgumentException("Invalid voxelization arguments");
        List<VoxelCell> cells = new ArrayList<>();
        Set<CellKey> occupied = new HashSet<>();
        Bounds3d total = null;
        int tested = 0;
        for (AnatomyGeometry.Part part : geometry.parts()) {
            if (part.surface().isEmpty()) continue;
            total = total == null ? part.bounds() : union(total, part.bounds());
            for (Triangle3d tri : part.surface()) {
                Bounds3d b = tri.bounds();
                int minX = floorIndex(b.min().x(), voxelSize), minY = floorIndex(b.min().y(), voxelSize), minZ = floorIndex(b.min().z(), voxelSize);
                int maxX = floorIndex(b.max().x(), voxelSize), maxY = floorIndex(b.max().y(), voxelSize), maxZ = floorIndex(b.max().z(), voxelSize);
                long candidates = (long)(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1);
                if (candidates < 0 || tested + candidates > maxCandidates)
                    throw new IllegalArgumentException("Voxelization candidate budget exceeded: " + maxCandidates);
                Vec3d a=tri.a(), c=tri.b(), d=tri.c();
                for(int x=minX;x<=maxX;x++) for(int y=minY;y<=maxY;y++) for(int z=minZ;z<=maxZ;z++) {
                    tested++;
                    Vec3d lo=new Vec3d(x*voxelSize,y*voxelSize,z*voxelSize);
                    if (triangleIntersectsCube(a,c,d,lo,voxelSize)) {
                        CellKey key=new CellKey(x,y,z,part.region(),part.material());
                        if(occupied.add(key)) cells.add(new VoxelCell(lo,voxelSize,part.region(),part.material()));
                    }
                }
            }
        }
        cells.sort(Comparator.comparingDouble((VoxelCell v)->v.min().x())
                .thenComparingDouble(v->v.min().y()).thenComparingDouble(v->v.min().z())
                .thenComparing(v->v.region().ordinal()));
        if(total==null) total=new Bounds3d(new Vec3d(0,0,0),new Vec3d(0,0,0));
        return new VoxelizationResult(voxelSize,total,cells,tested);
    }

    private static int floorIndex(double value,double size) { return (int)Math.floor(value/size); }
    private static Bounds3d union(Bounds3d a,Bounds3d b) {
        return new Bounds3d(Vec3d.min(a.min(),b.min()),Vec3d.max(a.max(),b.max()));
    }
    private record CellKey(int x,int y,int z,AnatomyRegion region,AnatomyMaterial material) {}

    /** Akenine-Möller triangle/AABB SAT test, expressed around a centered cube. */
    static boolean triangleIntersectsCube(Vec3d va,Vec3d vb,Vec3d vc,Vec3d cubeMin,double size) {
        return triangleIntersectsBox(va,vb,vc,cubeMin,new Vec3d(size,size,size));
    }

    /** The same test for a box; a triangle flattened to a segment is tested as that segment. */
    static boolean triangleIntersectsBox(Vec3d va,Vec3d vb,Vec3d vc,Vec3d boxMin,Vec3d extent) {
        Vec3d center=boxMin.add(extent.scale(.5));
        Vec3d half=new Vec3d(extent.x()*.5+EPS,extent.y()*.5+EPS,extent.z()*.5+EPS);
        Vec3d v0=va.subtract(center),v1=vb.subtract(center),v2=vc.subtract(center);
        Vec3d e0=v1.subtract(v0),e1=v2.subtract(v1),e2=v0.subtract(v2);
        // Box coordinate axes.
        if (separated(v0.x(),v1.x(),v2.x(),half.x()) || separated(v0.y(),v1.y(),v2.y(),half.y())
                || separated(v0.z(),v1.z(),v2.z(),half.z())) return false;
        Vec3d normal=e0.cross(e1);
        if (axisSeparates(normal,v0,v1,v2,half)) return false;
        Vec3d[] edges={e0,e1,e2};
        Vec3d[] boxAxes={new Vec3d(1,0,0),new Vec3d(0,1,0),new Vec3d(0,0,1)};
        for(Vec3d edge:edges) for(Vec3d axis:boxAxes)
            if(axisSeparates(edge.cross(axis),v0,v1,v2,half)) return false;
        return true;
    }
    private static boolean separated(double a,double b,double c,double radius) {
        return Math.min(a,Math.min(b,c))>radius || Math.max(a,Math.max(b,c)) < -radius;
    }
    private static boolean axisSeparates(Vec3d axis,Vec3d a,Vec3d b,Vec3d c,Vec3d half) {
        if(axis.lengthSquared()<1.0e-24) return false;
        double p0=a.dot(axis),p1=b.dot(axis),p2=c.dot(axis);
        double r=half.x()*Math.abs(axis.x())+half.y()*Math.abs(axis.y())+half.z()*Math.abs(axis.z());
        return Math.min(p0,Math.min(p1,p2))>r || Math.max(p0,Math.max(p1,p2)) < -r;
    }
}
