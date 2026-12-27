package dev.bladecraft.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * Time-bounded pose recording with sharp corner preservation and scripted playback.
 * During EXECUTING the recorded polyline is replayed kinematically: every client tick
 * the blade is placed exactly on the drawn path, timed by segment length, so the
 * trajectory the player drew is the trajectory the blade actually follows.
 */
public final class BladeMode {
    public enum Phase { READY, PLANNING, EXECUTING, RECOVERY }
    public record Pose(Vec3 position, Vec3 rotation) {
        public Pose interpolate(Pose next, double alpha) {
            return new Pose(position.lerp(next.position, alpha), rotation.lerp(next.rotation, alpha));
        }
    }
    /** One playback step: the pose to reach plus its scripted derivative. */
    public record Sample(Pose pose, Vec3 velocity, Vec3 angularVelocity) {}
    public static final int PLANNING_TICKS = 200;
    /** Fast execution pace along the drawn path, in blocks per second. */
    static final double PLAYBACK_SPEED = 13.0;
    /** Rotation changes contribute to segment timing with this position-equivalent scale. */
    private static final double ROTATION_TIME_SCALE = .3;
    private static final double POSITION_SAMPLE = .09;
    private static final double ROTATION_SAMPLE = .12;
    private static final double TURN_COSINE = .35;
    private final List<Pose> path = new ArrayList<>();
    private volatile Phase phase = Phase.READY;
    private int planningTicks;
    private int recoveryTicks;
    private int[] segmentTicks = new int[0];
    private int totalTicks;
    private int playbackCursor;

    public Phase phase() { return phase; }
    public int planningTicksRemaining() {
        return phase == Phase.PLANNING ? Math.max(0, PLANNING_TICKS - planningTicks) : 0;
    }
    public List<Pose> path() { return List.copyOf(path); }
    public void leaveWorld() {
        path.clear();
        segmentTicks = new int[0];
        planningTicks = recoveryTicks = totalTicks = playbackCursor = 0;
        phase = Phase.READY;
    }
    public void begin() {
        if (phase != Phase.READY) return;
        path.clear();
        segmentTicks = new int[0];
        planningTicks = totalTicks = playbackCursor = 0;
        phase = Phase.PLANNING;
    }
    public void begin(Pose initial) {
        begin();
        if (phase == Phase.PLANNING) path.add(initial);
    }
    public void record(Pose pose) {
        if (phase != Phase.PLANNING) return;
        if (path.isEmpty()) {
            path.add(pose);
            return;
        }
        int last = path.size() - 1;
        Pose end = path.get(last);
        Vec3 step = pose.position().subtract(end.position());
        double rotationChange = pose.rotation().subtract(end.rotation()).length();
        if (step.length() < POSITION_SAMPLE && rotationChange < ROTATION_SAMPLE) return;
        if (last == 0) path.add(pose);
        else {
            Vec3 previousStep = end.position().subtract(path.get(last - 1).position());
            boolean turning = step.length() >= POSITION_SAMPLE && previousStep.length() >= POSITION_SAMPLE
                    && previousStep.normalized().dot(step.normalized()) < TURN_COSINE;
            if (turning) path.add(pose);
            else path.set(last, pose);
        }
    }

    /**
     * Ends planning and starts playback. The live blade pose is bridged in front of the
     * recorded path so execution starts where the sword actually is, sweeps back to the
     * beginning of the drawing and then follows every recorded segment in order.
     */
    public void finish(Pose livePose) {
        if (phase != Phase.PLANNING) return;
        if (path.isEmpty()) {
            path.add(livePose);
        } else {
            Pose first = path.get(0);
            boolean displaced = livePose.position().subtract(first.position()).length() > POSITION_SAMPLE
                    || livePose.rotation().subtract(first.rotation()).length() > ROTATION_SAMPLE;
            if (displaced) path.add(0, livePose);
        }
        if (path.size() < 2) {
            phase = Phase.RECOVERY;
            recoveryTicks = 10;
            return;
        }
        buildSchedule();
        playbackCursor = 0;
        phase = Phase.EXECUTING;
    }

    /** Stops an ongoing execution immediately; the blade freezes and recovery takes over. */
    public void cancel() {
        if (phase != Phase.EXECUTING) return;
        playbackCursor = 0;
        phase = Phase.RECOVERY;
        recoveryTicks = 16;
    }

    private void buildSchedule() {
        segmentTicks = new int[path.size() - 1];
        totalTicks = 0;
        for (int i = 0; i < segmentTicks.length; i++) {
            Pose from = path.get(i);
            Pose to = path.get(i + 1);
            double length = Math.max(from.position().subtract(to.position()).length(),
                    from.rotation().subtract(to.rotation()).length() * ROTATION_TIME_SCALE);
            segmentTicks[i] = Math.max(1, (int) Math.round(length * 20.0 / PLAYBACK_SPEED));
            totalTicks += segmentTicks[i];
        }
    }

    /** The scripted pose for this client tick, or null once playback has finished. */
    public Sample next() {
        if (phase != Phase.EXECUTING || path.size() < 2) return null;
        if (playbackCursor >= totalTicks) {
            phase = Phase.RECOVERY;
            recoveryTicks = 16;
            playbackCursor = 0;
            Pose last = path.get(path.size() - 1);
            return new Sample(last, Vec3.ZERO, Vec3.ZERO);
        }
        int segment = 0;
        int remaining = playbackCursor;
        while (segment < segmentTicks.length && remaining >= segmentTicks[segment]) {
            remaining -= segmentTicks[segment];
            segment++;
        }
        double alpha = (double) remaining / segmentTicks[segment];
        Pose from = path.get(segment);
        Pose to = path.get(segment + 1);
        double ticksToSeconds = 20.0 / segmentTicks[segment];
        Vec3 velocity = to.position().subtract(from.position()).multiply(ticksToSeconds);
        Vec3 angularVelocity = to.rotation().subtract(from.rotation()).multiply(ticksToSeconds);
        playbackCursor++;
        return new Sample(from.interpolate(to, alpha), velocity, angularVelocity);
    }

    public void tick(Pose livePose) {
        if (phase == Phase.PLANNING) {
            if (++planningTicks >= PLANNING_TICKS) finish(livePose);
        } else if (phase == Phase.RECOVERY && --recoveryTicks <= 0) {
            phase = Phase.READY;
        }
    }
    public static int severityColor(double score) { return score >= 3.2 ? 0xD43B35 : score >= 1.2 ? 0xE2B53A : 0xEDEDE8; }
}
