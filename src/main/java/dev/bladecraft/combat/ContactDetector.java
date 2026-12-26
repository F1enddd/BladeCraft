package dev.bladecraft.combat;

import net.minecraft.world.phys.AABB;

/** Broad-phase swept bounds and narrow-phase blade geometry checks for vanilla entity boxes. */
public final class ContactDetector {
    private ContactDetector() {}

    public static AABB broadPhase(Vec3 oldHandle, Vec3 oldTip, Vec3 newHandle, Vec3 newTip) {
        double minX = Math.min(Math.min(oldHandle.x(), oldTip.x()), Math.min(newHandle.x(), newTip.x()));
        double minY = Math.min(Math.min(oldHandle.y(), oldTip.y()), Math.min(newHandle.y(), newTip.y()));
        double minZ = Math.min(Math.min(oldHandle.z(), oldTip.z()), Math.min(newHandle.z(), newTip.z()));
        double maxX = Math.max(Math.max(oldHandle.x(), oldTip.x()), Math.max(newHandle.x(), newTip.x()));
        double maxY = Math.max(Math.max(oldHandle.y(), oldTip.y()), Math.max(newHandle.y(), newTip.y()));
        double maxZ = Math.max(Math.max(oldHandle.z(), oldTip.z()), Math.max(newHandle.z(), newTip.z()));
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(.04);
    }

    public static boolean intersects(Vec3 oldHandle, Vec3 oldTip, Vec3 newHandle, Vec3 newTip, AABB entityBox) {
        return SweptBlade.intersects(oldHandle, oldTip, newHandle, newTip,
                new Vec3(entityBox.minX, entityBox.minY, entityBox.minZ),
                new Vec3(entityBox.maxX, entityBox.maxY, entityBox.maxZ));
    }
}
