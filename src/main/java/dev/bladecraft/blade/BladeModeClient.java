package dev.bladecraft.blade;

import dev.bladecraft.anatomy.DamageStore;
import dev.bladecraft.cut.CutContact;
import com.mojang.blaze3d.Blaze3D;
import dev.bladecraft.anatomy.AnatomyRenderCapture;
import dev.bladecraft.anatomy.Vec3d;
import dev.bladecraft.combat.BladeAttacks;
import dev.bladecraft.combat.CombatEngine;
import dev.bladecraft.combat.ScreenRays;
import dev.bladecraft.stroke.ScreenStroke;
import dev.bladecraft.stroke.StrokeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * R slows the integrated world and lets the player draw straight cuts; R again, or the last
 * allowed segment, returns normal time and performs them in order. The only limit is the
 * number of segments. There is no energy cost and no undo.
 */
public final class BladeModeClient {
    public static final int MAX_SEGMENTS = 6;
    /** Ticks per second while planning; vanilla runs at 20. */
    private static final float SLOW_TICK_RATE = 2;
    private static final double SEGMENT_SECONDS = .1, RECOVERY_SECONDS = .4;

    private enum Phase { IDLE, PLANNING, EXECUTING, RECOVERY }

    /** A planned cut: screen line, the mobs it crossed when drawn, and its preview colour. */
    public static final class Segment {
        public final SlashShape.Point from, to;
        /** Which drag it belongs to, so the renderer knows where the needle tails go. */
        public final int drag;
        final List<Integer> targets;
        private volatile Severity severity = Severity.WHITE;

        Segment(SlashShape.Point from, SlashShape.Point to, int drag, List<Integer> targets) {
            this.from = from;
            this.to = to;
            this.drag = drag;
            this.targets = targets;
        }

        public Severity severity() { return severity; }
    }

    private static Phase phase = Phase.IDLE;
    private static final List<Segment> segments = new ArrayList<>();
    /** Damage already planned per mob. Touched only on the server thread; replaced every session. */
    private static Map<Integer, Double> planned = new HashMap<>();
    private static IntegratedServer server;
    private static UUID playerId;
    private static float previousTickRate = 20;
    private static SlashShape shape;
    private static SlashShape.Point cursor;
    private static int drag, committed, index;
    private static double progress, lastTime, recoveryEnd;
    private static boolean arrived;
    private static double enteredAt, executedAt = Double.NEGATIVE_INFINITY;

    private BladeModeClient() {}

    public static boolean active() { return phase != Phase.IDLE; }
    public static boolean planning() { return phase == Phase.PLANNING; }
    public static double secondsPlanning() { return Blaze3D.getTime() - enteredAt; }
    public static double secondsSinceExecution() { return Blaze3D.getTime() - executedAt; }
    public static List<Segment> segments() { return segments; }
    public static SlashShape.Point cursor() { return cursor; }

    /** The line still being drawn, from the last corner to the cursor, or null. */
    public static SlashShape.Point openCorner() {
        return shape == null || segments.size() >= MAX_SEGMENTS ? null : shape.corners().getLast();
    }

    public static void onKey() {
        if (phase == Phase.IDLE) enter();
        else if (phase == Phase.PLANNING) execute();
    }

