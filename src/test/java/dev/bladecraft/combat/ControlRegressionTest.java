package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ControlRegressionTest {
    @Test void queuedClickIsConsumedBeforeTheFirstSimulationTick() {
        var input = new AttackInputState();
        assertTrue(BladeAnimationController.ownsAttack(true, true, BladeMode.Phase.READY));
        assertFalse(input.collect(false, true).held(), "a click released before sampling cannot manufacture a strike");
        assertFalse(BladeAnimationController.ownsAttack(true, false, BladeMode.Phase.READY));
        for (var phase : BladeMode.Phase.values())
            assertFalse(BladeAnimationController.ownsAttack(false, true, phase), "vanilla owns other items and contexts");
        assertTrue(BladeAnimationController.ownsAttack(true, false, BladeMode.Phase.EXECUTING));
    }

    @Test void focusLossRequiresReleaseAndDropsPendingMotion() {
        var state = new AttackInputState();
        state.move(true, true, 11, -7);
        state.loseFocus(true);
        assertFalse(state.collect(true, false).held());
        state.move(true, true, 6, 8);
        assertFalse(state.collect(true, true).held());
        assertFalse(state.collect(false, true).held());
        assertEquals(new AttackInputState.Sample(true, 0, 0), state.collect(true, true));
    }

    @Test void relativeInputIsBoundedAndNeverReusedAfterReleaseOrMenu() {
        var input = new AttackInputState();
        input.move(false, true, 91, -34);
        input.move(true, true, 15, -20);
        input.move(true, true, 50, -19);
        input.move(true, true, 0, Double.NaN);
        assertEquals(new AttackInputState.Sample(true, 65, -39), input.collect(true, true));
        input.move(true, true, 300, -50);
        assertEquals(new AttackInputState.Sample(true, 120, -50), input.collect(true, true),
                "a fast flick keeps its amplitude up to the flood guard");
        input.move(true, true, 2, 1);
        assertFalse(input.collect(false, true).held());
        assertEquals(new AttackInputState.Sample(true, 0, 0), input.collect(true, true));
        input.move(true, false, 1, 1);
        assertFalse(input.collect(true, false).held());
        assertFalse(input.collect(true, true).held());
    }

    @Test void releaseRestoresActionsBeforeTheVisualBlendEnds() {
        var animation = new BladeAnimationController();
        for (int i = 0; i < 6; i++) animation.advance(true, Grip.ONE_HANDED);
        assertEquals(1, animation.weight(.5));
        assertEquals(0, animation.support(1));
        animation.advance(true, Grip.TWO_HANDED);
        assertTrue(animation.support(.5) > 0 && animation.support(.5) < 1);
        animation.advance(false, Grip.TWO_HANDED);
        assertTrue(animation.visible());
        assertFalse(BladeAnimationController.ownsAttack(true, false, BladeMode.Phase.READY));
        for (int i = 0; i < 12; i++) animation.advance(false, Grip.TWO_HANDED);
        assertFalse(animation.visible());
        assertEquals(0, animation.weight(.5));
        animation.advance(true, Grip.ONE_HANDED);
        animation.reset(Grip.ONE_HANDED);
        assertFalse(animation.visible());
        assertEquals(0, animation.support(.5));
    }

    @Test void reversalRespondsEvenAfterAProlongedMoveAgainstTheJointLimit() {
        var controller = new WeaponController();
        for (int i = 0; i < 100; i++) {
            controller.acceptInput(true, true, 40, 0);
            controller.step(.05);
        }
        double yaw = controller.dynamics().rotation().y();
        controller.acceptInput(true, true, -20, 0);
        controller.step(.05);
        assertTrue(controller.dynamics().rotation().y() < yaw);
        assertTrue(controller.dynamics().velocity().x() < 0);
    }

    @Test void regrabbingAtRestDoesNotResumeAnOldTarget() {
        var controller = new WeaponController();
        controller.acceptInput(true, true, -40, 24);
        controller.step(.3);
        controller.acceptInput(false, true, 0, 0);
        for (int i = 0; i < 80; i++) controller.step(.05);
        Vec3 rest = controller.dynamics().position();
        controller.acceptInput(true, true, 0, 0);
        controller.step(.3);
        assertTrue(controller.dynamics().position().subtract(rest).length() < .001);
    }

    @Test void mouseTraceHasRepeatedDownMoveUpIntervalsInBothGrips() throws IOException {
        var stream = getClass().getResourceAsStream("/trajectories/held_mouse.csv");
        assertNotNull(stream);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            var trace = reader.lines().filter(line -> !line.startsWith("#")).toList();
            var first = replay(trace, Grip.ONE_HANDED);
            var second = replay(trace, Grip.TWO_HANDED);
            assertEquals(first, replay(trace, Grip.ONE_HANDED));
            assertEquals(second, replay(trace, Grip.TWO_HANDED));
            assertNotEquals(first, second);
        }
    }

    private static List<BladeMode.Pose> replay(List<String> trace, Grip grip) {
        var controller = new WeaponController();
        controller.setGrip(grip);
        var input = new AttackInputState();
        var values = new ArrayList<BladeMode.Pose>();
        var sword = controller.dynamics();
        int presses = 0, releases = 0;
        for (var row : trace) {
            var fields = row.split(",");
            boolean held = fields[0].equals("1");
            if (held && !sword.isControlled()) presses++;
            if (!held && sword.isControlled()) releases++;
            input.move(held, true, Double.parseDouble(fields[1]), Double.parseDouble(fields[2]));
            var delta = input.collect(held, true);
            controller.acceptInput(delta.held(), true, delta.dx(), delta.dy());
            controller.step(.05);
            assertEquals(held, sword.isControlled());
            values.add(new BladeMode.Pose(sword.position(), sword.rotation()));
        }
        assertEquals(3, presses);
        assertEquals(presses, releases);
        assertTrue(values.get(3).position().x() > values.getFirst().position().x());
        assertTrue(values.get(3).position().y() > values.getFirst().position().y());
        return values;
    }
}
