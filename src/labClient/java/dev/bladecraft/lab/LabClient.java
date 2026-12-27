package dev.bladecraft.lab;

import dev.bladecraft.lab.mixin.MouseHandlerInvoker;
import dev.bladecraft.stroke.BladeFollow;
import dev.bladecraft.stroke.ScreenStroke;
import dev.bladecraft.stroke.StrokeClient;
import dev.bladecraft.stroke.StrokePoint;
import dev.bladecraft.stroke.StrokeRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/**
 * Opt-in singleplayer checks for the screen stroke, loaded only by the marked Test Lab
 * instance. No production entrypoint.
 *
 * <p>{@code trail} exercises the real client gating and rendering: button events go through
 * the genuine {@link net.minecraft.client.MouseHandler#onPress} callbacks (so the mixins,
 * the GUI guard and the stroke gating all run), while move deltas are fed to the stroke
 * adapter directly - synthetic cursor positions on a desktop with a live physical mouse are
 * not reproducible. The trail scenario is synthetic; the native mouse run is {@code watch}.
 *
 * <p>{@code watch} generates nothing: it only logs genuine desktop mouse callbacks and the
 * stroke state for a native mouse run.
 */
public final class LabClient implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("BladeCraftLab");
    private static final int WATCH_TICKS = 400;
    private static LabClient active;

    private Minecraft mc;
    private String scenario, run, autoMode;
    private float strokeYaw, strokePitch, releaseYaw;
    private int tick, shots, downs, ups, nativeMoves, activeMoves;
    private double cameraDrift, releaseDrift;
    private boolean pressed, autoRequested, autoFinished, prepared, wasActive, swordless;
    private int warmup, originalSlot = -1;
    private float originalPitch;
    private boolean expectScreen, expectInactive;
    private StrokeRenderer.BladeDebug bladeReference;
    private final List<String> failures = new ArrayList<>();

    @Override public void onInitializeClient() {
        mc = Minecraft.getInstance();
        if (!Files.isRegularFile(mc.gameDirectory.toPath().resolve(".bladecraft-test-instance"))) return;
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var root = literal("bctest");
            for (String name : new String[]{"trail", "watch"}) {
                root.then(literal(name).executes(context -> start(name)));
            }
            dispatcher.register(root);
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (active == this) {
                before();
                return;
            }
            String mode = System.getProperty("bladecraft.lab.autorun");
            if (mode == null || autoRequested || autoFinished || client.player == null || client.level == null) return;
            var server = client.getSingleplayerServer();
            if (server == null || server.isPublished() || !server.getWorldData().getLevelName().equals("BladeCraft Lab")) return;
            if (!prepared) {
                prepared = true;
                client.player.connection.sendCommand("function bladecraft_lab:warp/animation");
                client.player.connection.sendCommand("time set day");
                client.player.connection.sendCommand("clear @s");
                client.player.connection.sendCommand("item replace entity @s weapon.mainhand with minecraft:diamond_sword");
            }
            if (!idle() || !client.isWindowActive() || client.screen != null || client.getOverlay() != null) return;
            if (warmup++ < 40) return;
            if (!client.mouseHandler.isMouseGrabbed()) client.mouseHandler.grabMouse();
            if (!client.mouseHandler.isMouseGrabbed()) return;
            autoMode = mode;
            if (start(mode) > 0) autoFinished = true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (active == this) after();
        });
    }

    private boolean idle() {
        var server = mc.getSingleplayerServer();
        return server != null && !server.isPublished() && server.getWorldData().getLevelName().equals("BladeCraft Lab")
                && mc.player != null && mc.player.isAlive();
    }

    private boolean lab() {
        return idle() && (swordless || mc.player.getMainHandItem().getItem() instanceof SwordItem);
    }

    private int start(String name) {
        if (active != null || !lab() || mc.gameMode.isDestroying()) {
            mc.gui.getChat().addMessage(Component.literal("BladeCraft Lab requires an idle local session and a sword"));
            return 0;
        }
        active = this;
        scenario = name;
        run = "bc-" + System.currentTimeMillis() + "-";
        tick = shots = downs = ups = nativeMoves = activeMoves = 0;
        cameraDrift = releaseDrift = 0;
        pressed = wasActive = expectScreen = expectInactive = swordless = false;
        bladeReference = null;
        originalSlot = -1;
        failures.clear();
        LOG.info("BC-LAB start {} {} yaw={} pitch={}", scenario, run, mc.player.getYRot(), mc.player.getXRot());
        return 1;
    }

    /** Native mouse trace, armed only by {@code watch}; never combined with generated events. */
    public static void observe(String kind, double dx, double dy) {
        LabClient test = active;
        if (test == null || !test.scenario.equals("watch") || test.mc.screen != null) return;
        var client = test.mc;
        boolean activeStroke = StrokeClient.stroke().isActive();
        if (kind.equals("move")) {
            test.nativeMoves++;
            if (activeStroke) test.activeMoves++;
            if (test.nativeMoves > 240) return;
        } else if (kind.equals("down")) {
            test.downs++;
            test.strokeYaw = client.player.getYRot();
            test.strokePitch = client.player.getXRot();
        } else if (kind.equals("up")) {
            test.ups++;
            test.releaseYaw = client.player.getYRot();
        }
        LOG.info("BC-WATCH t={} {} d=({}, {}) focused={} captured={} controlled={} yaw={} pitch={}",
                test.tick, kind, dx, dy, client.isWindowActive(), client.mouseHandler.isMouseGrabbed(),
                activeStroke, client.player.getYRot(), client.player.getXRot());
    }

    private void before() {
        if (!lab() || mc.getOverlay() != null || mc.isPaused()
                || (mc.screen != null) != expectScreen
                || (!mc.isWindowActive()) != expectInactive
                || mc.screen == null && !mc.mouseHandler.isMouseGrabbed()) {
            finish("ABORT context changed screen=" + mc.screen + " active=" + mc.isWindowActive());
            return;
        }
        if (scenario.equals("watch")) watch();
        else trail();
    }

    private void after() {
        boolean activeStroke = StrokeClient.stroke().isActive();
        if (activeStroke) {
            if (!wasActive && scenario.equals("watch")) {
                strokeYaw = mc.player.getYRot();
                strokePitch = mc.player.getXRot();
            }
            cameraDrift = Math.max(cameraDrift, Math.max(Math.abs(mc.player.getYRot() - strokeYaw),
                    Math.abs(mc.player.getXRot() - strokePitch)));
        }
        wasActive = activeStroke;
        if (++tick == (scenario.equals("watch") ? WATCH_TICKS : 120)) finish("FAIL timeout");
    }

    /** Synthetic events through the real client entry points. Deltas are window pixels. */
    private void trail() {
        ScreenStroke stroke = StrokeClient.stroke();
        StrokePoint head = stroke.head();
        switch (tick) {
            case 0 -> {
                strokeYaw = mc.player.getYRot();
                strokePitch = mc.player.getXRot();
                LOG.info("BC-LAB trail metrics screen={}x{} framebuffer={}x{} gui={}x{} scale={} cursor=({}, {})",
                        mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight(),
                        mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                        mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
                        mc.getWindow().getGuiScale(), mc.mouseHandler.xpos(), mc.mouseHandler.ypos());
                press(true);
            }
            case 1 -> check("press starts the stroke", stroke.isActive(), "head=" + head);
            case 2, 3, 4, 5, 6, 7, 8 -> moveGui(35, 0);
            case 10 -> {
                checkAim("right", 1, 0);
                checkBlade("right", 1, 0);
                shot("trail-right");
            }
            case 11, 12, 13, 14, 15, 16 -> moveGui(0, 35);
            case 18 -> {
                checkAim("down", 0, 1);
                checkBlade("down", 0, 1);
                shot("trail-down");
            }
            case 19, 20, 21, 22, 23 -> moveGui(-30, -30);
            case 25 -> {
                checkAim("up-left", -Math.sqrt(.5), -Math.sqrt(.5));
                checkBlade("up-left", -Math.sqrt(.5), -Math.sqrt(.5));
                shot("trail-diag");
            }
            case 27 -> moveGui(5000, 5000);
            case 28 -> {
                check("point stops at the bottom-right corner",
                        head != null && near(head.x(), stroke.width()) && near(head.y(), stroke.height()),
                        "head=" + head + " viewport=" + stroke.width() + "x" + stroke.height());
                shot("trail-edge");
            }
            case 30 -> moveGui(-5000, -5000);
            case 31 -> check("point stops at the top-left corner",
                    head != null && near(head.x(), 0) && near(head.y(), 0), "head=" + head);
            case 33 -> press(false);
            case 34 -> {
                check("release ends the stroke", !stroke.isActive(), "active=" + stroke.isActive());
                check("camera stayed still during the stroke", cameraDrift < .01, "drift=" + cameraDrift);
                shot("trail-release");
            }
            case 44 -> {
                check("trail fades after release", stroke.path().isEmpty(), "points=" + stroke.path().size());
                shot("trail-faded");
            }
            case 46 -> press(true);
            case 47 -> moveGui(60, 0);
            case 49 -> {
                check("second stroke is live", stroke.isActive(), "active=" + stroke.isActive());
                expectScreen = true;
                mc.setScreen(new ChatScreen(""));
            }
            case 51 -> {
                expectScreen = false;
                check("opening a screen ends the stroke", !stroke.isActive(), "active=" + stroke.isActive());
                press(false);
                mc.setScreen(null);
            }
            case 53 -> {
                check("third stroke is live after the screen", stroke.isActive(), "active=" + stroke.isActive());
                expectInactive = true;
                mc.setWindowActive(false);
            }
            case 55 -> {
                expectInactive = false;
                check("losing focus ends the stroke", !stroke.isActive(), "active=" + stroke.isActive());
                mc.setWindowActive(true);
                press(false);
            }
            case 57 -> {
                int slot = nonSwordSlot();
                if (slot < 0) {
                    check("without a sword", false, "every hotbar slot holds a sword");
                    return;
                }
                originalSlot = mc.player.getInventory().selected;
                originalPitch = mc.player.getXRot();
                mc.player.getInventory().selected = slot;
                mc.player.setXRot(-90);
                swordless = true;
            }
            case 59 -> {
                // Looking straight up so a plain click is a miss: the check must not alter the Lab.
                if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.MISS) {
                    press(true);
                } else {
                    LOG.info("BC-LAB trail without-sword press skipped: target={}",
                            mc.hitResult == null ? "none" : mc.hitResult.getType());
                }
                moveGui(80, 0);
            }
            case 61 -> {
                check("without a sword no stroke starts", !stroke.isActive(), "active=" + stroke.isActive());
                press(false);
                mc.player.getInventory().selected = originalSlot;
                mc.player.setXRot(originalPitch);
                originalSlot = -1;
                swordless = false;
            }
            case 65 -> finish(failures.isEmpty() ? "PASS" : "FAIL " + failures);
            default -> { }
        }
    }

    /** Genuine desktop mouse only: logs state, takes screenshots while a stroke is live, summarises at the end. */
    private void watch() {
        ScreenStroke stroke = StrokeClient.stroke();
        if (tick == 0) {
            LOG.info("BC-LAB watch armed screen={}x{} gui={}x{} scale={}", mc.getWindow().getScreenWidth(),
                    mc.getWindow().getScreenHeight(), mc.getWindow().getGuiScaledWidth(),
                    mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale());
        }
        if (tick % 10 == 0) {
            StrokePoint head = stroke.head();
            LOG.info("BC-WATCH state t={} active={} head={} aim=({}, {}) yaw={} pitch={}", tick, stroke.isActive(), head,
                    stroke.aimX(), stroke.aimY(), mc.player.getYRot(), mc.player.getXRot());
        }
        if (stroke.isActive() && tick % 4 == 0) shot("watch-" + tick);
        if (tick == WATCH_TICKS - 1) {
            if (ups > 0) releaseDrift = Math.max(Math.abs(mc.player.getYRot() - releaseYaw),
                    Math.abs(mc.player.getXRot() - releaseYaw));
            LOG.info("BC-WATCH summary moves={} activeMoves={} downs={} ups={} cameraDriftWhileActive={} yawChangeAfterRelease={}",
                    nativeMoves, activeMoves, downs, ups, cameraDrift, releaseDrift);
            finish("DONE");
        }
    }

    private void checkAim(String label, double wantX, double wantY) {
        ScreenStroke stroke = StrokeClient.stroke();
        StrokePoint head = stroke.head();
        double dot = stroke.aimX() * wantX + stroke.aimY() * wantY;
        LOG.info("BC-LAB trail aim {} head={} aim=({}, {}) dot={}", label, head, stroke.aimX(), stroke.aimY(), dot);
        check("aim follows the " + label + " stroke", stroke.isActive() && dot >= .9, "dot=" + dot);
    }

    /**
     * The rendered blade must stay rigid, keep its grip on the vanilla hand position and
     * point along the stroke direction.
     */
    private void checkBlade(String label, double wantX, double wantY) {
        StrokeRenderer.BladeDebug blade = StrokeRenderer.lastBlade();
        if (blade == null) {
            check("blade rendered for the " + label + " stroke", false, "no blade render observed");
            return;
        }
        if (bladeReference == null) {
            bladeReference = blade;
            LOG.info("BC-LAB trail blade {} grip=({}, {}, {}) tip=({}, {}, {}) length={}", label,
                    blade.handleX(), blade.handleY(), blade.handleZ(),
                    blade.tipX(), blade.tipY(), blade.tipZ(), blade.bladeLength());
            return;
        }
        double gripDrift = Math.hypot(blade.handleX() - bladeReference.handleX(),
                Math.hypot(blade.handleY() - bladeReference.handleY(), blade.handleZ() - bladeReference.handleZ()));
        double lengthDelta = Math.abs(blade.bladeLength() - bladeReference.bladeLength());
        double[] want = BladeFollow.viewDirection(wantX, wantY);
        double[] got = {blade.directionX(), blade.directionY(), blade.directionZ()};
        double length = Math.hypot(got[0], Math.hypot(got[1], got[2]));
        double dot = length < 1e-9 ? 0 : (got[0] * want[0] + got[1] * want[1] + got[2] * want[2]) / length;
        LOG.info("BC-LAB trail blade {} gripDrift={} lengthDelta={} dirDot={}", label, gripDrift, lengthDelta, dot);
        check("blade grip stays on the hand during the " + label + " stroke", gripDrift < 1e-6, "drift=" + gripDrift);
        check("blade stays rigid during the " + label + " stroke", lengthDelta < 1e-6, "delta=" + lengthDelta);
        check("blade points along the " + label + " stroke", dot >= .95, "dot=" + dot);
    }

    private void check(String name, boolean ok, String detail) {
        LOG.info("BC-LAB trail check {} ok={} {}", name, ok, detail);
        if (!ok) failures.add(name);
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value - expected) < 1.5;
    }

    private int nonSwordSlot() {
        var inventory = mc.player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            if (slot != inventory.selected && !(inventory.getItem(slot).getItem() instanceof SwordItem)) return slot;
        }
        return -1;
    }

    private MouseHandlerInvoker callbacks() {
        return (MouseHandlerInvoker) mc.mouseHandler;
    }

    /** Moves the virtual point by GUI-pixel deltas through the stroke adapter. */
    private void moveGui(double guiDx, double guiDy) {
        double scale = mc.getWindow().getGuiScaledWidth() / (double) mc.getWindow().getScreenWidth();
        StrokeClient.onMouseMove(guiDx / scale, guiDy / scale);
    }

    private void press(boolean down) {
        if (down) pressed = true;
        callbacks().bladecraft$press(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT,
                down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    private void shot(String label) {
        shots++;
        Screenshot.grab(mc.gameDirectory, run + label + ".png", mc.getMainRenderTarget(),
                message -> LOG.info("BC-LAB screenshot {}", message.getString()));
    }

    private void finish(String result) {
        active = null;
        if (mc.player != null) {
            if (pressed) {
                pressed = false;
                callbacks().bladecraft$press(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
            }
            if (originalSlot >= 0) {
                mc.player.getInventory().selected = originalSlot;
                mc.player.setXRot(originalPitch);
                originalSlot = -1;
            }
            if (mc.screen instanceof ChatScreen) mc.setScreen(null);
        }
        mc.setWindowActive(true);
        LOG.info("BC-LAB {} {} ticks={} shots={} failures={} yaw={} pitch={}", scenario, result, tick, shots,
                failures, mc.player == null ? null : mc.player.getYRot(), mc.player == null ? null : mc.player.getXRot());
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("BC " + scenario + " " + result), true);
        if (autoFinished) mc.stop();
    }
}
