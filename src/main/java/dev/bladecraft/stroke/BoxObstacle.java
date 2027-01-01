package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.anatomy.Vec3d;

/** A mob whose model was not captured: its hitbox is solid, and there is nothing in it to carve. */
record BoxObstacle(int owner, Bounds3d box) implements BladeCollision.Obstacle {
    @Override
    public Vec3d probe(Vec3d grip, Vec3d tip, Vec3d fromGrip, Vec3d fromTip, double skin) {
        Vec3d margin = new Vec3d(skin, skin, skin);
        Bounds3d grown = new Bounds3d(box.min().subtract(margin), box.max().add(margin));
        Vec3d along = tip.subtract(grip);
        double length = along.length();
        if (length < 1.0e-9 || !grown.overlapsSegment(grip, along.scale(1 / length), length)) return null;
        // The face the earlier pose was farthest outside of.
        Vec3d p = fromGrip.add(fromTip).scale(.5);
        double[] out = {box.min().x() - p.x(), p.x() - box.max().x(), box.min().y() - p.y(),
                p.y() - box.max().y(), box.min().z() - p.z(), p.z() - box.max().z()};
        int best = 0;
        for (int i = 1; i < 6; i++) if (out[i] > out[best]) best = i;
        double sign = best % 2 == 0 ? -1 : 1;
        return new Vec3d(best / 2 == 0 ? sign : 0, best / 2 == 1 ? sign : 0, best / 2 == 2 ? sign : 0);
    }
}
