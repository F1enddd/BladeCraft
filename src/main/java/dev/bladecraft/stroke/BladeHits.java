package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.bladecraft.combat.CombatEngine;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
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
    /** Contacts that are still going on, each judged once on entry. */
    private static final CutGate gate = new CutGate();
    private static double lastSweep;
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
            gate.clear();
            lastSweep = stroke.pressedAt();
            lastGrip = from;
            lastTip = to;
        }
        Vec3 oldGrip = lastGrip, oldTip = lastTip;
        lastGrip = from;
        lastTip = to;
        double now = Blaze3D.getTime(), previousSweep = lastSweep;
        lastSweep = now;

        AABB swept = new AABB(from, to).minmax(new AABB(oldGrip, oldTip)).inflate(.5);
        Set<Integer> touched = new HashSet<>();
        long time = minecraft.level.getGameTime();
        for (Entity entity : minecraft.level.getEntities(player, swept, CombatEngine::isTarget)) {
            if (!player.hasLineOfSight(entity)) continue;
            AABB box = entity.getBoundingBox();
            for (int step = 0; step <= STEPS; step++) {
                double f = step / (double) STEPS;
                Vec3 a = oldGrip.lerp(from, f), b = oldTip.lerp(to, f);
                b = CombatEngine.stopAtWall(minecraft.level, player, a, b);
                if (box.contains(a) || box.clip(a, b).isPresent()) {
                    int id = entity.getId();
                    touched.add(id);
                    Long last = lastHit.get(id);
                    if (gate.enter(id, stroke.speedBefore(previousSweep, now, f), MIN_CUT_SPEED)
                            && (last == null || time - last >= REHIT_TICKS || time < last)) {
                        lastHit.put(id, time);
                        pending.add(entity);
                    }
                    break;
                }
            }
        }
        gate.retain(touched); // the blade left these: the next touch is a new hit
    }

    static void attackPending() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.gameMode != null && minecraft.screen == null) {
            for (Entity entity : pending) {
                if (!entity.isAlive() || entity.level() != minecraft.level) continue;
                CombatEngine.attack(minecraft, entity);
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
