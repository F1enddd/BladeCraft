package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldTimeScaleTest {
    @Test void planningAndPlaybackAdvanceOneWorldTickOutOfThree() {
        WorldTimeScale scale = new WorldTimeScale();
        assertFalse(scale.shouldTick(BladeMode.Phase.PLANNING));
        assertFalse(scale.shouldTick(BladeMode.Phase.PLANNING));
        assertTrue(scale.shouldTick(BladeMode.Phase.PLANNING));
        assertFalse(scale.shouldTick(BladeMode.Phase.EXECUTING));
        assertFalse(scale.shouldTick(BladeMode.Phase.EXECUTING));
        assertTrue(scale.shouldTick(BladeMode.Phase.EXECUTING));
    }

    @Test void normalTimeResetsTheBladeModeDilationCounter() {
        WorldTimeScale scale = new WorldTimeScale();
        assertFalse(scale.shouldTick(BladeMode.Phase.EXECUTING));
        assertTrue(scale.shouldTick(BladeMode.Phase.READY));
        assertFalse(scale.shouldTick(BladeMode.Phase.PLANNING));
    }
}
