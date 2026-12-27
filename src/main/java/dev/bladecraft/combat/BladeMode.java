package dev.bladecraft.combat;

import java.util.ArrayList;
import java.util.List;

/**
 * Time-bounded trajectory recording with sharp corner preservation and scripted playback.
 *
 * Planning records what the player actually draws: mouse deltas drive a tip-space cursor
 * on the strike plane in front of the player (time is frozen meanwhile). The blade is
 * scripted onto that cursor every client tick, so the drawn stroke - preview line,
 * recorded polyline and executed playback - is one and the same trajectory. During
 * EXECUTING the recorded polyline is replayed kinematically: every client tick the blade
 * is placed exactly on the drawn path, timed by segment length, and the motion collides
 * with blocks and deals real damage through the vanilla attack path.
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
    /** Mouse pixels to metres on the strike plane. */
    static final double DRAW_SCALE = .004;
    /** The drawing cursor glides instead of teleporting; this is its top speed. */
    static final double CURSOR_SPEED = 6.0;
    /** Blade tip drawing plane and envelope in player-local space (+X right, +Y up, +Z forward).
     *  The forward (weapon-side) edge is longer: the arm keeps the wrist on the blade axis
     *  further out on the drawing side than across the body. */
    static final double PLANE_Z = .5;
    private static final double DRAW_FORWARD_X = 1.3;
    private static final double DRAW_CROSS_X = 1.0;
    private static final double DRAW_Y_MIN = -.55;
    private static final double DRAW_Y_MAX = .85;
    /** Planning stance: the cursor re-centres here so every stroke owns the full envelope. */
    private static final Vec3 STANCE = new Vec3(0, .15, PLANE_Z);
    /** Forward component kept in the blade axis so the cut always points out of the body. */
    private static final Vec3 CUT_FORWARD = new Vec3(0, 0, .35);
    /** Smallest drawn motion per tick that re-aims the cutting edge. */
    private static final double AIM_THRESHOLD = .04;
    /** Fastest the blade axis may re-aim per tick; keeps the scripted wrist gliding. */
    private static final double AIM_RATE = .35;
    private static final double CLIENT_TICK_SECONDS = .05;
    private final List<Pose> path = new ArrayList<>();
    private volatile Phase phase = Phase.READY;
    private int planningTicks;
    private int recoveryTicks;
    private int[] segmentTicks = new int[0];
    private int totalTicks;
    private int playbackCursor;
    private int planningSamples;
    private int side = 1;
    private Vec3 cursor = Vec3.ZERO;
    private Vec3 intent = Vec3.ZERO;
    private Vec3 lastIntent = Vec3.ZERO;
    private Vec3 lastCursor = Vec3.ZERO;
    private Vec3 drawingAxis = new Vec3(0, 0, 1);
    private Vec3 lastPosition = Vec3.ZERO;
    private Vec3 lastRotation = Vec3.ZERO;

    public Phase phase() { return phase; }
    public int planningTicksRemaining() {
        return phase == Phase.PLANNING ? Math.max(0, PLANNING_TICKS - planningTicks) : 0;
    }
    public List<Pose> path() { return List.copyOf(path); }
    /** How many planning ticks produced a scripted sample (diagnostics and lab checks). */
    public int planningSamplesRecorded() { return planningSamples; }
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
        planningSamples = 0;
        phase = Phase.PLANNING;
    }
    public void begin(Pose initial) {
        begin(initial, 1);
    }
    /** Starts planning from the live pose; the drawing cursor begins at the live tip. */
    public void begin(Pose initial, int mainSide) {
        begin();
        if (phase != Phase.PLANNING) return;
        side = mainSide;
        Vec3 axis = WeaponTransform.localAxis(initial.rotation(), side);
        cursor = initial.position().add(axis.multiply(WeaponTransform.LENGTH));
        // The first stroke starts from the planning stance, so every drawing owns the
        // whole strike envelope. The cursor glides there at its bounded speed - no jump.
        intent = planePoint(STANCE);
        lastIntent = intent;
        lastCursor = cursor;
        drawingAxis = axis;
        lastPosition = initial.position();
        lastRotation = initial.rotation();
        path.add(initial);
    }

    /** Feeds one client tick of held mouse motion into the drawing intent. */
    public void acceptMouse(double dx, double dy) {
        if (phase != Phase.PLANNING) return;
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) return;
        intent = planePoint(intent.add(new Vec3(dx * DRAW_SCALE, -dy * DRAW_SCALE, 0)));
    }

    /**
     * The scripted pose for this planning tick: the blade tip chases the drawn cursor,
     * the cutting edge aims along the drawing direction, and the pose is recorded.
     */
    public Sample planningSample() {
        if (phase != Phase.PLANNING) return null;
        planningSamples++;
        // The drawn direction drives the cut: the axis follows the drawing motion taken
        // straight from the mouse intent, never from clamped state, so a stalled pen
        // cannot lock the aim.
        Vec3 drawn = intent.subtract(lastIntent);
        lastIntent = intent;
        if (Math.hypot(drawn.x(), drawn.y()) > AIM_THRESHOLD) {
            Vec3 targetAxis = new Vec3(drawn.x(), drawn.y(), 0).normalized().add(CUT_FORWARD).normalized();
            drawingAxis = turnTowards(drawingAxis, targetAxis, AIM_RATE);
        }
        // The pen glides toward the drawn intent.
        Vec3 travel = intent.subtract(cursor);
        double distance = travel.length();
        double maxStep = CURSOR_SPEED * CLIENT_TICK_SECONDS;
        if (distance > maxStep) cursor = cursor.add(travel.multiply(maxStep / distance));
        // Reach correction: tilt the wrist just enough that the clamped handle points
        // at the pen again, so the tip lands on the drawn line wherever the arm's reach
        // shell allows; the tilt persists in drawingAxis so it accumulates over ticks,
        // and the pen only yields where the wrist limits truly end.
        Vec3 rotation = WeaponTransform.localRotationFor(drawingAxis, side);
        Vec3 axis = WeaponTransform.localAxis(rotation, side);
        Vec3 handle = clampHandle(cursor.subtract(axis.multiply(WeaponTransform.LENGTH)));
        Vec3 reach = cursor.subtract(handle);
        if (reach.lengthSquared() > 1e-9) {
            drawingAxis = turnTowards(drawingAxis, reach.normalized(), AIM_RATE);
            rotation = WeaponTransform.localRotationFor(drawingAxis, side);
            axis = WeaponTransform.localAxis(rotation, side);
            handle = clampHandle(cursor.subtract(axis.multiply(WeaponTransform.LENGTH)));
        }
        cursor = handle.add(axis.multiply(WeaponTransform.LENGTH));
        Vec3 velocity = handle.subtract(lastPosition).multiply(1.0 / CLIENT_TICK_SECONDS);
        Vec3 angularVelocity = rotation.subtract(lastRotation).multiply(1.0 / CLIENT_TICK_SECONDS);
        Pose pose = new Pose(handle, rotation);
        lastPosition = handle;
        lastRotation = rotation;
        lastCursor = cursor;
        record(pose);
        return new Sample(pose, velocity, angularVelocity);
    }

    /** Rotates one unit vector toward another by at most the given angle in radians. */
    private static Vec3 turnTowards(Vec3 from, Vec3 to, double maxAngle) {
        double dot = Math.clamp(from.normalized().dot(to.normalized()), -1, 1);
        double angle = Math.acos(dot);
        if (angle <= maxAngle || angle < 1e-9) return to.normalized();
        Vec3 result = from.normalized().lerp(to.normalized(), maxAngle / angle);
        return result.lengthSquared() < 1e-12 ? to.normalized() : result.normalized();
    }

    /** Envelope of the drawing plane in player-local space, pinned to the strike plane. */
    private Vec3 planePoint(Vec3 point) {
        double xMin = side > 0 ? -DRAW_CROSS_X : -DRAW_FORWARD_X;
        double xMax = side > 0 ? DRAW_FORWARD_X : DRAW_CROSS_X;
        return new Vec3(Math.clamp(point.x(), xMin, xMax), Math.clamp(point.y(), DRAW_Y_MIN, DRAW_Y_MAX), PLANE_Z);
    }

    /** Keeps the scripted wrist inside the physical joint box and the arm's reach sphere. */
    private Vec3 clampHandle(Vec3 handle) {
        Vec3 min = SwordDynamics.jointMin(), max = SwordDynamics.jointMax();
        Vec3 clamped = new Vec3(
                Math.clamp(handle.x(), min.x(), max.x()),
                Math.clamp(handle.y(), min.y(), max.y()),
                Math.clamp(handle.z(), min.z(), max.z()));
        Vec3 shoulder = new Vec3(side * .3, 0, .05);
        return shoulder.add(clamped.subtract(shoulder).clampLength(2 * HandPose.BONE - 1e-3));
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
