package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** While the left button is held, the view follows the nearest visible mob. V turns this off. */
public final class CameraLock {
    private static final double RANGE = 6;
    /** A new mob takes over only when it is this much closer, so the view does not jitter between two. */
    private static final double SWITCH_MARGIN = 1.5;
    private static boolean enabled = true;
    private static Mob target;
    /** Where on the target the player aims, from the box centre. */
    private static double[] aim;
    private static double lastTime;

    private CameraLock() {}

    public static void toggle() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        enabled = !enabled;
        target = null;
        aim = null;
        minecraft.player.displayClientMessage(
                Component.literal(enabled ? "Захват цели: включён" : "Захват цели: выключен"), true);
    }

    static void update(boolean cutting) {
        double now = Blaze3D.getTime(), dt = Math.min(.05, now - lastTime);
        lastTime = now;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!enabled || !cutting || player == null || minecraft.level == null) {
            target = null;
            aim = null;
            return;
        }
        Mob nearest = null;
        for (Mob mob : minecraft.level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE),
                candidate -> valid(player, candidate))) {
            if (nearest == null || player.distanceTo(mob) < player.distanceTo(nearest)) nearest = mob;
        }
        if (target == null || target.level() != minecraft.level || !valid(player, target)
                || nearest != null && player.distanceTo(nearest) + SWITCH_MARGIN < player.distanceTo(target)) {
            target = nearest;
            aim = null;
        }
        if (target == null) return;
        var box = target.getBoundingBox();
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        if (aim == null) {
            aim = LockAim.aimOffset(new double[]{eye.x, eye.y, eye.z}, new double[]{look.x, look.y, look.z},
                    new double[]{box.minX, box.minY, box.minZ}, new double[]{box.maxX, box.maxY, box.maxZ});
        }
        Vec3 offset = box.getCenter().add(aim[0], aim[1], aim[2]).subtract(eye);
        double[] step = LockAim.step(player.getYRot(), player.getXRot(), offset.x, offset.y, offset.z, dt);
        // Entity.turn takes mouse units, 0.15 degrees each.
        player.turn(step[0] / .15, step[1] / .15);
    }

    private static boolean valid(LocalPlayer player, Mob mob) {
        return mob.isAlive() && !mob.isInvisible() && player.distanceTo(mob) <= RANGE && player.hasLineOfSight(mob);
    }
}
