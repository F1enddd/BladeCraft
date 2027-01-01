package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AnatomySnapshotCacheTest {
    private AnatomyGeometry geometry() {
        return new AnatomyGeometry(List.of());
    }

    @Test
    void capturesOnlyOncePerEntityAndFrame() {
        AnatomySnapshotCache cache = new AnatomySnapshotCache();
        Object entity = new Object();
        AtomicInteger captures = new AtomicInteger();
        AnatomyGeometry first = geometry();

        assertSame(first, cache.getOrCapture(entity, 10, () -> {
            captures.incrementAndGet();
            return first;
        }));
        assertSame(first, cache.getOrCapture(entity, 10, () -> {
            captures.incrementAndGet();
            return geometry();
        }));
        assertEquals(1, captures.get());
    }

    @Test
    void recapturesWhenFrameChanges() {
        AnatomySnapshotCache cache = new AnatomySnapshotCache();
        Object entity = new Object();
        AnatomyGeometry first = geometry();
        AnatomyGeometry second = new AnatomyGeometry(List.of(
                new AnatomyGeometry.Part(AnatomyRegion.HEAD, AnatomyMaterial.FLESH,
                        new Bounds3d(new Vec3d(0, 0, 0), new Vec3d(1, 1, 1)))));
        assertSame(first, cache.getOrCapture(entity, 1, () -> first));
        assertSame(second, cache.getOrCapture(entity, 2, () -> second));
    }

    @Test
    void invalidationForcesRecapture() {
        AnatomySnapshotCache cache = new AnatomySnapshotCache();
        Object entity = new Object();
        AnatomyGeometry first = geometry();
        AnatomyGeometry second = new AnatomyGeometry(List.of(
                new AnatomyGeometry.Part(AnatomyRegion.TORSO, AnatomyMaterial.FLESH,
                        new Bounds3d(new Vec3d(0, 0, 0), new Vec3d(2, 2, 2)))));
        assertSame(first, cache.getOrCapture(entity, 1, () -> first));
        cache.invalidate(entity);
        assertSame(second, cache.getOrCapture(entity, 1, () -> second));
    }

    @Test
    void rejectsInvalidArgumentsAndNullCaptureResult() {
        AnatomySnapshotCache cache = new AnatomySnapshotCache();
        assertThrows(IllegalArgumentException.class, () -> cache.getOrCapture(null, 0, this::geometry));
        assertThrows(IllegalArgumentException.class, () -> cache.getOrCapture(new Object(), 0, null));
        assertThrows(IllegalStateException.class, () -> cache.getOrCapture(new Object(), 0, () -> null));
    }
}