    private static void enter() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!StrokeClient.canStroke() || !minecraft.options.getCameraType().isFirstPerson()) return;
        IntegratedServer integrated = minecraft.getSingleplayerServer();
        if (integrated == null || integrated.isPublished()) {
            minecraft.player.displayClientMessage(
                    Component.literal("Blade Mode: только в одиночном мире"), true);
            return;
        }
        StrokeClient.stroke().release(Blaze3D.getTime());
        server = integrated;
        playerId = minecraft.player.getUUID();
        segments.clear();
        planned = new HashMap<>();
        shape = null;
        drag = 0;
        cursor = new SlashShape.Point(minecraft.getWindow().getGuiScaledWidth() / 2.0,
                minecraft.getWindow().getGuiScaledHeight() / 2.0);
        phase = Phase.PLANNING;
        enteredAt = Blaze3D.getTime();
        integrated.execute(() -> {
            previousTickRate = integrated.tickRateManager().tickrate();
            integrated.tickRateManager().setTickRate(SLOW_TICK_RATE);
        });
    }

    private static void restoreTime() {
        IntegratedServer target = server;
        if (target != null) target.execute(() -> target.tickRateManager().setTickRate(previousTickRate));
    }

    public static void onMouseMove(double dx, double dy) {
        if (phase != Phase.PLANNING) return;
        Minecraft minecraft = Minecraft.getInstance();
        cursor = new SlashShape.Point(
                Mth.clamp(cursor.x() + dx, 0, minecraft.getWindow().getGuiScaledWidth()),
                Mth.clamp(cursor.y() + dy, 0, minecraft.getWindow().getGuiScaledHeight()));
        if (shape != null) {
            shape.add(cursor);
            commit(shape.corners());
        }
    }

    public static void onButton(boolean pressed) {
        if (phase != Phase.PLANNING) return;
        if (pressed && shape == null && StrokeClient.canStroke()) {
            int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
            shape = new SlashShape(height * .05, height * .07, cursor);
            drag++;
            committed = 0;
        } else if (!pressed) {
            finishDrag();
        }
    }

    private static void finishDrag() {
        if (shape == null) return;
        commit(shape.vertices());
        shape = null;
        if (segments.size() >= MAX_SEGMENTS) execute();
    }

    private static void commit(List<SlashShape.Point> vertices) {
        while (committed < vertices.size() - 1 && segments.size() < MAX_SEGMENTS) {
            SlashShape.Point from = vertices.get(committed), to = vertices.get(++committed);
            Segment segment = new Segment(from, to, drag, crossed(from, to));
            segments.add(segment);
            judge(segment);
        }
    }

    /** Mobs under the line that are in sword reach and not behind a wall, in the order crossed. */
    private static List<Integer> crossed(SlashShape.Point from, SlashShape.Point to) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        double reach = player.entityInteractionRange();
        List<Entity> near = minecraft.level.getEntities(player,
                player.getBoundingBox().inflate(reach + 2), CombatEngine::isTarget);
        List<Integer> result = new ArrayList<>();
        int steps = Math.max(1, (int) (from.distanceTo(to) / 3));
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            Vec3 end = eye.add(ScreenRays.direction(minecraft, Mth.lerp(f, from.x(), to.x()),
                    Mth.lerp(f, from.y(), to.y())).scale(reach));
            end = CombatEngine.stopAtWall(minecraft.level, player, eye, end);
            for (Entity entity : near) {
                if (!result.contains(entity.getId()) && touches(entity, eye, end)) {
                    result.add(entity.getId());
                }
            }
        }
        return result;
    }

    /** The drawn model decides; the entity box only for mobs whose model was not captured. */
    private static boolean touches(Entity entity, Vec3 from, Vec3 to) {
        var anatomy = AnatomyRenderCapture.shared().targets()
                .find(entity, AnatomyRenderCapture.currentFrame()).orElse(null);
        if (anatomy == null) return entity.getBoundingBox().clip(from, to).isPresent();
        return CutContact.touches(anatomy, DamageStore.shared().find(entity.getUUID()).orElse(null),
                new Vec3d(from.x, from.y, from.z), new Vec3d(to.x, to.y, to.z));
    }

    /** Colours the preview from the real weapon, enchantments and armour, on the server thread. */
    private static void judge(Segment segment) {
        IntegratedServer target = server;
        UUID id = playerId;
        Map<Integer, Double> totals = planned;
        target.execute(() -> {
            ServerPlayer player = target.getPlayerList().getPlayer(id);
            if (player == null) return;
            Severity worst = Severity.WHITE;
            for (int entityId : segment.targets) {
                if (!(player.serverLevel().getEntity(entityId) instanceof LivingEntity mob)) continue;
                DamageSource source = player.damageSources().playerAttack(player);
                float damage = EnchantmentHelper.modifyDamage(player.serverLevel(), player.getMainHandItem(), mob,
                        source, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
                damage = CombatRules.getDamageAfterAbsorb(mob, damage, source, mob.getArmorValue(),
                        (float) mob.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
                double before = totals.getOrDefault(entityId, 0.0);
                Severity severity = Severity.of(before, damage, mob.getHealth() + mob.getAbsorptionAmount());
                totals.put(entityId, before + damage);
                if (severity.ordinal() > worst.ordinal()) worst = severity;
            }
            segment.severity = worst;
        });
    }

    private static void execute() {
        if (shape != null) {
            commit(shape.vertices());
            shape = null;
        }
        restoreTime();
        if (segments.isEmpty()) {
            phase = Phase.IDLE;
            return;
        }
        phase = Phase.EXECUTING;
        executedAt = Blaze3D.getTime();
        index = 0;
        swing();
    }

    private static void swing() {
        Segment segment = segments.get(index);
        double now = Blaze3D.getTime();
        progress = 0;
        arrived = false;
        lastTime = now;
        StrokeClient.stroke().release(now);
        StrokeClient.stroke().pressAt(segment.from.x(), segment.from.y(), now);
    }

    /** Called once per frame. */
    public static void update() {
        if (phase == Phase.IDLE) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        double now = Blaze3D.getTime();
        if (player == null || minecraft.level == null || !player.isAlive()
                || minecraft.getSingleplayerServer() != server
                || !(player.getMainHandItem().getItem() instanceof SwordItem)) {
            abort();
            return;
        }
        if (phase == Phase.PLANNING) {
            if (!StrokeClient.canStroke()) finishDrag();
        } else if (phase == Phase.EXECUTING) {
            double dt = Math.min(.05, now - lastTime);
            lastTime = now;
            if (!StrokeClient.canStroke()) return;
            progress = Math.min(1, progress + dt / SEGMENT_SECONDS);
            Segment segment = segments.get(index);
            ScreenStroke stroke = StrokeClient.stroke();
            if (stroke.head() != null) {
                stroke.move(Mth.lerp(progress, segment.from.x(), segment.to.x()) - stroke.head().x(),
                        Mth.lerp(progress, segment.from.y(), segment.to.y()) - stroke.head().y(), now);
            }
            if (progress < 1) return;
            // The blade is drawn after this update: let the end of the segment be cut first.
            if (!arrived) {
                arrived = true;
                return;
            }
            for (int target : segment.targets) {
                // Health is taken only where the blade really got.
                if (!StrokeClient.takeReached(target)) continue;
                BladeAttacks.flash(target, minecraft.level.getGameTime());
                CombatEngine.executePlanned(server, playerId, target);
            }
            if (++index < segments.size()) {
                swing();
            } else {
                stroke.release(now);
                segments.clear();
                phase = Phase.RECOVERY;
                recoveryEnd = now + RECOVERY_SECONDS;
            }
        } else if (now >= recoveryEnd) {
            phase = Phase.IDLE;
        }
    }

    /** Death, leaving the world or losing the sword: time must never stay slowed. */
    private static void abort() {
        restoreTime();
        StrokeClient.stroke().release(Blaze3D.getTime());
        segments.clear();
        shape = null;
        phase = Phase.IDLE;
    }
}
