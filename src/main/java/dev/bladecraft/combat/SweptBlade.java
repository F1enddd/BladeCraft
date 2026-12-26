package dev.bladecraft.combat;

/** Checks a moving blade segment against an entity box using an adaptive swept narrow phase. */
public final class SweptBlade {
    private static final double SAMPLE_SPACING = 0.08;
    private static final double BLADE_RADIUS = 0.035;
    private static final int MAX_SAMPLES = 64;

    private SweptBlade() {}

    public static boolean intersects(Vec3 oldHandle, Vec3 oldTip, Vec3 newHandle, Vec3 newTip,
                                     Vec3 boxMin, Vec3 boxMax) {
        int samples = sampleCount(oldHandle, oldTip, newHandle, newTip);
        Vec3 min = boxMin.subtract(new Vec3(BLADE_RADIUS, BLADE_RADIUS, BLADE_RADIUS));
        Vec3 max = boxMax.add(new Vec3(BLADE_RADIUS, BLADE_RADIUS, BLADE_RADIUS));
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            Vec3 handle = interpolate(oldHandle, newHandle, t);
            Vec3 tip = interpolate(oldTip, newTip, t);
            if (SegmentAabb.intersects(handle, tip, min, max)) return true;
        }
        return false;
    }

    public static int sampleCount(Vec3 oldHandle, Vec3 oldTip, Vec3 newHandle, Vec3 newTip) {
        double travel = Math.max(oldHandle.subtract(newHandle).length(), oldTip.subtract(newTip).length());
        return Math.min(MAX_SAMPLES, Math.max(1, (int) Math.ceil(travel / SAMPLE_SPACING)));
    }

    private static Vec3 interpolate(Vec3 from, Vec3 to, double t) {
        return from.add(to.subtract(from).multiply(t));
    }
}
