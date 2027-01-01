package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.Bounds3d;
import dev.bladecraft.cut.BladeCut;
import dev.bladecraft.cut.CutEvents;
import dev.bladecraft.cut.WeaponProfiles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.bladecraft.anatomy.PartFrame;
import dev.bladecraft.combat.BladeAttacks;
import dev.bladecraft.combat.CombatEngine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyHitProcessor;
import dev.bladecraft.anatomy.AnatomyRenderCapture;
import dev.bladecraft.anatomy.AnatomyTargetRegistry;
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
 * The Minecraft side of the blade: gathers what is solid around it, lets {@link BladeContacts}
 * move and cut, and turns the result into vanilla attacks and reports. An attack belongs to the
 * moment a contact first changes the body; damage, cooldown and enchantments stay vanilla.
 */
final class BladeHits {
    /** Ticks before the same mob can be hit again: a full sword cooldown. */
    private static final int REHIT_TICKS = 13;
    private static final BladeContacts contacts = new BladeContacts();
    /** Mobs the running stroke really reached; Blade Mode damages only these. */
    private static final Set<Integer> reached = new HashSet<>();
    /** Entries are "REGION|part key": two legs of a spider are two entries of one region. */
    private static final ContactRegions<String> regions = new ContactRegions<>();
    /** Published by the render-side model capture hook; snapshots are world-space and tick-scoped. */
    public static final AnatomyTargetRegistry ANATOMY = AnatomyRenderCapture.shared().targets();
    private static double lastSweep;
    private static final Map<Integer, Long> lastHit = new HashMap<>();
    private static final Set<Entity> pending = new LinkedHashSet<>();
    /** Where the parts of a touched mob were last frame, so the blade rides along with them. */
    private static final Map<String, PartFrame> contactFrames = new HashMap<>();
    private static double press = Double.NaN;
    private static Vec3 lastGrip, lastTip;

    private BladeHits() {}

    /**
     * Takes the wanted blade of this frame in pose space; {@code view} turns pose space into camera
     * space. The blade is first stopped by whatever it may not enter, then what it really passed
     * through is recorded. {@code grip} and {@code tip} are changed to where the blade ended up.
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
            contacts.clear();
            reached.clear();
            regions.clear();
            contactFrames.clear();
            lastSweep = stroke.pressedAt();
            lastGrip = from;
            // A new stroke pushes the blade out of the hand, so a stroke that begins over a mob
            // stops on it. A planned segment keeps its full start: its plan must not be cut short.
            lastTip = attacks ? from.lerp(to, .2) : to;
        }
        Vec3 oldGrip = lastGrip, oldTip = lastTip;
        double now = Blaze3D.getTime(), previousSweep = lastSweep;
        lastSweep = now;

        // Animated limbs reach well outside the entity box, so the candidate search is generous.
        boolean planned = !attacks, testMode = TestMode.on();
        AABB swept = new AABB(from, to).minmax(new AABB(oldGrip, oldTip)).inflate(2);
        long time = minecraft.level.getGameTime();
        // A running cut goes on through a mob that dies of it; no new contact starts on a dead one.
        List<Entity> near = minecraft.level.getEntities(player, swept, entity -> CombatEngine.isTarget(entity)
                || entity instanceof LivingEntity && !entity.isRemoved() && contacts.cutting(entity.getId()));

        List<BladeCollision.Obstacle> obstacles = new ArrayList<>();
        obstacles.add(wall(minecraft.level, player));
        Vec3 carried = oldTip;
        Map<String, PartFrame> frames = new HashMap<>();
        Map<Integer, Entity> targets = new HashMap<>();
        for (Entity entity : near) {
            if (!player.hasLineOfSight(entity)) continue;
            int id = entity.getId();
            targets.put(id, entity);
            AnatomyGeometry anatomy = ANATOMY.find(entity, AnatomyRenderCapture.currentFrame()).orElse(null);
            if (anatomy == null || anatomy.parts().stream().noneMatch(AnatomyGeometry.Part::voxelized)) {
                // No model to be exact about: the hitbox still stops the blade.
                AABB box = entity.getBoundingBox();
                obstacles.add(new BoxObstacle(id, new Bounds3d(new Vec3d(box.minX, box.minY, box.minZ),
                        new Vec3d(box.maxX, box.maxY, box.maxZ))));
                continue;
            }
            var uuid = entity.getUUID();
            for (AnatomyGeometry.Part part : anatomy.parts()) {
                if (!part.voxelized()) continue;
                obstacles.add(new PartObstacle(id, part, () -> DamageStore.shared().find(uuid).orElse(null),
                        () -> DamageStore.shared().of(uuid)));
                String key = id + "|" + part.key();
                frames.put(key, part.frame());
                PartFrame before = contactFrames.get(key);
                // Resting on a moving body: the tip stays on the same spot of it.
                if (before != null && !contacts.cutting(id) && carried == oldTip
                        && new PartObstacle(id, new AnatomyGeometry.Part(part.region(), part.material(), part.bounds(),
                        part.surface(), part.key(), before, part.solids(), part.core(), part.coreFraction()),
                        DamageStore.shared().find(uuid).orElse(null))
                        .probe(vec(oldGrip), vec(oldTip), vec(oldGrip), vec(oldTip), BladeCollision.SKIN) != null) {
                    Vec3d moved = part.frame().toWorld(before.toLocal(vec(oldTip)));
                    carried = new Vec3(moved.x(), moved.y(), moved.z());
                }
            }
        }
        oldTip = carried;
        var input = new BladeContacts.Input(share -> stroke.speedBefore(previousSweep, now, share), testMode, planned,
                WeaponProfiles.of(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString(),
                        player.getAttributeValue(Attributes.ATTACK_DAMAGE)), now - previousSweep);
        BladeContacts.Frame frame = contacts.frame(vec(oldGrip), vec(oldTip), vec(from), vec(to), obstacles, input);
        Vec3d travel = frame.tip().subtract(vec(oldTip));
        from = new Vec3(frame.grip().x(), frame.grip().y(), frame.grip().z());
        to = new Vec3(frame.tip().x(), frame.tip().y(), frame.tip().z());
        lastGrip = from;
        lastTip = to;
        local(camera, view, from, widen, grip);
        local(camera, view, to, widen, tip);
        contactFrames.clear();
        frames.forEach((key, partFrame) -> {
            if (frame.touched().contains(Integer.parseInt(key.substring(0, key.indexOf('|'))))) {
                contactFrames.put(key, partFrame);
            }
        });

        frame.hits().forEach((id, hit) -> {
            Entity entity = targets.get(id);
            reached.add(id);
            Long last = lastHit.get(id);
            if (hit.started() && attacks && (last == null || time - last >= REHIT_TICKS || time < last)) {
                lastHit.put(id, time);
                pending.add(entity);
                if (hit.box()) AnatomyHitProcessor.onHitboxFallback(entity);
            }
            report(entity, hit.parts(), travel, now, minecraft);
        });
    }

    /** True once if the blade reached the mob since the stroke began or since the last call. */
    static boolean takeReached(int id) { return reached.remove(id); }

