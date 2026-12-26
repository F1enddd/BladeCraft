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
    private final WeaponController weaponController = new WeaponController();
    private final SwordDynamics dynamics = weaponController.dynamics();
    private final CombatEngine combatEngine = new CombatEngine();
    private final BladeMode bladeMode = new BladeMode();
    private final Minecraft client;
    private final AttackInputState input = new AttackInputState();
    private final BladeAnimationController animation = new BladeAnimationController();
    private volatile boolean available;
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
        active.input.move(active.client.options.keyAttack.isDown(), active.canControl(), x, y);
    }

    public static SwordDynamics current() { return active == null ? null : active.dynamics; }
    public static boolean isSwordControlled() { return active != null && active.dynamics.isControlled(); }

    private boolean canControl() {
        return client.player != null && client.level != null && client.hasSingleplayerServer()
                && client.player.isAlive() && !client.player.isSpectator() && !client.player.isUsingItem()
                && client.player.getMainHandItem().getItem() instanceof SwordItem
                && client.isWindowActive() && client.mouseHandler.isMouseGrabbed()
                && client.screen == null && client.getOverlay() == null;
    }

    public static boolean ownsAttack(boolean activation) {
        return active != null && BladeAnimationController.ownsAttack(active.canControl(), activation, active.bladeMode.phase());
    }

    public static void loseFocus() {
        if (active == null) return;
        active.input.loseFocus(active.client.options.keyAttack.isDown());
        active.suspend();
    }

    private void suspend() {
        available = false;
        weaponController.acceptInput(false, false, 0, 0);
        animation.reset(dynamics.grip());
        previousHandle = previousTip = null;
    }

    private void tick(Minecraft ignored) {
        available = canControl();
        AttackInputState.Sample sample = input.collect(client.options.keyAttack.isDown(), available);
        if (!available) {
            suspend();
            if (client.level == null || client.player == null || !client.player.isAlive()) {
                bladeMode.leaveWorld();
                cooldown = 0;
            }
            while (gripKey.consumeClick()) { /* discard out-of-context shortcuts */ }
            while (bladeKey.consumeClick()) { /* discard out-of-context shortcuts */ }
            return;
        }
        while (gripKey.consumeClick()) weaponController.setGrip(dynamics.grip() == Grip.ONE_HANDED ? Grip.TWO_HANDED : Grip.ONE_HANDED);
        while (bladeKey.consumeClick()) {
            if (bladeMode.phase() == BladeMode.Phase.READY) bladeMode.begin();
            else if (bladeMode.phase() == BladeMode.Phase.PLANNING) bladeMode.finish();
        }
        bladeMode.tick();
        weaponController.acceptInput(sample.held(), true, sample.dx(), sample.dy());
        if (bladeMode.phase() == BladeMode.Phase.EXECUTING) {
            BladeMode.Pose pose = bladeMode.next();
            if (pose != null) weaponController.drive(pose);
        } else if (bladeMode.phase() == BladeMode.Phase.PLANNING) {
            bladeMode.record(new BladeMode.Pose(dynamics.position(), dynamics.rotation()));
        }
        weaponController.step(1.0 / 20.0);
        animation.advance(dynamics.isControlled(), dynamics.grip());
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
        return active == null || !active.available ? BladeMode.Phase.READY : active.bladeMode.phase();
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
