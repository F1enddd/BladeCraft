package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldTimeScaleTest {
    @Test void planningFullyStopsWorldTicksAndPlaybackRestoresNormalWorldTime() {
        WorldTimeScale scale = new WorldTimeScale();
        long world = WorldTimeScale.worldTickCount();
        long frozen = WorldTimeScale.frozenTickCount();
        assertFalse(scale.shouldTick(BladeMode.Phase.PLANNING));
        assertFalse(scale.shouldTick(BladeMode.Phase.PLANNING));
        assertEquals(world, WorldTimeScale.worldTickCount());
        assertEquals(frozen + 2, WorldTimeScale.frozenTickCount());
        assertTrue(scale.shouldTick(BladeMode.Phase.EXECUTING));
        assertTrue(scale.shouldTick(BladeMode.Phase.READY));
        assertTrue(scale.shouldTick(BladeMode.Phase.RECOVERY));
        assertEquals(world + 3, WorldTimeScale.worldTickCount());
    }
}
