package dev.bladecraft.anatomy;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Debug view (N key) of the voxels a mob has lost. Each is drawn through the pose of its own part
 * in this frame, so it has to stay on the limb. Only voxels on a face of a cube are drawn: the
 * rest are inside the body.
 */
public final class AnatomyDebugRenderer {
    private static final int MAX_DRAWN_PER_MOB = 4_000;
    /** Lifts the outline off the model surface so that the depth test does not swallow it. */
    private static final double LIFT = .004;
    private static boolean enabled;

    private AnatomyDebugRenderer() {}

    public static void toggle() {
        enabled = !enabled;
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(
                enabled ? "Подсветка задетых вокселей: включена" : "Подсветка задетых вокселей: выключена"), true);
    }

    /** Call after the entity model and its layers are drawn: asking for the line buffer ends theirs. */
    public static void render(Entity entity, AnatomyGeometry geometry, MultiBufferSource buffers, Vec3d camera) {
        if (!enabled) return;
        BodyDamage damage = DamageStore.shared().find(entity.getUUID()).orElse(null);
        if (damage == null || damage.size() == 0) return;
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        int drawn = 0;
        for (AnatomyGeometry.Part part : geometry.parts()) {
            if (!part.voxelized()) continue;
            for (long voxel : damage.voxels(part.key())) {
                for (Bounds3d solid : part.solids()) {
                    if (drawn >= MAX_DRAWN_PER_MOB) return;
                    if (!onFace(voxel, solid)) continue;
                    outline(lines, part, voxel, solid, camera);
                    drawn++;
                    break;
                }
            }
        }
    }

    private static boolean onFace(long voxel, Bounds3d solid) {
        int[] index = {PartVoxels.x(voxel), PartVoxels.y(voxel), PartVoxels.z(voxel)};
        double[] min = {solid.min().x(), solid.min().y(), solid.min().z()};
        double[] max = {solid.max().x(), solid.max().y(), solid.max().z()};
        boolean face = false;
        for (int axis = 0; axis < 3; axis++) {
            int first = PartVoxels.first(min[axis]), last = PartVoxels.last(min[axis], max[axis]);
            if (index[axis] < first || index[axis] > last) return false;
            face |= index[axis] == first || index[axis] == last;
        }
        return face;
    }

    private static void outline(VertexConsumer lines, AnatomyGeometry.Part part, long voxel, Bounds3d solid,
                                Vec3d camera) {
        double s = PartVoxels.SIZE;
        double[] low = {PartVoxels.x(voxel) * s, PartVoxels.y(voxel) * s, PartVoxels.z(voxel) * s};
        double[] min = {solid.min().x(), solid.min().y(), solid.min().z()};
        double[] max = {solid.max().x(), solid.max().y(), solid.max().z()};
        double[] high = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            high[axis] = Math.min(low[axis] + s, max[axis]) + LIFT;
            low[axis] = Math.max(low[axis], min[axis]) - LIFT;
        }
        Vec3d[] corner = new Vec3d[8];
        for (int i = 0; i < 8; i++) {
            corner[i] = part.frame().toWorld(new Vec3d((i & 1) == 0 ? low[0] : high[0],
                    (i & 2) == 0 ? low[1] : high[1], (i & 4) == 0 ? low[2] : high[2])).subtract(camera);
        }
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) == 0) edge(lines, corner[i], corner[i | bit]);
            }
        }
    }

    private static void edge(VertexConsumer lines, Vec3d a, Vec3d b) {
        Vec3d d = b.subtract(a);
        double length = d.length();
        if (length < 1.0e-9) return;
        Vec3d n = d.scale(1 / length);
        for (Vec3d v : new Vec3d[]{a, b}) {
            lines.addVertex((float) v.x(), (float) v.y(), (float) v.z()).setColor(255, 40, 40, 255)
                    .setNormal((float) n.x(), (float) n.y(), (float) n.z());
        }
    }
}
