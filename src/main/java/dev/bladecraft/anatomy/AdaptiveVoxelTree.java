package dev.bladecraft.anatomy;

import java.util.ArrayList;
import java.util.List;

/** Sparse adaptive octree: only leaves intersecting a confirmed contact region are subdivided. */
public final class AdaptiveVoxelTree {
    private final Node root;
    private int leafCount = 1;
    public AdaptiveVoxelTree(Bounds3d bounds) { root = new Node(bounds, 0); }
    public int leafCount() { return leafCount; }
    public int nodeCount() { return countNodes(root); }
    /** Approximate structural memory: node count only, excluding JVM object/header overhead. */
    public long estimatedNodeBytes(int assumedBytesPerNode) {
        if (assumedBytesPerNode <= 0) throw new IllegalArgumentException("assumedBytesPerNode must be positive");
        return (long) nodeCount() * assumedBytesPerNode;
    }
    public Bounds3d bounds() { return root.bounds; }
    public void subdivide(Bounds3d contactRegion, int targetDepth) {
        if (targetDepth < 0 || targetDepth > 12) throw new IllegalArgumentException("targetDepth must be 0..12");
        if (!root.bounds.intersects(contactRegion)) return;
        subdivide(root, contactRegion, targetDepth);
    }
    private void subdivide(Node node, Bounds3d region, int targetDepth) {
        if (!node.bounds.intersects(region) || node.depth >= targetDepth) return;
        if (node.children == null) {
            node.children = split(node.bounds, node.depth + 1);
            leafCount += 7;
        }
        for (Node child : node.children) subdivide(child, region, targetDepth);
    }
    public List<Bounds3d> leavesIntersecting(Bounds3d region) {
        List<Bounds3d> out = new ArrayList<>(); collect(root, region, out); return List.copyOf(out);
    }
    private static int countNodes(Node node) {
        if (node.children == null) return 1;
        int count = 1;
        for (Node child : node.children) count += countNodes(child);
        return count;
    }
    private static void collect(Node n, Bounds3d r, List<Bounds3d> out) {
        if (!n.bounds.intersects(r)) return;
        if (n.children == null) { out.add(n.bounds); return; }
        for (Node c : n.children) collect(c,r,out);
    }
    private static Node[] split(Bounds3d b, int depth) {
        Vec3d mid = b.min().add(b.max()).scale(.5); Node[] out = new Node[8]; int i=0;
        for(int x=0;x<2;x++) for(int y=0;y<2;y++) for(int z=0;z<2;z++) {
            Vec3d lo=new Vec3d(x==0?b.min().x():mid.x(),y==0?b.min().y():mid.y(),z==0?b.min().z():mid.z());
            Vec3d hi=new Vec3d(x==0?mid.x():b.max().x(),y==0?mid.y():b.max().y(),z==0?mid.z():b.max().z());
            out[i++]=new Node(new Bounds3d(lo,hi),depth);
        }
        return out;
    }
    private static final class Node {
        final Bounds3d bounds; final int depth; Node[] children;
        Node(Bounds3d bounds,int depth){this.bounds=bounds;this.depth=depth;}
    }
}
