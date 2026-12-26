package dev.bladecraft.combat;

import java.util.ArrayList;
import java.util.List;

/** Time-bounded pose recording with sharp corner preservation and fast ordered playback. */
public final class BladeMode {
    public enum Phase { READY, PLANNING, EXECUTING, RECOVERY }
    public record Pose(Vec3 position, Vec3 rotation) {
        public Pose interpolate(Pose next, double alpha) {
            return new Pose(position.lerp(next.position, alpha), rotation.lerp(next.rotation, alpha));
        }
    }
    public static final int PLANNING_TICKS = 200;
    private static final double POSITION_SAMPLE = .09;
    private static final double ROTATION_SAMPLE = .12;
    private static final double TURN_COSINE = .35;
    private final List<Pose> path = new ArrayList<>();
    private volatile Phase phase = Phase.READY;
    private int planningTicks;
    private int playback;
    private int recoveryTicks;

    public Phase phase() { return phase; }
    public int planningTicksRemaining() {
        return phase == Phase.PLANNING ? Math.max(0, PLANNING_TICKS - planningTicks) : 0;
    }
    public List<Pose> path() { return List.copyOf(path); }
    public void leaveWorld() {
        path.clear();
        planningTicks = playback = recoveryTicks = 0;
        phase = Phase.READY;
    }
    public void begin() {
        if (phase != Phase.READY) return;
        path.clear(); planningTicks = playback = 0; phase = Phase.PLANNING;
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
    public void finish() {
        if (phase == Phase.PLANNING) {
            if (path.size() < 2) { phase = Phase.RECOVERY; recoveryTicks = 10; }
            else { phase = Phase.EXECUTING; playback = 0; }
        }
    }
    public Pose next() {
        if (phase != Phase.EXECUTING) return null;
        Pose pose = path.get(Math.min(playback, path.size() - 1));
        playback++;
        if (playback >= path.size()) { phase = Phase.RECOVERY; recoveryTicks = 16; }
        return pose;
    }
    public void tick() {
        if (phase == Phase.PLANNING && ++planningTicks >= PLANNING_TICKS) finish();
        else if (phase == Phase.RECOVERY && --recoveryTicks <= 0) phase = Phase.READY;
    }
    public static int severityColor(double score) { return score >= 3.2 ? 0xD43B35 : score >= 1.2 ? 0xE2B53A : 0xEDEDE8; }
}
