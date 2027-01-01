package dev.bladecraft.stroke;

import dev.bladecraft.anatomy.AnatomyRegion;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ContactRegionsTest {
    @Test
    void armThenTorsoInOneSwipeAreListedTogether() {
        var regions = new ContactRegions<AnatomyRegion>();
        regions.add(1, 10, List.of(AnatomyRegion.RIGHT_ARM));
        assertEquals(Set.of(AnatomyRegion.TORSO), regions.add(1, 10.1, List.of(AnatomyRegion.TORSO)));
        assertEquals(List.of(AnatomyRegion.RIGHT_ARM, AnatomyRegion.TORSO), List.copyOf(regions.all(1)));
        assertTrue(regions.add(1, 10.2, List.of(AnatomyRegion.TORSO)).isEmpty(), "reported once");
    }

    @Test
    void aPauseOrAnotherMobStartsANewList() {
        var regions = new ContactRegions<AnatomyRegion>();
        regions.add(1, 10, List.of(AnatomyRegion.RIGHT_ARM));
        regions.add(2, 10, List.of(AnatomyRegion.HEAD));
        regions.add(1, 11, List.of(AnatomyRegion.RIGHT_ARM));
        assertEquals(Set.of(AnatomyRegion.RIGHT_ARM), regions.all(1));
        assertEquals(Set.of(AnatomyRegion.HEAD), regions.all(2));
    }

    @Test
    void anAcceptedContactStaysAcceptedUntilTheBladeLeaves() {
        var gate = new CutGate();
        assertFalse(gate.enter(1, .5, 1.5));
        assertFalse(gate.isCut(1));
        gate.retain(Set.of());
        assertTrue(gate.enter(1, 2, 1.5));
        gate.retain(Set.of(1));
        assertTrue(gate.isCut(1));
        gate.retain(Set.of());
        assertFalse(gate.isCut(1));
        assertTrue(gate.enter(1, 0, 0), "speed check off: a resting touch counts");
    }
}
