package dev.bladecraft.stroke;

import dev.bladecraft.cut.CutEvents;
import dev.bladecraft.cut.CuttingEngine;
import dev.bladecraft.cut.Strike;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.bladecraft.combat.CombatEngine;
import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyHitProcessor;
import dev.bladecraft.anatomy.AnatomyRenderCapture;
import dev.bladecraft.anatomy.AnatomySweepQuery;
import dev.bladecraft.anatomy.AnatomyTargetRegistry;
import dev.bladecraft.anatomy.BodyDamage;
import dev.bladecraft.anatomy.DamageStore;
import dev.bladecraft.anatomy.PartVoxels;
import dev.bladecraft.anatomy.Vec3d;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hits mobs whose hitbox the moving blade touches. A hit is the vanilla attack with the held
 * sword, so damage, cooldown, enchantments and knockback stay vanilla. A mob can be hit again
 * in the same stroke once the blade has left it and the sword cooldown has passed. The cooldown
 * limits damage only: body regions are reported for every accepted contact. Contacts are found
 * while drawing and attacked at the start of the next frame.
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
    /** Entries are "REGION|part key": two legs of a spider are two entries of one region. */
    private static final ContactRegions<String> regions = new ContactRegions<>();
    /** Published by the render-side model capture hook; snapshots are world-space and tick-scoped. */
    public static final AnatomyTargetRegistry ANATOMY = AnatomyRenderCapture.shared().targets();
    private static double lastSweep;
    private static final Map<Integer, Long> lastHit = new HashMap<>();
    /** Energy left of each accepted contact, per mob. */
    private static final Map<Integer, Strike> strikes = new HashMap<>();
    private static final Set<Entity> pending = new LinkedHashSet<>();
    private static double press = Double.NaN;
    private static Vec3 lastGrip, lastTip;

    private BladeHits() {}

    /** One body part met in this frame: where first, and which voxels are still there to lose. */
    private static final class PartHit {
        final AnatomyHitProcessor.Impact impact;
        /** Null for a surface without a voxel lattice. */
        final AnatomyGeometry.Part part;
        final Set<Long> voxels = new LinkedHashSet<>();
        PartHit(AnatomyHitProcessor.Impact impact, AnatomyGeometry.Part part) {
            this.impact = impact;
            this.part = part;
        }
    }

    /**
     * Takes the blade of this frame in pose space; {@code view} turns pose space into camera space.
     *
     * @param attacks false while Blade Mode performs its plan: damage is recorded, nothing is attacked
     */
    static void sweep(Matrix4f view, Vector3f grip, Vector3f tip, ScreenStroke stroke, boolean attacks) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        if (DamageStore.shared().enter(minecraft.level)) {
            lastHit.clear();
            press = Double.NaN;
        }
        // The hand pass has its own FOV: widen to the world FOV so a touch on screen is a touch in the world.
        float widen = (float) (RenderSystem.getProjectionMatrix().m11()
                * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2));
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 from = world(camera, view, grip, widen), to = world(camera, view, tip, widen);
        if (press != stroke.pressedAt()) {
            press = stroke.pressedAt();
            gate.clear();
            regions.clear();
            strikes.clear();
            lastSweep = stroke.pressedAt();
            lastGrip = from;
            lastTip = to;
        }
        Vec3 oldGrip = lastGrip, oldTip = lastTip;
        lastGrip = from;
        lastTip = to;
        double now = Blaze3D.getTime(), previousSweep = lastSweep;
        lastSweep = now;

        // Animated limbs reach well outside the entity box, so the candidate search is generous.
        boolean speedCheck = attacks && StrokeClient.speedCheck();
        AABB swept = new AABB(from, to).minmax(new AABB(oldGrip, oldTip)).inflate(2);
        Set<Integer> touched = new HashSet<>();
        long time = minecraft.level.getGameTime();
        for (Entity entity : minecraft.level.getEntities(player, swept, CombatEngine::isTarget)) {
            if (!player.hasLineOfSight(entity)) continue;
            AABB box = entity.getBoundingBox();
            AnatomyGeometry anatomy = ANATOMY.find(entity, AnatomyRenderCapture.currentFrame()).orElse(null);
            int id = entity.getId();
            BodyDamage damage = anatomy == null ? null : DamageStore.shared().find(entity.getUUID()).orElse(null);
            // Voxels taken by an earlier contact are cavities; those of the running one still count.
            int running = damage != null && gate.isInside(id) ? damage.contact() : BodyDamage.NEW_CONTACT;
            // Every step is looked at: the blade may reach the arm in one and the torso in a later one.
            Map<String, PartHit> parts = new LinkedHashMap<>();
            double fraction = Double.NaN;
            for (int step = 0; step < STEPS; step++) {
                double f0 = step / (double) STEPS;
                double f1 = (step + 1) / (double) STEPS;
                Vec3 oldA = oldGrip.lerp(from, f0), oldB = oldTip.lerp(to, f0);
                Vec3 newA = oldGrip.lerp(from, f1), newB = oldTip.lerp(to, f1);
                newB = CombatEngine.stopAtWall(minecraft.level, player, newA, newB);
                boolean contact;
                if (anatomy != null) {
                    // The entity AABB remains broad-phase only. The captured model must confirm the contact.
                    boolean moved = oldA.distanceToSqr(newA) > 1.0e-12 || oldB.distanceToSqr(newB) > 1.0e-12;
                    contact = (moved || !speedCheck) && touch(anatomy, damage, running, parts,
                            vec(oldA), vec(oldB), vec(newA), vec(newB), !speedCheck);
                } else {
                    // Until the render capture hook is available for this entity, preserve vanilla-era behavior.
                    contact = box.contains(newA) || box.clip(newA, newB).isPresent();
                }
                if (contact && Double.isNaN(fraction)) fraction = f0 + (f1 - f0) * 0.5;
                if (contact && anatomy == null) break;
            }
            if (Double.isNaN(fraction)) continue;
            touched.add(id);
            Long last = lastHit.get(id);
            double speed = stroke.speedBefore(previousSweep, now, fraction);
            if (gate.enter(id, speed, speedCheck ? MIN_CUT_SPEED : 0)) {
                if (anatomy != null) {
                    damage = DamageStore.shared().of(entity.getUUID());
                    damage.beginContact();
                    // A planned Blade Mode segment moves at a fixed pace, not the player's: strength 1.
                    strikes.put(id, Strike.of(player.getAttributeValue(Attributes.ATTACK_DAMAGE),
                            attacks ? speed : 3));
                }
                if (attacks && (last == null || time - last >= REHIT_TICKS || time < last)) {
                    lastHit.put(id, time);
                    pending.add(entity);
                    if (anatomy == null) AnatomyHitProcessor.onHitboxFallback(entity);
                }
            }
            if (anatomy != null && gate.isCut(id)) {
                // The running contact was accepted earlier, so its damage record already exists.
                BodyDamage cut = DamageStore.shared().of(entity.getUUID());
                Map<String, PartHit> byLabel = new LinkedHashMap<>();
                var movement = new CuttingEngine.Sweep(vec(oldGrip), vec(oldTip), vec(from), vec(to),
                        now - previousSweep);
                Strike strike = strikes.get(id);
                parts.forEach((key, hit) -> {
                    byLabel.put(hit.impact.region() + "|" + key, hit);
                    if (hit.part == null || strike == null) return;
                    var result = CuttingEngine.apply(cut, hit.part, hit.voxels, movement, strike);
                    for (var fragment : result.fragments()) {
                        CutEvents.severed(entity.getUUID(), fragment);
                        AnatomyHitProcessor.onSevered(entity, fragment.region(), fragment.mass());
                    }
                });
                var fresh = regions.add(id, now, byLabel.keySet());
                if (!fresh.isEmpty()) {
                    AnatomyHitProcessor.onConfirmedContacts(entity,
                            fresh.stream().map(label -> byLabel.get(label).impact).toList(),
                            describe(regions.all(id)), cut.size(), minecraft.level);
                }
            }
        }
        gate.retain(touched); // the blade left these: the next touch is a new hit
        strikes.keySet().retainAll(touched);
    }

    /**
     * Adds what one step of the blade meets. Model parts are cut by volume in their own voxel
     * lattice; surfaces without a part frame are only tested for contact.
     */
    private static boolean touch(AnatomyGeometry anatomy, BodyDamage damage, int running, Map<String, PartHit> found,
                                 Vec3d oldA, Vec3d oldB, Vec3d newA, Vec3d newB, boolean resting) {
        boolean any = false;
        List<AnatomyGeometry.Part> surfaces = new ArrayList<>();
        for (AnatomyGeometry.Part part : anatomy.parts()) {
            if (!part.voxelized()) {
                surfaces.add(part);
                continue;
            }
            Set<Long> voxels = PartVoxels.swept(part, oldA, oldB, newA, newB);
            if (damage != null) voxels.removeIf(voxel -> !damage.intact(part.key(), voxel, running));
            if (voxels.isEmpty()) continue;
            any = true;
            found.computeIfAbsent(part.key(), key -> new PartHit(
                    impact(part, voxels.iterator().next(), oldA, oldB, newA, newB, resting), part)).voxels.addAll(voxels);
        }
        if (!surfaces.isEmpty()) {
            for (var hit : AnatomySweepQuery.queryRegions(new AnatomyGeometry(surfaces), oldA, oldB, newA, newB, 1,
                    AnatomySweepQuery.lanesFor(newA, newB), resting).values()) {
                var contact = hit.contact();
                var part = contact.part();
                any = true;
                found.computeIfAbsent("surface:" + part.region(), key -> new PartHit(new AnatomyHitProcessor.Impact(
                        contact.point(), contact.normal(), contact.direction(), part.region(), part.material(), ""), null));
            }
        }
        return any;
    }

    /** The surface point where the blade met this part, or the voxel itself if it started inside. */
    private static AnatomyHitProcessor.Impact impact(AnatomyGeometry.Part part, long voxel, Vec3d oldA, Vec3d oldB,
                                                     Vec3d newA, Vec3d newB, boolean resting) {
        Vec3d local = PartVoxels.center(voxel);
        var surface = AnatomySweepQuery.queryRegions(new AnatomyGeometry(List.of(part)), oldA, oldB, newA, newB, 1,
                AnatomySweepQuery.lanesFor(newA, newB), resting).values().stream().findFirst();
        Vec3d movement = newB.subtract(oldB).add(newA.subtract(oldA));
        // A resting blade has no movement, and one stopped by a wall at the grip has no length either.
        Vec3d along = movement.lengthSquared() > 1.0e-18 ? movement : newB.subtract(newA);
        Vec3d direction = along.lengthSquared() > 1.0e-18 ? along.normalized() : new Vec3d(0, -1, 0);
        Vec3d point = surface.map(hit -> hit.contact().point()).orElseGet(() -> part.frame().toWorld(local));
        Vec3d normal = surface.map(hit -> hit.contact().normal()).orElseGet(() -> direction.scale(-1));
        return new AnatomyHitProcessor.Impact(point, normal, direction, part.region(), part.materialAt(local), part.key());
    }

    /** "RIGHT_ARM + TORSO [right_arm, body]" from "REGION|part key" labels. */
    static String describe(Set<String> labels) {
        Set<String> found = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        for (String label : labels) {
            int split = label.indexOf('|');
            found.add(label.substring(0, split));
            String key = label.substring(split + 1);
            if (!key.startsWith("surface:")) names.add(key);
        }
        return String.join(" + ", found) + (names.isEmpty() ? "" : " [" + String.join(", ", names) + "]");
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

    private static Vec3d vec(Vec3 value) { return new Vec3d(value.x, value.y, value.z); }

    private static Vec3 world(Camera camera, Matrix4f view, Vector3f point, float widen) {
        Vector3f p = view.transformPosition(new Vector3f(point));
        p.x *= widen;
        p.y *= widen;
        camera.rotation().transform(p);
        return camera.getPosition().add(p.x, p.y, p.z);
    }
}
