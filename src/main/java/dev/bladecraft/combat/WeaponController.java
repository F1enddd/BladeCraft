package dev.bladecraft.combat;

/** Platform-independent input adapter; tests can inject held-button and mouse events without desktop input. */
public final class WeaponController {
    private static final double STROKE_TURN_RATE = 9.0;
    private static final double STROKE_ACQUIRE_SECONDS = .15;
    private static final double STROKE_HOLD_SECONDS = .15;
    private static final double STROKE_RELEASE_SECONDS = .20;
    private final SwordDynamics dynamics = new SwordDynamics();
    private final MouseMotionFilter mouseFilter = new MouseMotionFilter();
    private BladeMode.Pose playbackPose;
    private Vec3 target = SwordDynamics.GUARD;
    private Vec3 targetRotation = SwordDynamics.GUARD_ROTATION;
    private Vec3 strokeDirection = Vec3.ZERO;
    private Vec3 previousStrokeDirection = Vec3.ZERO;
    private Vec3 strokeTarget = Vec3.ZERO;
    private double strokeStrength;
    private double strokeTargetStrength;
    private double strokeHold;

    public SwordDynamics dynamics() { return dynamics; }
    public Vec3 targetRotation() { return targetRotation; }
    public Vec3 strokeDirection() { return strokeDirection; }
    /** True while Blade Mode playback scripts the pose kinematically. */
    public boolean isPlayback() { return playbackPose != null; }
    /** Interpolates the low-rate controller sample for every rendered frame. */
    public Vec3 renderStrokeDirection(double partialTick) {
        return previousStrokeDirection.lerp(strokeDirection, Math.clamp(partialTick, 0, 1));
    }
    public void setGrip(Grip grip) { dynamics.setGrip(grip); }

    public void acceptInput(boolean attackHeld, boolean swordInMainHand, double mouseDx, double mouseDy) {
        if (!dynamics.isControlled()) {
            target = dynamics.position();
            targetRotation = dynamics.rotation();
        }
        dynamics.setControlled(attackHeld && swordInMainHand);
        if (!dynamics.isControlled()) {
            strokeHold = 0;
            mouseFilter.reset();
            return;
        }
        double rawMouseLength = Math.hypot(mouseDx, mouseDy);
        MouseMotionFilter.Motion motion = mouseFilter.accept(mouseDx, mouseDy);
        mouseDx = motion.x();
        mouseDy = motion.y();
        double mouseLength = Math.hypot(mouseDx, mouseDy);
        if (rawMouseLength > MouseMotionFilter.SUBPIXEL_DEAD_ZONE && mouseLength > .01) {
            strokeTarget = new Vec3(mouseDx, -mouseDy, 0).multiply(1.0 / mouseLength);
            strokeTargetStrength = Math.clamp(rawMouseLength / 24.0, 0, 1);
            strokeHold = STROKE_HOLD_SECONDS;
            dynamics.addMouseImpulse(new Vec3(mouseDx * .048, -mouseDy * .048, 0));
        }
        target = SwordDynamics.softJointTarget(target.add(new Vec3(mouseDx * .022, -mouseDy * .022, 0)).clampLength(1.45));
        targetRotation = SwordDynamics.softAngleTarget(targetRotation.add(
                new Vec3(-mouseDy * .03, mouseDx * .03, mouseDx * .002)));
    }

    /** Blade Mode playback: the recorded script owns position, rotation and velocity. */
    public void driveSample(BladeMode.Sample sample) {
        mouseFilter.reset();
        clearStrokeDirection();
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
        previousStrokeDirection = strokeDirection;
        if (playbackPose != null) return; // the script already placed the weapon this tick
        advanceStroke(deltaSeconds);
        dynamics.step(target, targetRotation, deltaSeconds);
    }

    private void advanceStroke(double deltaSeconds) {
        if (!(deltaSeconds > 0) || !Double.isFinite(deltaSeconds)) return;
        if (strokeHold > 0) {
            strokeHold = Math.max(0, strokeHold - deltaSeconds);
            if (strokeDirection.lengthSquared() < 1e-8) {
                strokeDirection = strokeTarget.multiply(Math.min(strokeTargetStrength, deltaSeconds / STROKE_ACQUIRE_SECONDS));
            } else {
                Vec3 heading = strokeDirection.normalized();
                double dot = Math.clamp(heading.dot(strokeTarget), -1, 1);
                double angle = Math.acos(dot);
                double turn = Math.min(angle, STROKE_TURN_RATE * deltaSeconds);
                if (angle > 1e-8) {
                    double fraction = turn / angle;
                    heading = heading.lerp(strokeTarget, fraction).normalized();
                }
                strokeStrength = Math.min(strokeTargetStrength,
                        strokeStrength + deltaSeconds / STROKE_ACQUIRE_SECONDS);
                strokeDirection = heading.multiply(strokeStrength);
            }
            if (strokeDirection.lengthSquared() < 1e-8 && strokeTarget.lengthSquared() > 0) {
                strokeStrength = Math.min(strokeTargetStrength, deltaSeconds / STROKE_ACQUIRE_SECONDS);
                strokeDirection = strokeTarget.multiply(strokeStrength);
            } else if (strokeDirection.lengthSquared() > 1e-8) {
                strokeStrength = strokeDirection.length();
            }
        } else if (strokeStrength > 0) {
            strokeStrength = Math.max(0, strokeStrength - deltaSeconds / STROKE_RELEASE_SECONDS);
            strokeDirection = strokeDirection.normalized().multiply(strokeStrength);
        }
        if (strokeStrength == 0) {
            strokeDirection = Vec3.ZERO;
            strokeTarget = Vec3.ZERO;
            strokeTargetStrength = 0;
        }
    }

    public void clearStrokeDirection() {
        strokeDirection = Vec3.ZERO;
        previousStrokeDirection = Vec3.ZERO;
        strokeTarget = Vec3.ZERO;
        strokeStrength = strokeTargetStrength = strokeHold = 0;
    }

}
