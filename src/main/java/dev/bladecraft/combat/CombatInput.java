package dev.bladecraft.combat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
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
    private BladeMode.Pose previousPose = dynamics.pose();
    private Vec3 previousVelocity = Vec3.ZERO;
    private long ticks;
    private boolean previousHeld;
    private long blockContactCount;
    private long attackPacketCount;
    private static final int HIT_COOLDOWN_TICKS = 8;
    private final java.util.Map<Integer, Long> hitCooldowns = new java.util.HashMap<>();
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
        if (active == null) return;
        active.input.move(active.client.options.keyAttack.isDown(), active.canControl(), x, y);
    }

    public static SwordDynamics current() { return active == null ? null : active.dynamics; }
    public static boolean isSwordControlled() {
        return active != null && active.canControl()
                && (active.dynamics.isControlled() || active.client.options.keyAttack.isDown());
    }

    /** The camera yields to the weapon while a stroke is held or a trajectory is drawn. */
    public static boolean isViewLocked() {
        return active != null && active.canControl()
                && (active.dynamics.isControlled() || active.client.options.keyAttack.isDown()
                || active.bladeMode.phase() == BladeMode.Phase.PLANNING);
    }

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

    /** Shared transition used by the V key and the opt-in Test Lab. */
    public static BladeMode.Phase toggleBladeMode() {
        if (active == null) return BladeMode.Phase.READY;
        if (active.bladeMode.phase() == BladeMode.Phase.READY) active.bladeMode.begin(active.dynamics.pose());
        else if (active.bladeMode.phase() == BladeMode.Phase.PLANNING) active.bladeMode.finish(active.dynamics.pose());
        return active.bladeMode.phase();
    }

    public static BladeMode.Phase bladeModeState() {
        return active == null ? BladeMode.Phase.READY : active.bladeMode.phase();
    }

    public static void loseFocus() {
        if (active == null) return;
        active.input.loseFocus(active.client.options.keyAttack.isDown());
        active.suspend();
    }

    private void suspend() {
        available = false;
        dynamics.reset();
        weaponController.endPlayback();
        previousPose = dynamics.pose();
        previousVelocity = Vec3.ZERO;
        previousHeld = false;
        animation.reset(dynamics.grip());
        hitCooldowns.clear();
        previousHandle = previousTip = null;
        bladeMode.cancel();
        bladeMode.leaveWorld();
    }

    private void tick(Minecraft ignored) {
        ticks++;
        available = canControl();
        AttackInputState.Sample sample = input.collect(client.options.keyAttack.isDown(), available);
        if (!available) {
            suspend();
            if (client.level == null || client.player == null || !client.player.isAlive()) {
                bladeMode.leaveWorld();
            }
            while (gripKey.consumeClick()) { /* discard out-of-context shortcuts */ }
            while (bladeKey.consumeClick()) { /* discard out-of-context shortcuts */ }
            return;
        }
        while (gripKey.consumeClick()) weaponController.setGrip(dynamics.grip() == Grip.ONE_HANDED ? Grip.TWO_HANDED : Grip.ONE_HANDED);
        // The roll channel and the rendered edge basis must agree on the main-hand side.
        weaponController.setMainSide(client.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1);
        // The scripted phases own the weapon; mouse motion must not perturb them.
        BladeMode.Phase phase = bladeMode.phase();
        if (phase == BladeMode.Phase.READY || phase == BladeMode.Phase.RECOVERY) {
            weaponController.acceptInput(sample.held(), true, sample.dx(), sample.dy());
        }
        while (bladeKey.consumeClick()) toggleBladeMode();
        phase = bladeMode.phase();
        if (phase == BladeMode.Phase.PLANNING) {
            if (sample.held()) {
                // Drawing: the mouse cursor drives the blade tip on the strike plane.
                bladeMode.acceptMouse(sample.dx(), sample.dy());
                BladeMode.Sample planning = bladeMode.planningSample();
                if (planning != null) weaponController.driveSample(planning);
            } else if (previousHeld) {
                // Releasing the stroke is the natural "drawing finished" gesture.
                bladeMode.finish(dynamics.pose());
            }
        }
        previousHeld = sample.held();
        bladeMode.tick(dynamics.pose());
        if (bladeMode.phase() == BladeMode.Phase.EXECUTING) {
            BladeMode.Sample scripted = bladeMode.next();
            if (scripted != null) weaponController.driveSample(scripted);
        } else if (weaponController.isPlayback() && bladeMode.phase() != BladeMode.Phase.PLANNING) {
            weaponController.endPlayback();
        }
        previousPose = dynamics.pose();
        previousVelocity = dynamics.velocity();
        weaponController.step(1.0 / 20.0);
        // The controlled pose stays visible through planning, playback and recovery.
        animation.advance(dynamics.isControlled() || bladeMode.phase() != BladeMode.Phase.READY, dynamics.grip());
        detectContacts();
    }

    public static PlayerFrames.View view(AbstractClientPlayer player, float partialTick) {
        if (active == null || player != active.client.player || !active.animation.visible() || !active.canControl()) return null;
        double t = Math.clamp(partialTick, 0, 1);
        PlayerSpace space = PlayerFrames.capture(player, (float) t);
        boolean scripted = active.weaponController.isPlayback();
        // During scripted phases the recorded pose defines the blade; velocity-based
        // blending would silently replace the drawn trajectory with a motion shortcut.
        Vec3 velocity = scripted ? Vec3.ZERO : active.previousVelocity.lerp(active.dynamics.velocity(), t);
        BladeMode.Pose pose = active.previousPose.interpolate(active.dynamics.pose(), t);
        double support = active.animation.support(t);
        HandPose solved = scripted ? HandPose.solveDirect(space, pose, support)
                : HandPose.solve(space, pose, velocity, support);
        return new PlayerFrames.View(space, solved, active.animation.weight(t));
    }

    private void detectContacts() {
        PlayerSpace frame = PlayerFrames.capture(client.player, 1);
        boolean playback = weaponController.isPlayback();
        WeaponTransform weapon = (playback
                ? HandPose.solveDirect(frame, dynamics.pose(), animation.support(1))
                : HandPose.solve(frame, dynamics.pose(), dynamics.velocity(), animation.support(1))).weapon();
        Vec3 handle = frame.world(weapon.edge());
        Vec3 tip = frame.world(weapon.tip());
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
                    blockContactCount++;
                    Direction face = block.getDirection();
                    Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
                    dynamics.collide(frame.localDirection(normal), .08);
                    // A scripted strike stops at the wall instead of slicing through it.
                    if (playback) bladeMode.cancel();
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
                        client.player.getMainHandItem(), entity, movement.length(), movement, frame.worldDirection(weapon.axis()));
                Long lastHit = hitCooldowns.get(entity.getId());
                boolean cooling = lastHit != null && ticks - lastHit < HIT_COOLDOWN_TICKS;
                if (hit && bladeMode.phase() != BladeMode.Phase.PLANNING && !cooling && assessment.eligible()) {
                    lastAssessment = assessment;
                    if (combatEngine.applyVanillaAttack(client, entity)) {
                        attackPacketCount++;
                        if (hitCooldowns.size() > 128) hitCooldowns.clear();
                        hitCooldowns.put(entity.getId(), ticks);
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

    public SwordDynamics dynamics() { return dynamics; }
    public BladeMode bladeMode() { return bladeMode; }
    public static BladeMode.Phase currentBladeMode() {
        return active == null || !active.available ? BladeMode.Phase.READY : active.bladeMode.phase();
    }
    public static int bladePoseCount() { return active == null ? 0 : active.bladeMode.path().size(); }
    public static int bladePlanningTicksRemaining() {
        return active == null ? 0 : active.bladeMode.planningTicksRemaining();
    }
    public static CombatEngine.Assessment lastAssessment() {
        return active == null ? new CombatEngine.Assessment(0, CombatEngine.Severity.MINOR, false) : active.lastAssessment;
    }
    public static long blockContactCount() { return active == null ? 0 : active.blockContactCount; }
    public static long attackPacketCount() { return active == null ? 0 : active.attackPacketCount; }
    public static void registerEnchantmentModifier(CombatEngine.EnchantmentModifier modifier) {
        if (active != null) active.combatEngine.addEnchantmentModifier(modifier);
    }

    public static java.util.List<Vec3> previewWorldPath() {
        if (active == null || active.client.player == null) return java.util.List.of();
        PlayerSpace frame = PlayerFrames.capture(active.client.player, 1);
        return active.bladeMode.path().stream().map(pose ->
                frame.world(HandPose.solveDirect(frame, pose, active.animation.support(1)).weapon().tip())).toList();
    }
}
