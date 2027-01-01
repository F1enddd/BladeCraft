package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnatomyTargetRegistryTest {
    @Test void returnsOnlyGeometryPublishedForRequestedFrame() {
        AnatomyTargetRegistry registry = new AnatomyTargetRegistry();
        Object entity = new Object();
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of());
        registry.publish(entity, 10, geometry);
        assertSame(geometry, registry.find(entity, 10).orElseThrow());
        assertTrue(registry.find(entity, 11).isEmpty());
    }

    @Test void invalidationAndClearRemoveSnapshots() {
        AnatomyTargetRegistry registry = new AnatomyTargetRegistry();
        Object first = new Object(), second = new Object();
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of());
        registry.publish(first, 1, geometry);
        registry.publish(second, 1, geometry);
        registry.invalidate(first);
        assertTrue(registry.find(first, 1).isEmpty());
        registry.clear();
        assertTrue(registry.find(second, 1).isEmpty());
        assertEquals(0, registry.size());
    }

    @Test void rejectsNullInputs() {
        AnatomyTargetRegistry registry = new AnatomyTargetRegistry();
        AnatomyGeometry geometry = new AnatomyGeometry(java.util.List.of());
        assertThrows(IllegalArgumentException.class, () -> registry.publish(null, 1, geometry));
        assertThrows(IllegalArgumentException.class, () -> registry.publish(new Object(), 1, null));
    }
}
