package dev.bladecraft.combat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.item.SwordItem;
/** Polls captured mouse motion and advances the local weapon simulation. */
public final class CombatInput {
    private static CombatInput active;
    private final SwordDynamics dynamics = new SwordDynamics();
    private final CombatEngine combatEngine = new CombatEngine();
    private final BladeMode bladeMode = new BladeMode();
    private final Minecraft client;
    private Vec3 target = new Vec3(.35, -.25, .55);
    private Vec3 targetRotation = new Vec3(-.2, 0, .1);
    private double mouseDeltaX, mouseDeltaY;
    private int cooldown;
    private CombatEngine.Assessment lastAssessment = new CombatEngine.Assessment(0, CombatEngine.Severity.MINOR, false);
    private Vec3 previousHandle;
    private Vec3 previousTip;
    private final KeyMapping gripKey = new KeyMapping("key.bladecraft.grip", InputConstants.Type.KEYSYM,
            org.lwjgl.glfw.GLFW.GLFW_KEY_G, "category.bladecraft");
    private final KeyMapping bladeKey = new KeyMapping("key.bladecraft.blade_mode", InputConstants.Type.KEYSYM,
            org.lwjgl.glfw.GLFW.GLFW_KEY_V, "category.bladecraft");

    private CombatInput(Minecraft client) { this.client = client; }

    public static void register(Minecraft client) {
        CombatInput input = new CombatInput(client);
        active = input;
        KeyBindingHelper.registerKeyBinding(input.gripKey);
        KeyBindingHelper.registerKeyBinding(input.bladeKey);
        ClientTickEvents.END_CLIENT_TICK.register(input::tick);
        ClientHud.register();
    }

    public static void onMouseMove(double x, double y) {
        if (active == null || !active.dynamics.isControlled()) return;
        active.mouseDeltaX = Math.max(-40, Math.min(40, active.mouseDeltaX + x));
        active.mouseDeltaY = Math.max(-40, Math.min(40, active.mouseDeltaY + y));
    }

    public static SwordDynamics current() { return active == null ? null : active.dynamics; }
    public static boolean isSwordControlled() { return active != null && active.dynamics.isControlled(); }

    private void tick(Minecraft ignored) {
        while (gripKey.consumeClick()) dynamics.setGrip(dynamics.grip() == Grip.ONE_HANDED ? Grip.TWO_HANDED : Grip.ONE_HANDED);
        while (bladeKey.consumeClick()) {
            if (bladeMode.phase() == BladeMode.Phase.READY) bladeMode.begin();
            else if (bladeMode.phase() == BladeMode.Phase.PLANNING) bladeMode.finish();
        }
        bladeMode.tick();
        if (client.player == null || client.level == null) {
            dynamics.setControlled(false);
            mouseDeltaX = mouseDeltaY = 0;
            previousHandle = null;
            previousTip = null;
            return;
        }
        boolean sword = client.player.getMainHandItem().getItem() instanceof SwordItem;
        dynamics.setControlled(client.options.keyAttack.isDown() && sword);
        if (dynamics.isControlled()) {
            double dx = mouseDeltaX, dy = mouseDeltaY;
            mouseDeltaX = mouseDeltaY = 0;
            target = target.add(new Vec3(dx * .018, -dy * .018, 0)).clampLength(1.45);
            targetRotation = targetRotation.add(new Vec3(-dy * .035, dx * .035, dx * .018));
        } else {
            mouseDeltaX = mouseDeltaY = 0;
        }
        if (bladeMode.phase() == BladeMode.Phase.EXECUTING) {
            BladeMode.Pose pose = bladeMode.next();
            if (pose != null) { target = pose.position(); targetRotation = pose.rotation(); dynamics.setControlled(true); }
        } else if (bladeMode.phase() == BladeMode.Phase.PLANNING) {
            bladeMode.record(new BladeMode.Pose(dynamics.position(), dynamics.rotation()));
        }
        dynamics.step(target, targetRotation, 1.0 / 20.0);
        if (cooldown > 0) cooldown--;
        detectContacts();
    }