    private static void report(Entity entity, List<BladeCut.PartResult> results, Vec3d travel, double now,
                               Minecraft minecraft) {
        if (results.isEmpty()) return;
        Map<String, AnatomyHitProcessor.Impact> impacts = new LinkedHashMap<>();
        Vec3d direction = travel.lengthSquared() > 1.0e-18 ? travel.normalized() : new Vec3d(0, -1, 0);
        for (BladeCut.PartResult result : results) {
            var part = result.part();
            if (!result.removed().isEmpty()) {
                Vec3d local = PartVoxels.center(result.removed().getLong(0));
                impacts.put(part.region() + "|" + part.key(), new AnatomyHitProcessor.Impact(
                        part.frame().toWorld(local), direction.scale(-1), direction, part.region(),
                        part.materialAt(local), part.key()));
                CutEvents.wounded(entity.getUUID(), part.key(), result.removed());
            }
            for (var fragment : result.fragments()) {
                CutEvents.severed(entity.getUUID(), fragment);
                AnatomyHitProcessor.onSevered(entity, fragment.region(), fragment.mass());
            }
        }
        var fresh = regions.add(entity.getId(), now, impacts.keySet());
        if (!fresh.isEmpty()) {
            AnatomyHitProcessor.onConfirmedContacts(entity, fresh.stream().map(impacts::get).toList(),
                    describe(regions.all(entity.getId())),
                    DamageStore.shared().of(entity.getUUID()).size(), minecraft.level);
        }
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

    /** Solid blocks, met by the blade itself rather than by a ray from the eyes. */
    private static BladeCollision.Obstacle wall(Level level, LocalPlayer player) {
        return new BladeCollision.Obstacle() {
            @Override public int owner() { return -1; }

            @Override public Vec3d probe(Vec3d grip, Vec3d tip, Vec3d fromGrip, Vec3d fromTip, double skin) {
                BlockHitResult hit = level.clip(new ClipContext(new Vec3(grip.x(), grip.y(), grip.z()),
                        new Vec3(tip.x(), tip.y(), tip.z()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.MISS) return null;
                var face = hit.getDirection();
                return new Vec3d(face.getStepX(), face.getStepY(), face.getStepZ());
            }
        };
    }

    private static void local(Camera camera, Matrix4f view, Vec3 world, float widen, Vector3f out) {
        Vec3 p = world.subtract(camera.getPosition());
        out.set((float) p.x, (float) p.y, (float) p.z);
        camera.rotation().transformInverse(out);
        out.x /= widen;
        out.y /= widen;
        new Matrix4f(view).invert().transformPosition(out);
    }

    static void attackPending() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.gameMode != null && minecraft.screen == null) {
            for (Entity entity : pending) {
                if (!entity.isAlive() || entity.level() != minecraft.level) continue;
                BladeAttacks.flash(entity.getId(), minecraft.level.getGameTime());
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
