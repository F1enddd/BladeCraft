package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Hits mobs whose hitbox the moving blade touches. A hit is the vanilla attack with the held
 * sword, so damage, cooldown, enchantments and knockback stay vanilla. A mob can be hit again
 * in the same stroke once the blade has left it and the sword cooldown has passed. Contacts are found while drawing and attacked at the start of the next frame.
 */
final class BladeHits {
    /** In-between blade positions per frame, so a fast cut does not jump over a mob. */
    private static final int STEPS = 8;
    /** Ticks before the same mob can be hit again: a full sword cooldown. */
    private static final int REHIT_TICKS = 13;
    /** A touch counts as a cut from this mouse speed, in screen heights per second. */
    private static final double MIN_CUT_SPEED = 1.5;
    /** Mobs already hit by the contact that is still going on. */
    private static final Set<Integer> struck = new HashSet<>();
    private static final Map<Integer, Long> lastHit = new HashMap<>();
    private static final Set<Entity> pending = new LinkedHashSet<>();
    private static double press = Double.NaN;
    private static Vec3 lastGrip, lastTip;

    private BladeHits() {}

    /** Takes the blade of this frame in pose space; {@code view} turns pose space into camera space. */
    static void sweep(Matrix4f view, Vector3f grip, Vector3f tip, ScreenStroke stroke) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        // The hand pass has its own FOV: widen to the world FOV so a touch on screen is a touch in the world.
        float widen = (float) (RenderSystem.getProjectionMatrix().m11()
                * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2));
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 from = world(camera, view, grip, widen), to = world(camera, view, tip, widen);
        if (press != stroke.pressedAt()) {
            press = stroke.pressedAt();
            struck.clear();
            lastGrip = from;
            lastTip = to;
        }
        Vec3 oldGrip = lastGrip, oldTip = lastTip;
        lastGrip = from;
        lastTip = to;
        if (stroke.path().size() < 2) return; // pressing alone is not a cut

        AABB swept = new AABB(from, to).minmax(new AABB(oldGrip, oldTip)).inflate(.5);
        boolean fastEnough = stroke.speed(Blaze3D.getTime()) >= MIN_CUT_SPEED;
        Set<Integer> touched = new HashSet<>();
        long time = minecraft.level.getGameTime();
        for (Entity entity : minecraft.level.getEntities(player, swept, e -> e instanceof LivingEntity
                && e.isAlive() && e.isAttackable() && !e.isSpectator())) {
            if (!player.hasLineOfSight(entity)) continue;
            AABB box = entity.getBoundingBox();
            for (int step = 0; step <= STEPS; step++) {
                double f = step / (double) STEPS;
                Vec3 a = oldGrip.lerp(from, f), b = oldTip.lerp(to, f);
                if (box.contains(a) || box.clip(a, b).isPresent()) {
                    int id = entity.getId();
                    touched.add(id);
                    Long last = lastHit.get(id);
                    if (fastEnough && !struck.contains(id) && (last == null || time - last >= REHIT_TICKS || time < last)) {
                        struck.add(id);
                        lastHit.put(id, time);
                        pending.add(entity);
                    }
                    break;
                }
            }
        }
        struck.retainAll(touched); // the blade left these: the next touch is a new hit
    }

    static void attackPending() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.gameMode != null && minecraft.screen == null) {
            for (Entity entity : pending) {
                if (!entity.isAlive() || entity.level() != minecraft.level) continue;
                minecraft.gameMode.attack(minecraft.player, entity);
                minecraft.player.swing(InteractionHand.MAIN_HAND);
            }
        }
        pending.clear();
    }

    private static Vec3 world(Camera camera, Matrix4f view, Vector3f point, float widen) {
        Vector3f p = view.transformPosition(new Vector3f(point));
        p.x *= widen;
        p.y *= widen;
        camera.rotation().transform(p);
        return camera.getPosition().add(p.x, p.y, p.z);
    }
}