    private Vec3 worldPoint(Vec3 local) {
        double yaw = Math.toRadians(client.player.getYRot());
        double c = Math.cos(yaw), s = Math.sin(yaw);
        return new Vec3(client.player.getX() + c * local.x() - s * local.z(),
                client.player.getY() + 1.1 + local.y(),
                client.player.getZ() + s * local.x() + c * local.z());
    }

    private void detectContacts() {
        Vec3 handle = worldPoint(dynamics.position());
        Vec3 tip = worldPoint(dynamics.position().add(new Vec3(0, 0, .78)));
        if (previousTip == null || previousHandle == null) {
            previousHandle = handle;
            previousTip = tip;
        }
        if (dynamics.isControlled()) {
            int samples = SweptBlade.sampleCount(previousHandle, previousTip, handle, tip);
            for (int i = 0; i <= samples; i++) {
                double t = (double) i / samples;
                Vec3 sampleHandle = interpolate(previousHandle, handle, t);
                Vec3 sampleTip = interpolate(previousTip, tip, t);
                BlockHitResult block = client.level.clip(new net.minecraft.world.level.ClipContext(
                        sampleHandle.toMinecraft(), sampleTip.toMinecraft(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, client.player));
                if (block.getType() != HitResult.Type.MISS) {
                    Direction face = block.getDirection();
                    Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
                    dynamics.collide(worldToLocal(normal), .08);
                    break;
                }
            }
            AABB sweep = ContactDetector.broadPhase(previousHandle, previousTip, handle, tip);
            for (Entity entity : client.level.getEntities(client.player, sweep)) {
                if (!(entity instanceof LivingEntity)) continue;
                AABB box = entity.getBoundingBox();
                boolean hit = ContactDetector.intersects(previousHandle, previousTip, handle, tip, box);
                Vec3 movement = tip.subtract(previousTip).multiply(20);
                CombatEngine.Assessment assessment = combatEngine.assess(
                        client.player.getMainHandItem(), entity, movement.length(), movement, bladeAxisInWorld());
                if (hit && cooldown == 0 && assessment.eligible()) {
                    lastAssessment = assessment;
                    if (combatEngine.applyVanillaAttack(client, entity)) {
                        cooldown = 8;
                        break;
                    }
                }
            }
        }
        previousHandle = handle;
        previousTip = tip;
    }

    private static Vec3 interpolate(Vec3 from, Vec3 to, double t) {
        return from.add(to.subtract(from).multiply(t));
    }

    private Vec3 worldToLocal(Vec3 vector) {
        double yaw = Math.toRadians(client.player.getYRot());
        double c = Math.cos(yaw), s = Math.sin(yaw);
        return new Vec3(c * vector.x() + s * vector.z(), vector.y(), -s * vector.x() + c * vector.z());
    }

    private Vec3 bladeAxisInWorld() {
        Vec3 rotation = dynamics.rotation();
        Vec3 local = new Vec3(Math.sin(rotation.y()) * Math.cos(rotation.z()),
                -Math.sin(rotation.x()), Math.cos(rotation.y()) * Math.cos(rotation.z()));
        double yaw = Math.toRadians(client.player.getYRot());
        double c = Math.cos(yaw), s = Math.sin(yaw);
        return new Vec3(c * local.x() - s * local.z(), local.y(), s * local.x() + c * local.z()).normalized();
    }

    public SwordDynamics dynamics() { return dynamics; }
    public BladeMode bladeMode() { return bladeMode; }
    public static BladeMode.Phase currentBladeMode() {
        return active == null ? BladeMode.Phase.READY : active.bladeMode.phase();
    }
    public static CombatEngine.Assessment lastAssessment() {
        return active == null ? new CombatEngine.Assessment(0, CombatEngine.Severity.MINOR, false) : active.lastAssessment;
    }
    public static void registerEnchantmentModifier(CombatEngine.EnchantmentModifier modifier) {
        if (active != null) active.combatEngine.addEnchantmentModifier(modifier);
    }

    public static java.util.List<Vec3> previewWorldPath() {
        if (active == null || active.client.player == null) return java.util.List.of();
        return active.bladeMode.path().stream().map(pose -> active.worldPoint(pose.position())).toList();
    }
}
