package dev.bladecraft.combat;

import java.util.ArrayList;
import java.util.List;

/** Ordered pose recording and playback. Planning is capped at eight pose segments. */
public final class BladeMode {
    public enum Phase { READY, PLANNING, EXECUTING, RECOVERY }
    public record Pose(Vec3 position, Vec3 rotation) {}
    private static final int MAX_SEGMENTS = 8;
    private static final double POSITION_SAMPLE = .09;
    private static final double ROTATION_SAMPLE = .12;
    private final List<Pose> path = new ArrayList<>();
    private volatile Phase phase = Phase.READY;
    private int playback;
    private int recoveryTicks;

    public Phase phase() { return phase; }
    public List<Pose> path() { return List.copyOf(path); }
    public void leaveWorld() {
        path.clear();
        playback = recoveryTicks = 0;
        phase = Phase.READY;
    }
    public void begin() {
        if (phase != Phase.READY) return;
        path.clear(); playback = 0; phase = Phase.PLANNING;
    }
    public void record(Pose pose) {
        if (phase != Phase.PLANNING) return;
        if (path.isEmpty() || pose.position().subtract(path.get(path.size() - 1).position()).length() >= POSITION_SAMPLE
                || pose.rotation().subtract(path.get(path.size() - 1).rotation()).length() >= ROTATION_SAMPLE) {
            path.add(pose);
            if (path.size() >= MAX_SEGMENTS) finish();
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
        if (phase == Phase.RECOVERY && --recoveryTicks <= 0) phase = Phase.READY;
    }
    public static int severityColor(double score) { return score >= 3.2 ? 0xD43B35 : score >= 1.2 ? 0xE2B53A : 0xEDEDE8; }
}
