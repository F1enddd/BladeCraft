package dev.bladecraft.cut;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyMaterial;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.DamageStore;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws a damaged model part from its remaining voxels instead of its cubes. A part is recognised by
 * the identity of its cube list, learnt while the model was captured. Models are shared between
 * mobs, so whose damage applies is set around each mob's render. Render thread only.
 */
public final class CutRenderer {
    private static final Map<List<ModelPart.Cube>, AnatomyGeometry.Part> PARTS = new IdentityHashMap<>();
    private static final Map<ModelPart.Cube, CubeSurface> SURFACES = new IdentityHashMap<>();
    private static final Map<BodyDamage, Map<List<ModelPart.Cube>, Mesh>> MESHES = new WeakHashMap<>();
    private static BodyDamage current;

    private record Mesh(int revision, List<PartMesher.Quad> quads) {}

    private CutRenderer() {}

    public static void register(List<ModelPart.Cube> cubes, AnatomyGeometry.Part part) {
        if (part.voxelized()) PARTS.put(cubes, part);
    }

    public static void begin(Entity entity) {
        current = DamageStore.shared().find(entity.getUUID()).filter(damage -> damage.size() > 0).orElse(null);
    }

    public static void end() { current = null; }

    /** @return true when the part is damaged and has been drawn here, so vanilla must not draw it */
    public static boolean draw(List<ModelPart.Cube> cubes, PoseStack.Pose pose, VertexConsumer consumer,
                               int light, int overlay, int color) {
        if (current == null) return false;
        AnatomyGeometry.Part part = PARTS.get(cubes);
        if (part == null || current.voxels(part.key()).isEmpty()) return false;
        BodyDamage damage = current;
        Map<List<ModelPart.Cube>, Mesh> meshes = MESHES.computeIfAbsent(damage, key -> new IdentityHashMap<>());
        Mesh mesh = meshes.get(cubes);
        if (mesh == null || mesh.revision != damage.revision()) {
            List<CubeSurface> surfaces = new ArrayList<>(cubes.size());
            for (ModelPart.Cube cube : cubes) {
                CubeSurface surface = SURFACES.computeIfAbsent(cube, CutRenderer::read);
                if (surface != null) surfaces.add(surface);
            }
            var gone = damage.voxels(part.key());
            mesh = new Mesh(damage.revision(),
                    PartMesher.mesh(surfaces, voxel -> !gone.contains(voxel), part::materialAt));
            meshes.put(cubes, mesh);
        }
        Vector3f position = new Vector3f(), normal = new Vector3f();
        for (PartMesher.Quad quad : mesh.quads) {
            normal.set(quad.axis() == 0 ? quad.sign() : 0, quad.axis() == 1 ? quad.sign() : 0,
                    quad.axis() == 2 ? quad.sign() : 0);
            pose.normal().transform(normal).normalize();
            int tinted = quad.cut() == null ? color : multiply(color, tint(quad.cut()));
            double[] c = quad.corners();
            for (int i = 0; i < 4; i++) {
                pose.pose().transformPosition((float) c[i * 3], (float) c[i * 3 + 1], (float) c[i * 3 + 2], position);
                consumer.addVertex(position.x, position.y, position.z, tinted, quad.uv()[i * 2], quad.uv()[i * 2 + 1],
                        overlay, light, normal.x, normal.y, normal.z);
            }
        }
        return true;
    }

    /** Cut faces reuse the skin texture, tinted: no extra texture or render type. */
    private static int tint(AnatomyMaterial material) {
        return switch (material) {
            case FLESH, HIDE, UNKNOWN -> 0xFF99201A;
            case BONE -> 0xFFE8E0C8;
            case CHITIN -> 0xFF708020;
            case SLIME -> 0xFF50A040;
            case IRON -> 0xFFA0A0A8;
        };
    }

    private static int multiply(int a, int b) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) result |= (a >>> shift & 255) * (b >>> shift & 255) / 255 << shift;
        return result;
    }

    /** The cube's own quads, compiled with an identity pose: part coordinates and texture. */
    private static CubeSurface read(ModelPart.Cube cube) {
        List<CubeSurface.Vertex> vertices = new ArrayList<>(24);
        cube.compile(new PoseStack().last(), new VertexConsumer() {
            private float x, y, z;

            @Override public VertexConsumer addVertex(float vx, float vy, float vz) { x = vx; y = vy; z = vz; return this; }
            @Override public VertexConsumer setUv(float u, float v) { vertices.add(new CubeSurface.Vertex(x, y, z, u, v)); return this; }
            @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
            @Override public VertexConsumer setUv1(int u, int v) { return this; }
            @Override public VertexConsumer setUv2(int u, int v) { return this; }
            @Override public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }
        }, 0, 0, -1);
        return CubeSurface.of(vertices);
    }
}
