package dev.bladecraft.lab;

import com.mojang.blaze3d.platform.InputConstants;
import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.combat.Grip;
import dev.bladecraft.combat.WorldTimeScale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.SwordItem;
import dev.bladecraft.combat.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Opt-in singleplayer checks. No system input, camera corrections or production entrypoint. */
public final class LabClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("BladeCraftLab");
    private static LabClient active;
    private static final int CYCLE = 82;
    private Minecraft mc;
    private String scenario, run;
    private CameraType original;
    private Grip originalGrip;
    private float yaw, pitch;
    private int tick, frames, moves, presses, releases, heldTicks;
    private boolean pressed;
    private boolean autoRequested;
    private boolean autoFinished;
    private String autoMode;
    private int warmup;
    private double excursion;
    private double smoothTipTravel, strikeTipTravel;
    private Vec3 lastStrokeTip;
    private long allowedTicksAtPlanningStart;
    private long frozenTicksAtPlanningStart;
    private long blockContactsAtStart;
    private long attackPacketsAtStart;
    private float targetHealthAtStart;

    @Override public void onInitializeClient() {
        mc = Minecraft.getInstance();
        if (!Files.isRegularFile(mc.gameDirectory.toPath().resolve(".bladecraft-test-instance"))) return;
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var root = literal("bctest");
            for (String name : new String[]{"poses", "watch", "blade", "wall", "combat"}) {
                root.then(literal(name).executes(context -> start(name)));
            }
            dispatcher.register(root);
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (active == this) before();
            else if (!autoRequested && !autoFinished && ("poses".equals(System.getProperty("bladecraft.lab.autorun"))
                    || "blade".equals(System.getProperty("bladecraft.lab.autorun"))
                    || "wall".equals(System.getProperty("bladecraft.lab.autorun"))
                    || "combat".equals(System.getProperty("bladecraft.lab.autorun"))
                    || "watch".equals(System.getProperty("bladecraft.lab.autorun")))
                    && lab() && client.isWindowActive()
                    && client.screen == null && client.getOverlay() == null) {
                autoRequested = true;
                autoMode = System.getProperty("bladecraft.lab.autorun");
                client.player.connection.sendCommand("function bladecraft_lab:warp/"
                        + ("poses".equals(autoMode) ? "animation" : "combat"));
                client.player.connection.sendCommand("time set day");
                if ("combat".equals(autoMode)) {
                    client.player.connection.sendCommand("function bladecraft_lab:scenario/combat");
                    warmup = 100;
                } else warmup = 40;
            } else if (autoRequested && client.isWindowActive()
                    && client.screen == null && client.getOverlay() == null && lab()) {
                if (warmup > 0) warmup--;
                if (warmup == 0) {
                    if (!client.mouseHandler.isMouseGrabbed()) client.mouseHandler.grabMouse();
                    if (client.mouseHandler.isMouseGrabbed()) {
                        if (start(autoMode) > 0) autoFinished = true;
                        else warmup = 20;
                    }
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (active == this) after();
        });
        WorldRenderEvents.END.register(context -> {
            if (active == this) frames++;
        });
    }

    private boolean lab() {
        var server = mc.getSingleplayerServer();
        return server != null && !server.isPublished() && server.getWorldData().getLevelName().equals("BladeCraft Lab")
                && mc.player != null && mc.player.isAlive() && mc.player.getMainHandItem().getItem() instanceof SwordItem;
    }

    private int start(String name) {
        if (active != null || !lab() || mc.options.keyAttack.isDown() || mc.player.swinging
                || mc.gameMode.isDestroying()) {
            mc.gui.getChat().addMessage(Component.literal("BladeCraft Lab requires an idle local session and a sword"));
            return 0;
        }
        active = this;
        scenario = name;
        run = "bc-" + System.currentTimeMillis() + "-";
        original = mc.options.getCameraType();
        originalGrip = CombatInput.current().grip();
        tick = -1;
        frames = moves = presses = releases = heldTicks = 0;
        pressed = false;
        excursion = 0;
        smoothTipTravel = strikeTipTravel = 0;
        lastStrokeTip = null;
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        LOG.info("BC-LAB start {} {} yaw={} pitch={} grip={}", scenario, run, yaw, pitch, originalGrip);
        return 1;
    }

    /** Native mouse trace is armed explicitly and never combined with generated events. */
    public static void observe(String kind, double dx, double dy) {
        LabClient test = active;
        if (test == null || !test.scenario.equals("watch") || test.mc.screen != null || !test.lab()) return;
        var client = test.mc;
        if (kind.equals("down")) test.presses++;
        if (kind.equals("up")) test.releases++;
        if (kind.equals("move") && ++test.moves > 180) return;
        LOG.info("BC-WATCH t={} {} d=({}, {}) focused={} captured={} held={} controlled={} yaw={} pitch={}",
                test.tick, kind, dx, dy, client.isWindowActive(), client.mouseHandler.isMouseGrabbed(),
                client.options.keyAttack.isDown(), CombatInput.isSwordControlled(),
                client.player.getYRot(), client.player.getXRot());
    }

    private void before() {
        if (!lab() || !mc.isWindowActive() || !mc.mouseHandler.isMouseGrabbed() || mc.screen != null
                || mc.getOverlay() != null || mc.isPaused()) {
            finish("ABORT context changed");
            return;
        }
        if (scenario.equals("watch")) return;
        if (scenario.equals("blade")) {
            beforeBlade();
            return;
        }
        if (scenario.equals("wall")) {
            beforeWall();
            return;
        }
        if (scenario.equals("combat")) {
            beforeCombat();
            return;
        }
        int local = tick % CYCLE;
        int pass = tick / CYCLE;
        if (local == 0) {
            excursion = 0;
            frames = 0;
            mc.gui.getChat().clearMessages(false);
            mc.options.setCameraType(pass < 2 ? CameraType.FIRST_PERSON
                    : pass < 4 ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
            grip(pass % 2 == 0 ? Grip.ONE_HANDED : Grip.TWO_HANDED);
        }
        if (local == 7) {
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
            press(true);
        }
        if (local == 14) shot("guard-" + pass);
        if (local == 15) move(35, 0);
        if (local == 18) shot("horizontal-" + pass);
        if (local == 20) move(0, -35);
        if (local == 23) shot("vertical-" + pass);
        if (local == 24) move(30, -30);
        if (local == 27) shot("diagonal-" + pass);
        if (local == 31 || local == 33 || local == 35) move(2, 0);
        if (local == 36) shot("smooth-" + pass);
        if (local == 39) move(-40, 0);
        if (local == 40) move(0, 40);
        if (local == 43) move(40, -40);
        if (local == 46) move(-40, 0);
        if (local == 50) shot("change-" + pass);
        if (local == 51) shot("extent-" + pass);
        if (local == 52) move(40, 35);
        if (local == 53) move(25, 12);
        if (local == 55) press(false);
        if (local == 75 && pass == 0) shot("vanilla");
    }

    private void after() {
        if (mc.player == null || mc.gameMode == null) {
            finish("ABORT disconnected");
            return;
        }
        var sword = CombatInput.current();
        int local = tick % CYCLE;
        int pass = tick / CYCLE;
        if (sword.isControlled()) {
            heldTicks++;
            excursion = Math.max(excursion, sword.rotation().subtract(dev.bladecraft.combat.SwordDynamics.GUARD_ROTATION).length());
        }
        if (scenario.equals("watch")) {
            if (sword.isControlled() && heldTicks < 60) {
                LOG.info("BC-WATCH t={} held rotation={} swing={} mining={}", tick, sword.rotation(),
                        mc.player.swinging, mc.gameMode.isDestroying());
            }
            if (++tick == 900) finish("OBSERVED");
            return;
        }
        if (scenario.equals("blade")) {
            afterBlade();
            return;
        }
        if (scenario.equals("wall")) {
            afterWall();
            return;
        }
        if (scenario.equals("combat")) {
            afterCombat();
            return;
        }
        if (pressed != sword.isControlled() || pressed != mc.options.keyAttack.isDown()
                || mc.player.swinging || mc.gameMode.isDestroying()
                || pressed && (Math.abs(mc.player.getYRot() - yaw) > .01
                || Math.abs(mc.player.getXRot() - pitch) > .01)) {
            finish("FAIL attack, swing, mining or camera");
            return;
        }
        var view = CombatInput.view(mc.player, 1);
        if (local >= 12 && local < 55) {
            boolean dual = tick / CYCLE % 2 != 0;
            if (view == null || view.weight() != 1 || view.pose().support() != (dual ? 1 : 0)
                    || view.pose().main().joints().wrist().subtract(view.pose().weapon().handle()).length() > 1e-6
                    || dual && view.pose().other().joints().wrist().subtract(view.pose().weapon().secondGrip()).length() > 1e-6) {
                finish("FAIL wrist, grip or blend");
                return;
            }
        }
        if (local == 75) {
            LOG.info("BC-LAB {} {} frames={} peak={} yaw={} pitch={} restored={}", mc.options.getCameraType(),
                    sword.grip(), frames, excursion, mc.player.getYRot(), mc.player.getXRot(), view == null);
            if (view != null || frames < 5 || excursion < .08
                    || pass == 0 && strikeTipTravel < smoothTipTravel * 2) {
                finish("FAIL motion, frame count or return");
                return;
            }
        }
        if (++tick == 6 * CYCLE) finish("PASS");
    }

    private void beforeBlade() {
        if (tick == 0) LOG.info("BC-LAB blade toggle result={}", CombatInput.toggleBladeMode());
        if (tick == 1) press(true);
        if (tick >= 10 && tick < 190 && tick % 10 == 0) {
            int direction = (tick / 10 - 1) % 4;
            if (direction == 0) move(35, 0);
            else if (direction == 1) move(0, -35);
            else if (direction == 2) move(-35, 0);
            else move(0, 35);
        }
        if (tick == 199) press(false);
    }

    private void afterBlade() {
        if (tick == 0) {
            allowedTicksAtPlanningStart = WorldTimeScale.worldTickCount();
            frozenTicksAtPlanningStart = WorldTimeScale.frozenTickCount();
            LOG.info("BC-LAB blade started phase={} rawPhase={} controlled={}", CombatInput.currentBladeMode(),
                    CombatInput.bladeModeState(), CombatInput.isSwordControlled());
        }
        if (tick == 198) {
            var phase = CombatInput.currentBladeMode();
            int poses = CombatInput.bladePoseCount();
            long worldTicks = WorldTimeScale.worldTickCount() - allowedTicksAtPlanningStart;
            long frozenTicks = WorldTimeScale.frozenTickCount() - frozenTicksAtPlanningStart;
            LOG.info("BC-LAB blade recording phase={} rawPhase={} remaining={} poses={} controlled={} frozenWorldTicks={} allowedWorldTicks={}",
                    phase, CombatInput.bladeModeState(), CombatInput.bladePlanningTicksRemaining(), poses,
                    CombatInput.isSwordControlled(), frozenTicks, worldTicks);
            if (phase != dev.bladecraft.combat.BladeMode.Phase.PLANNING || poses < 8
                    || worldTicks != 0 || frozenTicks <= 0) {
                finish("FAIL planning or recorded strikes");
                return;
            }
            LOG.info("BC-LAB blade planning ticks={} remaining={} poses={} frozenWorldTicks={} allowedWorldTicks={}",
                    tick, CombatInput.bladePlanningTicksRemaining(), CombatInput.bladePoseCount(),
                    WorldTimeScale.frozenTickCount() - frozenTicksAtPlanningStart,
                    WorldTimeScale.worldTickCount() - allowedTicksAtPlanningStart);
            shot("blade-plan");
        }
        if (tick == 200) {
            var phase = CombatInput.currentBladeMode();
            if (phase != dev.bladecraft.combat.BladeMode.Phase.EXECUTING
                    && phase != dev.bladecraft.combat.BladeMode.Phase.RECOVERY) {
                finish("FAIL playback did not start after ten-second recording");
                return;
            }
            LOG.info("BC-LAB blade playback phase={} poses={}", phase, CombatInput.bladePoseCount());
            shot("blade-playback");
        }
        if (tick == 260) {
            var phase = CombatInput.currentBladeMode();
            LOG.info("BC-LAB blade recovery phase={} poses={}", phase, CombatInput.bladePoseCount());
            if (phase != dev.bladecraft.combat.BladeMode.Phase.READY) {
                finish("FAIL playback recovery");
                return;
            }
            shot("blade-recovery");
            finish("PASS");
            return;
        }
        tick++;
    }

    private void beforeWall() {
        if (tick == 0) {
            blockContactsAtStart = CombatInput.blockContactCount();
            mc.player.connection.sendCommand("setblock 12 101 0 minecraft:stone");
            mc.player.connection.sendCommand("setblock 12 102 0 minecraft:stone");
            mc.player.connection.sendCommand("tp @s 12.5 101 1.5 180 25");
        }
        if (tick == 30) press(true);
        if (tick == 31) move(35, 0);
        if (tick == 35) move(-35, 0);
        if (tick == 39) move(0, -30);
        if (tick == 43) move(0, 30);
        if (tick == 60) press(false);
        if (tick == 64) {
            mc.player.connection.sendCommand("setblock 12 101 0 minecraft:oak_fence");
            mc.player.connection.sendCommand("setblock 12 102 0 minecraft:air");
        }
    }

    private void afterWall() {
        if (tick == 75) {
            long contacts = CombatInput.blockContactCount() - blockContactsAtStart;
            LOG.info("BC-LAB wall contacts={} heldTicks={} yaw={} pitch={}", contacts, heldTicks,
                    mc.player.getYRot(), mc.player.getXRot());
            shot("wall");
            finish(contacts > 0 && !mc.player.swinging && !mc.gameMode.isDestroying() ? "PASS" : "FAIL block contact");
            return;
        }
        tick++;
    }

    private void beforeCombat() {
        if (tick == 0) {
            mc.player.connection.sendCommand("tp @s 12.5 101 9 180 0");
            mc.player.connection.sendCommand("tp @e[tag=bc_lab_combat,type=minecraft:skeleton,limit=1,sort=nearest] 12.8 101 8.2");
            mc.player.connection.sendCommand("data merge entity @e[tag=bc_lab_combat,type=minecraft:skeleton,limit=1,sort=nearest] {NoAI:1b}");
        }
        if (tick == 20) {
            LivingEntity target = targetSkeleton();
            if (target == null) {
                finish("FAIL target skeleton missing");
                return;
            }
            targetHealthAtStart = target.getHealth();
            attackPacketsAtStart = CombatInput.attackPacketCount();
            LOG.info("BC-LAB combat target id={} health={} position={}", target.getId(), targetHealthAtStart,
                    target.position());
        }
        if (tick == 25) press(true);
        if (tick == 26) move(35, 0);
        if (tick == 30) move(0, -35);
        if (tick == 34) move(-35, 0);
        if (tick == 38) move(0, 35);
        if (tick == 55) press(false);
    }

    private void afterCombat() {
        if (tick == 80) {
            LivingEntity target = targetSkeleton();
            float health = target == null ? 0 : target.getHealth();
            long packets = CombatInput.attackPacketCount() - attackPacketsAtStart;
            LOG.info("BC-LAB combat targetHealth={} startHealth={} attackPackets={} heldTicks={} yaw={} pitch={}",
                    health, targetHealthAtStart, attackPacketsAtStart, heldTicks, mc.player.getYRot(), mc.player.getXRot());
            shot("combat");
            finish(target != null && health < targetHealthAtStart && packets > 0 && !mc.player.swinging
                    && !mc.gameMode.isDestroying() ? "PASS" : "FAIL no server damage");
            return;
        }
        tick++;
    }

    private LivingEntity targetSkeleton() {
        return mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(11, 100, 7, 14, 104, 10),
                entity -> entity.getType() == EntityType.SKELETON)
                .stream().findFirst().orElse(null);
    }

    private void grip(Grip target) {
        if (CombatInput.current().grip() != target) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_G));
    }

    private void press(boolean down) {
        KeyMapping.set(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT), down);
        pressed = down;
        if (down) presses++; else releases++;
    }

    private void move(double dx, double dy) {
        CombatInput.onMouseMove(dx, dy);
        moves++;
    }

    private void shot(String label) {
        var view = CombatInput.view(mc.player, 1);
        if (view != null) {
            Vec3 tip = view.pose().weapon().tip();
            Vec3 expected = null;
            if (label.startsWith("horizontal-")) expected = new Vec3(1, 0, 0);
            else if (label.startsWith("vertical-")) expected = new Vec3(0, 1, 0);
            else if (label.startsWith("diagonal-")) expected = new Vec3(1, 1, 0).normalized();
            if (expected != null && lastStrokeTip != null) {
                // The strike is verified by the tip's actual motion: the mouse direction
                // must carry the tip, and the blade must keep a natural raised orientation
                // instead of lying flat sideways.
                Vec3 travel = tip.subtract(lastStrokeTip);
                double distance = travel.length();
                double alignment = distance < 1e-6 ? 0 : travel.dot(expected) / distance;
                double lift = view.pose().weapon().axis().y();
                LOG.info("BC-LAB stroke {} tipTravel={} alignment={} lift={} support={} weight={}", label,
                        distance, alignment, lift, view.pose().support(), view.weight());
                if (distance < .1 || alignment < .45 || lift < .25) finish("FAIL strike direction " + label);
            } else {
                LOG.info("BC-LAB stroke {} tip={} support={} weight={}", label,
                        tip, view.pose().support(), view.weight());
                if (label.startsWith("smooth-")) {
                    if (lastStrokeTip != null) smoothTipTravel = tip.subtract(lastStrokeTip).length();
                }
            }
            if (label.startsWith("change-") && lastStrokeTip != null) {
                strikeTipTravel = tip.subtract(lastStrokeTip).length();
            }
            lastStrokeTip = tip;
        }
        String name = run + label + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                message -> LOG.info("BC-LAB screenshot {}", message.getString()));
    }

    private void finish(String result) {
        active = null;
        if (pressed) {
            if (mc.screen == null && mc.player != null) press(false);
            else mc.options.keyAttack.setDown(false);
        }
        if (!scenario.equals("watch")) {
            mc.options.setCameraType(original);
            if (lab()) grip(originalGrip);
        }
        LOG.info("BC-LAB {} {} ticks={} down={} up={} moves={} heldTicks={} yaw={} pitch={} swing={} mining={}",
                scenario, result, tick, presses, releases, moves, heldTicks,
                mc.player == null ? null : mc.player.getYRot(), mc.player == null ? null : mc.player.getXRot(),
                mc.player != null && mc.player.swinging, mc.gameMode != null && mc.gameMode.isDestroying());
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("BC " + scenario + " " + result), true);
        if (autoFinished) mc.stop();
    }
}
