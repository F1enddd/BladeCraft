package dev.bladecraft.combat;

/**
 * Platform-independent input adapter; tests can inject held-button and mouse events
 * without desktop input.
 *
 * The strike is physical: a mouse sample moves the grip target, throws an angular
 * impulse into the wrist so the blade sweeps in the mouse direction, and accumulates
 * the wrist rotation target. The rendered blade axis therefore always follows the
 * sword's own integrated motion - it is never pinned to the raw cursor vector, which
 * used to lay the blade flat sideways on horizontal strokes.
 */
public final class WeaponController {
    // Grip target gain: mouse pixels to player-local metres per client-tick sample.
    private static final double POSITION_GAIN = .03;
    // Wrist target gain: mouse pixels to radians per client-tick sample.
    private static final double ROTATION_GAIN = .03;
    // Swing throw: mouse pixels to added angular velocity (rad/s) per sample.
    private static final double SWING_IMPULSE = .13;
    // Hand throw: mouse pixels to added grip velocity (m/s) per sample.
    private static final double POSITION_IMPULSE = .055;
    private final SwordDynamics dynamics = new SwordDynamics();
    private final MouseMotionFilter mouseFilter = new MouseMotionFilter();
    private BladeMode.Pose playbackPose;
    private Vec3 target = SwordDynamics.GUARD;
    private Vec3 targetRotation = SwordDynamics.GUARD_ROTATION;

    public SwordDynamics dynamics() { return dynamics; }
    public Vec3 targetRotation() { return targetRotation; }
    /** True while Blade Mode playback scripts the pose kinematically. */
    public boolean isPlayback() { return playbackPose != null; }

    public void setGrip(Grip grip) { dynamics.setGrip(grip); }

    public void acceptInput(boolean attackHeld, boolean swordInMainHand, double mouseDx, double mouseDy) {
        if (!dynamics.isControlled()) {
            target = dynamics.position();
            targetRotation = dynamics.rotation();
        }
        dynamics.setControlled(attackHeld && swordInMainHand);
        if (!dynamics.isControlled()) {
            mouseFilter.reset();
            return;
        }
        double rawMouseLength = Math.hypot(mouseDx, mouseDy);
        MouseMotionFilter.Motion motion = mouseFilter.accept(mouseDx, mouseDy);
        double filteredDx = motion.x();
        double filteredDy = motion.y();
        if (rawMouseLength > MouseMotionFilter.SUBPIXEL_DEAD_ZONE) {
            // The gesture throws the blade toward the mouse movement direction. Impulses
            // use the raw deltas so a deliberate flick stays decisive even while the
            // targets are smoothed, and they reach the angular state the same tick, so
            // the sword reacts immediately. Inertia stays with the fixed-step spring.
            dynamics.addMouseImpulse(new Vec3(mouseDx * POSITION_IMPULSE, -mouseDy * POSITION_IMPULSE, 0));
            dynamics.addMouseAngularImpulse(new Vec3(-mouseDy * SWING_IMPULSE, mouseDx * SWING_IMPULSE, 0));
        }
        target = SwordDynamics.softJointTarget(target.add(
                new Vec3(filteredDx * POSITION_GAIN, -filteredDy * POSITION_GAIN, 0)).clampLength(1.45));
        // Pitch and yaw follow the mouse; the edge roll is owned by the guard pose,
        // never accumulated from horizontal motion (that spun the edge during strokes).
        targetRotation = SwordDynamics.softAngleTarget(targetRotation.add(
                new Vec3(-filteredDy * ROTATION_GAIN, filteredDx * ROTATION_GAIN, 0)));
    }

    /** Blade Mode playback: the recorded script owns position, rotation and velocity. */
    public void driveSample(BladeMode.Sample sample) {
        mouseFilter.reset();
        playbackPose = sample.pose();
        dynamics.driveKinematic(sample.pose().position(), sample.pose().rotation(),
                sample.velocity(), sample.angularVelocity());
    }

    /** Hands the state back to the spring after playback ends or is cancelled. */
    public void endPlayback() {
        playbackPose = null;
        dynamics.endPlayback();
    }

    public void step(double deltaSeconds) {
        if (playbackPose != null) return; // the script already placed the weapon this tick
        dynamics.step(target, targetRotation, deltaSeconds);
    }
}
