package dev.bladecraft.anatomy;

import dev.bladecraft.cut.CutRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects the quads a model emits from its own {@code renderToBuffer}, so the collision surface is
 * the drawn surface: model-unit scale, baby proportions, hidden parts and custom model families are
 * all applied by the model itself. For vanilla parts it also keeps which part drew, where that part
 * is and which cuboids fill it. Draws nothing. Render thread only, one instance per capture.
 */
public final class ModelSurfaceRecorder implements VertexConsumer {
    private final AnatomyProfile profile;
    private final Vec3d offset;
    private final List<AnatomyGeometry.Part> parts = new ArrayList<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    private final Map<String, Integer> names = new HashMap<>();
    private final Vec3d[] quad = new Vec3d[4];
    private int corners;

    private static final class Frame {
        final String key;
        final AnatomyRegion region;
        final AnatomyMaterial material;
        final List<Triangle3d> triangles = new ArrayList<>();
        PartFrame pose;
        List<Bounds3d> solids = List.of();
        List<ModelPart.Cube> cubes;

        Frame(String key, AnatomyRegion region, AnatomyMaterial material) {
            this.key = key;
            this.region = region;
            this.material = material;
        }
    }

    /** @param offset added to every vertex: the camera position, as the render pose is camera-relative. */
    public ModelSurfaceRecorder(AnatomyProfile profile, Vec3d offset) {
        this.profile = profile;
        this.offset = offset;
        frames.push(new Frame("", AnatomyRegion.UNKNOWN, profile.surface()));
    }

    public ModelSurfaceRecorder(AnatomyMaterial material, Vec3d offset) {
        this(AnatomyProfiles.uniform(material), offset);
    }

    /**
     * A part starts drawing. A name that says nothing keeps the region of the parent. The key is
     * the path of names; hidden parts are counted too, so it does not shift with visibility.
     */
    public void beginPart(String name) {
        Frame parent = frames.peek();
        AnatomyProfile.Rule rule = name == null ? null : profile.parts().get(name);
        AnatomyRegion own = rule != null && rule.region() != null ? rule.region() : AnatomyRegion.fromPartName(name);
        String path = name == null ? parent.key : parent.key.isEmpty() ? name : parent.key + "/" + name;
        int seen = names.merge(path, 1, Integer::sum);
        frames.push(new Frame(seen == 1 ? path : path + "#" + seen,
                own == AnatomyRegion.UNKNOWN ? parent.region : own,
                rule != null && rule.material() != null ? rule.material() : parent.material));
    }

    /** The part is about to emit its cubes with this pose. */
    public void partPose(PoseStack.Pose pose, List<ModelPart.Cube> cubes) {
        Frame frame = frames.peek();
        frame.pose = PartFrame.of(pose.pose(), offset);
        List<Bounds3d> solids = new ArrayList<>(cubes.size());
        for (ModelPart.Cube cube : cubes) {
            LocalBounds bounds = new LocalBounds();
            // Compiled with an identity pose: part coordinates, including any cube inflation.
            cube.compile(new PoseStack().last(), bounds, 0, 0, -1);
            if (bounds.min != null) solids.add(new Bounds3d(bounds.min, bounds.max));
        }
        frame.solids = solids;
        frame.cubes = cubes;
    }

    public void endPart() {
        if (frames.size() > 1) flush(frames.pop());
    }

    public AnatomyGeometry build() {
        while (frames.size() > 1) endPart();
        Frame root = frames.peek();
        flush(root);
        root.triangles.clear();
        return new AnatomyGeometry(parts);
    }

    private void flush(Frame frame) {
        if (frame.triangles.isEmpty()) return;
        Bounds3d bounds = frame.triangles.get(0).bounds();
        for (Triangle3d triangle : frame.triangles) {
            Bounds3d next = triangle.bounds();
            bounds = new Bounds3d(Vec3d.min(bounds.min(), next.min()), Vec3d.max(bounds.max(), next.max()));
        }
        var part = new AnatomyGeometry.Part(frame.region, frame.material, bounds, frame.triangles,
                frame.key, frame.pose, frame.solids, profile.core(), profile.coreFraction());
        parts.add(part);
        if (frame.cubes != null) CutRenderer.register(frame.cubes, part);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        quad[corners++] = new Vec3d(x + offset.x(), y + offset.y(), z + offset.z());
        if (corners == 4) {
            corners = 0;
            add(quad[0], quad[1], quad[2]);
            add(quad[0], quad[2], quad[3]);
        }
        return this;
    }

    private void add(Vec3d a, Vec3d b, Vec3d c) {
        // Flat cubes (wings, webs) have faces without area: those cannot be touched.
        if (b.subtract(a).cross(c.subtract(a)).lengthSquared() < 1.0e-16) return;
        frames.peek().triangles.add(new Triangle3d(a, b, c));
    }

    @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }

    private static final class LocalBounds implements VertexConsumer {
        Vec3d min, max;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            Vec3d v = new Vec3d(x, y, z);
            min = min == null ? v : Vec3d.min(min, v);
            max = max == null ? v : Vec3d.max(max, v);
            return this;
        }

        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
